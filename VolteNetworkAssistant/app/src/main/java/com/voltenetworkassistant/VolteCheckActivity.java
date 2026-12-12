package com.voltenetworkassistant;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.core.widget.NestedScrollView;

import com.voltenetworkassistant.data.LiveReadings;
import com.voltenetworkassistant.data.SimOperatorInfo;
import com.voltenetworkassistant.ui.AppToolbar;
import com.voltenetworkassistant.ui.InfoCard;
import com.voltenetworkassistant.ui.ResponsiveUi;

import java.util.ArrayList;
import java.util.List;

/**
 * VoLTE Check screen: animated 3-step live check, then hero result + Identity card.
 * <p>
 * Logic lives in {@link LiveReadings#checkOutcomes(android.content.Context)}; this class only
 * runs the sequence, updates UI, and explains outcomes via strings. See {@code docs/VOLTE_LIVE_CHECK.md}.
 */
public class VolteCheckActivity extends AppCompatActivity {

    private static final long REVEAL_DURATION_MS = 320L;
    private static final int CHECK_COUNT = 3;

    private enum HeroState { CHECKING, PASS, FAIL }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ActivityResultLauncher<String> permissionLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.RequestPermission(), granted -> runCheckSequence());

    private View resultsPanel;
    private View heroRing;
    private View heroCircle;
    private ProgressBar mainSpinner;
    private ImageView mainDoneIcon;
    private TextView statusPill;
    private TextView checkingTitle;
    private TextView checkingSubtitle;
    private TextView checkedMeta;
    private TextView checkCount;
    private View identityCard;
    private NestedScrollView contentScroll;
    private boolean sequenceRunning;
    private int finishedSteps;
    private int passedSteps;

    private View stepDevice;
    private View stepSimNetwork;
    private View stepPhoneSettings;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applyScreenSystemBars();
        setContentView(R.layout.activity_volte_check);
        ResponsiveUi.bind(this);

        AppToolbar toolbar = findViewById(R.id.appToolbar);
        toolbar.setOnNavigationClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        toolbar.setOnActionClickListener(v -> startFreshCheck());
        findViewById(R.id.runAgainButton).setOnClickListener(v -> startFreshCheck());
        findViewById(R.id.openSettingsButton).setOnClickListener(v -> openVolteSettings());

        resultsPanel = findViewById(R.id.resultsPanel);
        heroRing = findViewById(R.id.heroRing);
        heroCircle = findViewById(R.id.heroCircle);
        mainSpinner = findViewById(R.id.mainSpinner);
        mainDoneIcon = findViewById(R.id.mainDoneIcon);
        statusPill = findViewById(R.id.statusPill);
        checkingTitle = findViewById(R.id.checkingTitle);
        checkingSubtitle = findViewById(R.id.checkingSubtitle);
     //   checkedMeta = findViewById(R.id.checkedMeta);
        checkCount = findViewById(R.id.checkCount);
        identityCard = findViewById(R.id.identityCard);
        contentScroll = findViewById(R.id.contentScroll);

        stepDevice = findViewById(R.id.stepDevice);
        stepSimNetwork = findViewById(R.id.stepSimNetwork);
        stepPhoneSettings = findViewById(R.id.stepPhoneSettings);

        setupStep(stepDevice, R.string.check_device_title, R.drawable.ic_smartphone);
        setupStep(stepSimNetwork, R.string.check_sim_network_title, R.drawable.ic_signal);
        setupStep(stepPhoneSettings, R.string.check_settings_title, R.drawable.ic_sliders);

        startFreshCheck();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    /** Resets UI, asks for {@link android.Manifest.permission#READ_PHONE_STATE} if needed, then starts {@link #runCheckSequence()}. */
    private void startFreshCheck() {
        handler.removeCallbacksAndMessages(null);
        sequenceRunning = false;
        finishedSteps = 0;
        passedSteps = 0;

        resultsPanel.animate().cancel();
        resultsPanel.setVisibility(View.GONE);
        applyHero(HeroState.CHECKING);
        checkingTitle.setText(R.string.checking_title);
        checkingSubtitle.setText(R.string.checking_subtitle);
       // checkedMeta.setVisibility(View.INVISIBLE);
        checkCount.setText(R.string.checks_progress_idle);
        checkCount.setTextColor(ContextCompat.getColor(this, R.color.volte_m3_text_secondary));
        resetStep(stepDevice);
        resetStep(stepSimNetwork);
        resetStep(stepPhoneSettings);
        contentScroll.scrollTo(0, 0);

        if (!LiveReadings.phoneGranted(this)) {
            permissionLauncher.launch(Manifest.permission.READ_PHONE_STATE);
            return;
        }
        runCheckSequence();
    }

    /**
     * Runs device → SIM/network → phone-settings steps (~1.1s apart). Each step calls
     * {@link LiveReadings#checkOutcomes(android.content.Context)} again for a fresh reading.
     */
    private void runCheckSequence() {
        if (sequenceRunning || isDestroyed()) {
            return;
        }
        sequenceRunning = true;

        appearStep(stepDevice);
        startStep(stepDevice);
        handler.postDelayed(() -> {
            if (isDestroyed()) {
                return;
            }
            LiveReadings.CheckOutcomes stepOne = LiveReadings.checkOutcomes(this);
            finishStep(stepDevice, stepOne.deviceSupported,
                    pick(stepOne.deviceSupported,
                            R.string.check_device_ok,
                            R.string.check_device_no,
                            R.string.check_device_unknown));

            appearStep(stepSimNetwork);
            startStep(stepSimNetwork);
            handler.postDelayed(() -> {
                if (isDestroyed()) {
                    return;
                }
                LiveReadings.CheckOutcomes stepTwo = LiveReadings.checkOutcomes(this);
                finishStep(stepSimNetwork, stepTwo.simNetworkSupported,
                        simSubtitle(stepTwo.simNetworkSupported));

                appearStep(stepPhoneSettings);
                startStep(stepPhoneSettings);
                handler.postDelayed(() -> {
                    if (isDestroyed()) {
                        return;
                    }
                    LiveReadings.CheckOutcomes stepThree = LiveReadings.checkOutcomes(this);
                    finishStep(stepPhoneSettings, stepThree.phoneSettingsSupported,
                            pick(stepThree.phoneSettingsSupported,
                                    R.string.check_settings_ok,
                                    R.string.check_settings_no,
                                    R.string.check_settings_unknown));
                    showFinalAndResults();
                }, 1100L);
            }, 1100L);
        }, 1100L);
    }

    /** After all steps: hero PASS/FAIL from {@link #volteFullySupported(LiveReadings.CheckOutcomes)}, then reveal Identity. */
    private void showFinalAndResults() {
        LiveReadings.CheckOutcomes outcomes = LiveReadings.checkOutcomes(this);
        boolean allPass = volteFullySupported(outcomes);

        applyHero(allPass ? HeroState.PASS : HeroState.FAIL);
        checkingTitle.setText(allPass ? R.string.volte_status_working : R.string.volte_status_failed);
        checkingSubtitle.setText(allPass ? R.string.volte_status_working_body : R.string.volte_status_failed_body);
       // checkedMeta.setText(checkedMetaLine());
       // checkedMeta.setVisibility(View.VISIBLE);

        handler.postDelayed(() -> {
            if (isDestroyed()) {
                return;
            }
            revealResults();
            sequenceRunning = false;
        }, 400L);
    }

    /** Top hero ring, spinner/tick/cross, and ACTIVE / INACTIVE / CHECKING pill colours. */
    private void applyHero(HeroState state) {
        @ColorRes int ring;
        @ColorRes int circle;
        @ColorRes int pillBg;
        @ColorRes int pillFg;
        @StringRes int pillText;
        switch (state) {
            case PASS:
                ring = R.color.volte_m3_success_surface;
                circle = R.color.volte_m3_success;
                pillBg = R.color.volte_m3_success_surface;
                pillFg = R.color.volte_m3_success;
                pillText = R.string.pill_active;
                break;
            case FAIL:
                ring = R.color.badge_red_bg;
                circle = R.color.badge_red;
                pillBg = R.color.badge_red_bg;
                pillFg = R.color.badge_red;
                pillText = R.string.pill_inactive;
                break;
            default:
                ring = R.color.volte_step_blue_bg;
                circle = R.color.white;
                pillBg = R.color.volte_step_blue_bg;
                pillFg = R.color.volte_m3_primary;
                pillText = R.string.pill_checking;
                break;
        }
        heroRing.setBackgroundTintList(tint(ring));
        heroCircle.setBackgroundTintList(tint(circle));

        boolean checking = state == HeroState.CHECKING;
        mainSpinner.setVisibility(checking ? View.VISIBLE : View.GONE);
        mainDoneIcon.setVisibility(checking ? View.GONE : View.VISIBLE);
        if (!checking) {
            if (state == HeroState.PASS) {
                mainDoneIcon.setBackgroundResource(R.drawable.bg_volte_success_inner);
                mainDoneIcon.setImageResource(R.drawable.ic_tick);
                mainDoneIcon.setImageTintList(tint(R.color.white));
            } else {
                mainDoneIcon.setBackground(null);
                mainDoneIcon.setImageResource(R.drawable.ic_status_fail);
                mainDoneIcon.setImageTintList(null);
            }
        }

        statusPill.setText(pillText);
        statusPill.setBackgroundTintList(tint(pillBg));
        statusPill.setTextColor(ContextCompat.getColor(this, pillFg));
        statusPill.setCompoundDrawableTintList(tint(pillFg));
    }

    /** "Checked just now · SIM 1 · Airtel" — SIM parts only when Android exposes them. */
    private String checkedMetaLine() {
        List<String> parts = new ArrayList<>();
        parts.add(getString(R.string.checked_just_now));
        SimOperatorInfo sim = LiveReadings.simOperatorInfo(this);
        if (sim != null) {
            addIfPresent(parts, sim.slotLabel);
            addIfPresent(parts, sim.operatorName);
        }
        return String.join(getString(R.string.meta_separator), parts);
    }

    /** Step 2 subtitle; includes carrier name when {@link LiveReadings#simOperatorInfo} returns it. */
    private String simSubtitle(Boolean outcome) {
        SimOperatorInfo sim = LiveReadings.simOperatorInfo(this);
        String carrier = sim == null ? null : sim.operatorName;
        boolean named = carrier != null && !carrier.trim().isEmpty();
        if (Boolean.TRUE.equals(outcome)) {
            return named ? getString(R.string.check_sim_ok_named, carrier.trim()) : getString(R.string.check_sim_ok);
        }
        if (Boolean.FALSE.equals(outcome)) {
            return named ? getString(R.string.check_sim_no_named, carrier.trim()) : getString(R.string.check_sim_no);
        }
        return getString(R.string.check_sim_unknown);
    }

    /** Maps {@code true}/{@code false}/{@code null} to OK / NO / Unknown user strings for steps 1 and 3. */
    private String pick(Boolean outcome, @StringRes int ok, @StringRes int no, @StringRes int unknown) {
        if (Boolean.TRUE.equals(outcome)) {
            return getString(ok);
        }
        return getString(Boolean.FALSE.equals(outcome) ? no : unknown);
    }

    private static void addIfPresent(List<String> parts, String value) {
        if (value != null && !value.trim().isEmpty()) {
            parts.add(value.trim());
        }
    }

    private ColorStateList tint(@ColorRes int color) {
        return ColorStateList.valueOf(ContextCompat.getColor(this, color));
    }

    /** Shows results panel and binds {@link LiveReadings#deviceIdentity(android.content.Context)} on the Identity card. */
    private void revealResults() {
        InfoCard.bind(identityCard, LiveReadings.deviceIdentity(this));
        resultsPanel.animate().cancel();
        resultsPanel.setVisibility(View.VISIBLE);
        resultsPanel.setAlpha(1f);
        resultsPanel.setTranslationY(20f);
        resultsPanel.animate()
                .translationY(0f)
                .setDuration(REVEAL_DURATION_MS)
                .setInterpolator(new DecelerateInterpolator(1.2f))
                .start();
    }

    /** Opens operator or wireless system settings so the user can enable VoLTE / Enhanced 4G manually. */
    private void openVolteSettings() {
        String[] actions = {
                Settings.ACTION_NETWORK_OPERATOR_SETTINGS,
                Settings.ACTION_WIRELESS_SETTINGS,
                Settings.ACTION_SETTINGS
        };
        for (String action : actions) {
            try {
                startActivity(new Intent(action));
                return;
            } catch (ActivityNotFoundException | SecurityException ignored) {
                // Try the next, more general settings screen.
            }
        }
    }

    private void applyScreenSystemBars() {
        getWindow().setStatusBarColor(ContextCompat.getColor(this, R.color.volte_m3_background));
        getWindow().setNavigationBarColor(ContextCompat.getColor(this, R.color.white));
        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }
    }

    /** Pass only if all three steps are explicitly true; false or unknown fails the run. */
    private static boolean volteFullySupported(LiveReadings.CheckOutcomes outcomes) {
        if (outcomes == null) {
            return false;
        }
        return Boolean.TRUE.equals(outcomes.deviceSupported)
                && Boolean.TRUE.equals(outcomes.simNetworkSupported)
                && Boolean.TRUE.equals(outcomes.phoneSettingsSupported);
    }

    private void setupStep(View step, @StringRes int titleRes, @DrawableRes int iconRes) {
        ((TextView) step.findViewById(R.id.stepTitle)).setText(titleRes);
        ((ImageView) step.findViewById(R.id.stepIcon)).setImageResource(iconRes);
        step.setVisibility(View.VISIBLE);
    }

    private void resetStep(View step) {
        ProgressBar spinner = step.findViewById(R.id.stepSpinner);
        ImageView done = step.findViewById(R.id.stepDoneIcon);
        spinner.setVisibility(View.GONE);
        done.setVisibility(View.INVISIBLE);
        ((TextView) step.findViewById(R.id.stepSubtitle)).setText(R.string.check_waiting);
        step.animate().cancel();
        step.setAlpha(0.55f);
    }

    private void appearStep(View step) {
        step.animate().alpha(1f).setDuration(220L).start();
    }

    private void startStep(View step) {
        step.findViewById(R.id.stepDoneIcon).setVisibility(View.GONE);
        step.findViewById(R.id.stepSpinner).setVisibility(View.VISIBLE);
        ((TextView) step.findViewById(R.id.stepSubtitle)).setText(R.string.check_running);
        step.setAlpha(1f);
    }

    /** Ends one compatibility row: tick/cross, subtitle, and updates "n of 3 passed" counter colour. */
    private void finishStep(View step, Boolean outcome, String subtitle) {
        ImageView done = step.findViewById(R.id.stepDoneIcon);
        step.findViewById(R.id.stepSpinner).setVisibility(View.GONE);
        done.setVisibility(View.VISIBLE);
        boolean passed = Boolean.TRUE.equals(outcome);
        done.setImageResource(passed ? R.drawable.ic_status_pass : R.drawable.ic_status_fail);
        ((TextView) step.findViewById(R.id.stepSubtitle)).setText(subtitle);

        finishedSteps++;
        if (passed) {
            passedSteps++;
        }
        checkCount.setText(getString(R.string.checks_progress, passedSteps, CHECK_COUNT));
        checkCount.setTextColor(ContextCompat.getColor(this,
                passedSteps == finishedSteps ? R.color.volte_m3_success : R.color.badge_red));
    }
}
