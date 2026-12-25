package com.voltenetworkassistant.fivegcheck.hardware.multilayer;

import android.content.Context;
import android.os.Build;

import androidx.annotation.NonNull;

import com.voltenetworkassistant.data.LiveReadings;
import com.voltenetworkassistant.fivegcheck.hardware.FiveGHardwareResult;
import com.voltenetworkassistant.fivegcheck.hardware.FiveGHardwareScanner;
import com.voltenetworkassistant.fivegcheck.hardware.FiveGHardwareVerdict;
import java.util.ArrayList;
import java.util.List;

/** Runs stage 1 + scanner (stages 2–3) → multi-layer verdict. */
public final class FiveGMultiLayerOrchestrator {

    private FiveGMultiLayerOrchestrator() {
    }

    @NonNull
    public static FiveGHardwareResult detectHardware(@NonNull Context context) {
        Context app = context.getApplicationContext();
        boolean phoneGranted = LiveReadings.phoneGranted(app);

        FiveGHardwareScanner.ScanPayload scanner =
                FiveGHardwareScanner.scan(app, phoneGranted);
        List<com.voltenetworkassistant.fivegcheck.hardware.FiveGHardwareEvidence> evidence =
                new ArrayList<>();
        evidence.addAll(FiveGHardwareStage1CurrentNr.collect(app, phoneGranted));
        evidence.addAll(scanner.evidence);

        FiveGHardwareVerdict verdict =
                FiveGMultiLayerVerdictEngine.compute(evidence);

        String model =
                scanner.deviceKey.model.isEmpty()
                        ? scanner.deviceKey.device
                        : scanner.deviceKey.model;
        String manufacturer =
                scanner.deviceKey.manufacturer.isEmpty()
                        ? scanner.deviceKey.brand
                        : scanner.deviceKey.manufacturer;
        String androidVersion = Build.VERSION.RELEASE == null ? "" : Build.VERSION.RELEASE;

        return new FiveGHardwareResult(
                verdict.status,
                verdict.confidence,
                model,
                manufacturer,
                androidVersion,
                Build.VERSION.SDK_INT,
                scanner.detectedSoC,
                evidence,
                verdict.reason,
                verdict.limitations);
    }
}