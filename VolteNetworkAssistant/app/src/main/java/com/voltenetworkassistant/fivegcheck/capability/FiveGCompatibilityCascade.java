package com.voltenetworkassistant.fivegcheck.capability;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.voltenetworkassistant.firebase.FirebaseTest;
import com.voltenetworkassistant.fivegcheck.FiveGDetectionResult;
import com.voltenetworkassistant.fivegcheck.FiveGDetectionStatus;
import com.voltenetworkassistant.fivegcheck.FiveGDetector;
import com.voltenetworkassistant.fivegcheck.FiveGReport;
import com.voltenetworkassistant.fivegcheck.FiveGSimInfo;

/**
 * 5G check step precedence:
 *
 * <ol>
 *   <li>Live network on 5G → all three steps pass (hardware/SIM not evaluated further).
 *   <li>Else SIM 5G-eligible → SIM + hardware pass; network shows actual result.
 *   <li>Else → full hardware from {@code 5g_supported_devices.json}; SIM and network as measured.
 * </ol>
 */
public final class FiveGCompatibilityCascade {

    public enum Mode {
        /** User is on 5G now — hardware and SIM treated as capable. */
        NETWORK_5G_SHORT_CIRCUIT,
        /** SIM/carrier 5G eligible — hardware treated as capable; JSON skipped. */
        SIM_5G_SHORT_CIRCUIT,
        /** Network and SIM did not pass — use JSON hardware list. */
        FULL_HARDWARE_JSON
    }

    public static final class EffectiveSteps {
        @NonNull public final Mode mode;
        @NonNull public final FiveGReport report;
        @Nullable public final Boolean deviceStepPass;
        @Nullable public final Boolean simStepPass;
        @Nullable public final Boolean networkStepPass;
        @NonNull public final FiveGDetectionResult deviceDisplay;
        @NonNull public final FiveGDetectionResult simDisplay;
        @NonNull public final FiveGDetectionResult networkDisplay;

        EffectiveSteps(
                @NonNull Mode mode,
                @NonNull FiveGReport report,
                @Nullable Boolean deviceStepPass,
                @Nullable Boolean simStepPass,
                @Nullable Boolean networkStepPass,
                @NonNull FiveGDetectionResult deviceDisplay,
                @NonNull FiveGDetectionResult simDisplay,
                @NonNull FiveGDetectionResult networkDisplay) {
            this.mode = mode;
            this.report = report;
            this.deviceStepPass = deviceStepPass;
            this.simStepPass = simStepPass;
            this.networkStepPass = networkStepPass;
            this.deviceDisplay = deviceDisplay;
            this.simDisplay = simDisplay;
            this.networkDisplay = networkDisplay;
        }

        public boolean allStepsPass() {
            return Boolean.TRUE.equals(deviceStepPass)
                    && Boolean.TRUE.equals(simStepPass)
                    && Boolean.TRUE.equals(networkStepPass);
        }
    }

    private FiveGCompatibilityCascade() {
    }

    @NonNull
    public static EffectiveSteps evaluate(@NonNull Context context) {
        return evaluateReport(FiveGDetector.analyze(context));
    }

    @NonNull
    static EffectiveSteps evaluateReport(@NonNull FiveGReport report) {
        FiveGDetectionResult network = report.currentNetwork;
        FiveGDetectionResult simMeasured = primarySim(report);

        Boolean networkPass = FiveGReport.stepOutcomeNetwork(network);
        if (Boolean.TRUE.equals(networkPass)) {
            return new EffectiveSteps(
                    Mode.NETWORK_5G_SHORT_CIRCUIT,
                    report,
                    true,
                    true,
                    true,
                    impliedHardwarePass("Confirmed on 5G network — device capable"),
                    impliedSimPass("Active SIM on 5G connection"),
                    network);
        }

        FiveGDetectionResult simForTier2 = evaluateSimWithImpliedHardware(report, simMeasured);
        Boolean simPass = FiveGReport.stepOutcomeSim(simForTier2);
        if (Boolean.TRUE.equals(simPass)) {
            return new EffectiveSteps(
                    Mode.SIM_5G_SHORT_CIRCUIT,
                    report,
                    true,
                    true,
                    networkPass,
                    impliedHardwarePass("5G SIM/carrier profile — hardware implied"),
                    simForTier2,
                    network);
        }

        Boolean devicePass = FiveGReport.stepOutcomeDeviceHardware(report.deviceHardware);
        Boolean simFinal = FiveGReport.stepOutcomeSim(simMeasured);
        if (Boolean.TRUE.equals(devicePass)) {
            return new EffectiveSteps(
                    Mode.FULL_HARDWARE_JSON,
                    report,
                    devicePass,
                    simFinal,
                    networkPass,
                    report.deviceHardware != null
                            ? report.deviceHardware
                            : impliedHardwarePass("No hardware result"),
                    simMeasured,
                    network);
        }
        FirebaseTest.testConnection();
        return new EffectiveSteps(
                Mode.FULL_HARDWARE_JSON,
                report,
                devicePass,
                simFinal,
                networkPass,
                report.deviceHardware != null
                        ? report.deviceHardware
                        : impliedHardwarePass("No hardware result"),
                simMeasured,
                network);


    }

    /**
     * SIM step without requiring JSON hardware match (carrier / modem hints only).
     */
    @NonNull
    private static FiveGDetectionResult evaluateSimWithImpliedHardware(
            FiveGReport report, FiveGDetectionResult simMeasured) {
        if (!report.sims.isEmpty() && report.sims.get(0).simReady) {
            return FiveGSimStepEvaluator.evaluate(
                    true,
                    impliedHardwarePass("Evaluating SIM only"),
                    report.currentNetwork,
                    report.carrierAvailability,
                    carrierNrFromReport(report),
                    report.networkSnapshot);
        }
        return simMeasured;
    }

    @Nullable
    private static Boolean carrierNrFromReport(FiveGReport report) {
        if (report.carrierAvailability == null) {
            return null;
        }
        if (report.carrierAvailability.status == FiveGDetectionStatus.CONFIRMED
                || report.carrierAvailability.status == FiveGDetectionStatus.SUPPORTED) {
            return true;
        }
        if (report.carrierAvailability.status == FiveGDetectionStatus.NOT_DETECTED) {
            return false;
        }
        return null;
    }

    @NonNull
    private static FiveGDetectionResult impliedHardwarePass(@NonNull String reason) {
        return new FiveGDetectionResult(
                "5G hardware support",
                FiveGDetectionStatus.SUPPORTED,
                "5G capable (short-circuit)",
                "FiveGCompatibilityCascade",
                reason,
                "Not using 5g_supported_devices.json on this path.");
    }

    @NonNull
    private static FiveGDetectionResult impliedSimPass(@NonNull String reason) {
        return new FiveGDetectionResult(
                "5G SIM eligibility",
                FiveGDetectionStatus.CONFIRMED,
                "5G SIM / on-network",
                "FiveGCompatibilityCascade",
                reason,
                null);
    }

    @NonNull
    public static FiveGDetectionResult primarySim(@NonNull FiveGReport report) {
        if (report.sims.isEmpty()) {
            return new FiveGDetectionResult(
                    "5G SIM eligibility",
                    FiveGDetectionStatus.UNKNOWN,
                    null,
                    "SubscriptionManager",
                    "No SIM data.",
                    "Insert SIM and grant phone permission.");
        }
        FiveGSimInfo first = report.sims.get(0);
        return first.eligibility != null
                ? first.eligibility
                : new FiveGDetectionResult(
                        "5G SIM eligibility",
                        FiveGDetectionStatus.UNKNOWN,
                        first.simStateLabel,
                        "SIM state",
                        "Could not assess eligibility.",
                        "See SIM card for details.");
    }
}