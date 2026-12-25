package com.voltenetworkassistant.voltecheck;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.PersistableBundle;
import android.telephony.CarrierConfigManager;
import android.telephony.SubscriptionManager;
import android.telephony.TelephonyManager;
import android.telephony.ims.ImsManager;
import android.telephony.ims.ImsMmTelManager;

import androidx.annotation.RequiresPermission;

import com.voltenetworkassistant.R;

/** Collects independent phone-setting evidence. Carrier and model support cannot prove a toggle is on. */
public final class PhoneSettingsCheck {
    private PhoneSettingsCheck() {}

    /** Snapshot of the information shown in the result card. Null means unavailable. */
    public static final class Snapshot {
        public Boolean advancedCalling;
        public Boolean carrierAvailable;
        public Boolean toggleHidden;
        public Boolean modelSupported;
        public Boolean imsRegistered;
        public Boolean voiceCapable;

    }

    /** Reads carrier policy, model information and the privileged user setting independently. */
    @RequiresPermission(Manifest.permission.READ_PHONE_STATE)
    public static Snapshot inspect(Context context) {
        Snapshot result = new Snapshot();
        int subId = SubscriptionManager.getDefaultVoiceSubscriptionId();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (!SubscriptionManager.isValidSubscriptionId(subId)) {
                return result;
            }
        }
        try {
            CarrierConfigManager manager = context.getSystemService(CarrierConfigManager.class);
            if (manager != null) {
                PersistableBundle config = manager.getConfigForSubId(subId);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    if (config != null && CarrierConfigManager.isConfigForIdentifiedCarrier(config)) {
                        result.carrierAvailable = readFlag(config, CarrierConfigManager.KEY_CARRIER_VOLTE_AVAILABLE_BOOL);
                        result.toggleHidden = readFlag(config, CarrierConfigManager.KEY_HIDE_ENHANCED_4G_LTE_BOOL);
                    if (Boolean.TRUE.equals(result.carrierAvailable)) {
                        return result;
                    }
                    }
                }
            }
        } catch (RuntimeException ignored) {
            // Missing phone permission or carrier configuration.
        }
        if (canReadIms(context, subId)) {
            try {
                ImsMmTelManager ims = imsManager(context, subId);
                if (ims != null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        result.advancedCalling = ims.isAdvancedCallingSettingEnabled();
                    if (Boolean.TRUE.equals(result.advancedCalling)) {
                        return result;
                    }
                    }
                }
            } catch (RuntimeException ignored) {
                // Privileges and IMS availability can change while the app is running.
            }
        }
        // Check the model catalog only when earlier sources did not confirm support.
        result.modelSupported = OemVolteDatabase.supportsVolte(context);
        return result;
    }

    private static Boolean readFlag(PersistableBundle config, String key) {
        return config.containsKey(key) ? config.getBoolean(key) : null;
    }

    /** IMS queries require precise phone state permission or carrier privileges. */
    static boolean canReadIms(Context context, int subId) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return false;
        }
        if (context.checkSelfPermission(android.Manifest.permission.READ_PRECISE_PHONE_STATE)
                == PackageManager.PERMISSION_GRANTED) {
            return true;
        }
        try {
            TelephonyManager phone = context.getSystemService(TelephonyManager.class);
            return phone != null && phone.createForSubscriptionId(subId).hasCarrierPrivileges();
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    static ImsMmTelManager imsManager(Context context, int subId) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return null;
        }
        ImsManager manager = context.getSystemService(ImsManager.class);
        return manager == null ? null : manager.getImsMmTelManager(subId);
    }

    /**
     * Reports support when any positive support signal is present.
     * Carrier and OEM support do not confirm the user's toggle is enabled.
     * Toggle visibility alone cannot establish support.
     */
    public static Boolean evaluate(Snapshot snapshot) {
        if (snapshot == null) return null;
        if (Boolean.TRUE.equals(snapshot.advancedCalling)
                || Boolean.TRUE.equals(snapshot.carrierAvailable)
                || Boolean.TRUE.equals(snapshot.modelSupported)
                || (Boolean.TRUE.equals(snapshot.imsRegistered)
                    && Boolean.TRUE.equals(snapshot.voiceCapable))) {
            return true;
        }
        if (Boolean.FALSE.equals(snapshot.advancedCalling)
                || Boolean.FALSE.equals(snapshot.carrierAvailable)
                || Boolean.FALSE.equals(snapshot.modelSupported)) {
            return false;
        }
        return null;
    }

    public static String subtitle(Context context, Boolean outcome) {
        return CheckText.pick(context, outcome, R.string.check_settings_ok,
                R.string.check_settings_no, R.string.check_settings_unknown);
    }

}
