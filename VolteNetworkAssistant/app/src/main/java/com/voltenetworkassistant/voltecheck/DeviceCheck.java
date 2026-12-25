package com.voltenetworkassistant.voltecheck;

import android.content.Context;
import android.content.pm.PackageManager;

import com.voltenetworkassistant.R;

/** Checks only the device's declared cellular hardware feature. */
public final class DeviceCheck {
    private DeviceCheck() {}

    /**
     * Android's telephony feature indicates cellular hardware support.
     * It does not establish VoLTE support, SIM readiness, or the VoLTE toggle state.
     */
    public static Boolean evaluate(Context context) {
        try {
            return context.getPackageManager().hasSystemFeature(PackageManager.FEATURE_TELEPHONY);
        } catch (RuntimeException exception) {
            return null;
        }
    }

    /** Selects text for the hardware result only. */
    public static String subtitle(Context context, Boolean outcome) {
        return CheckText.pick(context, outcome, R.string.check_device_ok,
                R.string.check_device_no, R.string.check_device_unknown);
    }
}
