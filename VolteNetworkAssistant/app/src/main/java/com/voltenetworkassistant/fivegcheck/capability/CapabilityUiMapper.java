package com.voltenetworkassistant.fivegcheck.capability;

import android.content.Context;

import com.voltenetworkassistant.R;
import com.voltenetworkassistant.data.DetailRow;
import com.voltenetworkassistant.data.DetailSection;

import java.util.ArrayList;
import java.util.List;

/** Maps capability results to existing {@link DetailSection} UI. */
public final class CapabilityUiMapper {

    private CapabilityUiMapper() {
    }

    public static List<DetailSection> toSections(Context context, List<HardwareCapabilityResult> results) {
        Context app = context.getApplicationContext();
        List<DetailSection> sections = new ArrayList<>();
        sections.add(new DetailSection(
                app.getString(R.string.capability_section_identification),
                rowsForPrefix(results, "id_")));
        sections.add(new DetailSection(
                app.getString(R.string.capability_section_cellular),
                rowsForPrefix(results, "cell_")));
        sections.add(new DetailSection(
                app.getString(R.string.capability_section_5g),
                rowsForPrefix(results, "5g_")));
        sections.add(new DetailSection(
                app.getString(R.string.capability_section_connectivity),
                rowsForPrefix(results, "conn_")));
        sections.add(new DetailSection(
                app.getString(R.string.capability_section_camera_sensor),
                rowsForPrefix(results, "cam_", "sensor_")));
        return sections;
    }

    public static DetailSection fiveGCheckSection(Context context, List<HardwareCapabilityResult> results) {
        return new DetailSection(
                context.getString(R.string.capability_section_5g_evidence),
                rowsForPrefix(results, "5g_"));
    }

    private static List<DetailRow> rowsForPrefix(List<HardwareCapabilityResult> results, String... prefixes) {
        List<DetailRow> rows = new ArrayList<>();
        for (HardwareCapabilityResult result : results) {
            if (!matchesPrefix(result.capabilityId, prefixes)) {
                continue;
            }
            String statusSuffix = statusSuffix(result.status);
            String value = result.displayValue();
            if (!statusSuffix.isEmpty() && result.value != null && !result.value.isEmpty()) {
                value = result.value + " — " + statusSuffix;
            } else if (!statusSuffix.isEmpty() && (result.value == null || result.value.isEmpty())) {
                value = value + " (" + statusSuffix + ")";
            }
            rows.add(new DetailRow(result.label, value));
        }
        return rows;
    }

    private static boolean matchesPrefix(String id, String... prefixes) {
        for (String prefix : prefixes) {
            if (id.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    private static String statusSuffix(CapabilityStatus status) {
        switch (status) {
            case SUPPORTED:
                return "";
            case NOT_SUPPORTED:
                return "verified absent";
            case POSSIBLE:
                return "possible";
            case RESTRICTED:
                return "restricted";
            case NOT_TESTED:
                return "not tested";
            default:
                return "unknown";
        }
    }
}