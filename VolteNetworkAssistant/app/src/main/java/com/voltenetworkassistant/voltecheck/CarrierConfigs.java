package com.voltenetworkassistant.voltecheck;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.PersistableBundle;
import android.telephony.CarrierConfigManager;
import android.telephony.TelephonyManager;

/** Reads identified carrier configuration across Android versions. */
final class CarrierConfigs {
    private CarrierConfigs() {}

    static PersistableBundle read(Context context, int subId) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null;
        try {
            boolean phonePermission = context.checkSelfPermission(Manifest.permission.READ_PHONE_STATE)
                    == PackageManager.PERMISSION_GRANTED;
            if (!phonePermission) {
                TelephonyManager phone = context.getSystemService(TelephonyManager.class);
                if (phone == null || !phone.createForSubscriptionId(subId).hasCarrierPrivileges()) {
                    return null;
                }
            }
            CarrierConfigManager manager = context.getSystemService(CarrierConfigManager.class);
            if (manager == null) return null;
            PersistableBundle config;
            if (Build.VERSION.SDK_INT >= 34) {
                config = manager.getConfigForSubId(subId,
                        CarrierConfigManager.KEY_CARRIER_VOLTE_AVAILABLE_BOOL,
                        CarrierConfigManager.KEY_HIDE_ENHANCED_4G_LTE_BOOL,
                        CarrierConfigManager.KEY_ENHANCED_4G_LTE_ON_BY_DEFAULT_BOOL);
            } else {
                config = legacyConfig(manager, subId);
            }
            return config != null && CarrierConfigManager.isConfigForIdentifiedCarrier(config)
                    ? config : null;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    @SuppressWarnings("deprecation")
    private static PersistableBundle legacyConfig(CarrierConfigManager manager, int subId) {
        return manager.getConfigForSubId(subId);
    }
}
