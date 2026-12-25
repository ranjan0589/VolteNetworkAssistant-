package com.voltenetworkassistant.fivegcheck.capability;

import com.voltenetworkassistant.fivegcheck.FiveGDetector;

import android.content.Context;
import android.util.Log;

import com.voltenetworkassistant.fivegcheck.FiveGDetectionResult;
import com.voltenetworkassistant.fivegcheck.hardware.DeviceHardware5GDetector;
import com.voltenetworkassistant.fivegcheck.hardware.FiveGHardwareBridge;
import com.voltenetworkassistant.fivegcheck.hardware.FiveGHardwareEvidence;
import com.voltenetworkassistant.fivegcheck.hardware.FiveGHardwareResult;

/**
 * Step 1 — <strong>Device 5G hardware</strong> on the 5G Compatibility Check screen.
 *
 * <p>Scope: physical 5G NR modem support only. Does <em>not</em> use SIM, carrier profile, live LTE/NR
 * connection, or status-bar 5G icon (those are steps 2–3 in {@code FiveGDetector}).
 *
 * <p>Implementation: {@link DeviceHardware5GDetector} → {@link FiveGHardwareBridge}
 * for legacy {@link FiveGDetectionResult} / UI.
 *
 * <p>UI tick (green ✓): {@link com.voltenetworkassistant.fivegcheck.FiveGReport#stepOutcomeDeviceHardware}
 * passes only on CONFIRMED/SUPPORTED — not on POSSIBLE or UNKNOWN.
 *
 * <p>Logcat: {@code adb logcat -s Hardware5GCheck Universal5GHardware}
 *
 * <p>Evidence IDs (see {@code docs/UNIVERSAL_5G_HARDWARE_DETECTOR.md}):
 * H0 telephony · H1 FEATURE_TELEPHONY_NR · H1A OEM NR features · H2 modem RAT bitmask ·
 * H3 5g_supported_devices.json (Build.MODEL = JSON model) · H4 SoC · H5 baseband · H8 NR false
 */
public final class FiveGDeviceHardwareEvaluator {

    /** Bridge / compatibility-check step logs (pairs with {@code Universal5GHardware} in detector). */
    private static final String TAG = "Hardware5GCheck";

    private FiveGDeviceHardwareEvaluator() {
    }

    /**
     * Runs the universal hardware detector for this device.
     *
     * @param cellular {@link android.content.pm.PackageManager#FEATURE_TELEPHONY} present
     * @param phoneGranted {@code READ_PHONE_STATE}; improves H2 modem RAT read but not required for H0/H1/H4/H5
     */
    public static FiveGDetectionResult evaluate(Context context, boolean cellular, boolean phoneGranted) {
        // Wi‑Fi-only / no modem: skip full scan (H0).
        if (!cellular) {
            FiveGHardwareResult offline =
                    new FiveGHardwareResult(
                            com.voltenetworkassistant.fivegcheck.hardware.FiveGHardwareStatus.NOT_AVAILABLE,
                            com.voltenetworkassistant.fivegcheck.hardware.FiveGHardwareConfidence.NONE,
                            "",
                            "",
                            "",
                            0,
                            null,
                            java.util.List.of(
                                    new FiveGHardwareEvidence(
                                            "H0",
                                            FiveGHardwareEvidence.Kind.NEGATIVE,
                                            "No telephony feature",
                                            "PackageManager.FEATURE_TELEPHONY",
                                            "Pre-check before detector")),
                            "No cellular telephony on this product.",
                            "Wi‑Fi-only devices are outside phone hardware checks.");
            return logAndBridge(offline);
        }
        FiveGHardwareResult result = DeviceHardware5GDetector.detect(context);
        if (!phoneGranted) {
            Log.d(TAG, "READ_PHONE_STATE not granted; detector does not require it for core H0/H1/H3/H4");
        }
        return logAndBridge(result);
    }

    private static FiveGDetectionResult logAndBridge(FiveGHardwareResult result) {
        Log.i(
                TAG,
                "bridge | universalStatus="
                        + result.finalStatus
                        + " | confidence="
                        + result.confidence
                        + " | hardware5gCapable="
                        + (result.finalStatus
                                        == com.voltenetworkassistant.fivegcheck.hardware.FiveGHardwareStatus.SUPPORTED)
                        + " | reason="
                        + result.reason);
        return FiveGHardwareBridge.toLegacyDetectionResult(result);
    }
}