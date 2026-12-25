package com.voltenetworkassistant.fivegcheck;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * One diagnostic finding with evidence and limits (for UI and explainability).
 */
public final class FiveGDetectionResult {
    @NonNull public final String label;
    @NonNull public final FiveGDetectionStatus status;
    @Nullable public final String displayValue;
    @NonNull public final String evidenceSource;
    @NonNull public final String reason;
    @NonNull public final String limitation;

    public FiveGDetectionResult(
            @NonNull String label,
            @NonNull FiveGDetectionStatus status,
            @Nullable String displayValue,
            @NonNull String evidenceSource,
            @NonNull String reason,
            @NonNull String limitation) {
        this.label = label;
        this.status = status;
        this.displayValue = displayValue;
        this.evidenceSource = evidenceSource;
        this.reason = reason;
        this.limitation = limitation;
    }

    @NonNull
    public String statusLabel() {
        switch (status) {
            case CONFIRMED:
                return "Confirmed";
            case SUPPORTED:
                return "Supported";
            case POSSIBLE:
                return "Possible";
            case NOT_DETECTED:
                return "Not detected";
            case NOT_AVAILABLE:
                return "Not available";
            default:
                return "Unknown";
        }
    }

    @NonNull
    public String valueOrStatus() {
        if (displayValue != null && !displayValue.trim().isEmpty()) {
            return displayValue.trim();
        }
        return statusLabel();
    }
}