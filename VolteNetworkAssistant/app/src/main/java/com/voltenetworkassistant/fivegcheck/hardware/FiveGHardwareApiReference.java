package com.voltenetworkassistant.fivegcheck.hardware;

import android.os.Build;

/**
 * Documented API levels for hardware probes (authority: Android TelephonyManager / PackageManager).
 * Used for evidence metadata and tests — not runtime reflection.
 */
public final class FiveGHardwareApiReference {

    /** {@link android.content.pm.PackageManager#FEATURE_TELEPHONY} — all API levels. */
    public static final int H0_FEATURE_TELEPHONY = 1;

    /** {@code FEATURE_TELEPHONY_NR} — Android 10 (API 29)+. */
    public static final int H1_FEATURE_TELEPHONY_NR = Build.VERSION_CODES.Q;

    /**
     * {@link android.telephony.TelephonyManager#getSupportedRadioAccessFamily()} — API 33 (Tiramisu)+
     * in current platform stubs; may throw {@link SecurityException} without carrier/privileged access.
     */
    public static final int H2_SUPPORTED_RADIO_ACCESS_FAMILY = Build.VERSION_CODES.TIRAMISU;

    /** {@link android.os.Build#SOC_MODEL} — API 31 (S)+. */
    public static final int H4_SOC_MODEL = Build.VERSION_CODES.S;

    /** {@link android.os.Build#getRadioVersion()} — all API levels (may be empty). */
    public static final int H5_RADIO_VERSION = 1;

    /**
     * H6 audit: no additional public NR-hardware-only API was added beyond H0–H5 without using
     * live network/SIM/carrier/display. {@code PhoneCapability} stubs vary by compile SDK.
     */
    public static final boolean H6_ADDITIONAL_PUBLIC_API = false;

    private FiveGHardwareApiReference() {
    }
}