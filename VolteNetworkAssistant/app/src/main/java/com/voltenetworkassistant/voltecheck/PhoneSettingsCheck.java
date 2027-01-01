package com.voltenetworkassistant.voltecheck;

import android.content.ContentResolver;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.PersistableBundle;
import android.provider.Settings;
import android.telephony.CarrierConfigManager;
import android.telephony.SubscriptionManager;
import android.telephony.ims.ImsManager;
import android.util.Log;

import com.voltenetworkassistant.R;

/** Checks Advanced Calling when Android allows access. */
public final class PhoneSettingsCheck {
    private PhoneSettingsCheck() {}

    private static final String TAG = "VOLTE_SETTING";
    private static final String[] VOLTE_SETTING_KEYS = {
            "volte_vt_enabled", "volte_enabled", "enhanced_4g_mode_enabled"
    };

    /** Any positive indicator wins. Use the user's answer only if no indicator is found. */
    public static Boolean evaluate(Context context, boolean hasManualAnswer, Boolean manualAnswer) {
        Boolean automatic = evaluate(context);
        if (automatic != null) return automatic;
        if (hasManualAnswer) {
            Log.d(TAG, "Using user confirmation");
            return manualAnswer;
        }
        return null;
    }

    /** Checks the default voice SIM. Use the overload to select a different SIM. */
    public static Boolean evaluate(Context context) {
        try {
            return evaluate(context, SubscriptionManager.getDefaultVoiceSubscriptionId());
        } catch (RuntimeException e) {
            Log.w(TAG, "Default voice subscription unavailable", e);
            return evaluate(context, SubscriptionManager.INVALID_SUBSCRIPTION_ID);
        }
    }

    /** Returns true for any positive indicator, null when none can be established. */
    public static Boolean evaluate(Context context, int subId) {
        if (Boolean.TRUE.equals(readAdvancedCalling(context, subId))) {
            Log.d(TAG, "VoLTE indication: Advanced Calling");
            return true;
        }
        if (Boolean.TRUE.equals(readCarrierIndicator(context, subId))) {
            Log.d(TAG, "VoLTE indication: carrier configuration");
            return true;
        }
        if (hasSettingsIndicator(context)) return true;
        Log.d(TAG, "No positive VoLTE indication found");
        return null;
    }

    /** Carrier policy and defaults are indications only, including a hidden toggle. */
    private static Boolean readCarrierIndicator(Context context, int subId) {
        if (!SubscriptionIds.isValid(subId)) return null;
        try {
            PersistableBundle config = CarrierConfigs.read(context, subId);
            if (config == null) return null;
            return config.getBoolean(CarrierConfigManager.KEY_HIDE_ENHANCED_4G_LTE_BOOL, false)
                    || config.getBoolean(CarrierConfigManager.KEY_ENHANCED_4G_LTE_ON_BY_DEFAULT_BOOL, false)
                    || config.getBoolean(CarrierConfigManager.KEY_CARRIER_VOLTE_AVAILABLE_BOOL, false);
        } catch (RuntimeException e) {
            Log.w(TAG, "Carrier indicator unavailable", e);
            return null;
        }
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
            ImsManager manager = context.getSystemService(ImsManager.class);
            if (manager == null) {
                Log.d(TAG, "Unavailable: IMS manager missing");
                return null;
            }
            // Android enforces access for this API.
            return manager.getImsMmTelManager(subId).isAdvancedCallingSettingEnabled();
        } catch (SecurityException e) {
            Log.w(TAG, "Advanced Calling access denied by Android", e);
            return null;
        } catch (RuntimeException e) {
            Log.w(TAG, "Advanced Calling read failed: " + e.getClass().getSimpleName(), e);
            return null;
        }
    }

    /** Checks the configured legacy keys for positive indications only. */
    private static boolean hasSettingsIndicator(Context context) {
        ContentResolver resolver = context.getContentResolver();
        for (String key : VOLTE_SETTING_KEYS) {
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
                    if ("1".equals(value) || "true".equalsIgnoreCase(value)) {
                        Log.d(TAG, "VoLTE indication: " + location + " | " + key);
                        return true;
                    }
                } catch (RuntimeException e) {
                    Log.w(TAG, location + " | " + key + " read failed", e);
                }
            }
        }
        return false;
    }

    public static String subtitle(Context context, Boolean outcome) {
        return CheckText.pick(context, outcome, R.string.check_settings_ok,
                R.string.check_settings_no, R.string.check_settings_unknown);
    }
}
