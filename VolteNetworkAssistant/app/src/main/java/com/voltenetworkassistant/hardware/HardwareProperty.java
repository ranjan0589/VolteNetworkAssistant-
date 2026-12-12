package com.voltenetworkassistant.hardware;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** One detected hardware field with source and confidence metadata. */
public final class HardwareProperty {
    @NonNull public final String label;
    @Nullable public final String value;
    @NonNull public final String source;
    @NonNull public final HardwareConfidence confidence;
    @Nullable public final String explanation;

    public HardwareProperty(
            @NonNull String label,
            @Nullable String value,
            @NonNull String source,
            @NonNull HardwareConfidence confidence,
            @Nullable String explanation) {
        this.label = label;
        this.value = value;
        this.source = source;
        this.confidence = confidence;
        this.explanation = explanation;
    }

    /** Value shown in {@link com.voltenetworkassistant.data.DetailRow} lists. */
    @NonNull
    public String displayValue() {
        if (value != null && !value.trim().isEmpty()) {
            switch (confidence) {
                case CONFIRMED:
                case VERIFIED:
                    return value.trim();
                case ESTIMATED:
                    return value.trim() + " (estimated)";
                case POSSIBLE:
                    return value.trim() + " (possible)";
                case RESTRICTED:
                    return value.trim() + " (restricted)";
                default:
                    return value.trim();
            }
        }
        switch (confidence) {
            case RESTRICTED:
                return "Restricted";
            case NOT_AVAILABLE:
                return "Not available";
            default:
                return "Unknown";
        }
    }
}