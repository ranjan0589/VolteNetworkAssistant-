package com.voltenetworkassistant.capability;

import androidx.annotation.Nullable;

import java.util.Locale;

/** Shared parsing for 5G display / NR state strings (network + SIM steps stay aligned). */
final class FiveGSignalHeuristics {

    private FiveGSignalHeuristics() {
    }

    static boolean displayIndicates5g(@Nullable String displayOverrideLabel) {
        if (displayOverrideLabel == null) {
            return false;
        }
        String lower = displayOverrideLabel.toLowerCase(Locale.US);
        return lower.contains("5g")
                || lower.contains("nsa")
                || lower.contains("advanced")
                || lower.contains("nr");
    }

    /** True when modem exposes any NR state other than explicit none. */
    static boolean nrStateIndicatesNr(@Nullable String nrStateLabel) {
        if (nrStateLabel == null) {
            return false;
        }
        String lower = nrStateLabel.toLowerCase(Locale.US);
        if (lower.contains("none")) {
            return false;
        }
        return lower.contains("connected")
                || lower.contains("not restricted")
                || lower.contains("restricted");
    }
}