package com.voltenetworkassistant.voltecheck;

public final class VolteResult {
    private VolteResult() {}

    /** False wins over unknown. All three positive results are required for pass. */
    public static Boolean evaluate(VolteCheckReadings.CheckOutcomes readings) {
        if (readings == null) return null;
        if (Boolean.FALSE.equals(readings.deviceSupported)
                || Boolean.FALSE.equals(readings.simNetworkSupported)
                || Boolean.FALSE.equals(readings.phoneSettingsSupported)) return false;
        if (Boolean.TRUE.equals(readings.deviceSupported)
                && Boolean.TRUE.equals(readings.simNetworkSupported)
                && Boolean.TRUE.equals(readings.phoneSettingsSupported)) return true;
        return null;
    }
}
