package com.voltenetworkassistant.fivegcheck.capability;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/** One verified handset variant in the offline capability database. */
public final class DeviceSpecificationRecord {
    public final int matchScore;
    @NonNull public final String displayName;
    @Nullable public final String regionalVariant;
    @Nullable public final String soc;
    @Nullable public final String modem;
    @NonNull public final List<String> lteBands;
    @NonNull public final List<String> nrBands;
    @Nullable public final Boolean nrSa;
    @Nullable public final Boolean nrNsa;
    @NonNull public final List<String> wifiStandards;
    @Nullable public final String bluetoothVersion;
    @Nullable public final Boolean nfc;
    @NonNull public final List<String> sources;

    public DeviceSpecificationRecord(
            int matchScore,
            @NonNull String displayName,
            @Nullable String regionalVariant,
            @Nullable String soc,
            @Nullable String modem,
            @NonNull List<String> lteBands,
            @NonNull List<String> nrBands,
            @Nullable Boolean nrSa,
            @Nullable Boolean nrNsa,
            @NonNull List<String> wifiStandards,
            @Nullable String bluetoothVersion,
            @Nullable Boolean nfc,
            @NonNull List<String> sources) {
        this.matchScore = matchScore;
        this.displayName = displayName;
        this.regionalVariant = regionalVariant;
        this.soc = soc;
        this.modem = modem;
        this.lteBands = lteBands;
        this.nrBands = nrBands;
        this.nrSa = nrSa;
        this.nrNsa = nrNsa;
        this.wifiStandards = wifiStandards;
        this.bluetoothVersion = bluetoothVersion;
        this.nfc = nfc;
        this.sources = sources;
    }

    @NonNull
    static DeviceSpecificationRecord fromJson(
            int matchScore,
            @NonNull Map<String, String> match,
            @NonNull org.json.JSONObject object) throws org.json.JSONException {
        return new DeviceSpecificationRecord(
                matchScore,
                object.optString("displayName", "Unknown variant"),
                emptyToNull(object.optString("regionalVariant")),
                emptyToNull(object.optString("soc")),
                emptyToNull(object.optString("modem")),
                stringList(object.optJSONArray("lteBands")),
                stringList(object.optJSONArray("nrBands")),
                optBoolean(object, "nrSa"),
                optBoolean(object, "nrNsa"),
                stringList(object.optJSONArray("wifiStandards")),
                emptyToNull(object.optString("bluetoothVersion")),
                optBoolean(object, "nfc"),
                stringList(object.optJSONArray("sources")));
    }

    @Nullable
    private static Boolean optBoolean(org.json.JSONObject o, String key) {
        if (!o.has(key)) {
            return null;
        }
        return o.optBoolean(key);
    }

    @NonNull
    private static List<String> stringList(@Nullable org.json.JSONArray array) {
        if (array == null) {
            return Collections.emptyList();
        }
        List<String> out = new java.util.ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            String s = array.optString(i);
            if (s != null && !s.trim().isEmpty()) {
                out.add(s.trim());
            }
        }
        return out;
    }

    @Nullable
    private static String emptyToNull(String v) {
        return v == null || v.trim().isEmpty() ? null : v.trim();
    }
}