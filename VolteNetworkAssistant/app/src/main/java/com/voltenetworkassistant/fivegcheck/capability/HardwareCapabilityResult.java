package com.voltenetworkassistant.fivegcheck.capability;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Collections;
import java.util.List;

/** Evidence-based capability row for UI and 5G integration. */
public final class HardwareCapabilityResult {
    @NonNull public final String capabilityId;
    @NonNull public final String label;
    @NonNull public final CapabilityStatus status;
    @Nullable public final String value;
    @NonNull public final List<CapabilityEvidence> evidence;

    public HardwareCapabilityResult(
            @NonNull String capabilityId,
            @NonNull String label,
            @NonNull CapabilityStatus status,
            @Nullable String value,
            @NonNull List<CapabilityEvidence> evidence) {
        this.capabilityId = capabilityId;
        this.label = label;
        this.status = status;
        this.value = value;
        this.evidence = evidence == null ? Collections.emptyList() : evidence;
    }

    @NonNull
    public String displayValue() {
        if (value != null && !value.trim().isEmpty()) {
            return value.trim();
        }
        switch (status) {
            case SUPPORTED:
                return "Supported";
            case NOT_SUPPORTED:
                return "Not supported";
            case POSSIBLE:
                return "Possible";
            case RESTRICTED:
                return "Restricted";
            case NOT_TESTED:
                return "Not tested";
            default:
                return "Unknown";
        }
    }
}