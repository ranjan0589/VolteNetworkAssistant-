package com.voltenetworkassistant.fivegcheck.hardware;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Structured result of {@link DeviceHardware5GDetector} — device 5G hardware check output.
 * Use {@link #finalStatus} + {@link #evidence} for UI/detail screens; bridge via {@link FiveGHardwareBridge}.
 */
public final class FiveGHardwareResult {

    @NonNull public final FiveGHardwareStatus finalStatus;
    @NonNull public final FiveGHardwareConfidence confidence;
    @NonNull public final String deviceModel;
    @NonNull public final String manufacturer;
    @NonNull public final String androidVersion;
    public final int sdkVersion;
    @Nullable public final String detectedSoC;
    @NonNull public final List<String> evidenceSources;
    @NonNull public final List<String> evidenceDetails;
    @NonNull public final String reason;
    @NonNull public final String limitations;
    @NonNull public final List<FiveGHardwareEvidence> evidence;

    public FiveGHardwareResult(
            @NonNull FiveGHardwareStatus finalStatus,
            @NonNull FiveGHardwareConfidence confidence,
            @NonNull String deviceModel,
            @NonNull String manufacturer,
            @NonNull String androidVersion,
            int sdkVersion,
            @Nullable String detectedSoC,
            @NonNull List<FiveGHardwareEvidence> evidence,
            @NonNull String reason,
            @NonNull String limitations) {
        this.finalStatus = finalStatus;
        this.confidence = confidence;
        this.deviceModel = deviceModel;
        this.manufacturer = manufacturer;
        this.androidVersion = androidVersion;
        this.sdkVersion = sdkVersion;
        this.detectedSoC = detectedSoC;
        this.evidence = Collections.unmodifiableList(new ArrayList<>(evidence));
        this.evidenceSources = buildSourceList(evidence);
        this.evidenceDetails = buildDetailList(evidence);
        this.reason = reason;
        this.limitations = limitations;
    }

    @NonNull
    private static List<String> buildSourceList(@NonNull List<FiveGHardwareEvidence> evidence) {
        List<String> out = new ArrayList<>();
        for (FiveGHardwareEvidence item : evidence) {
            if (item.kind == FiveGHardwareEvidence.Kind.POSITIVE
                    || item.kind == FiveGHardwareEvidence.Kind.NEGATIVE
                    || item.kind == FiveGHardwareEvidence.Kind.RESTRICTED) {
                out.add(item.checkId + " · " + item.source);
            }
        }
        return Collections.unmodifiableList(out);
    }

    @NonNull
    private static List<String> buildDetailList(@NonNull List<FiveGHardwareEvidence> evidence) {
        List<String> out = new ArrayList<>();
        for (FiveGHardwareEvidence item : evidence) {
            String line = item.checkId + ": " + item.summary;
            if (item.detail != null && !item.detail.isEmpty()) {
                line += " — " + item.detail;
            }
            out.add(line);
        }
        return Collections.unmodifiableList(out);
    }
}