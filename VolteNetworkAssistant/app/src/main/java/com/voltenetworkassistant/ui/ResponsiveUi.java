package com.voltenetworkassistant.ui;

import android.app.Activity;
import android.view.View;
import android.widget.ScrollView;

import androidx.annotation.IdRes;
import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.voltenetworkassistant.R;

/**
 * Keeps scrollable screens readable on phones, tablets, and notched / gesture-nav devices.
 */
public final class ResponsiveUi {
    private ResponsiveUi() {
    }

    public static void bind(Activity activity) {
        if (activity == null) {
            return;
        }
        applyScroll(activity.findViewById(R.id.content));
        applyScroll(activity.findViewById(R.id.contentScroll));
    }

    public static void applyScroll(@Nullable View scroll) {
        if (!(scroll instanceof ScrollView)) {
            return;
        }
        ScrollView scrollView = (ScrollView) scroll;
        scrollView.setClipToPadding(false);
        scrollView.setFillViewport(true);
        scrollView.setScrollBarStyle(View.SCROLLBARS_OUTSIDE_OVERLAY);

        final int baseBottom = scrollView.getResources().getDimensionPixelSize(R.dimen.screen_padding_bottom);
        ViewCompat.setOnApplyWindowInsetsListener(scrollView, (view, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(view.getPaddingLeft(), view.getPaddingTop(), view.getPaddingRight(),
                    baseBottom + bars.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(scrollView);
    }

    public static void bindId(Activity activity, @IdRes int scrollId) {
        applyScroll(activity.findViewById(scrollId));
    }
}