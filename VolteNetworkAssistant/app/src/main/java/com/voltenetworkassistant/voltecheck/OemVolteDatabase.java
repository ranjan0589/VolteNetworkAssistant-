package com.voltenetworkassistant.voltecheck;

import android.content.Context;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** Offline, source-backed model information. An exact model name match is required. */
final class OemVolteDatabase {
    private OemVolteDatabase() {}

    /** Returns null for unlisted variants or unreadable data. This cannot reveal the toggle state. */
    static Boolean supportsVolte(Context context) {
        try (InputStream input = context.getAssets().open("voltecheck/oem_volte_models.json")) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) {
                bytes.write(buffer, 0, count);
            }
            JSONArray models = new JSONArray(new String(bytes.toByteArray(), StandardCharsets.UTF_8));
            for (int i = 0; i < models.length(); i++) {
                JSONObject model = models.getJSONObject(i);
                if (model.getString("manufacturer").equalsIgnoreCase(Build.MANUFACTURER.trim())
                        && model.getString("model").equalsIgnoreCase(Build.MODEL.trim())) {
                    return model.getBoolean("supported");
                }
            }
        } catch (Exception ignored) {
            // Missing or invalid catalog data leaves support unknown.
        }
        return null;
    }
}
