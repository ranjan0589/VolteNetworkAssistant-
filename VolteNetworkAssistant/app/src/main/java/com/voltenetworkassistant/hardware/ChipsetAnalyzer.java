package com.voltenetworkassistant.hardware;

import android.os.Build;
import android.text.TextUtils;

import androidx.annotation.Nullable;

import java.util.Locale;

/** SoC / CPU hints from {@link Build} and {@link ProcCpuInfoReader} — never from brand alone. */
public final class ChipsetAnalyzer {

  public static final class Result {
    @Nullable public final String socModel;
    @Nullable public final String socManufacturer;
    @Nullable public final String cpuHardware;
    @Nullable public final String processorLine;
    @Nullable public final String platformFamily;
    @Nullable public final HardwareConfidence familyConfidence;

    Result(
        @Nullable String socModel,
        @Nullable String socManufacturer,
        @Nullable String cpuHardware,
        @Nullable String processorLine,
        @Nullable String platformFamily,
        @Nullable HardwareConfidence familyConfidence) {
      this.socModel = socModel;
      this.socManufacturer = socManufacturer;
      this.cpuHardware = cpuHardware;
      this.processorLine = processorLine;
      this.platformFamily = platformFamily;
      this.familyConfidence = familyConfidence;
    }

    /** Short line for 5G diagnostics cards (informational). */
    @Nullable
    public String summaryForCard() {
      if (!TextUtils.isEmpty(socModel) && !TextUtils.isEmpty(socManufacturer)) {
        return socManufacturer + " " + socModel;
      }
      if (!TextUtils.isEmpty(socModel)) {
        return socModel;
      }
      if (!TextUtils.isEmpty(cpuHardware)) {
        return cpuHardware;
      }
      if (!TextUtils.isEmpty(platformFamily)) {
        return platformFamily + " (platform hint)";
      }
      return null;
    }
  }

  private ChipsetAnalyzer() {}

  public static Result analyze() {
    String socModel = socModel();
    String socManufacturer = socManufacturer();
    String cpuHardware = emptyToNull(ProcCpuInfoReader.hardwareLine());
    String processor = emptyToNull(ProcCpuInfoReader.processorDescription());
    FamilyHint family = inferPlatformFamily(socModel, socManufacturer, cpuHardware, Build.HARDWARE, Build.BOARD);
    return new Result(
        socModel,
        socManufacturer,
        cpuHardware,
        processor,
        family.label,
        family.confidence);
  }

  @Nullable
  private static String socModel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      return emptyToNull(Build.SOC_MODEL);
    }
    return null;
  }

  @Nullable
  private static String socManufacturer() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      return emptyToNull(Build.SOC_MANUFACTURER);
    }
    return null;
  }

  private static final class FamilyHint {
    @Nullable final String label;
    @Nullable final HardwareConfidence confidence;

    FamilyHint(@Nullable String label, @Nullable HardwareConfidence confidence) {
      this.label = label;
      this.confidence = confidence;
    }
  }

  private static FamilyHint inferPlatformFamily(
      @Nullable String socModel,
      @Nullable String socManufacturer,
      @Nullable String cpuHardware,
      @Nullable String buildHardware,
      @Nullable String board) {
    String blob =
        joinLower(
            socModel,
            socManufacturer,
            cpuHardware,
            buildHardware,
            board);
    if (blob.isEmpty()) {
      return new FamilyHint(null, HardwareConfidence.UNKNOWN);
    }

    if (containsAny(blob, "tensor", "gs101", "gs201", "gs301", "zuma")) {
      return new FamilyHint("Google Tensor", confidenceForSoc(socModel, HardwareConfidence.POSSIBLE));
    }
    if (containsAny(blob, "exynos", "s5e", "erd8835", "universal")) {
      return new FamilyHint("Samsung Exynos", confidenceForSoc(socModel, HardwareConfidence.POSSIBLE));
    }
    if (containsAny(blob, "snapdragon", "qcom", "lahaina", "kona", "sm8", "sm7", "sm6", "sdm", "msm")) {
      if (socModel != null && socModel.toLowerCase(Locale.US).contains("snapdragon")) {
        return new FamilyHint("Qualcomm Snapdragon", HardwareConfidence.CONFIRMED);
      }
      return new FamilyHint("Qualcomm platform", HardwareConfidence.POSSIBLE);
    }
    if (containsAny(blob, "mediatek", "mt6", "mt7", "mt8", "dimensity", "helio")) {
      if (socModel != null && containsAny(socModel.toLowerCase(Locale.US), "dimensity", "helio")) {
        return new FamilyHint("MediaTek " + socModel.trim(), HardwareConfidence.CONFIRMED);
      }
      return new FamilyHint("MediaTek platform", HardwareConfidence.POSSIBLE);
    }
    if (containsAny(blob, "unisoc", "spreadtrum", "ums", "sc98", "t610", "t700")) {
      return new FamilyHint("UNISOC", confidenceForSoc(socModel, HardwareConfidence.POSSIBLE));
    }
    return new FamilyHint(null, HardwareConfidence.UNKNOWN);
  }

  private static HardwareConfidence confidenceForSoc(@Nullable String socModel, HardwareConfidence fallback) {
    return socModel != null && !socModel.isEmpty() ? HardwareConfidence.CONFIRMED : fallback;
  }

  private static boolean containsAny(String haystack, String... needles) {
    for (String needle : needles) {
      if (haystack.contains(needle)) {
        return true;
      }
    }
    return false;
  }

  private static String joinLower(String... parts) {
    StringBuilder sb = new StringBuilder();
    for (String part : parts) {
      if (part != null && !part.trim().isEmpty()) {
        if (sb.length() > 0) {
          sb.append(' ');
        }
        sb.append(part.trim().toLowerCase(Locale.US));
      }
    }
    return sb.toString();
  }

  @Nullable
  private static String emptyToNull(@Nullable String value) {
    if (value == null || value.trim().isEmpty() || "unknown".equalsIgnoreCase(value.trim())) {
      return null;
    }
    return value.trim();
  }
}