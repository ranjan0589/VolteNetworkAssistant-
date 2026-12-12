package com.voltenetworkassistant.data;

/** Active SIM slot and carrier name, shown in the VoLTE check summary line. */
public final class SimOperatorInfo {
    /** e.g. "SIM 1". */
    public final String slotLabel;
    /** Carrier name, or null when Android does not expose it. */
    public final String operatorName;

    public SimOperatorInfo(String slotLabel, String operatorName) {
        this.slotLabel = slotLabel;
        this.operatorName = operatorName;
    }
}
