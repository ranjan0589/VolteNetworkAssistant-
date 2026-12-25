package com.voltenetworkassistant.fivegcheck.capability;

import android.os.Build;
import android.text.TextUtils;

import androidx.annotation.NonNull;

/** Normalized identity used to match verified specification records. */
public final class DeviceVariantKey {
    @NonNull public final String manufacturer;
    @NonNull public final String brand;
    @NonNull public final String model;
    @NonNull public final String device;
    @NonNull public final String product;
    @NonNull public final String board;
    @NonNull public final String hardware;
    @NonNull public final String socModel;
    @NonNull public final String socManufacturer;
    @NonNull public final String fingerprint;
    @NonNull public final String sku;

    public DeviceVariantKey(
            @NonNull String manufacturer,
            @NonNull String brand,
            @NonNull String model,
            @NonNull String device,
            @NonNull String product,
            @NonNull String board,
            @NonNull String hardware,
            @NonNull String socModel,
            @NonNull String socManufacturer,
            @NonNull String fingerprint,
            @NonNull String sku) {
        this.manufacturer = manufacturer;
        this.brand = brand;
        this.model = model;
        this.device = device;
        this.product = product;
        this.board = board;
        this.hardware = hardware;
        this.socModel = socModel;
        this.socManufacturer = socManufacturer;
        this.fingerprint = fingerprint;
        this.sku = sku;
    }

    public static DeviceVariantKey fromBuild() {
        String socModel = "";
        String socManufacturer = "";
        String sku = "";
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            socModel = safe(Build.SOC_MODEL);
            socManufacturer = safe(Build.SOC_MANUFACTURER);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            sku = safe(Build.SKU);
        }
        return new DeviceVariantKey(
                safe(Build.MANUFACTURER),
                safe(Build.BRAND),
                safe(Build.MODEL),
                safe(Build.DEVICE),
                safe(Build.PRODUCT),
                safe(Build.BOARD),
                safe(Build.HARDWARE),
                socModel,
                socManufacturer,
                safe(Build.FINGERPRINT),
                sku);
    }

    private static String safe(String raw) {
        return raw == null ? "" : raw.trim();
    }

    /** Regional / marketing variant hint from fingerprint tail. */
    @NonNull
    public String regionalVariantHint() {
        if (fingerprint.isEmpty()) {
            return "";
        }
        String[] parts = fingerprint.split("/");
        if (parts.length >= 3) {
            String tail = parts[parts.length - 1];
            int colon = tail.indexOf(':');
            if (colon > 0) {
                return tail.substring(0, colon);
            }
            return tail;
        }
        return "";
    }

    @NonNull
    public String hardwareField() {
        return hardware;
    }

    public boolean matchesField(@NonNull String keyValue, @NonNull String recordValue) {
        if (recordValue.isEmpty()) {
            return true;
        }
        if (keyValue.isEmpty()) {
            return false;
        }
        return keyValue.equalsIgnoreCase(recordValue)
                || keyValue.toLowerCase().contains(recordValue.toLowerCase());
    }
}