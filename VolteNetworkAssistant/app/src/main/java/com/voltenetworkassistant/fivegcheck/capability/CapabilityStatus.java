package com.voltenetworkassistant.fivegcheck.capability;

/** Verdict for a hardware capability. Never treat UNKNOWN as NOT_SUPPORTED. */
public enum CapabilityStatus {
    SUPPORTED,
    NOT_SUPPORTED,
    POSSIBLE,
    UNKNOWN,
    RESTRICTED,
    NOT_TESTED
}