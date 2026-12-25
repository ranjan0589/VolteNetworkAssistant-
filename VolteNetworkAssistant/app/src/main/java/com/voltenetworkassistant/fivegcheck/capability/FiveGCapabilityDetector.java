package com.voltenetworkassistant.fivegcheck.capability;


import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.provider.Settings;
import android.telephony.TelephonyManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.voltenetworkassistant.fivegcheck.FiveGNetworkMonitor;
import com.voltenetworkassistant.fivegcheck.hardware.FiveGDatabaseLoader;
import com.voltenetworkassistant.fivegcheck.hardware.FiveGSupportedDevicesCatalog;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Evidence-based 5G capability matrix: modem, RF (from verified DB), SA/NSA, carrier, SIM, live RAT.
 * Does not infer bands or SA/NSA from chipset marketing names alone.
 */
public final class FiveGCapabilityDetector {

    private FiveGCapabilityDetector() {
    }

    @NonNull
    public static List<HardwareCapabilityResult> detect(
            @NonNull Context context,
            @Nullable DeviceSpecificationRecord dbRecord) {
        Context app = context.getApplicationContext();
        List<HardwareCapabilityResult> out = new ArrayList<>();
        boolean cellular =
                TelephonyCapabilityProbe.hasFeature(app, PackageManager.FEATURE_TELEPHONY);
        boolean phoneRestricted = TelephonyCapabilityProbe.phonePermissionRestricted(app);
        Boolean nrFeature = TelephonyCapabilityProbe.hasNrFeature(app);
        Long ratFamily = TelephonyCapabilityProbe.supportedRadioAccessFamily(app);
        Boolean carrierNr = TelephonyCapabilityProbe.carrierNrAvailability(app);
        FiveGNetworkMonitor.Snapshot network = TelephonyCapabilityProbe.networkSnapshot(app);
        int dataType = TelephonyCapabilityProbe.dataNetworkType(app);
        boolean airplane = airplaneOn(app);

        out.add(result(
                "5g_modem_cellular",
                "Cellular modem present",
                cellular ? CapabilityStatus.SUPPORTED : CapabilityStatus.NOT_SUPPORTED,
                cellular ? "Telephony hardware" : "No telephony feature",
                ev("PackageManager.FEATURE_TELEPHONY",
                        cellular ? "Declared" : "Not declared",
                        cellular ? CapabilityStatus.SUPPORTED : CapabilityStatus.NOT_SUPPORTED)));

        out.add(lteDeviceCapability(app, cellular, dbRecord));
        out.add(nrModemHardware(app, nrFeature, ratFamily, dbRecord));
        out.add(dbBands(dbRecord));
        out.add(dbSaNsa(dbRecord, "5g_sa_standalone", "5G SA (standalone)", true));
        out.add(dbSaNsa(dbRecord, "5g_nsa_non_standalone", "5G NSA (non-standalone)", false));
        out.add(carrierCompatibility(carrierNr, phoneRestricted));
        out.add(simEligibilityNote(phoneRestricted));
        out.add(liveConnection(
                airplane, phoneRestricted, dataType, network, nrFeature, dbRecord));

        return out;
    }

    private static HardwareCapabilityResult lteDeviceCapability(
            Context app,
            boolean cellular,
            DeviceSpecificationRecord dbRecord) {
        List<CapabilityEvidence> evidence = new ArrayList<>();
        CapabilityStatus status = CapabilityStatus.UNKNOWN;
        String value = null;

        if (!cellular) {
            return result("5g_lte_device", "LTE device capability", CapabilityStatus.NOT_SUPPORTED,
                    "No cellular modem", evidence);
        }

        if (dbRecord != null && !dbRecord.lteBands.isEmpty()) {
            status = CapabilityStatus.SUPPORTED;
            value = "LTE bands (verified variant): " + joinBands(dbRecord.lteBands);
            evidence.add(ev("Device specification DB", dbRecord.displayName, CapabilityStatus.SUPPORTED));
        } else {
            evidence.add(ev("Device specification DB", "No exact variant match", CapabilityStatus.UNKNOWN));
        }

        boolean lteRat = dataTypeSafe(app) == TelephonyManager.NETWORK_TYPE_LTE;
        if (lteRat) {
            evidence.add(ev("TelephonyManager.getDataNetworkType()",
                    "Currently on LTE",
                    CapabilityStatus.SUPPORTED));
            if (status == CapabilityStatus.UNKNOWN) {
                status = CapabilityStatus.POSSIBLE;
                value = "On LTE now; device band list unknown without DB match";
            }
        } else {
            evidence.add(ev("Live RAT",
                    "Not on LTE at check time",
                    CapabilityStatus.UNKNOWN));
        }

        if (status == CapabilityStatus.UNKNOWN && cellular) {
            status = CapabilityStatus.POSSIBLE;
            value = "Cellular device; LTE capability not verified without DB or live LTE RAT";
        }

        return result("5g_lte_device", "LTE device capability", status, value, evidence);
    }

    private static int dataTypeSafe(Context app) {
        if (TelephonyCapabilityProbe.phonePermissionRestricted(app)) {
            return TelephonyManager.NETWORK_TYPE_UNKNOWN;
        }
        return TelephonyCapabilityProbe.dataNetworkType(app);
    }

    private static HardwareCapabilityResult nrModemHardware(
            Context app,
            Boolean nrFeature,
            Long ratFamily,
            DeviceSpecificationRecord dbRecord) {
        List<CapabilityEvidence> evidence = new ArrayList<>();
        CapabilityStatus status = CapabilityStatus.UNKNOWN;
        String value = null;

        DeviceVariantKey key = DeviceVariantKey.fromBuild();
        FiveGSupportedDevicesCatalog.LookupResult listHit =
                FiveGSupportedDevicesCatalog.get(app).lookup(key);
        if (listHit != null && listHit.row.is5G) {
            String title =
                    listHit.row.marketingName.isEmpty()
                            ? listHit.row.model
                            : listHit.row.marketingName;
            evidence.add(
                    ev(
                            FiveGDatabaseLoader.ASSET_5G_LIST,
                            "model="
                                    + listHit.row.model
                                    + " · "
                                    + listHit.matchedBuildField,
                            CapabilityStatus.SUPPORTED));
            return result(
                    "5g_nr_modem_rf",
                    "5G NR modem / RF (device)",
                    CapabilityStatus.SUPPORTED,
                    title + " (5g_supported_devices.json)",
                    evidence);
        }
        if (listHit != null && !listHit.row.is5G) {
            evidence.add(
                    ev(
                            FiveGDatabaseLoader.ASSET_5G_LIST,
                            "is5G=false for model " + listHit.row.model,
                            CapabilityStatus.NOT_SUPPORTED));
            return result(
                    "5g_nr_modem_rf",
                    "5G NR modem / RF (device)",
                    CapabilityStatus.NOT_SUPPORTED,
                    "Listed as non-5G in 5g_supported_devices.json",
                    evidence);
        }
        String modelLabel = key.model.isEmpty() ? "(empty Build.MODEL)" : key.model;
        evidence.add(
                ev(
                        FiveGDatabaseLoader.ASSET_5G_LIST,
                        "No row for Build.MODEL=" + modelLabel,
                        CapabilityStatus.NOT_SUPPORTED));
        return result(
                "5g_nr_modem_rf",
                "5G NR modem / RF (device)",
                CapabilityStatus.NOT_SUPPORTED,
                "Build.MODEL not in 5g_supported_devices.json",
                evidence);
    }

    private static HardwareCapabilityResult dbBands(DeviceSpecificationRecord dbRecord) {
        if (dbRecord == null) {
            return result(
                    "5g_db_variant",
                    "Exact device variant (database)",
                    CapabilityStatus.UNKNOWN,
                    "No verified variant match",
                    ev("Device specification DB",
                            "Fingerprint/model not in offline DB",
                            CapabilityStatus.UNKNOWN));
        }
        String variant = dbRecord.displayName
                + (dbRecord.regionalVariant != null ? " · " + dbRecord.regionalVariant : "");
        return result(
                "5g_db_variant",
                "Exact device variant (database)",
                CapabilityStatus.SUPPORTED,
                variant,
                ev("Device specification DB", "Match score " + dbRecord.matchScore,
                        CapabilityStatus.SUPPORTED));
    }

    private static HardwareCapabilityResult dbSaNsa(
            DeviceSpecificationRecord dbRecord,
            String id,
            String label,
            boolean sa) {
        if (dbRecord == null) {
            return result(id, label, CapabilityStatus.UNKNOWN, null,
                    ev("Device specification DB", "No variant match — cannot verify",
                            CapabilityStatus.UNKNOWN));
        }
        Boolean flag = sa ? dbRecord.nrSa : dbRecord.nrNsa;
        if (flag == null) {
            return result(id, label, CapabilityStatus.UNKNOWN, "Not in DB record",
                    ev("Device specification DB", "Field absent", CapabilityStatus.UNKNOWN));
        }
        CapabilityStatus status = flag ? CapabilityStatus.SUPPORTED : CapabilityStatus.NOT_SUPPORTED;
        return result(id, label, status, flag ? "Yes (verified variant)" : "No (verified variant)",
                ev("Device specification DB", dbRecord.displayName, status));
    }

    private static HardwareCapabilityResult carrierCompatibility(
            Boolean carrierNr, boolean phoneRestricted) {
        if (phoneRestricted) {
            return result(
                    "5g_carrier_profile",
                    "Carrier 5G profile (on-device)",
                    CapabilityStatus.RESTRICTED,
                    "Phone permission required",
                    ev("READ_PHONE_STATE", "Denied", CapabilityStatus.RESTRICTED));
        }
        if (Boolean.TRUE.equals(carrierNr)) {
            return result(
                    "5g_carrier_profile",
                    "Carrier 5G profile (on-device)",
                    CapabilityStatus.SUPPORTED,
                    "Carrier config allows NR",
                    ev("CarrierConfigManager.carrier_nr_availability_bool", "true",
                            CapabilityStatus.SUPPORTED));
        }
        if (Boolean.FALSE.equals(carrierNr)) {
            return result(
                    "5g_carrier_profile",
                    "Carrier 5G profile (on-device)",
                    CapabilityStatus.NOT_SUPPORTED,
                    "Carrier config: NR not available",
                    ev("CarrierConfigManager.carrier_nr_availability_bool", "false",
                            CapabilityStatus.NOT_SUPPORTED));
        }
        return result(
                "5g_carrier_profile",
                "Carrier 5G profile (on-device)",
                CapabilityStatus.UNKNOWN,
                "Carrier NR flag not exposed",
                ev("CarrierConfigManager", "Key missing or unreadable", CapabilityStatus.UNKNOWN));
    }

    private static HardwareCapabilityResult simEligibilityNote(boolean phoneRestricted) {
        if (phoneRestricted) {
            return result(
                    "5g_sim_eligibility",
                    "SIM / plan eligibility",
                    CapabilityStatus.RESTRICTED,
                    "Cannot read SIM with current permission",
                    ev("SubscriptionManager", "Restricted", CapabilityStatus.RESTRICTED));
        }
        return result(
                "5g_sim_eligibility",
                "SIM / plan eligibility",
                CapabilityStatus.UNKNOWN,
                "SIM READY ≠ 5G plan; contact carrier",
                ev("Policy",
                        "Eligibility is billing/provisioning — not provable from hardware APIs alone",
                        CapabilityStatus.UNKNOWN));
    }

    private static HardwareCapabilityResult liveConnection(
            boolean airplane,
            boolean phoneRestricted,
            int dataType,
            FiveGNetworkMonitor.Snapshot network,
            Boolean nrFeature,
            DeviceSpecificationRecord dbRecord) {
        List<CapabilityEvidence> evidence = new ArrayList<>();
        if (airplane) {
            return result("5g_live_connection", "Current 5G connection", CapabilityStatus.NOT_SUPPORTED,
                    "Airplane mode",
                    ev("Settings.Global.AIRPLANE_MODE_ON", "true", CapabilityStatus.NOT_SUPPORTED));
        }
        if (phoneRestricted) {
            return result("5g_live_connection", "Current 5G connection", CapabilityStatus.RESTRICTED,
                    "Phone permission required",
                    ev("READ_PHONE_STATE", "Denied", CapabilityStatus.RESTRICTED));
        }

        boolean nrRat = dataType == TelephonyConstants.NETWORK_TYPE_NR;
        String override = network.displayOverrideLabel;
        String nrState = network.nrStateLabel;
        boolean nsaUi = override != null && override.toLowerCase(Locale.ROOT).contains("nsa");
        boolean saStyle = nrRat;
        boolean nrSignal = nrState != null && nrState.toLowerCase(Locale.ROOT).contains("connected");

        CapabilityStatus status = CapabilityStatus.UNKNOWN;
        String value = network.dataNetworkLabel;

        if (nrRat) {
            status = CapabilityStatus.SUPPORTED;
            value = "On 5G NR RAT (SA-style data)";
            evidence.add(ev("getDataNetworkType", "NETWORK_TYPE_NR", CapabilityStatus.SUPPORTED));
        } else if (nrSignal) {
            status = CapabilityStatus.SUPPORTED;
            value = "NR modem state: " + nrState;
            evidence.add(ev("ServiceState NR state", nrState, CapabilityStatus.SUPPORTED));
        } else if (nsaUi) {
            status = CapabilityStatus.SUPPORTED;
            value = override;
            evidence.add(ev("TelephonyDisplayInfo", override, CapabilityStatus.SUPPORTED));
        } else if (dataType == TelephonyManager.NETWORK_TYPE_LTE) {
            status = CapabilityStatus.NOT_SUPPORTED;
            value = "On LTE — not on 5G now";
            evidence.add(ev("getDataNetworkType", "LTE", CapabilityStatus.NOT_SUPPORTED));
            if (Boolean.TRUE.equals(nrFeature) || (dbRecord != null && !dbRecord.nrBands.isEmpty())) {
                evidence.add(ev("Hardware/DB",
                        "Device is 5G-capable; LTE link is not proof of incompatibility",
                        CapabilityStatus.POSSIBLE));
            }
        } else {
            evidence.add(ev("Live RAT", value != null ? value : "unknown", CapabilityStatus.UNKNOWN));
        }

        return result("5g_live_connection", "Current 5G connection", status, value, evidence);
    }

    private static boolean airplaneOn(Context context) {
        try {
            return Settings.Global.getInt(
                    context.getContentResolver(), Settings.Global.AIRPLANE_MODE_ON, 0) != 0;
        } catch (RuntimeException exception) {
            return false;
        }
    }

    private static String joinBands(List<String> bands) {
        if (bands.size() <= 8) {
            return android.text.TextUtils.join(", ", bands);
        }
        return android.text.TextUtils.join(", ", bands.subList(0, 8)) + "… (+" + (bands.size() - 8) + ")";
    }

    private static HardwareCapabilityResult result(
            String id,
            String label,
            CapabilityStatus status,
            String value,
            CapabilityEvidence single) {
        List<CapabilityEvidence> list = new ArrayList<>();
        list.add(single);
        return result(id, label, status, value, list);
    }

    private static HardwareCapabilityResult result(
            String id,
            String label,
            CapabilityStatus status,
            String value,
            List<CapabilityEvidence> evidence) {
        return new HardwareCapabilityResult(id, label, status, value, evidence);
    }

    private static CapabilityEvidence ev(String source, String detail, CapabilityStatus suggests) {
        return new CapabilityEvidence(source, detail, suggests);
    }
}