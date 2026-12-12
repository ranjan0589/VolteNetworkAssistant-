package com.voltenetworkassistant.data;

import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.StringRes;

import com.voltenetworkassistant.R;

public enum StatusBadge {
    AVAILABLE(R.string.badge_available, R.drawable.bg_badge_available, R.color.badge_green),
    UNAVAILABLE(R.string.badge_unavailable, R.drawable.bg_badge_unavailable, R.color.badge_red),
    UNKNOWN(R.string.badge_unknown, R.drawable.bg_badge_unknown, R.color.badge_grey);

    @StringRes public final int labelRes;
    @DrawableRes public final int backgroundRes;
    @ColorRes public final int textColorRes;

    StatusBadge(@StringRes int labelRes, @DrawableRes int backgroundRes, @ColorRes int textColorRes) {
        this.labelRes = labelRes;
        this.backgroundRes = backgroundRes;
        this.textColorRes = textColorRes;
    }
}
