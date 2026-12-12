package com.voltenetworkassistant.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import com.voltenetworkassistant.R;
import com.voltenetworkassistant.data.DetailRow;
import com.voltenetworkassistant.data.DetailSection;
import com.voltenetworkassistant.data.StatusBadge;

import java.util.List;
import java.util.Locale;

public final class VolteDetailList {
    private VolteDetailList() {
    }

    public static void render(ViewGroup container, List<DetailSection> sections) {
        container.removeAllViews();
        Context context = container.getContext();
        LayoutInflater inflater = LayoutInflater.from(context);
        if (sections == null) {
            return;
        }
        int index = 0;
        for (DetailSection section : sections) {
            if (section == null || section.rows == null) {
                continue;
            }
            for (DetailRow row : section.rows) {
                if (row == null) {
                    continue;
                }
                View card = inflater.inflate(R.layout.view_volte_metric_card, container, false);
                TextView label = card.findViewById(R.id.infoLabel);
                TextView value = card.findViewById(R.id.infoValue);
                TextView badge = card.findViewById(R.id.infoBadge);
                View accent = card.findViewById(R.id.metricAccent);
                ImageView icon = card.findViewById(R.id.metricIcon);

                label.setText(row.label);
                value.setText(displayValue(context, row.value));
                icon.setImageResource(iconFor(row));
                accent.setBackgroundResource(accentFor(row.badge));

                if (row.badge != null) {
                    badge.setVisibility(View.VISIBLE);
                    badge.setText(row.badge.labelRes);
                    badge.setBackgroundResource(row.badge.backgroundRes);
                    badge.setTextColor(context.getColor(row.badge.textColorRes));
                } else {
                    badge.setVisibility(View.GONE);
                }

                card.setAlpha(0f);
                card.setTranslationY(18f);
                card.animate()
                        .alpha(1f)
                        .translationY(0f)
                        .setStartDelay(Math.min(index * 45L, 360L))
                        .setDuration(280L)
                        .start();
                index++;
                container.addView(card);
            }
        }
    }

    private static int iconFor(DetailRow row) {
        String label = row.label == null ? "" : row.label.toLowerCase(Locale.ROOT);
        if (label.contains("hardware") || label.contains("cellular")) {
            return R.drawable.ic_chip;
        }
        if (label.contains("software") || label.contains("android") || label.contains("ims")) {
            return R.drawable.ic_settings;
        }
        if (label.contains("manufacturer") || label.contains("model") || label.contains("voice")) {
            return R.drawable.ic_device;
        }
        if (label.contains("volte") || label.contains("capability") || label.contains("support")
                || label.contains("compatibility")) {
            return R.drawable.ic_volte;
        }
        return R.drawable.ic_info;
    }

    private static int accentFor(StatusBadge badge) {
        if (badge == StatusBadge.AVAILABLE) {
            return R.drawable.bg_accent_bar_green;
        }
        if (badge == StatusBadge.UNAVAILABLE) {
            return R.drawable.bg_accent_bar_red;
        }
        if (badge == StatusBadge.UNKNOWN) {
            return R.drawable.bg_accent_bar_grey;
        }
        return R.drawable.bg_accent_bar_blue;
    }

    private static String displayValue(Context context, String value) {
        if (value == null || value.trim().isEmpty()) {
            return context.getString(R.string.badge_unknown);
        }
        return value;
    }
}
