package com.voltenetworkassistant.data;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class DetailSection {
    public final String title;
    public final List<DetailRow> rows;

    public DetailSection(String title, List<DetailRow> rows) {
        this.title = title;
        this.rows = rows == null ? Collections.emptyList() : rows;
    }

    public static DetailSection of(DetailRow... rows) {
        return new DetailSection(null, Arrays.asList(rows));
    }

    public static DetailSection titled(String title, DetailRow... rows) {
        return new DetailSection(title, Arrays.asList(rows));
    }
}
