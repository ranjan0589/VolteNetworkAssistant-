package com.voltenetworkassistant.voltecheck;

import android.os.Build;
import android.telephony.SubscriptionManager;

/** Validates concrete subscription IDs across Android versions. */
final class SubscriptionIds {
    private SubscriptionIds() {}

    static boolean isValid(int subId) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return SubscriptionManager.isValidSubscriptionId(subId);
        }
        return subId >= 0 && subId != SubscriptionManager.DEFAULT_SUBSCRIPTION_ID;
    }
}
