package com.voltenetworkassistant.fivegcheck.capability;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** One independent signal contributing to a capability verdict. */
public final class CapabilityEvidence {
    @NonNull public final String source;
    @NonNull public final String detail;
    @NonNull public final CapabilityStatus suggests;

    public CapabilityEvidence(
            @NonNull String source,
            @NonNull String detail,
            @NonNull CapabilityStatus suggests) {
        this.source = source;
        this.detail = detail;
        this.suggests = suggests;
    }
}