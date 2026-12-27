package com.voltenetworkassistant.voltecheck;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.telephony.TelephonyManager;

import com.voltenetworkassistant.R;

/** Checks device-declared cellular and IMS capabilities without reading SIM or settings. */
public final class DeviceCheck {
    private DeviceCheck() {}

    /**
     * Checks device capability indicators only. No SIM state, carrier policy or
     * user setting is consulted. These indicators cannot prove VoLTE support.
     * Returns null if Android cannot expose a required capability.
     */
    public static Boolean evaluate(Context context) {
        try {
            PackageManager pm = context.getPackageManager();
            if (!pm.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)) return false;

            boolean ims = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                    && pm.hasSystemFeature(PackageManager.FEATURE_TELEPHONY_IMS);
            TelephonyManager phone = context.getSystemService(TelephonyManager.class);
            if (phone == null) return null;
            boolean voice = Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM
                    ? phone.isDeviceVoiceCapable() : legacyVoiceCapable(phone);
            if (!voice) return false;
            // IMS + voice indicate capability. Android cannot confirm VoLTE hardware here.
            return ims ? Boolean.TRUE : null;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    @SuppressWarnings("deprecation")
    private static boolean legacyVoiceCapable(TelephonyManager phone) {
        return phone.isVoiceCapable();
    }

    public static String subtitle(Context context, Boolean outcome) {
        return CheckText.pick(context, outcome, R.string.check_device_ok,
                R.string.check_device_no, R.string.check_device_unknown);
    }
}
