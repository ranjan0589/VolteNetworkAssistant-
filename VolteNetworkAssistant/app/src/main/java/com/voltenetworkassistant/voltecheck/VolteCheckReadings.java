package com.voltenetworkassistant.voltecheck;

/** Stores the three independently collected results for the final screen. */
public final class VolteCheckReadings {
    private VolteCheckReadings() {}

    /** A null result means Android could not provide enough information. */
    public static final class CheckOutcomes {
        public final Boolean deviceSupported;
        public final Boolean simNetworkSupported;
        public final Boolean phoneSettingsSupported;

        public CheckOutcomes(Boolean deviceSupported, Boolean simNetworkSupported,
                Boolean phoneSettingsSupported) {
            this.deviceSupported = deviceSupported;
            this.simNetworkSupported = simNetworkSupported;
            this.phoneSettingsSupported = phoneSettingsSupported;
        }
    }
}
