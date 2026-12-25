package com.voltenetworkassistant.fivegcheck.capability;

import android.os.Build;

import java.util.Locale;

/**
 * Detects Android Emulator / SDK images where telephony and 5G are software-simulated.
 * Those builds often declare {@code FEATURE_TELEPHONY_NR} and fake NR display — not real hardware.
 */
public final class TelephonyTestEnvironment {

    private TelephonyTestEnvironment() {
    }

    public static boolean isLikelyEmulator() {
        String fingerprint = safe(Build.FINGERPRINT);
        String model = safe(Build.MODEL);
        String product = safe(Build.PRODUCT);
        String hardware = safe(Build.HARDWARE);
        String manufacturer = safe(Build.MANUFACTURER);
        String brand = safe(Build.BRAND);

        if (fingerprint.contains("generic")
                || fingerprint.contains("emulator")
                || fingerprint.contains("ranchu")
                || fingerprint.contains("goldfish")
                || fingerprint.contains("sdk_gphone")
                || fingerprint.contains("vbox")) {
            return true;
        }
        if (hardware.equals("ranchu") || hardware.equals("goldfish") || hardware.equals("vbox86")) {
            return true;
        }
        if (model.contains("emulator") || model.contains("android sdk built for")) {
            return true;
        }
        if (product.contains("sdk") || product.contains("emulator") || product.contains("gphone")) {
            return true;
        }
        if (manufacturer.contains("genymotion") || brand.contains("generic")) {
            return true;
        }
        return googleSdkEmulator(model, product);
    }

    private static boolean googleSdkEmulator(String model, String product) {
        return model.startsWith("sdk ") || product.startsWith("sdk");
    }

    private static String safe(String raw) {
        return raw == null ? "" : raw.toLowerCase(Locale.US).trim();
    }
}