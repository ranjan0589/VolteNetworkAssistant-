package com.voltenetworkassistant.fivegcheck.hardware;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/** Loads {@code fiveg-database/5g_supported_devices.json} from assets or files-dir override. */
public final class FiveGDatabaseLoader {

    private static final String TAG = "FiveGDatabaseLoader";

    public static final String REL_DIR = "fiveg-database";
    public static final String FILE_5G_LIST = "5g_supported_devices.json";
    public static final String ASSET_5G_LIST = REL_DIR + "/" + FILE_5G_LIST;

    private FiveGDatabaseLoader() {
    }

    @Nullable
    public static String readAssetOrOverride(@NonNull Context context, @NonNull String assetPath) {
        Context app = context.getApplicationContext();
        String fileName = assetPath;
        int slash = assetPath.lastIndexOf('/');
        if (slash >= 0 && slash < assetPath.length() - 1) {
            fileName = assetPath.substring(slash + 1);
        }
        String json = readOverride(app, fileName);
        if (json == null) {
            json = readAsset(app, assetPath);
        }
        return json;
    }

    @Nullable
    private static String readOverride(Context app, String fileName) {
        File file = new File(app.getFilesDir(), REL_DIR + "/" + fileName);
        if (!file.isFile()) {
            return null;
        }
        return readFile(file);
    }

    @Nullable
    private static String readAsset(Context app, String path) {
        try (InputStream in = app.getAssets().open(path)) {
            return readStream(in);
        } catch (IOException exception) {
            Log.w(TAG, "Asset missing: " + path);
            return null;
        }
    }

    @Nullable
    private static String readFile(File file) {
        try (InputStream in = new FileInputStream(file)) {
            return readStream(in);
        } catch (IOException exception) {
            return null;
        }
    }

    private static String readStream(InputStream in) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader =
                new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
        }
        return sb.toString();
    }
}