package com.voltenetworkassistant.fiveg;

import android.os.Build;
import android.telephony.ServiceState;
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

    /** {@link android.telephony.TelephonyDisplayInfo} override types */
    static final int OVERRIDE_NETWORK_TYPE_NONE = 0;
    static final int OVERRIDE_NETWORK_TYPE_NR_NSA = 1;
    static final int OVERRIDE_NETWORK_TYPE_NR_NSA_MMWAVE = 2;
    static final int OVERRIDE_NETWORK_TYPE_NR_ADVANCED = 5;

    /**
     * Reflection fallback when compile stubs lack {@code TelephonyManager.getTelephonyDisplayInfo()}.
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

    /**
     * Reflection fallback when compile stubs lack {@code ServiceState.getNrState()}.
     */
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

    private FiveGTelephonyCompat() {
    }
}