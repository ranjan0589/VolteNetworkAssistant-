package com.voltenetworkassistant.fivegcheck.hardware;

/** Final hardware-only 5G NR capability status (no SIM / live network). */
public enum FiveGHardwareStatus {
    /** Strong positive evidence: OS feature, modem RAT, or exact verified 5G variant. */
    SUPPORTED,
    /** Exact verified variant documented as LTE-only (4G modem / no NR bands). */
    NOT_SUPPORTED,
    /** Chipset-level or incomplete positive evidence only. */
    POSSIBLE,
    /** Insufficient or conflicting evidence; do not treat as 4G-only. */
    UNKNOWN,
    /** Useful telephony API blocked by Android; not proof of missing 5G hardware. */
    RESTRICTED,
    /** No cellular telephony feature (e.g. Wi‑Fi tablet). */
    NOT_AVAILABLE
}