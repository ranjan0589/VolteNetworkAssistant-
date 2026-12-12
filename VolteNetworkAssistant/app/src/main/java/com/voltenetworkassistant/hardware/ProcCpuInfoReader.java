package com.voltenetworkassistant.hardware;

import androidx.annotation.Nullable;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Reads public {@code /proc/cpuinfo} fields when the kernel exposes them. */
final class ProcCpuInfoReader {

  private ProcCpuInfoReader() {}

  static Map<String, String> readFirstOccurrence() {
    Map<String, String> out = new LinkedHashMap<>();
    File file = new File("/proc/cpuinfo");
    if (!file.canRead()) {
      return out;
    }
    try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
      String line;
      int lines = 0;
      while ((line = reader.readLine()) != null && lines++ < 512) {
        int colon = line.indexOf(':');
        if (colon <= 0) {
          continue;
        }
        String key = line.substring(0, colon).trim();
        String value = line.substring(colon + 1).trim();
        if (!key.isEmpty() && !out.containsKey(key)) {
          out.put(key, value);
        }
      }
    } catch (IOException | SecurityException ignored) {
      // not readable on this device / profile
    }
    return out;
  }

  @Nullable
  static String hardwareLine() {
    return readFirstOccurrence().get("Hardware");
  }

  @Nullable
  static String processorDescription() {
    return readFirstOccurrence().get("Processor");
  }

  @Nullable
  static String cpuFeatures() {
    return readFirstOccurrence().get("Features");
  }

  @Nullable
  static String maxCpuFreqKhz(int cpuIndex) {
    String path =
        String.format(
            Locale.US, "/sys/devices/system/cpu/cpu%d/cpufreq/cpuinfo_max_freq", cpuIndex);
    File file = new File(path);
    if (!file.canRead()) {
      return null;
    }
    try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
      String line = reader.readLine();
      if (line == null || line.trim().isEmpty()) {
        return null;
      }
      return line.trim();
    } catch (IOException | SecurityException ignored) {
      return null;
    }
  }
}