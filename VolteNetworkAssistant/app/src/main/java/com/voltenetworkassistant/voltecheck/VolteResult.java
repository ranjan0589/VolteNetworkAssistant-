package com.voltenetworkassistant.voltecheck;


public final class VolteResult {
    private VolteResult() {}

    public static boolean fullySupported(VolteCheckReadings.CheckOutcomes readings) {
        return readings != null
                && Boolean.TRUE.equals(readings.deviceSupported)
                && Boolean.TRUE.equals(readings.simNetworkSupported)
                && Boolean.TRUE.equals(readings.phoneSettingsSupported);
    }
}
