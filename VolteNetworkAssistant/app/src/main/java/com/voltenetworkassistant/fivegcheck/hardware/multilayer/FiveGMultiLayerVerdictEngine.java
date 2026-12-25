package com.voltenetworkassistant.fivegcheck.hardware.multilayer;

import androidx.annotation.NonNull;

import com.voltenetworkassistant.fivegcheck.hardware.FiveGHardwareConfidence;
import com.voltenetworkassistant.fivegcheck.hardware.FiveGHardwareEvidence;
import com.voltenetworkassistant.fivegcheck.hardware.FiveGHardwareStatus;
import com.voltenetworkassistant.fivegcheck.hardware.FiveGHardwareVerdict;

import java.util.List;

/**
 * Hardware 5G verdict from {@code 5g_supported_devices.json}: {@code Build.MODEL} must match JSON
 * {@code model} with {@code is5G=true}. Modem/SIM/network signals do not override a list miss.
 */
public final class FiveGMultiLayerVerdictEngine {

    private FiveGMultiLayerVerdictEngine() {
    }

    @NonNull
    public static FiveGHardwareVerdict compute(@NonNull List<FiveGHardwareEvidence> evidence) {
        boolean telephony = hasKind(evidence, "H0", FiveGHardwareEvidence.Kind.POSITIVE);
        if (!telephony) {
            return new FiveGHardwareVerdict(
                    FiveGHardwareStatus.NOT_AVAILABLE,
                    FiveGHardwareConfidence.NONE,
                    "Device does not declare cellular telephony hardware.",
                    "Wi‑Fi-only products are outside cellular hardware classification.");
        }

        boolean list5g = hasStrongPositive(evidence, "H3");
        boolean listNot5g = hasStrongNegative(evidence, "H3");
        boolean h2Restricted = hasKind(evidence, "H2", FiveGHardwareEvidence.Kind.RESTRICTED);
        boolean s1Restricted = hasKind(evidence, "S1", FiveGHardwareEvidence.Kind.RESTRICTED);

        if (list5g) {
            return new FiveGHardwareVerdict(
                    FiveGHardwareStatus.SUPPORTED,
                    FiveGHardwareConfidence.HIGH,
                    "Build.MODEL matches 5g_supported_devices.json (is5G=true).",
                    "List match only; independent of SIM or current network.");
        }

        if (listNot5g) {
            return new FiveGHardwareVerdict(
                    FiveGHardwareStatus.NOT_SUPPORTED,
                    FiveGHardwareConfidence.HIGH,
                    reasonListReject(evidence),
                    "See 5g_supported_devices.json in app assets.");
        }

        if (h2Restricted || s1Restricted) {
            return new FiveGHardwareVerdict(
                    FiveGHardwareStatus.RESTRICTED,
                    FiveGHardwareConfidence.NONE,
                    "Optional modem checks blocked; 5G list had no match.",
                    "Grant phone permission to run full diagnostics.");
        }

        return new FiveGHardwareVerdict(
                FiveGHardwareStatus.NOT_SUPPORTED,
                FiveGHardwareConfidence.MEDIUM,
                "Build.MODEL is not listed as a 5G device in 5g_supported_devices.json.",
                "Hardware pass requires exact model key match in the JSON file.");
    }

    private static String reasonListReject(List<FiveGHardwareEvidence> evidence) {
        for (FiveGHardwareEvidence row : evidence) {
            if ("H3".equals(row.checkId) && row.kind == FiveGHardwareEvidence.Kind.NEGATIVE) {
                return row.summary;
            }
        }
        return "Device model is not marked 5G in 5g_supported_devices.json.";
    }

    private static boolean hasKind(
            List<FiveGHardwareEvidence> evidence, String id, FiveGHardwareEvidence.Kind kind) {
        return evidence.stream().anyMatch(e -> id.equals(e.checkId) && e.kind == kind);
    }

    private static boolean hasStrongPositive(List<FiveGHardwareEvidence> evidence, String id) {
        return evidence.stream()
                .anyMatch(
                        e ->
                                id.equals(e.checkId)
                                        && e.kind == FiveGHardwareEvidence.Kind.POSITIVE
                                        && e.strength == FiveGHardwareEvidence.Strength.STRONG);
    }

    private static boolean hasStrongNegative(List<FiveGHardwareEvidence> evidence, String id) {
        return evidence.stream()
                .anyMatch(
                        e ->
                                id.equals(e.checkId)
                                        && e.kind == FiveGHardwareEvidence.Kind.NEGATIVE
                                        && e.strength == FiveGHardwareEvidence.Strength.STRONG);
    }
}