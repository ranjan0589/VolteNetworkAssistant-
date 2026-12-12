package com.voltenetworkassistant.capability;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.voltenetworkassistant.hardware.fiveg.FiveGSupportedDevicesCatalog;

/**
 * Capability UI variant row — {@code 5g_supported_devices.json} via {@link DeviceVariantKey#model}.
 */
public final class DeviceSpecificationDatabase {

    private static final String TAG = "DeviceSpecDb";

    @Nullable private static volatile Context appContext;

    private DeviceSpecificationDatabase() {
    }

    @NonNull
    public static DeviceSpecificationDatabase get(@NonNull Context context) {
        appContext = context.getApplicationContext();
        return new DeviceSpecificationDatabase();
    }

    public static void invalidateCache() {
        appContext = null;
        FiveGSupportedDevicesCatalog.invalidateCache();
    }

    @Nullable
    public DeviceSpecificationRecord lookup(@NonNull DeviceVariantKey key) {
        Context ctx = appContext;
        if (ctx == null) {
            return null;
        }
        FiveGSupportedDevicesCatalog.LookupResult hit =
                FiveGSupportedDevicesCatalog.get(ctx).lookup(key);
        if (hit == null) {
            return null;
        }
        FiveGSupportedDevicesCatalog.DeviceRow row = hit.row;
        String title = row.marketingName.isEmpty() ? row.model : row.marketingName;
        return new DeviceSpecificationRecord(
                5,
                title,
                row.device,
                null,
                null,
                java.util.List.of(),
                row.is5G ? java.util.List.of("5G list") : java.util.List.of(),
                row.is5G,
                row.is5G,
                java.util.List.of(),
                null,
                null,
                java.util.List.of("5g_supported_devices.json"));
    }

    public static boolean refreshFromNetwork(@NonNull Context context, @NonNull String url) {
        Log.i(TAG, "Online DB update not wired; url=" + url);
        return false;
    }
}