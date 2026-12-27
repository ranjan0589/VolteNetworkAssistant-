package com.voltenetworkassistant.voltecheck;

import android.Manifest;
import android.content.ContentResolver;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.PersistableBundle;
import android.provider.Settings;
import android.telephony.CarrierConfigManager;
import android.telephony.SubscriptionManager;
import android.telephony.TelephonyManager;
import android.telephony.ims.ImsManager;
import android.util.Log;

import com.voltenetworkassistant.R;

/** Checks Advanced Calling when Android allows access. */
public final class PhoneSettingsCheck {
    private PhoneSettingsCheck() {}

    private static final String TAG = "VOLTE_SETTING";
    private static final String[] GLOBAL_VOLTE_KEYS = {
            "volte_vt_enabled", "volte_enabled", "enhanced_4g_mode_enabled"
    };

    /** Only add a global key after verifying 0/1 against the toggle on this build. */
    private static final class VerifiedOemKey {
        final String fingerprint;
        final String key;

        VerifiedOemKey(String fingerprint, String key) {
            this.fingerprint = fingerprint;
            this.key = key;
        }
    }

    // No firmware-specific keys have been verified for this project yet.
    private static final VerifiedOemKey[] VERIFIED_OEM_KEYS = {};

    /** Uses the user's answer for this run if one was provided, including Unknown. */
    public static Boolean evaluate(Context context, boolean hasManualAnswer, Boolean manualAnswer) {
        if (hasManualAnswer) return manualAnswer;
        return evaluate(context);
    }

    /** Checks the default voice SIM. Use the overload to select a different SIM. */
    public static Boolean evaluate(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            Log.d(TAG, "Advanced Calling unavailable: SDK=" + Build.VERSION.SDK_INT);
            return readVerifiedOemSetting(context);
        }
        try {
            return evaluate(context, SubscriptionManager.getDefaultVoiceSubscriptionId());
        } catch (RuntimeException e) {
            Log.w(TAG, "Default voice subscription unavailable", e);
            return readVerifiedOemSetting(context);
        }
    }

    /** Returns null if access or the setting is unconfirmed. */
    public static Boolean evaluate(Context context, int subId) {
        Log.d(TAG, "Checking Advanced Calling: subId=" + subId);
        Boolean result = readAdvancedCalling(context, subId);
        if (result == null) result = readVerifiedOemSetting(context);
        Log.d(TAG, "Advanced Calling result=" + (result == null ? "Unknown" : result ? "ON" : "OFF"));
        if (result == null) logSettingDiagnostics(context);
        return result;
    }

    /** Global keys only. Per-SIM keys require a verified subscription-specific reader. */
    private static Boolean readVerifiedOemSetting(Context context) {
        for (VerifiedOemKey entry : VERIFIED_OEM_KEYS) {
            if (!entry.fingerprint.equals(Build.FINGERPRINT)) continue;
            try {
                String value = Settings.Global.getString(context.getContentResolver(), entry.key);
                if ("1".equals(value)) return true;
                if ("0".equals(value)) return false;
            } catch (RuntimeException e) {
                Log.w(TAG, "Verified OEM setting unavailable", e);
            }
        }
        return null;
    }

    private static Boolean readAdvancedCalling(Context context, int subId) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            Log.d(TAG, "Unavailable: Android below API 30");
            return null;
        }
        try {
            if (!context.getPackageManager().hasSystemFeature(PackageManager.FEATURE_TELEPHONY_IMS)) {
                Log.d(TAG, "Unavailable: IMS feature not declared");
                return null;
            }
            if (!SubscriptionIds.isValid(subId)) {
                Log.d(TAG, "Unavailable: invalid subscription ID");
                return null;
            }
            boolean precise = context.checkSelfPermission(Manifest.permission.READ_PRECISE_PHONE_STATE)
                    == PackageManager.PERMISSION_GRANTED;
            TelephonyManager phone = context.getSystemService(TelephonyManager.class);
            boolean carrier = phone != null && phone.createForSubscriptionId(subId).hasCarrierPrivileges();
            Log.d(TAG, "Permission check: precise=" + precise + ", carrier=" + carrier);
            if (!precise && !carrier) {
                Log.d(TAG, "Unavailable: precise permission and carrier privileges absent");
                return null;
            }

            // Hidden toggles can report a default rather than a user choice.
            PersistableBundle config = CarrierConfigs.read(context, subId);
            String hiddenKey = CarrierConfigManager.KEY_HIDE_ENHANCED_4G_LTE_BOOL;
            if (config == null || !config.containsKey(hiddenKey) || config.getBoolean(hiddenKey)) {
                Log.d(TAG, "Unavailable: carrier config missing or toggle hidden");
                return null;
            }
            ImsManager manager = context.getSystemService(ImsManager.class);
            if (manager == null) {
                Log.d(TAG, "Unavailable: IMS manager missing");
                return null;
            }
            return manager.getImsMmTelManager(subId).isAdvancedCallingSettingEnabled();
        } catch (RuntimeException e) {
            Log.w(TAG, "Advanced Calling read failed: " + e.getClass().getSimpleName(), e);
            return null;
        }
    }

    /** Legacy keys are diagnostic only until verified for the device and SIM. */
    private static void logSettingDiagnostics(Context context) {
        ContentResolver resolver = context.getContentResolver();
        for (String key : GLOBAL_VOLTE_KEYS) {
            for (int source = 0; source < 3; source++) {
                String location = source == 0 ? "Global" : source == 1 ? "System" : "Secure";
                try {
                    String value;
                    if (source == 0) {
                        value = Settings.Global.getString(resolver, key);
                    } else if (source == 1) {
                        value = Settings.System.getString(resolver, key);
                    } else {
                        value = Settings.Secure.getString(resolver, key);
                    }
                    Log.d(TAG, location + " | " + key + " = " + value);
                } catch (RuntimeException e) {
                    Log.w(TAG, location + " | " + key + " read failed", e);
                }
            }
        }
    }

    public static String subtitle(Context context, Boolean outcome) {
        return CheckText.pick(context, outcome, R.string.check_settings_ok,
                R.string.check_settings_no, R.string.check_settings_unknown);
    }
}
