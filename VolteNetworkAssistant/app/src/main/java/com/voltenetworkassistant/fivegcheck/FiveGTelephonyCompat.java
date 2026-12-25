package com.voltenetworkassistant.fivegcheck;

import android.os.Build;
import android.telephony.ServiceState;
import android.telephony.TelephonyDisplayInfo;
import android.telephony.TelephonyManager;

import androidx.annotation.Nullable;

import java.lang.reflect.Method;

/**
 * Telephony constants as numeric/string literals so the project compiles even when the
 * installed compile SDK stubs omit newer {@link android.telephony.TelephonyManager} fields.
 */
public final class FiveGTelephonyCompat {

    static final String FEATURE_TELEPHONY_NR = "android.hardware.telephony.nr";

    /** {@link android.telephony.TelephonyManager#NETWORK_TYPE_NR} */
    static final int NETWORK_TYPE_NR = 20;

    /** {@link android.telephony.TelephonyManager#NETWORK_TYPE_BITMASK_NR} (API 30+) */
    static final long NETWORK_TYPE_BITMASK_NR = 524288L;

    /** {@link android.telephony.ServiceState#NR_STATE_NONE} */
    static final int NR_STATE_NONE = 0;
    static final int NR_STATE_RESTRICTED = 1;
    static final int NR_STATE_NOT_RESTRICTED = 2;
    public static final int NR_STATE_CONNECTED = 3;

    /**
     * Preferred on API 30+: direct {@link TelephonyDisplayInfo}; reflection only if that throws.
     */
    @Nullable
    static Integer readTelephonyDisplayOverride(@Nullable TelephonyManager tm) {
        if (tm == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return null;
        }
        try {
            Method getInfo = TelephonyManager.class.getMethod("getTelephonyDisplayInfo");
            Object displayInfo = getInfo.invoke(tm);
            if (displayInfo == null) {
                return null;
            }
            Method getOverride = displayInfo.getClass().getMethod("getOverrideNetworkType");
            return (Integer) getOverride.invoke(displayInfo);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }

    @Nullable
    public static Integer readServiceNrState(@Nullable ServiceState state) {
        if (state == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return null;
        }
        try {
            Method getNrState = ServiceState.class.getMethod("getNrState");
            return (Integer) getNrState.invoke(state);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }

    /** Maps {@link TelephonyDisplayInfo#getOverrideNetworkType()} to text the 5G heuristics understand. */
    @Nullable
    static String overrideNetworkTypeLabel(int override) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return null;
        }
        if (override == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NONE) {
            return "None (raw RAT shown)";
        }
        if (override == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_LTE_CA) {
            return "LTE carrier aggregation";
        }
        if (override == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_LTE_ADVANCED_PRO) {
            return "LTE Advanced Pro";
        }
        if (override == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_NSA) {
            return "LTE display with 5G NSA";
        }
        if (override == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_NSA_MMWAVE) {
            return "LTE display with 5G NSA (mmWave)";
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && override == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_ADVANCED) {
            return "5G Advanced indication";
        }
        // AOSP override 6 = NR standalone on some API levels (not in all compile stubs).
        if (override == 6) {
            return "5G SA indication";
        }
        return "Display override (" + override + ")";
    }

    /** True for AOSP override codes that mean 5G marketing / NSA display (not plain LTE CA). */
    public static boolean overrideCodeIndicates5g(int override) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return false;
        }
        if (override == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_NSA
                || override == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_NSA_MMWAVE) {
            return true;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && override == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_ADVANCED) {
            return true;
        }
        return override == 6;
    }

    private FiveGTelephonyCompat() {
    }
}