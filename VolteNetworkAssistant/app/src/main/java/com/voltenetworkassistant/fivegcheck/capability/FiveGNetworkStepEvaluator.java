package com.voltenetworkassistant.fivegcheck.capability;


import android.telephony.TelephonyManager;
import android.util.Log;

import com.voltenetworkassistant.fivegcheck.FiveGDetectionResult;
import com.voltenetworkassistant.fivegcheck.FiveGDetectionStatus;
import com.voltenetworkassistant.fivegcheck.FiveGTelephonyCompat;
import com.voltenetworkassistant.fivegcheck.FiveGNetworkMonitor;

import androidx.annotation.Nullable;

/** Step 3: live network — pass only when actually on 5G/NR indicators (not plain LTE). */
public final class FiveGNetworkStepEvaluator {

    private static final String TAG = "Network5GCheck";
    private static final String LABEL = "Current network";

    private FiveGNetworkStepEvaluator() {
    }

    public static FiveGDetectionResult evaluate(
            boolean phoneGranted,
            boolean airplane,
            @Nullable TelephonyManager active,
            FiveGNetworkMonitor.Snapshot network) {
        if (TelephonyTestEnvironment.isLikelyEmulator()) {
            return finish(
                    "N_EMULATOR",
                    FiveGDetectionStatus.UNKNOWN,
                    "Simulated network",
                    "Android Emulator",
                    "Emulator can fake 5G labels and NR state without a real radio.",
                    "Test network step on a physical phone with mobile data.");
        }
        if (airplane) {
            return finish(
                    "N0_AIRPLANE",
                    FiveGDetectionStatus.NOT_DETECTED,
                    "Radio unavailable",
                    "Settings.Global.AIRPLANE_MODE_ON",
                    "Airplane mode is on.",
                    "Cannot detect 5G while radio is off.");
        }
        if (!phoneGranted || active == null) {
            return finish(
                    "N9_NO_PERMISSION",
                    FiveGDetectionStatus.UNKNOWN,
                    null,
                    "READ_PHONE_STATE",
                    "Grant phone permission to read live network type.",
                    "Network step needs an active subscription.");
        }

        int dataType = safeDataNetworkType(active);
        int voiceType = safeVoiceNetworkType(active);
        String override = network.displayOverrideLabel;
        String nrState = network.nrStateLabel;

        Log.d(
                TAG,
                "evaluate dataType="
                        + dataType
                        + " voiceType="
                        + voiceType
                        + " override="
                        + override
                        + " nrState="
                        + nrState);

        boolean nrDataRat = dataType == TelephonyConstants.NETWORK_TYPE_NR;
        boolean nrVoiceRat = voiceType == TelephonyConstants.NETWORK_TYPE_NR;
        boolean lteRat = dataType == TelephonyManager.NETWORK_TYPE_LTE
                || (dataType == TelephonyManager.NETWORK_TYPE_UNKNOWN
                && voiceType == TelephonyManager.NETWORK_TYPE_LTE);
        boolean display5g =
                FiveGSignalHeuristics.displayIndicates5g(override)
                        || (network.displayOverrideCode != null
                        && FiveGTelephonyCompat.overrideCodeIndicates5g(
                        network.displayOverrideCode));
        boolean nrActive = FiveGSignalHeuristics.nrStateIndicatesNr(nrState);

        if (nrDataRat) {
            return finish(
                    "N1_DATA_RAT_NR",
                    FiveGDetectionStatus.CONFIRMED,
                    "5G NR (data RAT)",
                    "TelephonyManager.getDataNetworkType() == NETWORK_TYPE_NR",
                    "Packet data is on 5G NR.",
                    "Marketing label may differ from SA/NSA.");
        }
        if (nrVoiceRat && dataType != TelephonyConstants.NETWORK_TYPE_NR) {
            return finish(
                    "N2_VOICE_RAT_NR",
                    FiveGDetectionStatus.CONFIRMED,
                    "5G NR (voice RAT)",
                    "TelephonyManager.getVoiceNetworkType() == NETWORK_TYPE_NR",
                    "Voice/data stack reports NR (mobile data may be off or idle).",
                    "Turn mobile data on for a fuller data-RAT reading.");
        }
        if (nrActive) {
            return finish(
                    "N2_NR_STATE_ACTIVE",
                    FiveGDetectionStatus.CONFIRMED,
                    nrState,
                    "ServiceState.getNrState()",
                    "Modem reports active NR state (connected or not restricted).",
                    "Common in NSA: LTE anchor with 5G NR leg.");
        }
        if (display5g) {
            return finish(
                    "N3_DISPLAY_5G_INDICATION",
                    FiveGDetectionStatus.CONFIRMED,
                    override,
                    "TelephonyDisplayInfo",
                    "System status bar / telephony UI shows a 5G-related indication.",
                    "Underlying packet RAT may still be LTE in NSA.");
        }
        if (lteRat) {
            return finish(
                    "N4_ON_LTE_NOT_5G",
                    FiveGDetectionStatus.NOT_DETECTED,
                    "4G LTE",
                    "TelephonyManager.getDataNetworkType() == LTE",
                    "You are on 4G LTE now, not on a 5G connection.",
                    "LTE does not mean the phone lacks 5G hardware.");
        }
        if (isLegacyRat(dataType)) {
            return finish(
                    "N5_LEGACY_RAT",
                    FiveGDetectionStatus.NOT_DETECTED,
                    network.dataNetworkLabel != null ? network.dataNetworkLabel : "2G/3G",
                    "TelephonyManager.getDataNetworkType()",
                    "Not on 5G — legacy or non-LTE radio.",
                    "Move to LTE/5G coverage for a 5G check.");
        }
        return finish(
                "N9_RAT_UNKNOWN",
                FiveGDetectionStatus.UNKNOWN,
                network.dataNetworkLabel,
                "TelephonyManager network type",
                "Could not confirm 5G from current RAT or display info.",
                "Retry with mobile data on and phone permission granted.");
    }

    private static boolean isLegacyRat(int dataType) {
        switch (dataType) {
            case TelephonyManager.NETWORK_TYPE_GPRS:
            case TelephonyManager.NETWORK_TYPE_EDGE:
            case TelephonyManager.NETWORK_TYPE_CDMA:
            case TelephonyManager.NETWORK_TYPE_1xRTT:
            case TelephonyManager.NETWORK_TYPE_IDEN:
            case TelephonyManager.NETWORK_TYPE_UMTS:
            case TelephonyManager.NETWORK_TYPE_EVDO_0:
            case TelephonyManager.NETWORK_TYPE_EVDO_A:
            case TelephonyManager.NETWORK_TYPE_HSDPA:
            case TelephonyManager.NETWORK_TYPE_HSUPA:
            case TelephonyManager.NETWORK_TYPE_HSPA:
            case TelephonyManager.NETWORK_TYPE_EVDO_B:
            case TelephonyManager.NETWORK_TYPE_EHRPD:
            case TelephonyManager.NETWORK_TYPE_HSPAP:
                return true;
            default:
                return false;
        }
    }

    private static int safeDataNetworkType(TelephonyManager tm) {
        try {
            return tm.getDataNetworkType();
        } catch (RuntimeException exception) {
            return TelephonyManager.NETWORK_TYPE_UNKNOWN;
        }
    }

    @SuppressWarnings("deprecation")
    private static int safeVoiceNetworkType(TelephonyManager tm) {
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                return tm.getVoiceNetworkType();
            }
            return tm.getNetworkType();
        } catch (RuntimeException exception) {
            return TelephonyManager.NETWORK_TYPE_UNKNOWN;
        }
    }

    private static FiveGDetectionResult finish(
            String conditionId,
            FiveGDetectionStatus status,
            String displayValue,
            String evidenceSource,
            String reason,
            String limitation) {
        boolean on5g = status == FiveGDetectionStatus.CONFIRMED;
        Log.i(
                TAG,
                conditionId
                        + " | status="
                        + status
                        + " | on5gNow="
                        + on5g
                        + " | evidence="
                        + evidenceSource
                        + (displayValue != null ? " | value=" + displayValue : "")
                        + " | reason="
                        + reason);
        return new FiveGDetectionResult(LABEL, status, displayValue, evidenceSource, reason, limitation);
    }
}