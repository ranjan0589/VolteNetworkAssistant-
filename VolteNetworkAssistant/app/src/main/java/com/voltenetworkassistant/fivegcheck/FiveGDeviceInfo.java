package com.voltenetworkassistant.fivegcheck;

import androidx.annotation.Nullable;

/** Device identity fields used for 5G hardware diagnostics (informational only). */
public final class FiveGDeviceInfo {
    @Nullable public final String manufacturer;
    @Nullable public final String model;
    @Nullable public final String device;
    @Nullable public final String product;
    @Nullable public final String hardware;
    @Nullable public final String board;
    @Nullable public final String chipsetHint;
    public final int sdkInt;

    public FiveGDeviceInfo(
            @Nullable String manufacturer,
            @Nullable String model,
            @Nullable String device,
            @Nullable String product,
            @Nullable String hardware,
            @Nullable String board,
            @Nullable String chipsetHint,
            int sdkInt) {
        this.manufacturer = manufacturer;
        this.model = model;
        this.device = device;
        this.product = product;
        this.hardware = hardware;
        this.board = board;
        this.chipsetHint = chipsetHint;
        this.sdkInt = sdkInt;
    }
}