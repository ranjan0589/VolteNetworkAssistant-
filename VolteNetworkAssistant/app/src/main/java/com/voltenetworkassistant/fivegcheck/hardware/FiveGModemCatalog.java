package com.voltenetworkassistant.fivegcheck.hardware;

import android.os.Build;
import android.text.TextUtils;

import androidx.annotation.Nullable;

import java.util.Locale;

/**
 * H5 — dynamic modem/baseband hints from {@link Build#getRadioVersion()}.
 * Pattern catalog (modem generations), not a list of every {@link android.os.Build#MODEL} name.
 */
final class FiveGModemCatalog {

    private FiveGModemCatalog() {
    }

    @Nullable
    static String readRadioVersion() {
        try {
            String raw = Build.getRadioVersion();
            return TextUtils.isEmpty(raw) ? null : raw.trim();
        } catch (RuntimeException exception) {
            return null;
        }
    }

    /** True when the reported baseband/modem build string looks like a 5G-capable stack. */
    static boolean radioStringSuggestsNrModem(@Nullable String radioVersion) {
        if (radioVersion == null || radioVersion.isEmpty()) {
            return false;
        }
        String s = radioVersion.toLowerCase(Locale.US);
        // Avoid bare "5g" substring — too many false positives on LTE-only OEM version strings.
        if (s.contains("_nr_") || s.contains("-nr-") || s.contains("nr5g") || s.contains("_5g_")) {
            return true;
        }
        return containsAny(
                s,
                "snapdragon x70",
                "snapdragon x65",
                "snapdragon x62",
                "snapdragon x60",
                "snapdragon x55",
                "snapdragon x53",
                "x70_modem",
                "x65_modem",
                "exynos_modem_5300",
                "exynos modem 5300",
                "exynos_modem_5123",
                "mt698",
                "mt688",
                "mt6877",
                "mv31x");
    }

    private static boolean containsAny(String haystack, String... needles) {
        for (String needle : needles) {
            if (haystack.contains(needle)) {
                return true;
            }
        }
        return false;
    }
}