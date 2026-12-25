package com.voltenetworkassistant.voltecheck;

import android.content.Context;
import android.telephony.CarrierConfigManager;
import android.telephony.ServiceState;
import android.telephony.SubscriptionInfo;
import android.telephony.TelephonyManager;

import com.voltenetworkassistant.R;
import com.voltenetworkassistant.data.SimOperatorInfo;

import java.util.Map;

import static com.voltenetworkassistant.data.LiveReadings.carrierFlag;
import static com.voltenetworkassistant.data.LiveReadings.forSubscription;
import static com.voltenetworkassistant.data.LiveReadings.modemCount;
import static com.voltenetworkassistant.data.LiveReadings.networkRegisteredForVolte;
import static com.voltenetworkassistant.data.LiveReadings.phoneGranted;
import static com.voltenetworkassistant.data.LiveReadings.pickDisplaySimSlot;
import static com.voltenetworkassistant.data.LiveReadings.radioBlockedForVolte;
import static com.voltenetworkassistant.data.LiveReadings.safeSimState;
import static com.voltenetworkassistant.data.LiveReadings.serviceState;
import static com.voltenetworkassistant.data.LiveReadings.subscriptionsBySlot;
import static com.voltenetworkassistant.data.LiveReadings.telephony;

/** Checks the active SIM and its current mobile network. */
public final class SimNetworkCheck {
    private SimNetworkCheck() {}

    /**
     * Checks SIM readiness, network registration and the carrier's VoLTE availability flag.
     * Returns null when Android does not expose enough information.
     * Device hardware and user settings are evaluated separately.
     */
    public static Boolean evaluate(Context context) {
        try {
            if (!phoneGranted(context)) {
                return null;
            }
            TelephonyManager base = telephony(context);
            if (base == null) {
                return null;
            }
            Map<Integer, SubscriptionInfo> subscriptions = subscriptionsBySlot(context);
            int slot = pickDisplaySimSlot(modemCount(context), subscriptions, base);
            if (safeSimState(base, slot) != TelephonyManager.SIM_STATE_READY) {
                return false;
            }
            SubscriptionInfo info = subscriptions.get(slot);
            TelephonyManager sim = info == null ? (slot == 0 ? base : null)
                    : forSubscription(base, info.getSubscriptionId());
            if (sim == null) {
                return null;
            }
            ServiceState state = serviceState(sim);
            if (radioBlockedForVolte(state)) {
                return false;
            }
            if (state == null) {
                return null;
            }
            if (!networkRegisteredForVolte(state, sim)) {
                return false;
            }
            return carrierFlag(context, sim, CarrierConfigManager.KEY_CARRIER_VOLTE_AVAILABLE_BOOL);
        } catch (RuntimeException exception) {
            return null;
        }
    }

    /** Includes the carrier name when Android exposes it. */
    public static String subtitle(Context context, Boolean outcome) {
        SimOperatorInfo sim = com.voltenetworkassistant.data.LiveReadings.simOperatorInfo(context);
        String carrier = sim == null ? null : sim.operatorName;
        boolean named = carrier != null && !carrier.trim().isEmpty();
        if (Boolean.TRUE.equals(outcome)) {
            return named ? context.getString(R.string.check_sim_ok_named, carrier.trim())
                    : context.getString(R.string.check_sim_ok);
        }
        if (Boolean.FALSE.equals(outcome)) {
            return named ? context.getString(R.string.check_sim_no_named, carrier.trim())
                    : context.getString(R.string.check_sim_no);
        }
        return context.getString(R.string.check_sim_unknown);
    }
}
