package com.voltenetworkassistant.capability;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.voltenetworkassistant.fiveg.FiveGDetectionResult;
import com.voltenetworkassistant.fiveg.FiveGDetectionStatus;
import com.voltenetworkassistant.fiveg.FiveGReport;

import org.junit.Test;

import java.util.Collections;

public class FiveGCompatibilityCascadeTest {

    @Test
    public void network5gPassesAllStepsWithoutJson() {
        FiveGDetectionResult on5g =
                new FiveGDetectionResult(
                        "Network",
                        FiveGDetectionStatus.CONFIRMED,
                        "5G",
                        "RAT",
                        "On 5G",
                        null);
        FiveGReport report =
                new FiveGReport(
                        on5g,
                        notInJsonHardware(),
                        on5g,
                        on5g,
                        null,
                        Collections.emptyList(),
                        null,
                        on5g,
                        on5g,
                        false,
                        true);

        FiveGCompatibilityCascade.EffectiveSteps steps =
                FiveGCompatibilityCascade.evaluateReport(report);

        assertEquals(FiveGCompatibilityCascade.Mode.NETWORK_5G_SHORT_CIRCUIT, steps.mode);
        assertTrue(steps.allStepsPass());
    }

    @Test
    public void networkFailUsesJsonHardwarePathWhenSimFails() {
        FiveGDetectionResult lte =
                new FiveGDetectionResult(
                        "Network",
                        FiveGDetectionStatus.NOT_DETECTED,
                        "LTE",
                        "RAT",
                        "Not on 5G",
                        null);
        FiveGDetectionResult inJson =
                new FiveGDetectionResult(
                        "5G hardware support",
                        FiveGDetectionStatus.SUPPORTED,
                        "Listed",
                        "5g_supported_devices.json",
                        "Match",
                        null);
        FiveGReport report =
                new FiveGReport(
                        inJson,
                        inJson,
                        lte,
                        lte,
                        null,
                        Collections.emptyList(),
                        null,
                        lte,
                        lte,
                        false,
                        true);

        FiveGCompatibilityCascade.EffectiveSteps steps =
                FiveGCompatibilityCascade.evaluateReport(report);

        assertEquals(FiveGCompatibilityCascade.Mode.FULL_HARDWARE_JSON, steps.mode);
        assertTrue(Boolean.TRUE.equals(steps.deviceStepPass));
    }

    private static FiveGDetectionResult notInJsonHardware() {
        return new FiveGDetectionResult(
                "5G hardware support",
                FiveGDetectionStatus.NOT_DETECTED,
                null,
                "5g_supported_devices.json",
                "Not in list",
                null);
    }
}