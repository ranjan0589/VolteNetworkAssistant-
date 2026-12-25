package com.voltenetworkassistant.fivegcheck.hardware;

import androidx.annotation.NonNull;

/** Immutable hardware verdict from {@link com.voltenetworkassistant.fivegcheck.hardware.multilayer.FiveGMultiLayerVerdictEngine}. */
public final class FiveGHardwareVerdict {

  @NonNull public final FiveGHardwareStatus status;
  @NonNull public final FiveGHardwareConfidence confidence;
  @NonNull public final String reason;
  @NonNull public final String limitations;

  public FiveGHardwareVerdict(
      @NonNull FiveGHardwareStatus status,
      @NonNull FiveGHardwareConfidence confidence,
      @NonNull String reason,
      @NonNull String limitations) {
    this.status = status;
    this.confidence = confidence;
    this.reason = reason;
    this.limitations = limitations;
  }
}