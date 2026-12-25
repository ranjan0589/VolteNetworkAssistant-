package com.voltenetworkassistant.fivegcheck.hardware;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.voltenetworkassistant.fivegcheck.capability.DeviceVariantKey;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Offline list {@code fiveg-database/5g_supported_devices.json}.
 * Hardware 5G: {@link DeviceVariantKey#model} must equal JSON {@code model} (case-insensitive, trimmed).
 */
public final class FiveGSupportedDevicesCatalog {

    private static final String TAG = "FiveGSupportedDevices";
    static final String ASSET_PATH = FiveGDatabaseLoader.REL_DIR + "/" + FiveGDatabaseLoader.FILE_5G_LIST;

    public static final class DeviceRow {
        @NonNull public final String manufacturer;
        @NonNull public final String marketingName;
        @NonNull public final String device;
        @NonNull public final String model;
        public final boolean is5G;

        DeviceRow(
                @NonNull String manufacturer,
                @NonNull String marketingName,
                @NonNull String device,
                @NonNull String model,
                boolean is5G) {
            this.manufacturer = manufacturer;
            this.marketingName = marketingName;
            this.device = device;
            this.model = model;
            this.is5G = is5G;
        }
    }

    public static final class LookupResult {
        @NonNull public final DeviceRow row;
        @NonNull public final String matchedBuildField;
        @NonNull public final String matchedValue;

        LookupResult(
                @NonNull DeviceRow row,
                @NonNull String matchedBuildField,
                @NonNull String matchedValue) {
            this.row = row;
            this.matchedBuildField = matchedBuildField;
            this.matchedValue = matchedValue;
        }
    }

    @Nullable private static volatile FiveGSupportedDevicesCatalog instance;

    private final Map<String, DeviceRow> byModelKey = new HashMap<>();

    private FiveGSupportedDevicesCatalog() {
    }

    @NonNull
    public static FiveGSupportedDevicesCatalog get(@NonNull Context context) {
        if (instance == null) {
            synchronized (FiveGSupportedDevicesCatalog.class) {
                if (instance == null) {
                    FiveGSupportedDevicesCatalog cat = new FiveGSupportedDevicesCatalog();
                    cat.load(context.getApplicationContext());
                    instance = cat;
                }
            }
        }
        return instance;
    }

    public static void invalidateCache() {
        instance = null;
    }

    /** Primary rule: {@link DeviceVariantKey#model} equals JSON {@code model}. */
    @Nullable
    public LookupResult lookup(@NonNull DeviceVariantKey key) {
        LookupResult byModel = lookupField("Build.MODEL", key.model);
        if (byModel != null) {
            return byModel;
        }
        return null;
    }

    @Nullable
    private LookupResult lookupField(@NonNull String fieldLabel, @Nullable String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        DeviceRow row = byModelKey.get(modelKey(raw));
        if (row == null) {
            return null;
        }
        return new LookupResult(row, fieldLabel, raw.trim());
    }

    int loadedCount() {
        return byModelKey.size();
    }

    private void load(Context context) {
        byModelKey.clear();
        String json = FiveGDatabaseLoader.readAssetOrOverride(context, ASSET_PATH);
        if (json == null) {
            Log.e(TAG, "5g_supported_devices.json not loaded");
            return;
        }
        try {
            JSONArray array = new JSONArray(json);
            int rows = 0;
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.optJSONObject(i);
                if (item == null) {
                    continue;
                }
                String model = item.optString("model", "").trim();
                if (model.isEmpty()) {
                    continue;
                }
                DeviceRow row =
                        new DeviceRow(
                                item.optString("manufacturer", "").trim(),
                                item.optString("marketingName", "").trim(),
                                item.optString("device", "").trim(),
                                model,
                                item.optBoolean("is5G", true));
                byModelKey.put(modelKey(model), row);
                rows++;
            }
            Log.i(TAG, "Loaded " + rows + " devices, " + byModelKey.size() + " unique model keys");
        } catch (Exception exception) {
            Log.e(TAG, "Parse error", exception);
        }
    }

    @NonNull
    static String modelKey(@NonNull String model) {
        return model.trim().toLowerCase(Locale.US).replaceAll("\\s+", " ");
    }
}