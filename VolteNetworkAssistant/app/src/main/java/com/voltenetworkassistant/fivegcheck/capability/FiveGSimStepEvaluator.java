package com.voltenetworkassistant.fivegcheck.capability;


import android.util.Log;

import androidx.annotation.Nullable;

import com.voltenetworkassistant.fivegcheck.FiveGDetectionResult;
import com.voltenetworkassistant.fivegcheck.FiveGDetectionStatus;
import com.voltenetworkassistant.fivegcheck.FiveGNetworkMonitor;

/** Step 2 checks SIM readiness and the subscription's carrier NR profile independently. */
public final class FiveGSimStepEvaluator {

    private static final String TAG = "Sim5GCheck";
    private static final String LABEL = "5G SIM eligibility";

    private FiveGSimStepEvaluator() {
    }

    public static FiveGDetectionResult evaluate(
            boolean simReady,
            FiveGDetectionResult hardware,
            FiveGDetectionResult network,
            FiveGDetectionResult carrier,
            @Nullable Boolean carrierNrAvailability,
            FiveGNetworkMonitor.Snapshot networkSnapshot) {
        if (TelephonyTestEnvironment.isLikelyEmulator()) {
            return finish(
                    "S_EMULATOR",
                    FiveGDetectionStatus.UNKNOWN,
                    "Emulator SIM",
                    "Android Emulator",
                    "SIM and carrier profile are simulated on the emulator.",
                    "Insert a real SIM in a physical phone for eligibility checks.");
        }

        Log.d(
                TAG,
                "evaluate simReady="
                        + simReady
                        + " hardware="
                        + hardware.status
                        + " network="
                        + network.status
                        + " carrier="
                        + carrier.status
                        + " carrierNrAvailability="
                        + carrierNrAvailability);

        if (!simReady) {
            return finish(
                    "S0_SIM_NOT_READY",
                    FiveGDetectionStatus.NOT_AVAILABLE,
                    "SIM not ready",
                    "TelephonyManager SIM state",
                    "SIM is absent, locked, or not ready.",
                    "Insert an active SIM to check 5G eligibility.");
        }

        // A carrier NR profile can support this SIM even while the phone is on LTE.
        // SIM readiness alone cannot establish a 5G plan or hardware capability.
        if (Boolean.TRUE.equals(carrierNrAvailability)) {
            return finish(
                    "S4_CARRIER_NR_ALLOWED",
                    FiveGDetectionStatus.SUPPORTED,
                    "Carrier profile allows 5G",
                    "CarrierConfig carrier_nr_availability_bool",
                    "The active subscription's carrier profile allows NR.",
                    "Plan eligibility and coverage may still vary.");
        }
        return finish(
                "S9_INCONCLUSIVE",
                FiveGDetectionStatus.UNKNOWN,
                "SIM ready — 5G profile unconfirmed",
                "SubscriptionManager / CarrierConfig",
                "The SIM is ready, but its 5G carrier profile was not confirmed.",
                "SIM state alone does not establish 5G eligibility.");
    }

    private static FiveGDetectionResult finish(
            String conditionId,
            FiveGDetectionStatus status,
            String displayValue,
            String evidenceSource,
            String reason,
            String limitation) {
        boolean sim5gOk =
                status == FiveGDetectionStatus.CONFIRMED
                        || status == FiveGDetectionStatus.SUPPORTED;
        Log.i(
                TAG,
                conditionId
                        + " | status="
                        + status
                        + " | sim5gEligible="
                        + sim5gOk
                        + " | evidence="
                        + evidenceSource
                        + (displayValue != null ? " | value=" + displayValue : "")
                        + " | reason="
                        + reason);
        return new FiveGDetectionResult(LABEL, status, displayValue, evidenceSource, reason, limitation);
    }
}