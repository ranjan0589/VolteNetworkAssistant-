package com.voltenetworkassistant.capability;

import android.util.Log;

import androidx.annotation.Nullable;

import com.voltenetworkassistant.fiveg.FiveGDetectionResult;
import com.voltenetworkassistant.fiveg.FiveGDetectionStatus;
import com.voltenetworkassistant.fiveg.FiveGNetworkMonitor;

/**
 * Step 2: SIM — Android does not expose “5G SIM” from the SIM chip; we combine SIM READY,
 * device 5G hardware, live network, and {@code carrier_nr_availability_bool} on this subscription.
 */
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

        if (network.status == FiveGDetectionStatus.CONFIRMED) {
            return finish(
                    "S2_ON_5G_WITH_SIM",
                    FiveGDetectionStatus.CONFIRMED,
                    "On 5G with active SIM",
                    network.evidenceSource,
                    "Live network shows 5G with this SIM — strongest on-device proof.",
                    "Does not read plan from SIM EEPROM; only modem/network signals.");
        }

        if (hardwareIndicates5g(hardware)) {
            if (Boolean.TRUE.equals(carrierNrAvailability) || carrierAllowsNr(carrier)) {
                return finish(
                        "S4_CARRIER_NR_ALLOWED",
                        FiveGDetectionStatus.SUPPORTED,
                        "5G-capable SIM profile",
                        "CarrierConfig carrier_nr_availability_bool",
                        "Phone and carrier profile allow 5G NR for this SIM.",
                        "You may still be on LTE until 5G coverage attaches.");
            }
            if (carrierHasNrHints(carrier) || modemHasNrHints(networkSnapshot)) {
                return finish(
                        "S4_MODEM_NR_HINTS",
                        FiveGDetectionStatus.SUPPORTED,
                        "SIM ready — NR signals present",
                        carrier.evidenceSource + "; ServiceState",
                        "Modem/network exposes NR-related state with this SIM.",
                        "Carrier config flag alone does not disprove a 5G plan.");
            }
            if (carrierNrAvailability == null) {
                return finish(
                        "S7_CARRIER_FLAG_MISSING",
                        FiveGDetectionStatus.UNKNOWN,
                        "SIM ready — plan not verified",
                        hardware.evidenceSource,
                        "5G phone with active SIM, but this Android build does not expose operator 5G (NR) config for your SIM.",
                        "The app cannot read a “5G SIM” sticker from the card. A ✓ here needs carrier NR flag, modem NR hints, or live 5G.");
            }
            if (Boolean.FALSE.equals(carrierNrAvailability)) {
                return finish(
                        "S6_CARRIER_SAYS_NO_NR",
                        FiveGDetectionStatus.UNKNOWN,
                        "Carrier profile: NR disabled",
                        "CarrierConfig carrier_nr_availability_bool=false",
                        "Phone config says NR is off for this profile. If your plan is 5G, update carrier settings or contact operator.",
                        "This is not a scan of the SIM chip; mismatched configs happen on some phones.");
            }
            return finish(
                    "S5_HARDWARE_OK_CARRIER_UNKNOWN",
                    FiveGDetectionStatus.UNKNOWN,
                    "SIM ready",
                    hardware.evidenceSource,
                    "5G hardware OK; carrier NR settings could not be confirmed.",
                    "Grant phone permission and retry.");
        }

        if (hardware.status == FiveGDetectionStatus.NOT_AVAILABLE
                || hardware.status == FiveGDetectionStatus.NOT_DETECTED) {
            return finish(
                    "S1_NO_5G_HARDWARE",
                    FiveGDetectionStatus.NOT_DETECTED,
                    "5G not available on this phone",
                    hardware.evidenceSource,
                    "This phone does not report 5G NR hardware — a 5G plan SIM cannot run 5G here.",
                    "This is a device limit, not proof your SIM is non‑5G.");
        }

        return finish(
                "S9_INCONCLUSIVE",
                FiveGDetectionStatus.UNKNOWN,
                "SIM ready",
                "SIM state READY",
                "Cannot confirm 5G SIM eligibility from available signals.",
                "See Device hardware and Network steps.");
    }

    private static boolean hardwareIndicates5g(FiveGDetectionResult hardware) {
        return hardware.status == FiveGDetectionStatus.CONFIRMED
                || hardware.status == FiveGDetectionStatus.SUPPORTED;
    }

    private static boolean carrierAllowsNr(FiveGDetectionResult carrier) {
        return carrier.status == FiveGDetectionStatus.SUPPORTED
                || carrier.status == FiveGDetectionStatus.CONFIRMED;
    }

    private static boolean carrierHasNrHints(FiveGDetectionResult carrier) {
        return carrier.status == FiveGDetectionStatus.POSSIBLE;
    }

    private static boolean modemHasNrHints(@Nullable FiveGNetworkMonitor.Snapshot snapshot) {
        if (snapshot == null) {
            return false;
        }
        if (FiveGSignalHeuristics.displayIndicates5g(snapshot.displayOverrideLabel)) {
            return true;
        }
        if (snapshot.displayOverrideCode != null
                && com.voltenetworkassistant.fiveg.FiveGTelephonyCompat.overrideCodeIndicates5g(
                snapshot.displayOverrideCode)) {
            return true;
        }
        return FiveGSignalHeuristics.nrStateIndicatesNr(snapshot.nrStateLabel);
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