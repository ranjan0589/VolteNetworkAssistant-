package com.voltenetworkassistant.fiveg;

import android.content.Context;

import com.voltenetworkassistant.data.DetailRow;
import com.voltenetworkassistant.data.DetailSection;
import com.voltenetworkassistant.data.StatusBadge;
import com.voltenetworkassistant.capability.CapabilityUiMapper;
import com.voltenetworkassistant.capability.HardwareCapabilityDetector;
import com.voltenetworkassistant.hardware.DeviceHardwareScanner;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Full 5G diagnostic snapshot for {@link com.voltenetworkassistant.FiveGCheckActivity}. */
public final class FiveGReport {
    public final FiveGDetectionResult overallCompatibility;
    public final FiveGDetectionResult deviceHardware;
    public final FiveGDetectionResult currentNetwork;
    public final FiveGDetectionResult carrierAvailability;
    public final FiveGDeviceInfo deviceInfo;
    public final List<FiveGSimInfo> sims;
    public final FiveGNetworkMonitor.Snapshot networkSnapshot;
    public final FiveGDetectionResult permissionStatus;
    public final FiveGDetectionResult apiAvailability;
    public final boolean airplaneMode;
    public final boolean cellularPresent;

    public FiveGReport(
            FiveGDetectionResult overallCompatibility,
            FiveGDetectionResult deviceHardware,
            FiveGDetectionResult currentNetwork,
            FiveGDetectionResult carrierAvailability,
            FiveGDeviceInfo deviceInfo,
            List<FiveGSimInfo> sims,
            FiveGNetworkMonitor.Snapshot networkSnapshot,
            FiveGDetectionResult permissionStatus,
            FiveGDetectionResult apiAvailability,
            boolean airplaneMode,
            boolean cellularPresent) {
        this.overallCompatibility = overallCompatibility;
        this.deviceHardware = deviceHardware;
        this.currentNetwork = currentNetwork;
        this.carrierAvailability = carrierAvailability;
        this.deviceInfo = deviceInfo;
        this.sims = sims == null ? Collections.emptyList() : sims;
        this.networkSnapshot = networkSnapshot;
        this.permissionStatus = permissionStatus;
        this.apiAvailability = apiAvailability;
        this.airplaneMode = airplaneMode;
        this.cellularPresent = cellularPresent;
    }

    /**
     * Maps a phase to tick/cross for the 3-step UI.
     * Overall hero passes only when all three return {@link Boolean#TRUE} (see {@code FiveGCheckActivity}).
     */
    public static Boolean stepOutcome(FiveGDetectionResult result) {
        if (result == null) {
            return null;
        }
        switch (result.status) {
            case CONFIRMED:
            case SUPPORTED:
                return true;
            case NOT_DETECTED:
            case NOT_AVAILABLE:
                return false;
            default:
                return null;
        }
    }

    /** Step 2 (SIM): pass on confirmed on-5G use, or supported 5G-capable profile (hardware + carrier). */
    public static Boolean stepOutcomeSim(FiveGDetectionResult result) {
        if (result == null) {
            return null;
        }
        switch (result.status) {
            case CONFIRMED:
            case SUPPORTED:
                return true;
            case NOT_DETECTED:
            case NOT_AVAILABLE:
                return false;
            default:
                return null;
        }
    }


    /**
     * Step 3 (Network):
     * Green tick ONLY when live 5G NR is confirmed.
     */
    public static Boolean stepOutcomeNetwork(FiveGDetectionResult result) {

        if (result == null || result.status == null) {
            return null;
        }

        switch (result.status) {

            case CONFIRMED:
                return true;

            case SUPPORTED:
            case POSSIBLE:
            case NOT_DETECTED:
            case NO_SERVICE:
            case AIRPLANE_MODE:
                return false;

            case UNKNOWN:
            case NOT_AVAILABLE:
            case PERMISSION_REQUIRED:
            case UNSUPPORTED_API:
            case SERVICE_UNAVAILABLE:
            case ERROR:
            case TIMEOUT:
            default:
                return null;
        }
    }


    /** Step 1 (Device hardware): green tick only on confirmed/supported 5G NR hardware evidence. */
    public static Boolean stepOutcomeDeviceHardware(FiveGDetectionResult result) {
        if (result == null) {
            return null;
        }
        switch (result.status) {
            case CONFIRMED:
            case SUPPORTED:
                return true;
            case NOT_DETECTED:
            case NOT_AVAILABLE:
                return false;
            default:
                return null;
        }
    }

    public List<DetailSection> buildDetailSections(Context context) {
        List<DetailSection> sections = new ArrayList<>();
        sections.add(sectionHardware(context));
        sections.add(CapabilityUiMapper.fiveGCheckSection(
                context, HardwareCapabilityDetector.detectFiveGOnly(context)));
        sections.add(sectionSim());
        sections.add(sectionNetwork());
        sections.add(sectionAvailability());
        sections.add(sectionDetectionDetails(context));
        return sections;
    }

    private DetailSection sectionHardware(Context context) {
        List<DetailRow> rows = new ArrayList<>();
        Collections.addAll(rows, resultRows(deviceHardware));
        rows.add(row("Model", deviceInfo.model));
        rows.add(row("Manufacturer", deviceInfo.manufacturer));
        rows.add(row("Device / product", join(deviceInfo.device, deviceInfo.product)));
        rows.add(row("Hardware / board", join(deviceInfo.hardware, deviceInfo.board)));
        rows.addAll(DeviceHardwareScanner.fiveGDeviceHardwareRows(context));
        return new DetailSection("Device hardware", rows);
    }

    private DetailSection sectionSim() {
        List<DetailRow> rows = new ArrayList<>();
        if (sims.isEmpty()) {
            rows.add(row("SIM status", "No subscription data"));
            rows.add(row("5G eligibility", "Unknown"));
        } else {
            for (FiveGSimInfo sim : sims) {
                String prefix = sim.slotLabel == null ? "SIM" : sim.slotLabel;
                rows.add(row(prefix + " status", sim.simStateLabel));
                rows.add(row(prefix + " operator", sim.carrierName != null ? sim.carrierName : sim.displayName));
                rows.add(row(prefix + " country", sim.simCountryIso));
                rows.add(row(prefix + " network operator", sim.networkOperator));
                if (sim.eligibility != null) {
                    Collections.addAll(rows, resultRows(sim.eligibility));
                }
            }
        }
        return new DetailSection("SIM information", rows);
    }

    private DetailSection sectionNetwork() {
        List<DetailRow> rows = new ArrayList<>();
        Collections.addAll(rows, resultRows(currentNetwork));
        if (networkSnapshot != null) {
            rows.add(row("Data network type", networkSnapshot.dataNetworkLabel));
            rows.add(row("Voice network type", networkSnapshot.voiceNetworkLabel));
            rows.add(row("Display override (SA/NSA UI)", networkSnapshot.displayOverrideLabel));
            rows.add(row("NR state (ServiceState)", networkSnapshot.nrStateLabel));
            rows.add(row("Registration", networkSnapshot.registrationLabel));
            rows.add(row("Roaming", roamingLabel(networkSnapshot.roaming)));
        }
        return new DetailSection("Network information", rows);
    }

    private DetailSection sectionAvailability() {
        List<DetailRow> rows = new ArrayList<>();
        Collections.addAll(rows, resultRows(carrierAvailability));
        rows.add(row("Airplane mode", airplaneMode ? "On" : "Off"));
        return new DetailSection("5G availability", rows);
    }

    private DetailSection sectionDetectionDetails(Context context) {
        List<DetailRow> rows = new ArrayList<>();
        Collections.addAll(rows, resultRows(permissionStatus));
        Collections.addAll(rows, resultRows(apiAvailability));
        rows.add(row("Android API", String.valueOf(deviceInfo.sdkInt)));
        rows.add(row("Cellular telephony", cellularPresent ? "Present" : "Not present"));
        return new DetailSection("Detection details", rows);
    }

    private static DetailRow[] resultRows(FiveGDetectionResult result) {
        return new DetailRow[] {
                row(result.label, result.valueOrStatus(), badgeFor(result.status)),
                row("Evidence", result.evidenceSource),
                row("Reason", result.reason),
                row("Limitation", result.limitation)
        };
    }

    private static DetailRow row(String label, String value) {
        return new DetailRow(label, value);
    }

    private static DetailRow row(String label, String value, StatusBadge badge) {
        return new DetailRow(label, value, badge);
    }

    private static StatusBadge badgeFor(FiveGDetectionStatus status) {
        switch (status) {
            case CONFIRMED:
            case SUPPORTED:
                return StatusBadge.AVAILABLE;
            case NOT_DETECTED:
                return StatusBadge.UNAVAILABLE;
            case POSSIBLE:
            case UNKNOWN:
            case NOT_AVAILABLE:
            default:
                return StatusBadge.UNKNOWN;
        }
    }

    private static String join(String a, String b) {
        if (a == null && b == null) {
            return null;
        }
        if (a == null) {
            return b;
        }
        if (b == null) {
            return a;
        }
        return a + " / " + b;
    }

    private static String roamingLabel(Boolean roaming) {
        if (roaming == null) {
            return null;
        }
        return roaming ? "Roaming" : "Not roaming";
    }
}