package com.voltenetworkassistant.data;

public final class DetailRow {
    public final String label;
    public final String value;
    public final StatusBadge badge;

    public DetailRow(String label, String value) {
        this(label, value, null);
    }

    public DetailRow(String label, String value, StatusBadge badge) {
        this.label = label;
        this.value = value;
        this.badge = badge;
    }
}
