package com.voltenetworkassistant.voltecheck;

import android.content.Context;

import androidx.annotation.StringRes;

final class CheckText {
    private CheckText() {}

    static String pick(Context context, Boolean outcome, @StringRes int ok,
            @StringRes int no, @StringRes int unknown) {
        if (Boolean.TRUE.equals(outcome)) {
            return context.getString(ok);
        }
        return context.getString(Boolean.FALSE.equals(outcome) ? no : unknown);
    }
}
