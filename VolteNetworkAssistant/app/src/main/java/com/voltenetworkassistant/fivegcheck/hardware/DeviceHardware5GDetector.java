package com.voltenetworkassistant.fivegcheck.hardware;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;

import com.voltenetworkassistant.fivegcheck.hardware.multilayer.FiveGMultiLayerOrchestrator;

/**
 * Universal offline 5G NR <strong>hardware</strong> detector — public entry point.
 *
 * <p>Flow: {@link FiveGMultiLayerOrchestrator} — Stage S1 NR + scanner (H0–H5) + SDK merge →
 * {@link com.voltenetworkassistant.fivegcheck.hardware.multilayer.FiveGMultiLayerVerdictEngine} (S1 + H0–H5, H3 DB).
 *
 */
public final class DeviceHardware5GDetector {

    /** Filter logcat: {@code adb logcat -s Universal5GHardware} */
    private static final String TAG = "Universal5GHardware";

    private DeviceHardware5GDetector() {
    }

    @NonNull
    public static FiveGHardwareResult detect(@NonNull Context context) {
        FiveGHardwareResult result = FiveGMultiLayerOrchestrator.detectHardware(context);

        for (FiveGHardwareEvidence item : result.evidence) {
            Log.i(
                    TAG,
                    item.checkId
                            + " | kind="
                            + item.kind
                            + " | strength="
                            + item.strength
                            + " | source="
                            + item.source
                            + (item.rawValue != null ? " | raw=" + item.rawValue : "")
                            + " | "
                            + item.summary);
        }
        Log.i(
                TAG,
                "FINAL | status="
                        + result.finalStatus
                        + " | confidence="
                        + result.confidence
                        + " | reason="
                        + result.reason);

        return result;
    }
}