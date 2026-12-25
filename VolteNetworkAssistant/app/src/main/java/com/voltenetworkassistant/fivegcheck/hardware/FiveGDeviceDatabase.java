package com.voltenetworkassistant.fivegcheck.hardware;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.voltenetworkassistant.fivegcheck.capability.DeviceVariantKey;

import java.util.List;

/**
 * Hardware 5G list lookup — {@code 5g_supported_devices.json}, JSON {@code model} =
 * {@link DeviceVariantKey#model}.
 */
public final class FiveGDeviceDatabase {

    public enum MatchPrecision {
        EXACT_VARIANT,
        NO_MATCH
    }

    public enum ModemCapability {
        NR_5G,
        LTE_ONLY,
        UNKNOWN
    }

    public static final class LookupHit {
        public final MatchPrecision precision;
        public final ModemCapability modemCapability;
        @Nullable public final String sourceBucket;
        @Nullable public final String dbConfidence;
        @NonNull public final String displayName;
        @Nullable public final String regionalVariant;
        @Nullable public final String verifiedAt;
        @NonNull public final List<String> nrBands;
        @NonNull public final List<String> sources;
        public final int matchScore;
        @NonNull public final String matchedBuildField;

        LookupHit(
                MatchPrecision precision,
                ModemCapability modemCapability,
                @Nullable String sourceBucket,
                @Nullable String dbConfidence,
                @NonNull String displayName,
                @Nullable String regionalVariant,
                @Nullable String verifiedAt,
                @NonNull List<String> nrBands,
                @NonNull List<String> sources,
                int matchScore,
                @NonNull String matchedBuildField) {
            this.precision = precision;
            this.modemCapability = modemCapability;
            this.sourceBucket = sourceBucket;
            this.dbConfidence = dbConfidence;
            this.displayName = displayName;
            this.regionalVariant = regionalVariant;
            this.verifiedAt = verifiedAt;
            this.nrBands = nrBands;
            this.sources = sources;
            this.matchScore = matchScore;
            this.matchedBuildField = matchedBuildField;
        }
    }

    @Nullable private static volatile Context appContext;

    private FiveGDeviceDatabase() {
    }

    @NonNull
    public static FiveGDeviceDatabase get(@NonNull Context context) {
        appContext = context.getApplicationContext();
        return new FiveGDeviceDatabase();
    }

    public static void invalidateCache() {
        appContext = null;
        FiveGSupportedDevicesCatalog.invalidateCache();
    }

    @NonNull
    public LookupHit lookup(@NonNull DeviceVariantKey key) {
        Context ctx = appContext;
        if (ctx == null) {
            return miss();
        }
        FiveGSupportedDevicesCatalog.LookupResult result =
                FiveGSupportedDevicesCatalog.get(ctx).lookup(key);
        if (result == null) {
            return miss();
        }
        FiveGSupportedDevicesCatalog.DeviceRow row = result.row;
        if (!row.is5G) {
            return new LookupHit(
                    MatchPrecision.EXACT_VARIANT,
                    ModemCapability.LTE_ONLY,
                    "lteOnly",
                    "HIGH",
                    row.marketingName.isEmpty() ? row.model : row.marketingName,
                    row.device,
                    null,
                    List.of(),
                    List.of(FiveGDatabaseLoader.ASSET_5G_LIST),
                    5,
                    result.matchedBuildField);
        }
        String name = row.marketingName.isEmpty() ? row.model : row.marketingName;
        return new LookupHit(
                MatchPrecision.EXACT_VARIANT,
                ModemCapability.NR_5G,
                "5gSupported",
                "HIGH",
                name,
                row.device,
                null,
                List.of(),
                List.of(FiveGDatabaseLoader.ASSET_5G_LIST + " · model=" + row.model),
                5,
                result.matchedBuildField);
    }

    public static boolean patternMatch(@NonNull String actual, @NonNull String expected) {
        return FiveGSupportedDevicesCatalog.modelKey(actual)
                .equals(FiveGSupportedDevicesCatalog.modelKey(expected));
    }

    public static boolean modelFieldMatch(@NonNull DeviceVariantKey key, @NonNull String expected) {
        return patternMatch(key.model, expected);
    }

    @NonNull
    private static LookupHit miss() {
        return new LookupHit(
                MatchPrecision.NO_MATCH,
                ModemCapability.UNKNOWN,
                null,
                null,
                "No database match",
                null,
                null,
                List.of(),
                List.of(),
                0,
                "");
    }
}