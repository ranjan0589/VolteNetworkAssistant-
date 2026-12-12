package com.voltenetworkassistant.fiveg;

/**
 * Confidence-aware classification. Never treat {@link #UNKNOWN} as "not supported".
 */
public enum FiveGDetectionStatus {
    CONFIRMED,
    SUPPORTED,
    POSSIBLE,
    NOT_DETECTED,
    UNKNOWN,
    NOT_AVAILABLE
}