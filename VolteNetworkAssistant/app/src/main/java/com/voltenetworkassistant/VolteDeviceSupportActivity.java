package com.voltenetworkassistant;

import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.voltenetworkassistant.data.DetailSection;
import com.voltenetworkassistant.data.LiveReadings;
import com.voltenetworkassistant.data.StatusBadge;
import com.voltenetworkassistant.data.VolteSupportSummary;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class VolteDeviceSupportActivity extends InformationActivity {

    private static final Pattern ANDROID_VERSION = Pattern.compile("Android\\s+([^/\\s]+)", Pattern.CASE_INSENSITIVE);

    private String focus = VolteDeviceSetupActivity.FOCUS_SUPPORT;

    @Override
    protected int layoutResId() {
        return R.layout.activity_volte_device_support;
    }

    @Override
    protected boolean needsPhonePermission() {
        return false;
    }

    @Override
    protected List<DetailSection> loadSections() {
        if (getIntent() != null) {
            String extra = getIntent().getStringExtra(VolteDeviceSetupActivity.EXTRA_FOCUS);
            if (extra != null && !extra.trim().isEmpty()) {
                focus = extra.trim();
            }
        }
        bindSummary(LiveReadings.deviceVolteSupportSummary(this, focus));
        return Arrays.asList(DetailSection.of(
                new com.voltenetworkassistant.data.DetailRow(" ", " ")));
    }

    @Override
    protected void renderSections(LinearLayout container, List<DetailSection> sections) {
        if (container != null) {
            container.removeAllViews();
            container.setVisibility(View.GONE);
        }
    }

    @Override
    protected void onContentRendered(List<DetailSection> sections) {
        animateIn(findViewById(R.id.resultHero), 0L);
        animateIn(findViewById(R.id.cardOne), 80L);
        animateIn(findViewById(R.id.cardTwo), 140L);
    }

    private void animateIn(View view, long delay) {
        if (view == null || view.getVisibility() != View.VISIBLE) {
            return;
        }
        view.setAlpha(0f);
        view.setTranslationY(22f);
        view.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(delay)
                .setDuration(300L)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    private void hideCard(View card, View spaceBefore) {
        if (card != null) {
            card.setVisibility(View.GONE);
        }
        if (spaceBefore != null) {
            spaceBefore.setVisibility(View.GONE);
        }
    }

    private void bindSummary(VolteSupportSummary summary) {
        View hero = findViewById(R.id.resultHero);
        ImageView icon = findViewById(R.id.resultIcon);
        TextView question = findViewById(R.id.resultQuestion);
        TextView answer = findViewById(R.id.resultAnswer);
        TextView message = findViewById(R.id.resultMessage);
        TextView deviceChip = findViewById(R.id.deviceChip);
        TextView heading = findViewById(R.id.storyCardsHeading);
        if (hero == null || summary == null) {
            return;
        }

        question.setText(simpleQuestion());
        answer.setText(simpleAnswer(summary.badge, summary));
        message.setText(summary.message);

        String phone = simplePhoneName(summary.deviceLine);
        if (phone.isEmpty()) {
            deviceChip.setVisibility(View.GONE);
        } else {
            deviceChip.setVisibility(View.VISIBLE);
            deviceChip.setText(phone);
        }

        if (summary.badge == StatusBadge.AVAILABLE) {
            hero.setBackgroundResource(R.drawable.bg_hero_success);
            icon.setImageResource(R.drawable.ic_check_circle);
        } else if (summary.badge == StatusBadge.UNAVAILABLE) {
            hero.setBackgroundResource(R.drawable.bg_hero_fail);
            icon.setImageResource(R.drawable.ic_close_circle);
        } else {
            hero.setBackgroundResource(R.drawable.bg_hero_unknown);
            icon.setImageResource(R.drawable.ic_help_circle);
        }

        heading.setText(R.string.story_cards_heading);

        hideCard(findViewById(R.id.cardThree), findViewById(R.id.spaceTwo));
        hideCard(findViewById(R.id.cardFour), findViewById(R.id.spaceThree));

        if (VolteDeviceSetupActivity.FOCUS_CAPABILITY.equals(focus)) {
            bindEasyCapability(summary);
        } else if (VolteDeviceSetupActivity.FOCUS_COMPATIBILITY.equals(focus)) {
            bindEasyCompatibility(summary);
        } else {
            bindEasySupport(summary);
        }
    }

    private void bindEasySupport(VolteSupportSummary summary) {
        bindStoryCard(
                findViewById(R.id.cardOne),
                R.drawable.ic_volte,
                getString(R.string.simple_q_support),
                tristate(summary.capability),
                easySupportLine(summary.capability),
                summary.capability);

        bindStoryCard(
                findViewById(R.id.cardTwo),
                R.drawable.ic_smartphone,
                getString(R.string.easy_phone_title),
                phoneOrUnknown(summary.deviceLine),
                getString(R.string.easy_android_label) + ": " + simpleAndroidVersion(summary.androidBuild),
                null);
    }

    private void bindEasyCapability(VolteSupportSummary summary) {
        bindStoryCard(
                findViewById(R.id.cardOne),
                R.drawable.ic_volte,
                getString(R.string.simple_q_capability),
                tristate(summary.capability),
                easyCapabilityLine(summary.capability),
                summary.capability);

        Boolean callsOk = callsReady(summary);
        bindStoryCard(
                findViewById(R.id.cardTwo),
                R.drawable.ic_signal,
                getString(R.string.easy_calls_title),
                tristate(callsOk),
                easyCallsLine(callsOk),
                callsOk);
    }

    private void bindEasyCompatibility(VolteSupportSummary summary) {
        Boolean overall = overallFrom(summary);
        bindStoryCard(
                findViewById(R.id.cardOne),
                R.drawable.ic_volte,
                getString(R.string.simple_q_compatibility),
                tristate(overall),
                easyCompatLine(overall, summary),
                overall);

        bindStoryCard(
                findViewById(R.id.cardTwo),
                R.drawable.ic_device,
                getString(R.string.easy_phone_title),
                phoneOrUnknown(summary.deviceLine),
                getString(R.string.easy_android_label) + ": " + simpleAndroidVersion(summary.androidBuild),
                null);
    }

    private int simpleQuestion() {
        if (VolteDeviceSetupActivity.FOCUS_CAPABILITY.equals(focus)) {
            return R.string.simple_q_capability;
        }
        if (VolteDeviceSetupActivity.FOCUS_COMPATIBILITY.equals(focus)) {
            return R.string.simple_q_compatibility;
        }
        return R.string.simple_q_support;
    }

    private String simpleAnswer(StatusBadge badge, VolteSupportSummary summary) {
        if (VolteDeviceSetupActivity.FOCUS_COMPATIBILITY.equals(focus)) {
            Boolean overall = overallFrom(summary);
            return tristate(overall);
        }
        return tristate(summary.capability);
    }

    private String tristate(Boolean value) {
        if (value == null) {
            return getString(R.string.easy_not_sure);
        }
        return value ? getString(R.string.easy_yes_short) : getString(R.string.easy_no_short);
    }

    private String tristate(StatusBadge badge) {
        if (badge == StatusBadge.AVAILABLE) {
            return getString(R.string.easy_yes_short);
        }
        if (badge == StatusBadge.UNAVAILABLE) {
            return getString(R.string.easy_no_short);
        }
        return getString(R.string.easy_not_sure);
    }

    private Boolean callsReady(VolteSupportSummary summary) {
        if (!summary.cellularPresent) {
            return false;
        }
        return summary.voiceCapable;
    }

    private Boolean overallFrom(VolteSupportSummary summary) {
        if (Boolean.FALSE.equals(summary.hardwareOk)) {
            return false;
        }
        if (Boolean.TRUE.equals(summary.capability)) {
            return true;
        }
        if (Boolean.TRUE.equals(summary.hardwareOk) && Boolean.TRUE.equals(summary.softwareOk)) {
            return true;
        }
        if (Boolean.FALSE.equals(summary.softwareOk) && Boolean.FALSE.equals(summary.capability)) {
            return false;
        }
        return summary.capability;
    }

    private String easySupportLine(Boolean capability) {
        if (Boolean.TRUE.equals(capability)) {
            return getString(R.string.easy_support_line_yes);
        }
        if (Boolean.FALSE.equals(capability)) {
            return getString(R.string.easy_support_line_no);
        }
        return getString(R.string.easy_support_line_unknown);
    }

    private String easyCapabilityLine(Boolean capability) {
        if (Boolean.TRUE.equals(capability)) {
            return getString(R.string.easy_capability_line_yes);
        }
        if (Boolean.FALSE.equals(capability)) {
            return getString(R.string.easy_capability_line_no);
        }
        return getString(R.string.easy_support_line_unknown);
    }

    private String easyCallsLine(Boolean callsOk) {
        if (Boolean.TRUE.equals(callsOk)) {
            return getString(R.string.easy_calls_ok);
        }
        if (Boolean.FALSE.equals(callsOk)) {
            return getString(R.string.easy_calls_no);
        }
        return getString(R.string.easy_calls_unknown);
    }

    private String easyCompatLine(Boolean overall, VolteSupportSummary summary) {
        if (Boolean.TRUE.equals(overall)) {
            return getString(R.string.result_msg_compat_yes);
        }
        if (Boolean.FALSE.equals(overall)) {
            return getString(R.string.result_msg_compat_no);
        }
        StringBuilder builder = new StringBuilder(getString(R.string.easy_support_line_unknown));
        if (Boolean.TRUE.equals(summary.hardwareOk)) {
            builder.append("\n").append(getString(R.string.easy_hw_line_ok));
        } else if (Boolean.FALSE.equals(summary.hardwareOk)) {
            builder.append("\n").append(getString(R.string.easy_hw_line_no));
        }
        if (Boolean.TRUE.equals(summary.softwareOk)) {
            builder.append("\n").append(getString(R.string.easy_sw_line_ok));
        } else if (Boolean.FALSE.equals(summary.softwareOk)) {
            builder.append("\n").append(getString(R.string.easy_sw_line_no));
        }
        return builder.toString();
    }

    private String phoneOrUnknown(String deviceLine) {
        String phone = simplePhoneName(deviceLine);
        return phone.isEmpty() ? getString(R.string.badge_unknown) : phone;
    }

    private String simplePhoneName(String deviceLine) {
        if (deviceLine == null) {
            return "";
        }
        String trimmed = deviceLine.trim();
        if (trimmed.isEmpty()) {
            return "";
        }
        int slash = trimmed.indexOf('/');
        if (slash > 0) {
            return trimmed.substring(0, slash).trim() + " · " + trimmed.substring(slash + 1).trim();
        }
        return trimmed;
    }

    private String simpleAndroidVersion(String androidBuild) {
        if (androidBuild == null || androidBuild.trim().isEmpty()) {
            return getString(R.string.badge_unknown);
        }
        Matcher matcher = ANDROID_VERSION.matcher(androidBuild);
        if (matcher.find()) {
            return matcher.group(1).trim();
        }
        if (androidBuild.toLowerCase(Locale.ROOT).startsWith("android ")) {
            String rest = androidBuild.substring(8).trim();
            int slash = rest.indexOf('/');
            return slash > 0 ? rest.substring(0, slash).trim() : rest;
        }
        return getString(R.string.badge_unknown);
    }

    private void bindStoryCard(
            View card,
            int iconRes,
            String title,
            String value,
            String body,
            Boolean status) {
        if (card == null) {
            return;
        }
        card.setVisibility(View.VISIBLE);
        ImageView icon = card.findViewById(R.id.cardIcon);
        TextView titleView = card.findViewById(R.id.cardTitle);
        TextView valueView = card.findViewById(R.id.cardValue);
        TextView bodyView = card.findViewById(R.id.cardBody);
        TextView pill = card.findViewById(R.id.cardPill);
        if (icon != null) {
            icon.setImageResource(iconRes);
        }
        titleView.setText(title);
        valueView.setText(value);
        bodyView.setText(body);
        applyPill(pill, status);
    }

    private void applyPill(TextView pill, Boolean status) {
        if (pill == null) {
            return;
        }
        if (status == null) {
            pill.setVisibility(View.GONE);
            return;
        }
        pill.setVisibility(View.VISIBLE);
        if (status) {
            pill.setText(R.string.easy_ready);
            pill.setBackgroundResource(R.drawable.bg_status_pill_ok);
            pill.setTextColor(getColor(R.color.badge_green));
        } else {
            pill.setText(R.string.easy_not_ready);
            pill.setBackgroundResource(R.drawable.bg_status_pill_no);
            pill.setTextColor(getColor(R.color.badge_red));
        }
    }
}