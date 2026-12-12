package com.voltenetworkassistant.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.voltenetworkassistant.R;
import com.voltenetworkassistant.data.DetailRow;
import com.voltenetworkassistant.data.DetailSection;

/**
 * One dynamic card: title + label/value rows. Everything shown comes from a {@link DetailSection}.
 */
public final class InfoCard {
    private InfoCard() {
    }

    /** Inflates a new card for {@code section} and adds it to {@code parent}. */
    public static View addTo(ViewGroup parent, DetailSection section) {
        View card = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.view_info_card, parent, false);
        bind(card, section);
        parent.addView(card);
        return card;
    }

    /** Fills an already inflated {@code view_info_card} with {@code section}. */
    public static void bind(View card, DetailSection section) {
        if (card == null) {
            return;
        }
        Context context = card.getContext();
        TextView title = card.findViewById(R.id.cardTitle);
        ViewGroup rows = card.findViewById(R.id.cardRows);
        rows.removeAllViews();

        String heading = section == null ? null : section.title;
        boolean hasTitle = heading != null && !heading.trim().isEmpty();
        title.setVisibility(hasTitle ? View.VISIBLE : View.GONE);
        if (hasTitle) {
            title.setText(heading);
        }
        if (section == null || section.rows == null) {
            return;
        }

        LayoutInflater inflater = LayoutInflater.from(context);
        boolean first = true;
        for (DetailRow row : section.rows) {
            if (row == null) {
                continue;
            }
            View rowView = inflater.inflate(R.layout.view_info_row, rows, false);
            rowView.findViewById(R.id.rowDivider).setVisibility(first ? View.GONE : View.VISIBLE);
            ((TextView) rowView.findViewById(R.id.rowLabel)).setText(row.label);

            TextView value = rowView.findViewById(R.id.rowValue);
            TextView badge = rowView.findViewById(R.id.rowBadge);
            if (row.badge != null) {
                value.setVisibility(View.INVISIBLE);
                badge.setVisibility(View.VISIBLE);
                badge.setText(row.badge.labelRes);
                badge.setBackgroundResource(row.badge.backgroundRes);
                badge.setTextColor(context.getColor(row.badge.textColorRes));
            } else {
                value.setText(displayValue(context, row.value));
            }
            rows.addView(rowView);
            first = false;
        }
    }

    private static String displayValue(Context context, String value) {
        if (value == null || value.trim().isEmpty()) {
            return context.getString(R.string.badge_unknown);
        }
        return value;
    }
}
