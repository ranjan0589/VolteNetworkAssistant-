package com.voltenetworkassistant.fivegcheck.capability;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.PersistableBundle;
import android.telephony.CarrierConfigManager;
import android.telephony.SubscriptionManager;
import android.telephony.TelephonyManager;

import androidx.annotation.Nullable;

import com.voltenetworkassistant.data.LiveReadings;
import com.voltenetworkassistant.fivegcheck.FiveGNetworkMonitor;

/** PackageManager + TelephonyManager probes shared by 5G capability detection. */
final class TelephonyCapabilityProbe {

    private static final String CARRIER_NR_AVAILABILITY = "carrier_nr_availability_bool";

    private TelephonyCapabilityProbe() {
    }

    static boolean hasFeature(Context context, String feature) {
        try {
            return context.getPackageManager().hasSystemFeature(feature);
        } catch (RuntimeException exception) {
            return false;
        }
    }

    @Nullable
    static Boolean hasNrFeature(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return null;
        }
        try {
            return context.getPackageManager().hasSystemFeature(TelephonyConstants.FEATURE_TELEPHONY_NR);
        } catch (RuntimeException exception) {
            return null;
        }
    }

    @Nullable
    static Long supportedRadioAccessFamily(Context context) {
        if (!LiveReadings.phoneGranted(context) || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return null;
        }
        TelephonyManager tm = telephony(context);
        if (tm == null) {
            return null;
        }
        try {
            long families = tm.getSupportedRadioAccessFamily();
            return families == 0 ? null : families;
        } catch (RuntimeException | NoSuchMethodError exception) {
            return null;
        }
    }

    @Nullable
    static Boolean carrierNrAvailability(Context context) {
        if (!LiveReadings.phoneGranted(context)) {
            return null;
        }
        TelephonyManager tm = telephony(context);
        CarrierConfigManager manager =
                (CarrierConfigManager) context.getSystemService(Context.CARRIER_CONFIG_SERVICE);
        if (manager == null || tm == null) {
            return null;
        }
        try {
            int subId = SubscriptionManager.INVALID_SUBSCRIPTION_ID;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                subId = tm.getSubscriptionId();
            }
            PersistableBundle bundle = subId != SubscriptionManager.INVALID_SUBSCRIPTION_ID
                    ? manager.getConfigForSubId(subId)
                    : manager.getConfig();
            if (bundle == null || !bundle.containsKey(CARRIER_NR_AVAILABILITY)) {
                return null;
            }
            return bundle.getBoolean(CARRIER_NR_AVAILABILITY);
        } catch (RuntimeException exception) {
            return null;
        }
    }

    @Nullable
    static TelephonyManager defaultDataTelephony(Context context) {
        if (!LiveReadings.phoneGranted(context)) {
            return null;
        }
        TelephonyManager base = telephony(context);
        if (base == null) {
            return null;
        }
        try {
            int dataId = SubscriptionManager.getDefaultDataSubscriptionId();
            if (dataId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
                return base.createForSubscriptionId(dataId);
            }
        } catch (RuntimeException ignored) {
            return base;
        }
        return base;
    }

    static FiveGNetworkMonitor.Snapshot networkSnapshot(Context context) {
        return new FiveGNetworkMonitor().capture(context, defaultDataTelephony(context));
    }

    static int dataNetworkType(Context context) {
        TelephonyManager tm = defaultDataTelephony(context);
        if (tm == null) {
            return TelephonyManager.NETWORK_TYPE_UNKNOWN;
        }
        try {
            return tm.getDataNetworkType();
        } catch (RuntimeException exception) {
            return TelephonyManager.NETWORK_TYPE_UNKNOWN;
        }
    }

    @Nullable
    static TelephonyManager telephony(Context context) {
        try {
            return (TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE);
        } catch (RuntimeException exception) {
            return null;
        }
    }

    static boolean phonePermissionRestricted(Context context) {
        return context.checkSelfPermission(Manifest.permission.READ_PHONE_STATE)
                != PackageManager.PERMISSION_GRANTED;
    }
}