package com.voltenetworkassistant.hardware;

import android.content.Context;
import android.os.Build;
import android.provider.Settings;
import android.text.TextUtils;

import com.voltenetworkassistant.R;
import com.voltenetworkassistant.data.DetailRow;
import com.voltenetworkassistant.data.DetailSection;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Device identification and processor/chipset detection using public Android APIs and readable
 * kernel files. See {@code docs/HARDWARE_DETECTION.md}.
 */
public final class DeviceHardwareScanner {

    private DeviceHardwareScanner() {
    }

    public static List<DetailSection> buildDetailSections(Context context) {
        Context app = context.getApplicationContext();
        return Arrays.asList(
                new DetailSection(
                        app.getString(R.string.hardware_section_identification),
                        toRows(identificationProperties(app))),
                new DetailSection(
                        app.getString(R.string.hardware_section_processor),
                        toRows(processorProperties(app))),
                new DetailSection(
                        app.getString(R.string.hardware_section_build),
                        toRows(buildProperties(app))));
    }

    public static List<DetailRow> fiveGDeviceHardwareRows(Context context) {
        Context app = context.getApplicationContext();
        List<DetailRow> rows = new ArrayList<>();
        ChipsetAnalyzer.Result chipset = ChipsetAnalyzer.analyze();
        String summary = chipset.summaryForCard();
        rows.add(new DetailRow(
                app.getString(R.string.hardware_label_chipset_summary),
                summary != null ? summary : app.getString(R.string.badge_unknown)));
        for (HardwareProperty property : processorProperties(app)) {
            rows.add(new DetailRow(property.label, property.displayValue()));
        }
        rows.add(new DetailRow(
                app.getString(R.string.hardware_label_primary_abi),
                displayOrUnknown(primaryAbi(), app)));
        rows.add(new DetailRow(
                app.getString(R.string.hardware_label_radio),
                displayOrUnknown(radioVersion(), app)));
        return rows;
    }

    public static String chipsetSummaryLine() {
        ChipsetAnalyzer.Result r = ChipsetAnalyzer.analyze();
        String summary = r.summaryForCard();
        return summary != null ? summary + " (informational)" : null;
    }

    private static String displayOrUnknown(String value, Context app) {
        return value != null ? value : app.getString(R.string.badge_unknown);
    }

    private static List<DetailRow> toRows(List<HardwareProperty> properties) {
        List<DetailRow> rows = new ArrayList<>(properties.size());
        for (HardwareProperty property : properties) {
            rows.add(new DetailRow(property.label, property.displayValue()));
        }
        return rows;
    }

    private static List<HardwareProperty> identificationProperties(Context app) {
        List<HardwareProperty> list = new ArrayList<>();
        list.add(prop(app, R.string.label_manufacturer, displayName(Build.MANUFACTURER), "Build.MANUFACTURER",
                HardwareConfidence.CONFIRMED, null));
        list.add(prop(app, R.string.label_brand, displayName(Build.BRAND), "Build.BRAND",
                HardwareConfidence.CONFIRMED, null));
        list.add(prop(app, R.string.label_device_model, text(Build.MODEL), "Build.MODEL",
                HardwareConfidence.CONFIRMED, null));
        list.add(prop(app, R.string.hardware_label_device_codename, text(Build.DEVICE), "Build.DEVICE",
                HardwareConfidence.CONFIRMED, null));
        list.add(prop(app, R.string.hardware_label_product, text(Build.PRODUCT), "Build.PRODUCT",
                HardwareConfidence.CONFIRMED, null));
        list.add(prop(app, R.string.hardware_label_hardware_name, text(Build.HARDWARE), "Build.HARDWARE",
                HardwareConfidence.CONFIRMED, null));
        list.add(prop(app, R.string.hardware_label_board, text(Build.BOARD), "Build.BOARD",
                HardwareConfidence.CONFIRMED, null));
        list.add(prop(app, R.string.label_device_name, deviceName(app), "Settings / Build.MODEL",
                deviceName(app) != null ? HardwareConfidence.CONFIRMED : HardwareConfidence.UNKNOWN,
                "Uses Global.DEVICE_NAME when set, else Build.MODEL."));
        list.add(prop(app, R.string.label_android_version, text(Build.VERSION.RELEASE), "Build.VERSION.RELEASE",
                HardwareConfidence.CONFIRMED, null));
        list.add(prop(app, R.string.label_sdk, String.valueOf(Build.VERSION.SDK_INT), "Build.VERSION.SDK_INT",
                HardwareConfidence.CONFIRMED, null));
        list.add(prop(app, R.string.hardware_label_security_patch, securityPatch(), "Build.VERSION.SECURITY_PATCH",
                securityPatch() != null ? HardwareConfidence.CONFIRMED : HardwareConfidence.NOT_AVAILABLE,
                null));
        list.add(prop(app, R.string.hardware_label_bootloader, text(Build.BOOTLOADER), "Build.BOOTLOADER",
                HardwareConfidence.CONFIRMED, null));
        list.add(prop(app, R.string.hardware_label_radio, radioVersion(), "Build.getRadioVersion()",
                radioVersion() != null ? HardwareConfidence.CONFIRMED : HardwareConfidence.UNKNOWN,
                "Modem/baseband string when exposed by OEM."));
        list.add(prop(app, R.string.hardware_label_fingerprint, text(Build.FINGERPRINT), "Build.FINGERPRINT",
                HardwareConfidence.CONFIRMED, null));
        list.add(prop(app, R.string.hardware_label_primary_abi, primaryAbi(), "Build.SUPPORTED_ABIS",
                HardwareConfidence.CONFIRMED, null));
        list.add(prop(app, R.string.hardware_label_all_abis, allAbis(), "Build.SUPPORTED_ABIS",
                HardwareConfidence.CONFIRMED, null));
        return list;
    }

    private static List<HardwareProperty> processorProperties(Context app) {
        ChipsetAnalyzer.Result chipset = ChipsetAnalyzer.analyze();
        List<HardwareProperty> list = new ArrayList<>();
        list.add(new HardwareProperty(
                app.getString(R.string.hardware_label_soc_model),
                chipset.socModel,
                "Build.SOC_MODEL (API 31+)",
                chipset.socModel != null ? HardwareConfidence.CONFIRMED : HardwareConfidence.NOT_AVAILABLE,
                "Not populated on Android 11 and below."));
        list.add(new HardwareProperty(
                app.getString(R.string.hardware_label_soc_manufacturer),
                chipset.socManufacturer,
                "Build.SOC_MANUFACTURER (API 31+)",
                chipset.socManufacturer != null ? HardwareConfidence.CONFIRMED : HardwareConfidence.NOT_AVAILABLE,
                null));
        list.add(new HardwareProperty(
                app.getString(R.string.hardware_label_platform_family),
                chipset.platformFamily,
                "SoC / cpuinfo / board heuristics",
                chipset.familyConfidence != null ? chipset.familyConfidence : HardwareConfidence.UNKNOWN,
                "Never inferred from handset brand alone."));
        list.add(new HardwareProperty(
                app.getString(R.string.hardware_label_cpu_hardware),
                chipset.cpuHardware,
                "/proc/cpuinfo Hardware",
                chipset.cpuHardware != null ? HardwareConfidence.CONFIRMED : HardwareConfidence.NOT_AVAILABLE,
                null));
        list.add(new HardwareProperty(
                app.getString(R.string.hardware_label_cpu_processor),
                chipset.processorLine,
                "/proc/cpuinfo Processor",
                chipset.processorLine != null ? HardwareConfidence.CONFIRMED : HardwareConfidence.NOT_AVAILABLE,
                null));
        int cores = Runtime.getRuntime().availableProcessors();
        list.add(new HardwareProperty(
                app.getString(R.string.hardware_label_cpu_cores),
                String.valueOf(cores),
                "Runtime.availableProcessors()",
                HardwareConfidence.CONFIRMED,
                "Logical processors visible to the app."));
        String features = ProcCpuInfoReader.cpuFeatures();
        list.add(new HardwareProperty(
                app.getString(R.string.hardware_label_cpu_features),
                features,
                "/proc/cpuinfo Features",
                features != null ? HardwareConfidence.CONFIRMED : HardwareConfidence.NOT_AVAILABLE,
                null));
        String freqDisplay = formatMaxFreq(ProcCpuInfoReader.maxCpuFreqKhz(0));
        list.add(new HardwareProperty(
                app.getString(R.string.hardware_label_cpu_max_freq),
                freqDisplay,
                "/sys/.../cpuinfo_max_freq",
                freqDisplay != null ? HardwareConfidence.CONFIRMED : HardwareConfidence.RESTRICTED,
                "Some OEM builds block cpufreq sysfs."));
        return list;
    }

    private static List<HardwareProperty> buildProperties(Context app) {
        List<HardwareProperty> list = new ArrayList<>();
        list.add(prop(app, R.string.hardware_label_build_id, text(Build.ID), "Build.ID",
                HardwareConfidence.CONFIRMED, null));
        list.add(prop(app, R.string.label_build, text(Build.DISPLAY), "Build.DISPLAY",
                HardwareConfidence.CONFIRMED, null));
        list.add(prop(app, R.string.hardware_label_build_user, text(Build.USER), "Build.USER",
                HardwareConfidence.CONFIRMED, null));
        list.add(prop(app, R.string.hardware_label_build_type, text(Build.TYPE), "Build.TYPE",
                HardwareConfidence.CONFIRMED, null));
        list.add(prop(app, R.string.hardware_label_build_tags, text(Build.TAGS), "Build.TAGS",
                HardwareConfidence.CONFIRMED, null));
        return list;
    }

    private static HardwareProperty prop(
            Context app,
            int labelRes,
            String value,
            String source,
            HardwareConfidence confidence,
            String explanation) {
        return new HardwareProperty(app.getString(labelRes), value, source, confidence, explanation);
    }

    private static String securityPatch() {
        return text(Build.VERSION.SECURITY_PATCH);
    }

    private static String radioVersion() {
        try {
            return text(Build.getRadioVersion());
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private static String primaryAbi() {
        if (Build.SUPPORTED_ABIS.length > 0) {
            return Build.SUPPORTED_ABIS[0];
        }
        return null;
    }

    private static String allAbis() {
        if (Build.SUPPORTED_ABIS.length == 0) {
            return null;
        }
        return TextUtils.join(", ", Build.SUPPORTED_ABIS);
    }

    private static String formatMaxFreq(String khz) {
        if (khz == null) {
            return null;
        }
        try {
            long value = Long.parseLong(khz.trim());
            if (value <= 0) {
                return null;
            }
            double mhz = value / 1000.0;
            return String.format(Locale.US, "%.0f MHz (max reported)", mhz);
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private static String deviceName(Context context) {
        String fromSettings = null;
        try {
            fromSettings = Settings.Global.getString(context.getContentResolver(), Settings.Global.DEVICE_NAME);
        } catch (RuntimeException ignored) {
            // ignore
        }
        if (fromSettings != null && !fromSettings.trim().isEmpty()) {
            return fromSettings.trim();
        }
        return text(Build.MODEL);
    }

    private static String displayName(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        String lower = raw.trim().toLowerCase(Locale.US);
        if (lower.length() == 0) {
            return null;
        }
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }

    private static String text(String raw) {
        if (raw == null || raw.trim().isEmpty() || "unknown".equalsIgnoreCase(raw.trim())) {
            return null;
        }
        return raw.trim();
    }
}