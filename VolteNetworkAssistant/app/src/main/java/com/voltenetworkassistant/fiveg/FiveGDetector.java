package com.voltenetworkassistant.fiveg;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.PersistableBundle;
import android.provider.Settings;
import android.telephony.CarrierConfigManager;
import android.telephony.ServiceState;
import android.telephony.SubscriptionInfo;
import android.telephony.SubscriptionManager;
import android.telephony.TelephonyManager;

import androidx.annotation.Nullable;

import com.voltenetworkassistant.data.LiveReadings;
import com.voltenetworkassistant.capability.FiveGDeviceHardwareEvaluator;
import com.voltenetworkassistant.capability.FiveGNetworkStepEvaluator;
import com.voltenetworkassistant.capability.FiveGSimStepEvaluator;
import com.voltenetworkassistant.hardware.DeviceHardwareScanner;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 5G diagnostics using public Android telephony APIs only. Results stay confidence-aware:
 * {@link FiveGDetectionStatus#UNKNOWN} is never promoted to unsupported.
 */
public final class FiveGDetector {

    /** Carrier config key (when exposed in bundle); not a public SDK constant on all API levels. */
    private static final String CARRIER_NR_AVAILABILITY = "carrier_nr_availability_bool";

    private FiveGDetector() {
    }

    public static FiveGReport analyze(Context context) {
        Context app = context.getApplicationContext();
        boolean cellular = hasCellular(app);
        boolean airplane = airplaneModeOn(app);
        boolean phoneGranted = LiveReadings.phoneGranted(app);

        FiveGDetectionResult permission = permissionResult(app, phoneGranted);
        FiveGDetectionResult apis = apiAvailabilityResult();

        FiveGDeviceInfo deviceInfo = readDeviceInfo();
        FiveGDetectionResult hardware = detectHardware(app, cellular, phoneGranted);

        TelephonyManager active = activeSubscriptionTelephony(app, phoneGranted);
        FiveGNetworkMonitor monitor = new FiveGNetworkMonitor();
        FiveGNetworkMonitor.Snapshot network = phoneGranted && active != null
                ? monitor.capture(app, active)
                : FiveGNetworkMonitor.emptySnapshot();

        FiveGDetectionResult currentNetwork = FiveGNetworkStepEvaluator.evaluate(
                phoneGranted, airplane, active, network);
        Boolean carrierNr =
                phoneGranted && active != null ? carrierNrFlag(app, active) : null;
        FiveGDetectionResult carrier =
                detectCarrierAvailability(app, phoneGranted, active, network, carrierNr);
        List<FiveGSimInfo> sims =
                readSims(app, phoneGranted, hardware, currentNetwork, carrier, carrierNr, network);

        FiveGDetectionResult overall = overallCompatibility(hardware, currentNetwork, carrier, airplane);

        return new FiveGReport(
                overall,
                hardware,
                currentNetwork,
                carrier,
                deviceInfo,
                sims,
                network,
                permission,
                apis,
                airplane,
                cellular);
    }

    private static FiveGDetectionResult permissionResult(Context context, boolean granted) {
        if (granted) {
            return new FiveGDetectionResult(
                    "Phone permission",
                    FiveGDetectionStatus.CONFIRMED,
                    "Granted",
                    "PackageManager / READ_PHONE_STATE",
                    "READ_PHONE_STATE (or READ_BASIC_PHONE_STATE) is granted.",
                    "Does not grant carrier-privileged modem introspection.");
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                && context.checkSelfPermission(Manifest.permission.READ_BASIC_PHONE_STATE)
                == PackageManager.PERMISSION_GRANTED) {
            return new FiveGDetectionResult(
                    "Phone permission",
                    FiveGDetectionStatus.SUPPORTED,
                    "Basic phone state granted",
                    "READ_BASIC_PHONE_STATE",
                    "Limited telephony APIs may work.",
                    "Some network and SIM fields still unavailable.");
        }
        return new FiveGDetectionResult(
                "Phone permission",
                FiveGDetectionStatus.UNKNOWN,
                "Not granted",
                "Permission check",
                "READ_PHONE_STATE was denied or not requested.",
                "SIM and live network detection cannot run.");
    }

    private static FiveGDetectionResult apiAvailabilityResult() {
        StringBuilder evidence = new StringBuilder();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            evidence.append("FEATURE_TELEPHONY_NR (API 29+); ");
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            evidence.append("TelephonyDisplayInfo, ServiceState.getNrState (API 30+); ");
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            evidence.append("TelephonyCallback display listener (API 31+); ");
        }
        return new FiveGDetectionResult(
                "API availability",
                FiveGDetectionStatus.CONFIRMED,
                "SDK " + Build.VERSION.SDK_INT,
                evidence.toString().trim(),
                "Version-gated public telephony APIs with fallbacks.",
                "getSupportedRadioAccessFamily() needs permission and is often blocked for normal apps.");
    }

    /** Step 1 only: 5G NR hardware (see {@link FiveGDeviceHardwareEvaluator} / {@code DeviceHardware5GDetector}). */
    private static FiveGDetectionResult detectHardware(Context context, boolean cellular, boolean phoneGranted) {
        return FiveGDeviceHardwareEvaluator.evaluate(context, cellular, phoneGranted);
    }

    private static FiveGDetectionResult detectCarrierAvailability(
            Context context,
            boolean phoneGranted,
            @Nullable TelephonyManager active,
            FiveGNetworkMonitor.Snapshot network,
            @Nullable Boolean carrierNr) {
        if (!phoneGranted || active == null) {
            return new FiveGDetectionResult(
                    "Carrier / network 5G availability",
                    FiveGDetectionStatus.UNKNOWN,
                    null,
                    "CarrierConfigManager",
                    "Need phone permission and active subscription.",
                    "Cannot read carrier bundle without subscription context.");
        }

        String registration = network.registrationLabel;
        Boolean roaming = network.roaming;

        if (Boolean.FALSE.equals(carrierNr)) {
            return new FiveGDetectionResult(
                    "Carrier / network 5G availability",
                    FiveGDetectionStatus.NOT_DETECTED,
                    "Carrier config: NR not available",
                    "CarrierConfig " + CARRIER_NR_AVAILABILITY,
                    "Carrier bundle indicates NR is not available for this profile.",
                    "Roaming or outdated carrier config may differ.");
        }
        if (Boolean.TRUE.equals(carrierNr)) {
            return new FiveGDetectionResult(
                    "Carrier / network 5G availability",
                    FiveGDetectionStatus.SUPPORTED,
                    "Carrier config: NR available",
                    "CarrierConfig " + CARRIER_NR_AVAILABILITY,
                    "Carrier profile allows NR capability on device.",
                    "Does not guarantee 5G signal at your location.");
        }

        if ("In service".equals(registration)
                && network.nrStateLabel != null
                && !network.nrStateLabel.toLowerCase(Locale.ROOT).contains("none")) {
            return new FiveGDetectionResult(
                    "Carrier / network 5G availability",
                    FiveGDetectionStatus.POSSIBLE,
                    "Registered with NR state signal",
                    "ServiceState + NR state",
                    "Network registered and modem exposes NR state hints.",
                    "Carrier bundle boolean was not readable.");
        }

        String roamingNote = roaming == null ? "" : roaming ? " Roaming." : " Home network.";
        return new FiveGDetectionResult(
                "Carrier / network 5G availability",
                FiveGDetectionStatus.UNKNOWN,
                registration,
                "ServiceState / carrier config",
                "No direct carrier 5G availability flag." + roamingNote,
                "Coverage and plan eligibility are outside this app.");
    }

    private static List<FiveGSimInfo> readSims(
            Context context,
            boolean phoneGranted,
            FiveGDetectionResult hardware,
            FiveGDetectionResult network,
            FiveGDetectionResult carrier,
            @Nullable Boolean carrierNrAvailability,
            FiveGNetworkMonitor.Snapshot networkSnapshot) {
        List<FiveGSimInfo> list = new ArrayList<>();
        if (!phoneGranted) {
            return list;
        }
        SubscriptionManager sm = subscriptionManager(context);
        if (sm == null) {
            return list;
        }
        try {
            List<SubscriptionInfo> subs = sm.getActiveSubscriptionInfoList();
            if (subs == null || subs.isEmpty()) {
                list.add(emptySimSlot(0, "Absent"));
                return list;
            }
            TelephonyManager base = telephony(context);
            for (SubscriptionInfo info : subs) {
                int slot = info.getSimSlotIndex();
                TelephonyManager perSub = base;
                if (base != null) {
                    perSub = base.createForSubscriptionId(info.getSubscriptionId());
                }
                String state = simStateLabel(perSub, slot);
                boolean ready = "Ready".equals(state);
                FiveGDetectionResult eligibility = FiveGSimStepEvaluator.evaluate(
                        ready, hardware, network, carrier, carrierNrAvailability, networkSnapshot);
                list.add(new FiveGSimInfo(
                        slot,
                        "SIM " + (slot + 1),
                        info.getDisplayName() == null ? null : info.getDisplayName().toString(),
                        info.getCarrierName() == null ? null : info.getCarrierName().toString(),
                        emptyToNull(info.getCountryIso()),
                        perSub == null ? null : emptyToNull(perSub.getNetworkOperatorName()),
                        state,
                        ready,
                        eligibility));
            }
        } catch (SecurityException exception) {
            return list;
        }
        return list;
    }

    private static FiveGSimInfo emptySimSlot(int slot, String state) {
        return new FiveGSimInfo(
                slot,
                "SIM " + (slot + 1),
                null,
                null,
                null,
                null,
                state,
                false,
                new FiveGDetectionResult(
                        "5G SIM eligibility",
                        FiveGDetectionStatus.UNKNOWN,
                        null,
                        "SubscriptionManager",
                        "No active SIM profile.",
                        "SIM READY alone does not prove 5G eligibility."));
    }

    private static FiveGDetectionResult overallCompatibility(
            FiveGDetectionResult hardware,
            FiveGDetectionResult network,
            FiveGDetectionResult carrier,
            boolean airplane) {
        if (airplane) {
            return new FiveGDetectionResult(
                    "Overall 5G compatibility",
                    FiveGDetectionStatus.NOT_DETECTED,
                    "Radio off",
                    "Airplane mode",
                    "Checks require cellular radio.",
                    "Disable airplane mode to re-run.");
        }
        if (network.status == FiveGDetectionStatus.CONFIRMED) {
            return new FiveGDetectionResult(
                    "Overall 5G compatibility",
                    FiveGDetectionStatus.CONFIRMED,
                    "Connected to 5G indicators",
                    network.evidenceSource,
                    "Live network shows 5G/NR or NSA/advanced display evidence.",
                    "Diagnostic only; not a speed or coverage guarantee.");
        }
        if (hardware.status == FiveGDetectionStatus.CONFIRMED
                && (network.status == FiveGDetectionStatus.SUPPORTED
                || carrier.status == FiveGDetectionStatus.SUPPORTED
                || carrier.status == FiveGDetectionStatus.POSSIBLE)) {
            return new FiveGDetectionResult(
                    "Overall 5G compatibility",
                    FiveGDetectionStatus.SUPPORTED,
                    "5G-capable; not on 5G now",
                    hardware.evidenceSource + "; " + network.evidenceSource,
                    "Hardware supports 5G; current RAT or carrier signals are non-NR.",
                    "Move to 5G coverage or check carrier settings.");
        }
        if (hardware.status == FiveGDetectionStatus.CONFIRMED) {
            return new FiveGDetectionResult(
                    "Overall 5G compatibility",
                    FiveGDetectionStatus.SUPPORTED,
                    "5G hardware indicated",
                    hardware.evidenceSource,
                    "Device declares 5G hardware; network/carrier inconclusive.",
                    "See detail cards for UNKNOWN areas.");
        }
        if (hardware.status == FiveGDetectionStatus.NOT_DETECTED) {
            return new FiveGDetectionResult(
                    "Overall 5G compatibility",
                    FiveGDetectionStatus.NOT_DETECTED,
                    null,
                    hardware.evidenceSource,
                    hardware.reason,
                    hardware.limitation);
        }
        return new FiveGDetectionResult(
                "Overall 5G compatibility",
                FiveGDetectionStatus.UNKNOWN,
                null,
                "Combined telephony signals",
                "Insufficient confirmed evidence for hardware and/or network.",
                "Do not infer unsupported from UNKNOWN alone.");
    }

    @Nullable
    private static Long readRadioAccessFamily(Context context, boolean phoneGranted) {
        if (!phoneGranted || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return null;
        }
        TelephonyManager tm = telephony(context);
        if (tm == null) {
            return null;
        }
        try {
            long families = tm.getSupportedRadioAccessFamily();
            return families == 0 ? null : families;
        } catch (NoSuchMethodError error) {
            return null;
        } catch (RuntimeException exception) {
            return null;
        }
    }

    @Nullable
    private static Boolean carrierNrFlag(Context context, TelephonyManager telephony) {
        if (!LiveReadings.phoneGranted(context)) {
            return null;
        }
        CarrierConfigManager manager =
                (CarrierConfigManager) context.getSystemService(Context.CARRIER_CONFIG_SERVICE);
        if (manager == null || telephony == null) {
            return null;
        }
        try {
            int subId = SubscriptionManager.INVALID_SUBSCRIPTION_ID;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                subId = telephony.getSubscriptionId();
            }
            PersistableBundle bundle = subId != SubscriptionManager.INVALID_SUBSCRIPTION_ID
                    ? manager.getConfigForSubId(subId)
                    : manager.getConfig();
            if (bundle == null || !bundle.containsKey(CARRIER_NR_AVAILABILITY)) {
                return null;
            }
            return bundle.getBoolean(CARRIER_NR_AVAILABILITY);
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private static FiveGDeviceInfo readDeviceInfo() {
        return new FiveGDeviceInfo(
                emptyToNull(Build.MANUFACTURER),
                emptyToNull(Build.MODEL),
                emptyToNull(Build.DEVICE),
                emptyToNull(Build.PRODUCT),
                emptyToNull(Build.HARDWARE),
                emptyToNull(Build.BOARD),
                DeviceHardwareScanner.chipsetSummaryLine(),
                Build.VERSION.SDK_INT);
    }

    @Nullable
    private static TelephonyManager activeSubscriptionTelephony(Context context, boolean phoneGranted) {
        if (!phoneGranted) {
            return null;
        }
        TelephonyManager base = telephony(context);
        if (base == null) {
            return null;
        }
        SubscriptionManager sm = subscriptionManager(context);
        if (sm == null) {
            return base;
        }
        try {
            int defaultId = SubscriptionManager.getDefaultDataSubscriptionId();
            if (defaultId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
                return base.createForSubscriptionId(defaultId);
            }
            List<SubscriptionInfo> list = sm.getActiveSubscriptionInfoList();
            if (list != null && !list.isEmpty()) {
                return base.createForSubscriptionId(list.get(0).getSubscriptionId());
            }
        } catch (RuntimeException ignored) {
            return base;
        }
        return base;
    }

    private static int safeDataNetworkType(TelephonyManager tm) {
        try {
            return tm.getDataNetworkType();
        } catch (RuntimeException exception) {
            return TelephonyManager.NETWORK_TYPE_UNKNOWN;
        }
    }

    private static String simStateLabel(@Nullable TelephonyManager tm, int slot) {
        if (tm == null) {
            return "Unknown";
        }
        try {
            int state = tm.getSimState(slot);
            switch (state) {
                case TelephonyManager.SIM_STATE_READY:
                    return "Ready";
                case TelephonyManager.SIM_STATE_ABSENT:
                    return "Absent";
                case TelephonyManager.SIM_STATE_PIN_REQUIRED:
                case TelephonyManager.SIM_STATE_PUK_REQUIRED:
                case TelephonyManager.SIM_STATE_NETWORK_LOCKED:
                    return "Locked";
                default:
                    return "Unavailable";
            }
        } catch (RuntimeException exception) {
            return "Unknown";
        }
    }

    private static boolean hasCellular(Context context) {
        try {
            return context.getPackageManager().hasSystemFeature(PackageManager.FEATURE_TELEPHONY);
        } catch (RuntimeException exception) {
            return false;
        }
    }

    private static boolean airplaneModeOn(Context context) {
        try {
            return Settings.Global.getInt(
                    context.getContentResolver(), Settings.Global.AIRPLANE_MODE_ON, 0) != 0;
        } catch (RuntimeException exception) {
            return false;
        }
    }

    @Nullable
    private static TelephonyManager telephony(Context context) {
        try {
            return (TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE);
        } catch (RuntimeException exception) {
            return null;
        }
    }

    @Nullable
    private static SubscriptionManager subscriptionManager(Context context) {
        try {
            return (SubscriptionManager) context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE);
        } catch (RuntimeException exception) {
            return null;
        }
    }

    @Nullable
    private static String emptyToNull(@Nullable String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        return value.trim();
    }

    private static long nrRadioBitmask() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return FiveGTelephonyCompat.NETWORK_TYPE_BITMASK_NR;
        }
        return 0L;
    }

    private static String join(@Nullable String a, @Nullable String b) {
        if (a == null) {
            return b == null ? "" : b;
        }
        if (b == null) {
            return a;
        }
        return a + " / " + b;
    }
}