package com.voltenetworkassistant.fivegcheck.hardware;

import androidx.annotation.NonNull;

import com.voltenetworkassistant.fivegcheck.capability.TelephonyTestEnvironment;
import com.voltenetworkassistant.fivegcheck.FiveGDetectionResult;
import com.voltenetworkassistant.fivegcheck.FiveGDetectionStatus;

/**
 * Maps {@link FiveGHardwareResult} → {@link FiveGDetectionResult} for 5G Check UI cards.
 * SUPPORTED requires 5G in model name (H6) or verified 5G SKU (H3); modem-only hints map to POSSIBLE.
 */
public final class FiveGHardwareBridge {

    private FiveGHardwareBridge() {
    }

    @NonNull
    public static FiveGDetectionResult toLegacyDetectionResult(@NonNull FiveGHardwareResult result) {
        if (TelephonyTestEnvironment.isLikelyEmulator()) {
            return new FiveGDetectionResult(
                    "5G hardware support",
                    FiveGDetectionStatus.UNKNOWN,
                    "Android Emulator",
                    "Build / synthetic modem",
                    "Emulator telephony is simulated — not a physical 5G modem.",
                    "Use a real phone to verify 5G hardware.");
        }
        FiveGDetectionStatus status = mapStatus(result);
        String display = result.deviceModel.isEmpty() ? null : result.deviceModel;
        String evidence =
                result.evidenceSources.isEmpty()
                        ? "DeviceHardware5GDetector"
                        : String.join("; ", result.evidenceSources);
        return new FiveGDetectionResult(
                "5G hardware support",
                status,
                displayValue(result, display),
                evidence,
                result.reason,
                result.limitations);
    }

    private static String displayValue(FiveGHardwareResult result, String display) {
        switch (result.finalStatus) {
            case SUPPORTED:
                return "5G NR hardware (" + result.confidence.name() + ")";
            case NOT_SUPPORTED:
                return "LTE-only (verified variant)";
            case POSSIBLE:
                return "Possible 5G hardware (SoC)";
            case RESTRICTED:
                return "Hardware check restricted";
            case NOT_AVAILABLE:
                return "No cellular hardware";
            case UNKNOWN:
            default:
                return display;
        }
    }

    private static FiveGDetectionStatus mapStatus(FiveGHardwareResult result) {
        switch (result.finalStatus) {
            case SUPPORTED:
                if (osOrModemConfirmed(result)) {
                    return FiveGDetectionStatus.CONFIRMED;
                }
                return FiveGDetectionStatus.SUPPORTED;
            case NOT_SUPPORTED:
                return FiveGDetectionStatus.NOT_DETECTED;
            case POSSIBLE:
                return FiveGDetectionStatus.POSSIBLE;
            case NOT_AVAILABLE:
                return FiveGDetectionStatus.NOT_AVAILABLE;
            case RESTRICTED:
            case UNKNOWN:
            default:
                return FiveGDetectionStatus.UNKNOWN;
        }
    }

    private static boolean osOrModemConfirmed(FiveGHardwareResult result) {
        for (FiveGHardwareEvidence item : result.evidence) {
            if (item.kind != FiveGHardwareEvidence.Kind.POSITIVE) {
                continue;
            }
            if ("H2".equals(item.checkId)) {
                return true;
            }
            if ("H1".equals(item.checkId)) {
                return true;
            }
            if ("H1A".equals(item.checkId)
                    && item.strength == FiveGHardwareEvidence.Strength.MODERATE) {
                return true;
            }
            if ("H3".equals(item.checkId)
                    && item.kind == FiveGHardwareEvidence.Kind.POSITIVE
                    && item.strength == FiveGHardwareEvidence.Strength.STRONG) {
                return true;
            }
            if ("S1".equals(item.checkId)
                    && item.kind == FiveGHardwareEvidence.Kind.POSITIVE
                    && item.strength == FiveGHardwareEvidence.Strength.STRONG) {
                return true;
            }
            if ("H3".equals(item.checkId)
                    && item.kind == FiveGHardwareEvidence.Kind.POSITIVE
                    && item.strength == FiveGHardwareEvidence.Strength.STRONG) {
                return true;
            }
        }
        return false;
    }
}