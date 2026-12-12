package com.voltenetworkassistant.hardware.fiveg;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.telephony.TelephonyManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.voltenetworkassistant.capability.DeviceVariantKey;
import com.voltenetworkassistant.hardware.fiveg.FiveGDatabaseLoader;
import com.voltenetworkassistant.hardware.ChipsetAnalyzer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Collects hardware-only evidence rows for 5G NR capability. Does not decide final pass/fail.
 *
 * <p>Checks run on every phone (dynamic APIs), in order:
 * <ul>
 *   <li><b>H0</b> — {@link android.content.pm.PackageManager#FEATURE_TELEPHONY}</li>
 *   <li><b>H1</b> — {@code FEATURE_TELEPHONY_NR} (API 29+)</li>
 *   <li><b>H8 + H1A</b> — when H1 is false: inconclusive flag + scan OEM NR feature strings</li>
 *   <li><b>H2</b> — {@link TelephonyManager#getSupportedRadioAccessFamily()} NR bitmask (API 33+)</li>
 *   <li><b>H3</b> — {@link FiveGDeviceDatabase} / {@code 5g_supported_devices.json}</li>
 *   <li><b>H4</b> — {@link com.voltenetworkassistant.hardware.ChipsetAnalyzer} / SOC_MODEL</li>
 *   <li><b>H5</b> — {@link android.os.Build#getRadioVersion()} modem/baseband patterns</li>
 *   <li><b>H3</b> — {@code 5g_supported_devices.json}: {@code Build.MODEL} = JSON {@code model}, {@code is5G}</li>
 * </ul>
 *
 * <p>Never reads: SIM state, carrier_nr_availability_bool, getDataNetworkType(), NR display override.
 */
public final class FiveGHardwareScanner {

    private static final String FEATURE_TELEPHONY = PackageManager.FEATURE_TELEPHONY;
    private static final String FEATURE_TELEPHONY_NR = "android.hardware.telephony.nr";
    private static final long NETWORK_TYPE_BITMASK_NR = 524288L;

    private FiveGHardwareScanner() {
    }

    @NonNull
    public static ScanPayload scan(@NonNull Context context, boolean phoneGranted) {
        Context app = context.getApplicationContext();
        DeviceVariantKey key = DeviceVariantKey.fromBuild();
        PackageManager pm = app.getPackageManager();
        List<FiveGHardwareEvidence> evidence = new ArrayList<>();

        boolean telephony = hasSystemFeature(pm, FEATURE_TELEPHONY);
        if (!telephony) {
            evidence.add(
                    new FiveGHardwareEvidence(
                            "H0",
                            FiveGHardwareEvidence.Kind.NEGATIVE,
                            "No telephony hardware feature",
                            "PackageManager.FEATURE_TELEPHONY",
                            "Wi‑Fi-only or non-cellular product"));
            return new ScanPayload(key, null, evidence);
        }
        evidence.add(
                new FiveGHardwareEvidence(
                        "H0",
                        FiveGHardwareEvidence.Kind.POSITIVE,
                        "Cellular telephony declared",
                        "PackageManager.FEATURE_TELEPHONY",
                        null));

        // --- H1 / H8: OS-declared NR telephony feature (strong when true; false alone is not LTE-only proof).
        Boolean nrFeature = readNrFeature(pm);
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            evidence.add(
                    new FiveGHardwareEvidence(
                            "H1",
                            FiveGHardwareEvidence.Kind.UNAVAILABLE,
                            "NR feature not exposed before API 29",
                            "PackageManager.FEATURE_TELEPHONY_NR",
                            "Android " + Build.VERSION.SDK_INT));
        } else if (Boolean.TRUE.equals(nrFeature)) {
            evidence.add(
                    new FiveGHardwareEvidence(
                            "H1",
                            FiveGHardwareEvidence.Kind.POSITIVE,
                            FiveGHardwareEvidence.Strength.STRONG,
                            "Android declares 5G NR telephony",
                            "PackageManager.FEATURE_TELEPHONY_NR",
                            "hasSystemFeature=true",
                            FiveGHardwareApiReference.H1_FEATURE_TELEPHONY_NR,
                            false,
                            "true"));
        } else if (Boolean.FALSE.equals(nrFeature)) {
            evidence.add(
                    new FiveGHardwareEvidence(
                            "H8",
                            FiveGHardwareEvidence.Kind.INCONCLUSIVE,
                            "FEATURE_TELEPHONY_NR=false on this build",
                            "PackageManager.FEATURE_TELEPHONY_NR",
                            "OEMs sometimes omit the flag on 5G phones — modem capability checks below"));
            evidence.addAll(probeAlternateNrFeatures(pm));
        } else {
            evidence.add(
                    new FiveGHardwareEvidence(
                            "H1",
                            FiveGHardwareEvidence.Kind.UNAVAILABLE,
                            "NR feature unreadable",
                            "PackageManager.FEATURE_TELEPHONY_NR",
                            null));
        }

        // --- H2: modem-supported RAT families (hardware modem capability, not current connection).
        evidence.add(probeRadioAccessFamily(app, phoneGranted));

        // --- H3: optional verified SKU file — missing match is normal for most handsets.
        FiveGDeviceDatabase.LookupHit dbHit = FiveGDeviceDatabase.get(app).lookup(key);
        evidence.add(databaseEvidence(key, dbHit));

        // --- H4 / H5: SoC and baseband software identity (weaker than H1/H2; verdict → POSSIBLE).
        ChipsetAnalyzer.Result chipset = ChipsetAnalyzer.analyze();
        evidence.add(socEvidence(chipset));
        evidence.add(modemSoftwareEvidence());

        String soc = formatSoc(chipset);
        return new ScanPayload(key, soc, evidence);
    }

    @NonNull
    private static FiveGHardwareEvidence probeRadioAccessFamily(Context context, boolean phoneGranted) {
        if (Build.VERSION.SDK_INT < FiveGHardwareApiReference.H2_SUPPORTED_RADIO_ACCESS_FAMILY) {
            return new FiveGHardwareEvidence(
                    "H2",
                    FiveGHardwareEvidence.Kind.UNAVAILABLE,
                    FiveGHardwareEvidence.Strength.NONE,
                    "getSupportedRadioAccessFamily() requires API 33+",
                    "TelephonyManager.getSupportedRadioAccessFamily()",
                    "SDK " + Build.VERSION.SDK_INT,
                    FiveGHardwareApiReference.H2_SUPPORTED_RADIO_ACCESS_FAMILY,
                    true,
                    null);
        }
        // Device-level modem capability — not tied to default data SIM / subscription.
        TelephonyManager tm = telephony(context);
        if (tm == null) {
            return new FiveGHardwareEvidence(
                    "H2",
                    FiveGHardwareEvidence.Kind.UNAVAILABLE,
                    "Telephony service missing",
                    "TelephonyManager",
                    null);
        }
        try {
            long families = tm.getSupportedRadioAccessFamily();
            if (families == 0L) {
                return new FiveGHardwareEvidence(
                        "H2",
                        FiveGHardwareEvidence.Kind.INCONCLUSIVE,
                        "RAT family returned zero",
                        "TelephonyManager.getSupportedRadioAccessFamily()",
                        "Not treated as proof of LTE-only");
            }
            if ((families & NETWORK_TYPE_BITMASK_NR) != 0L) {
                return new FiveGHardwareEvidence(
                        "H2",
                        FiveGHardwareEvidence.Kind.POSITIVE,
                        FiveGHardwareEvidence.Strength.STRONG,
                        "Modem RAT bitmask includes NR",
                        "TelephonyManager.getSupportedRadioAccessFamily()",
                        "DEVICE-level TelephonyManager (not subscription-specific)",
                        FiveGHardwareApiReference.H2_SUPPORTED_RADIO_ACCESS_FAMILY,
                        phoneGranted,
                        "0x" + Long.toHexString(families));
            }
            return new FiveGHardwareEvidence(
                    "H2",
                    FiveGHardwareEvidence.Kind.INCONCLUSIVE,
                    "RAT bitmask has no NR bit",
                    "TelephonyManager.getSupportedRadioAccessFamily()",
                    "May still be 5G if API data is incomplete on this build");
        } catch (SecurityException securityException) {
            return new FiveGHardwareEvidence(
                    "H2",
                    FiveGHardwareEvidence.Kind.RESTRICTED,
                    "Radio access family denied by Android",
                    "TelephonyManager.getSupportedRadioAccessFamily()",
                    securityException.getClass().getSimpleName());
        } catch (UnsupportedOperationException unsupported) {
            return new FiveGHardwareEvidence(
                    "H2",
                    FiveGHardwareEvidence.Kind.RESTRICTED,
                    "Radio access family unsupported on device",
                    "TelephonyManager.getSupportedRadioAccessFamily()",
                    unsupported.getMessage());
        } catch (RuntimeException runtime) {
            return new FiveGHardwareEvidence(
                    "H2",
                    FiveGHardwareEvidence.Kind.RESTRICTED,
                    "Radio access family call failed",
                    "TelephonyManager.getSupportedRadioAccessFamily()",
                    runtime.getClass().getSimpleName());
        }
    }

    /**
     * H1A: whitelisted OEM feature names only (moderate). H1B: exploratory scan — never SUPPORTED alone.
     */
    @NonNull
    private static List<FiveGHardwareEvidence> probeAlternateNrFeatures(PackageManager pm) {
        List<FiveGHardwareEvidence> list = new ArrayList<>();
        String[] whitelist =
                new String[] {
                    "android.hardware.telephony.radio.access.nr",
                    "android.hardware.radio.access.nr"
                };
        for (String name : whitelist) {
            if (hasSystemFeature(pm, name)) {
                list.add(
                        new FiveGHardwareEvidence(
                                "H1A",
                                FiveGHardwareEvidence.Kind.POSITIVE,
                                FiveGHardwareEvidence.Strength.MODERATE,
                                "Whitelisted NR feature: " + name,
                                "PackageManager.hasSystemFeature",
                                "Used when FEATURE_TELEPHONY_NR is false",
                                FiveGHardwareApiReference.H1_FEATURE_TELEPHONY_NR,
                                false,
                                name));
                return list;
            }
        }
        List<String> exploratory = new ArrayList<>();
        try {
            for (android.content.pm.FeatureInfo info : pm.getSystemAvailableFeatures()) {
                if (info.name == null) {
                    continue;
                }
                String lower = info.name.toLowerCase(Locale.US);
                if (lower.contains("telephony")
                        && lower.contains("nr")
                        && !isWhitelistedNrFeatureName(info.name)) {
                    exploratory.add(info.name);
                }
            }
        } catch (RuntimeException ignored) {
            // ignore
        }
        if (!exploratory.isEmpty()) {
            list.add(
                    new FiveGHardwareEvidence(
                            "H1B",
                            FiveGHardwareEvidence.Kind.INCONCLUSIVE,
                            FiveGHardwareEvidence.Strength.WEAK,
                            "OEM features mentioning telephony+nr (not whitelisted)",
                            "PackageManager.getSystemAvailableFeatures",
                            "Count="
                                    + exploratory.size()
                                    + "; not used as definitive proof",
                            FiveGHardwareApiReference.H1_FEATURE_TELEPHONY_NR,
                            false,
                            exploratory.get(0)));
        }
        return list;
    }

    private static boolean isWhitelistedNrFeatureName(String name) {
        return "android.hardware.telephony.radio.access.nr".equals(name)
                || "android.hardware.radio.access.nr".equals(name);
    }

    @NonNull
    private static FiveGHardwareEvidence databaseEvidence(
            @NonNull DeviceVariantKey key, @NonNull FiveGDeviceDatabase.LookupHit hit) {
        String source = FiveGDatabaseLoader.ASSET_5G_LIST;
        if (hit.precision == FiveGDeviceDatabase.MatchPrecision.NO_MATCH) {
            String model = key.model.isEmpty() ? "(empty)" : key.model;
            return new FiveGHardwareEvidence(
                    "H3",
                    FiveGHardwareEvidence.Kind.NEGATIVE,
                    FiveGHardwareEvidence.Strength.STRONG,
                    "Build.MODEL not in 5g_supported_devices.json",
                    source,
                    "Build.MODEL=" + model + " — add this model key to the JSON file if missing",
                    0,
                    false,
                    model);
        }
        if (hit.modemCapability == FiveGDeviceDatabase.ModemCapability.LTE_ONLY) {
            return new FiveGHardwareEvidence(
                    "H3",
                    FiveGHardwareEvidence.Kind.NEGATIVE,
                    FiveGHardwareEvidence.Strength.STRONG,
                    "Listed with is5G=false: " + hit.displayName,
                    source,
                    hit.matchedBuildField + " · model key match",
                    0,
                    false,
                    hit.displayName);
        }
        return new FiveGHardwareEvidence(
                "H3",
                FiveGHardwareEvidence.Kind.POSITIVE,
                FiveGHardwareEvidence.Strength.STRONG,
                "5G device list match: " + hit.displayName,
                source,
                hit.matchedBuildField + " · JSON model key match · is5G=true",
                0,
                false,
                hit.displayName);
    }

    /** True when the string contains a {@code 5G} marketing token (not Wi‑Fi 5GHz). */
    static boolean marketingModelIndicates5g(@Nullable String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return false;
        }
        String lower = raw.toLowerCase(Locale.US);
        if (lower.contains("5ghz") || lower.contains("5 ghz")) {
            return false;
        }
        if (lower.matches(".*(^|[^a-z0-9])5g([^a-z0-9]|$).*")) {
            return true;
        }
        return lower.contains(" 5g") || lower.endsWith("5g") || lower.startsWith("5g ");
    }

    @NonNull
    private static FiveGHardwareEvidence modemSoftwareEvidence() {
        String radio = FiveGModemCatalog.readRadioVersion();
        if (radio == null) {
            return new FiveGHardwareEvidence(
                    "H5",
                    FiveGHardwareEvidence.Kind.UNAVAILABLE,
                    "Radio/baseband version not reported",
                    "Build.getRadioVersion()",
                    null);
        }
        if (FiveGModemCatalog.radioStringSuggestsNrModem(radio)) {
            return new FiveGHardwareEvidence(
                    "H5",
                    FiveGHardwareEvidence.Kind.INCONCLUSIVE,
                    FiveGHardwareEvidence.Strength.WEAK,
                    "Baseband string matches modem-generation patterns",
                    "Build.getRadioVersion()",
                    "Indirect — not independent of SoC",
                    FiveGHardwareApiReference.H5_RADIO_VERSION,
                    false,
                    truncate(radio, 120));
        }
        return new FiveGHardwareEvidence(
                "H5",
                FiveGHardwareEvidence.Kind.INCONCLUSIVE,
                FiveGHardwareEvidence.Strength.NONE,
                "Baseband string does not match known 5G modem patterns",
                "Build.getRadioVersion()",
                null,
                FiveGHardwareApiReference.H5_RADIO_VERSION,
                false,
                truncate(radio, 80));
    }

    @NonNull
    private static String truncate(String value, int max) {
        if (value.length() <= max) {
            return value;
        }
        return value.substring(0, max) + "…";
    }

    @NonNull
    private static FiveGHardwareEvidence socEvidence(@NonNull ChipsetAnalyzer.Result chipset) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return new FiveGHardwareEvidence(
                    "H4",
                    FiveGHardwareEvidence.Kind.UNAVAILABLE,
                    "SOC_MODEL requires API 31+",
                    "Build.SOC_MODEL",
                    "SDK " + Build.VERSION.SDK_INT);
        }
        String model = chipset.socModel;
        if (model == null || model.trim().isEmpty()) {
            return new FiveGHardwareEvidence(
                    "H4",
                    FiveGHardwareEvidence.Kind.UNAVAILABLE,
                    "SOC model not reported",
                    "Build.SOC_MODEL",
                    null);
        }
        if (FiveGSocCatalog.isKnown5gCapableSilicon(model)) {
            return new FiveGHardwareEvidence(
                    "H4",
                    FiveGHardwareEvidence.Kind.POSITIVE,
                    FiveGHardwareEvidence.Strength.WEAK,
                    "5G-era SoC silicon: " + formatSoc(chipset),
                    "Build.SOC_MODEL",
                    "Silicon catalog — not handset RF proof",
                    FiveGHardwareApiReference.H4_SOC_MODEL,
                    false,
                    model);
        }
        return new FiveGHardwareEvidence(
                "H4",
                FiveGHardwareEvidence.Kind.INCONCLUSIVE,
                "SoC not in verified 5G-capable catalog: " + model,
                "Build.SOC_MODEL",
                null);
    }

    @Nullable
    private static Boolean readNrFeature(PackageManager pm) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return null;
        }
        try {
            return pm.hasSystemFeature(FEATURE_TELEPHONY_NR);
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private static boolean hasSystemFeature(PackageManager pm, String feature) {
        try {
            return pm.hasSystemFeature(feature);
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
    static String formatSoc(@NonNull ChipsetAnalyzer.Result chipset) {
        if (chipset.socModel == null || chipset.socModel.isEmpty()) {
            return null;
        }
        if (chipset.socManufacturer != null && !chipset.socManufacturer.isEmpty()) {
            return chipset.socManufacturer + " " + chipset.socModel;
        }
        return chipset.socModel;
    }

    public static final class ScanPayload {
        @NonNull public final DeviceVariantKey deviceKey;
        @Nullable public final String detectedSoC;
        @NonNull public final List<FiveGHardwareEvidence> evidence;

        ScanPayload(
                @NonNull DeviceVariantKey deviceKey,
                @Nullable String detectedSoC,
                @NonNull List<FiveGHardwareEvidence> evidence) {
            this.deviceKey = deviceKey;
            this.detectedSoC = detectedSoC;
            this.evidence = evidence;
        }
    }
}