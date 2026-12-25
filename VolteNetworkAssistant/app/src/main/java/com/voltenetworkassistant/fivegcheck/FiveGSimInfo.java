package com.voltenetworkassistant.fivegcheck;

import androidx.annotation.Nullable;

/** Per-slot SIM snapshot. {@code simReady} does not imply 5G eligibility. */
public final class FiveGSimInfo {
    public final int slotIndex;
    @Nullable public final String slotLabel;
    @Nullable public final String displayName;
    @Nullable public final String carrierName;
    @Nullable public final String simCountryIso;
    @Nullable public final String networkOperator;
    @Nullable public final String simStateLabel;
    public final boolean simReady;
    @Nullable public final FiveGDetectionResult eligibility;

    public FiveGSimInfo(
            int slotIndex,
            @Nullable String slotLabel,
            @Nullable String displayName,
            @Nullable String carrierName,
            @Nullable String simCountryIso,
            @Nullable String networkOperator,
            @Nullable String simStateLabel,
            boolean simReady,
            @Nullable FiveGDetectionResult eligibility) {
        this.slotIndex = slotIndex;
        this.slotLabel = slotLabel;
        this.displayName = displayName;
        this.carrierName = carrierName;
        this.simCountryIso = simCountryIso;
        this.networkOperator = networkOperator;
        this.simStateLabel = simStateLabel;
        this.simReady = simReady;
        this.eligibility = eligibility;
    }
}