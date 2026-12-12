package com.voltenetworkassistant.ui;

import android.view.ViewGroup;

import com.voltenetworkassistant.data.DetailSection;

import java.util.List;

/** Renders every {@link DetailSection} as one {@link InfoCard}. */
public final class DetailList {
    private DetailList() {
    }

    public static void render(ViewGroup container, List<DetailSection> sections) {
        container.removeAllViews();
        if (sections == null) {
            return;
        }
        for (DetailSection section : sections) {
            if (section == null || section.rows == null || section.rows.isEmpty()) {
                continue;
            }
            InfoCard.addTo(container, section);
        }
    }
}
