package com.voltenetworkassistant.hardware.fiveg.multilayer;

import static org.junit.Assert.assertEquals;

import com.voltenetworkassistant.hardware.fiveg.FiveGHardwareConfidence;
import com.voltenetworkassistant.hardware.fiveg.FiveGHardwareEvidence;
import com.voltenetworkassistant.hardware.fiveg.FiveGHardwareStatus;
import com.voltenetworkassistant.hardware.fiveg.FiveGDatabaseLoader;
import com.voltenetworkassistant.hardware.fiveg.FiveGHardwareVerdict;

import org.junit.Test;

import java.util.List;

public class FiveGMultiLayerVerdictEngineTest {

    @Test
    public void listMatch_supported() {
        FiveGHardwareVerdict v =
                FiveGMultiLayerVerdictEngine.compute(
                        List.of(
                                h0(),
                                h3Positive("Moto G85 5G")));
        assertEquals(FiveGHardwareStatus.SUPPORTED, v.status);
        assertEquals(FiveGHardwareConfidence.HIGH, v.confidence);
    }

    @Test
    public void listMiss_notSupported() {
        FiveGHardwareVerdict v =
                FiveGMultiLayerVerdictEngine.compute(
                        List.of(
                                h0(),
                                new FiveGHardwareEvidence(
                                        "H3",
                                        FiveGHardwareEvidence.Kind.NEGATIVE,
                                        FiveGHardwareEvidence.Strength.STRONG,
                                        "Build.MODEL not in 5g_supported_devices.json",
                                        FiveGDatabaseLoader.ASSET_5G_LIST,
                                        null,
                                        0,
                                        false,
                                        "SM-UNKNOWN")));
        assertEquals(FiveGHardwareStatus.NOT_SUPPORTED, v.status);
    }

    @Test
    public void liveNrAlone_doesNotOverrideListMiss() {
        FiveGHardwareVerdict v =
                FiveGMultiLayerVerdictEngine.compute(
                        List.of(
                                h0(),
                                new FiveGHardwareEvidence(
                                        "S1",
                                        FiveGHardwareEvidence.Kind.POSITIVE,
                                        FiveGHardwareEvidence.Strength.STRONG,
                                        "On NR",
                                        "ServiceState",
                                        null,
                                        0,
                                        true,
                                        "5G"),
                                new FiveGHardwareEvidence(
                                        "H3",
                                        FiveGHardwareEvidence.Kind.NEGATIVE,
                                        FiveGHardwareEvidence.Strength.STRONG,
                                        "Build.MODEL not in 5g_supported_devices.json",
                                        FiveGDatabaseLoader.ASSET_5G_LIST,
                                        null,
                                        0,
                                        false,
                                        "LTE-ONLY")));
        assertEquals(FiveGHardwareStatus.NOT_SUPPORTED, v.status);
    }

    private static FiveGHardwareEvidence h3Positive(String name) {
        return new FiveGHardwareEvidence(
                "H3",
                FiveGHardwareEvidence.Kind.POSITIVE,
                FiveGHardwareEvidence.Strength.STRONG,
                "5G device list match: " + name,
                FiveGDatabaseLoader.ASSET_5G_LIST,
                null,
                0,
                false,
                name);
    }

    private static FiveGHardwareEvidence h0() {
        return new FiveGHardwareEvidence(
                "H0",
                FiveGHardwareEvidence.Kind.POSITIVE,
                "telephony",
                "PackageManager",
                null);
    }
}