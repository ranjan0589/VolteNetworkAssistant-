package com.voltenetworkassistant.hardware;

/** How strongly a hardware value is supported by the detection source. */
public enum HardwareConfidence {
    CONFIRMED,
    VERIFIED,
    ESTIMATED,
    POSSIBLE,
    UNKNOWN,
    RESTRICTED,
    NOT_AVAILABLE
}