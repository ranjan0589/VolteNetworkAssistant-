package com.voltenetworkassistant.data;

public final class VolteSupportSummary {
    public final String question;
    public final String answer;
    public final String message;
    public final String deviceLine;
    public final String androidBuild;
    public final StatusBadge badge;
    public final Boolean hardwareOk;
    public final Boolean softwareOk;
    public final Boolean capability;
    public final boolean cellularPresent;
    public final Boolean voiceCapable;
    public final Boolean imsDeclared;

    public VolteSupportSummary(
            String question,
            String answer,
            String message,
            String deviceLine,
            String androidBuild,
            StatusBadge badge,
            Boolean hardwareOk,
            Boolean softwareOk,
            Boolean capability,
            boolean cellularPresent,
            Boolean voiceCapable,
            Boolean imsDeclared) {
        this.question = question;
        this.answer = answer;
        this.message = message;
        this.deviceLine = deviceLine;
        this.androidBuild = androidBuild;
        this.badge = badge == null ? StatusBadge.UNKNOWN : badge;
        this.hardwareOk = hardwareOk;
        this.softwareOk = softwareOk;
        this.capability = capability;
        this.cellularPresent = cellularPresent;
        this.voiceCapable = voiceCapable;
        this.imsDeclared = imsDeclared;
    }
}
