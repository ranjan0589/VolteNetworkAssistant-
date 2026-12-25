package com.voltenetworkassistant.fivegcheck;

/**
 * Confidence-aware classification. Never treat {@link #UNKNOWN} as "not supported".
 */
public enum FiveGDetectionStatus {
    // Live 5G NR connection successfully detected
    CONFIRMED,

    // Device/network capability supports 5G,
    // but live connection is not confirmed
    SUPPORTED,

    // 5G may be available, but detection is inconclusive
    POSSIBLE,

    // 5G connection is not currently detected
    NOT_DETECTED,

    // Detection result is unknown
    UNKNOWN,

    // Required API or information is unavailable
    NOT_AVAILABLE,

    // Required permission is missing
    PERMISSION_REQUIRED,

    // Android API does not support this detection
    UNSUPPORTED_API,

    // Telephony service or SIM information unavailable
    SERVICE_UNAVAILABLE,

    // No active network connection
    NO_SERVICE,

    // Airplane mode is enabled
    AIRPLANE_MODE,

    // Detection operation failed
    ERROR,

    // Detection operation timed out
    TIMEOUT
}