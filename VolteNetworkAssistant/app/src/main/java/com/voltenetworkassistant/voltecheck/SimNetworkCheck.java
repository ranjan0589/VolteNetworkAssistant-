package com.voltenetworkassistant.voltecheck;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.PersistableBundle;
import android.telephony.CarrierConfigManager;
import android.telephony.SubscriptionInfo;
import android.telephony.SubscriptionManager;

import com.voltenetworkassistant.R;

import java.util.List;

/** Checks VoLTE carrier policy for the default voice subscription. */
public final class SimNetworkCheck {
    private SimNetworkCheck() {}

    /** Carrier policy describes availability, not provisioning or a live call. */
    public static Boolean evaluate(Context context) {
        try {
            if (context.checkSelfPermission(Manifest.permission.READ_PHONE_STATE)
                    != PackageManager.PERMISSION_GRANTED) return null;
            int subId = SubscriptionManager.getDefaultVoiceSubscriptionId();
            if (!SubscriptionIds.isValid(subId)) return null;
            SubscriptionManager subscriptions = context.getSystemService(SubscriptionManager.class);
            if (subscriptions == null) return null;
            List<SubscriptionInfo> active = subscriptions.getActiveSubscriptionInfoList();
            boolean found = false;
            if (active != null) {
                for (SubscriptionInfo info : active) {
                    if (info.getSubscriptionId() == subId) found = true;
                }
            }
            if (!found) return null;
            PersistableBundle config = CarrierConfigs.read(context, subId);
            if (config == null
                    || !config.containsKey(CarrierConfigManager.KEY_CARRIER_VOLTE_AVAILABLE_BOOL)) return null;
            return config.getBoolean(CarrierConfigManager.KEY_CARRIER_VOLTE_AVAILABLE_BOOL);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    public static String subtitle(Context context, Boolean outcome) {
        return CheckText.pick(context, outcome, R.string.check_sim_ok,
                R.string.check_sim_no, R.string.check_sim_unknown);
    }
}
