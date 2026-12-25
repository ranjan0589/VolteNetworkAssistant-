package com.voltenetworkassistant.fivegcheck.hardware;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * One row of 5G hardware detection (H0, H1, H1A, H1B, H2, H3, H4, H5, H8).
 * Logged by {@link DeviceHardware5GDetector}; shown in {@link FiveGHardwareResult#evidenceDetails}.
 */
public final class FiveGHardwareEvidence {

    /** How to interpret this row when merging in {@link com.voltenetworkassistant.fivegcheck.hardware.multilayer.FiveGMultiLayerVerdictEngine}. */
    public enum Kind {
        POSITIVE,
        NEGATIVE,
        UNAVAILABLE,
        RESTRICTED,
        INCONCLUSIVE
    }

    /** Per-row confidence for verdict weighting — weak rows cannot alone yield SUPPORTED. */
    public enum Strength {
        STRONG,
        MODERATE,
        WEAK,
        NONE
    }

    @NonNull public final String checkId;
    @NonNull public final Kind kind;
    @NonNull public final Strength strength;
    @NonNull public final String summary;
    @NonNull public final String source;
    @Nullable public final String detail;
    /** Minimum Android API for this probe; 0 if not API-gated. */
    public final int minApiLevel;
    /** True when {@code READ_PHONE_STATE} (or similar) may be required for this source on some OEMs. */
    public final boolean mayRequirePhonePermission;
    @Nullable public final String rawValue;

    public FiveGHardwareEvidence(
            @NonNull String checkId,
            @NonNull Kind kind,
            @NonNull String summary,
            @NonNull String source,
            @Nullable String detail) {
        this(checkId, kind, defaultStrength(kind), summary, source, detail, 0, false, null);
    }

    public FiveGHardwareEvidence(
            @NonNull String checkId,
            @NonNull Kind kind,
            @NonNull Strength strength,
            @NonNull String summary,
            @NonNull String source,
            @Nullable String detail,
            int minApiLevel,
            boolean mayRequirePhonePermission,
            @Nullable String rawValue) {
        this.checkId = checkId;
        this.kind = kind;
        this.strength = strength;
        this.summary = summary;
        this.source = source;
        this.detail = detail;
        this.minApiLevel = minApiLevel;
        this.mayRequirePhonePermission = mayRequirePhonePermission;
        this.rawValue = rawValue;
    }

    private static Strength defaultStrength(Kind kind) {
        switch (kind) {
            case POSITIVE:
                return Strength.MODERATE;
            case NEGATIVE:
                return Strength.STRONG;
            case RESTRICTED:
            case UNAVAILABLE:
            case INCONCLUSIVE:
            default:
                return Strength.NONE;
        }
    }

    @NonNull
    @Override
    public String toString() {
        return checkId + ":" + kind + "/" + strength + " " + summary;
    }
}