package com.voltenetworkassistant.fivegcheck;

import com.voltenetworkassistant.R;

import com.voltenetworkassistant.voltecheck.VolteCheckActivity;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.core.widget.NestedScrollView;

import com.voltenetworkassistant.fivegcheck.capability.FiveGCompatibilityCascade;
import com.voltenetworkassistant.fivegcheck.capability.TelephonyTestEnvironment;
import com.voltenetworkassistant.data.DetailSection;
import com.voltenetworkassistant.data.LiveReadings;
import com.voltenetworkassistant.ui.AppToolbar;
import com.voltenetworkassistant.ui.InfoCard;
import com.voltenetworkassistant.ui.ResponsiveUi;

/**
 * 5G compatibility checker UI â€” mirrors {@link VolteCheckActivity} layout and flow.
 * Detection logic: {@link FiveGDetector}; see {@code docs/FIVE_G_CHECK.md}.
 */
public class FiveGCheckActivity extends AppCompatActivity {

    private static final long REVEAL_DURATION_MS = 320L;
    private static final int CHECK_COUNT = 3;
    private static final long STEP_DELAY_MS = 1100L;

    private enum HeroState { CHECKING, PASS, FAIL }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final FiveGNetworkMonitor networkMonitor = new FiveGNetworkMonitor();
    private final ActivityResultLauncher<String> permissionLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.RequestPermission(), granted -> runCheckSequence());

    private FiveGReport latestReport;
    @Nullable private FiveGCompatibilityCascade.EffectiveSteps latestCascade;
    private LinearLayout fiveGDetailsContainer;
    private View resultsPanel;
    private View heroRing;
    private View heroCircle;
    private ProgressBar mainSpinner;
    private ImageView mainDoneIcon;
    private TextView statusPill;
    private TextView checkingTitle;
    private TextView checkingSubtitle;
    private TextView summaryDevice;
    private TextView summaryNetwork;
    private TextView checkCount;
    private NestedScrollView contentScroll;
    private boolean sequenceRunning;
    private int finishedSteps;
    private int passedSteps;

    private View stepDevice;
    private View stepSim;
    private View stepNetwork;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applyScreenSystemBars();
        setContentView(R.layout.activity_five_g_check);
        ResponsiveUi.bind(this);

        AppToolbar toolbar = findViewById(R.id.appToolbar);
        toolbar.setOnNavigationClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        toolbar.setOnActionClickListener(v -> startFreshCheck());
        findViewById(R.id.runAgainButton).setOnClickListener(v -> startFreshCheck());
        findViewById(R.id.openSettingsButton).setOnClickListener(v -> openWirelessSettings());

        resultsPanel = findViewById(R.id.resultsPanel);
        fiveGDetailsContainer = findViewById(R.id.fiveGDetailsContainer);
        heroRing = findViewById(R.id.heroRing);
        heroCircle = findViewById(R.id.heroCircle);
        mainSpinner = findViewById(R.id.mainSpinner);
        mainDoneIcon = findViewById(R.id.mainDoneIcon);
        statusPill = findViewById(R.id.statusPill);
        checkingTitle = findViewById(R.id.checkingTitle);
        checkingSubtitle = findViewById(R.id.checkingSubtitle);
        summaryDevice = findViewById(R.id.summaryDevice);
        summaryNetwork = findViewById(R.id.summaryNetwork);
        checkCount = findViewById(R.id.checkCount);
        contentScroll = findViewById(R.id.contentScroll);

        stepDevice = findViewById(R.id.stepDevice);
        stepSim = findViewById(R.id.stepSim);
        stepNetwork = findViewById(R.id.stepNetwork);

        setupStep(stepDevice, R.string.five_g_step_hardware, R.drawable.ic_smartphone);
        setupStep(stepSim, R.string.five_g_step_sim, R.drawable.ic_sim);
        setupStep(stepNetwork, R.string.five_g_step_network, R.drawable.ic_signal);
        startFreshCheck();
    }

    @Override
    protected void onResume() {
        super.onResume();
        networkMonitor.start(this, null, this::refreshFromNetworkChange);
    }

    @Override
    protected void onPause() {
        networkMonitor.stop();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        networkMonitor.stop();
        super.onDestroy();
    }

    private void refreshFromNetworkChange() {
        if (sequenceRunning || isDestroyed()) {
            return;
        }
        latestReport = FiveGDetector.analyze(this);
        if (summaryNetwork != null && latestReport.currentNetwork != null) {
            summaryNetwork.setText(getString(
                    R.string.five_g_summary_network,
                    latestReport.currentNetwork.valueOrStatus()));
        }
    }

    private void startFreshCheck() {
        handler.removeCallbacksAndMessages(null);
        sequenceRunning = false;
        finishedSteps = 0;
        passedSteps = 0;
        latestReport = null;
        latestCascade = null;

        resultsPanel.animate().cancel();
        resultsPanel.setVisibility(View.GONE);
        fiveGDetailsContainer.removeAllViews();
        summaryDevice.setVisibility(View.GONE);
        summaryNetwork.setVisibility(View.GONE);

        applyHero(HeroState.CHECKING);
        checkingTitle.setText(R.string.five_g_checking_title);
        checkingSubtitle.setText(R.string.five_g_checking_subtitle);
        checkCount.setText(R.string.checks_progress_idle);
        checkCount.setTextColor(ContextCompat.getColor(this, R.color.volte_m3_text_secondary));
        resetStep(stepDevice);
        resetStep(stepSim);
        resetStep(stepNetwork);
        contentScroll.scrollTo(0, 0);

        if (!LiveReadings.phoneGranted(this)) {
            permissionLauncher.launch(Manifest.permission.READ_PHONE_STATE);
            return;
        }
        runCheckSequence();
    }

    private void runCheckSequence() {
        if (sequenceRunning || isDestroyed()) {
            return;
        }
        sequenceRunning = true;

        latestCascade = FiveGCompatibilityCascade.evaluate(this);
        latestReport = latestCascade.report;

        appearStep(stepDevice);
        startStep(stepDevice);
        handler.postDelayed(this::runStepSim, STEP_DELAY_MS);
    }

    /** UI order: hardware â†’ SIM â†’ network. Step outcomes from {@link FiveGCompatibilityCascade}. */
    private void runStepSim() {
        if (isDestroyed() || latestCascade == null) {
            return;
        }
        finishStep(
                stepDevice,
                latestCascade.deviceStepPass,
                hardwareStepSubtitle(latestCascade.deviceDisplay));

        appearStep(stepSim);
        startStep(stepSim);
        handler.postDelayed(this::runStepNetwork, STEP_DELAY_MS);
    }

    private void runStepNetwork() {
        if (isDestroyed() || latestCascade == null) {
            return;
        }
        finishStep(stepSim, latestCascade.simStepPass, stepLine(latestCascade.simDisplay));

        appearStep(stepNetwork);
        startStep(stepNetwork);
        handler.postDelayed(this::finishNetworkStep, STEP_DELAY_MS);
    }

    private void updateFinishedStep(View step, Boolean passed, String subtitle) {
        ((TextView) step.findViewById(R.id.stepSubtitle)).setText(subtitle);
        ImageView icon = step.findViewById(R.id.stepDoneIcon);
        icon.setImageResource(passed == null ? R.drawable.ic_status_inconclusive
                : passed ? R.drawable.ic_status_pass : R.drawable.ic_status_fail);
    }

    private void finishNetworkStep() {
        if (isDestroyed() || latestCascade == null) {
            return;
        }
        // Display callbacks may arrive while the animation is running. Read the latest
        // cached subscription display information before showing the final steps.
        latestCascade = FiveGCompatibilityCascade.evaluate(this);
        latestReport = latestCascade.report;
        updateFinishedStep(stepDevice, latestCascade.deviceStepPass, hardwareStepSubtitle(latestCascade.deviceDisplay));
        updateFinishedStep(stepSim, latestCascade.simStepPass, stepLine(latestCascade.simDisplay));
        passedSteps = (Boolean.TRUE.equals(latestCascade.deviceStepPass) ? 1 : 0)
                + (Boolean.TRUE.equals(latestCascade.simStepPass) ? 1 : 0);
        finishStep(
                stepNetwork,
                latestCascade.networkStepPass,
                stepLine(latestCascade.networkDisplay));
        showFinalAndResults();
    }

    private void showFinalAndResults() {
        if (latestCascade == null) {
            latestCascade = FiveGCompatibilityCascade.evaluate(this);
            latestReport = latestCascade.report;
        }
        boolean success = latestCascade.allStepsPass();
        applyHero(success ? HeroState.PASS : HeroState.FAIL);

        checkingTitle.setText(success ? R.string.five_g_status_working : R.string.five_g_status_failed);
        if (TelephonyTestEnvironment.isLikelyEmulator()) {
            checkingSubtitle.setText(R.string.five_g_emulator_disclaimer);
        } else if (success) {
            checkingSubtitle.setText(R.string.five_g_status_working_body);
        } else if (fiveGCapableButNotOn5gNow(latestCascade)) {
            checkingSubtitle.setText(R.string.five_g_status_failed_capable_lte);
        } else {
            checkingSubtitle.setText(R.string.five_g_status_failed_body);
        }

        summaryDevice.setVisibility(View.VISIBLE);
        summaryDevice.setText(
                getString(
                        R.string.five_g_summary_device,
                        latestCascade.deviceDisplay.valueOrStatus()));
        if (latestCascade.networkDisplay != null) {
            summaryNetwork.setVisibility(View.VISIBLE);
            summaryNetwork.setText(
                    getString(
                            R.string.five_g_summary_network,
                            latestCascade.networkDisplay.valueOrStatus()));
        }

        handler.postDelayed(() -> {
            if (isDestroyed()) {
                return;
            }
            revealResults();
            sequenceRunning = false;
        }, 400L);
    }

    private static boolean fiveGCapableButNotOn5gNow(
            FiveGCompatibilityCascade.EffectiveSteps cascade) {
        return Boolean.TRUE.equals(cascade.deviceStepPass)
                && Boolean.TRUE.equals(cascade.simStepPass)
                && !Boolean.TRUE.equals(cascade.networkStepPass);
    }

    private String stepLine(FiveGDetectionResult result) {
        if (result == null) {
            return getString(R.string.check_waiting);
        }
        return result.reason;
    }

    private String hardwareStepSubtitle(@Nullable FiveGDetectionResult hardware) {
        if (hardware == null) {
            return getString(R.string.check_waiting);
        }
        String status = hardware.statusLabel();
        String detail =
                hardware.displayValue != null && !hardware.displayValue.isEmpty()
                        ? hardware.displayValue
                        : hardware.evidenceSource;
        return status + " â€” " + hardware.reason + (detail != null ? " (" + detail + ")" : "");
    }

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

    private void revealResults() {
        fiveGDetailsContainer.removeAllViews();
        if (latestReport != null) {
            for (DetailSection section : latestReport.buildDetailSections(this)) {
                InfoCard.addTo(fiveGDetailsContainer, section);
            }
        }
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

    private void openWirelessSettings() {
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
                // try next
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

    private void setupStep(View step, @StringRes int titleRes, @DrawableRes int iconRes) {
        ((TextView) step.findViewById(R.id.stepTitle)).setText(titleRes);
        ((ImageView) step.findViewById(R.id.stepIcon)).setImageResource(iconRes);
        step.setVisibility(View.VISIBLE);
    }

    private void resetStep(View step) {
        step.findViewById(R.id.stepSpinner).setVisibility(View.GONE);
        ImageView done = step.findViewById(R.id.stepDoneIcon);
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

    private void finishStep(View step, Boolean outcome, String subtitle) {
        ImageView done = step.findViewById(R.id.stepDoneIcon);
        step.findViewById(R.id.stepSpinner).setVisibility(View.GONE);
        done.setVisibility(View.VISIBLE);
        boolean passed = Boolean.TRUE.equals(outcome);
        boolean failed = Boolean.FALSE.equals(outcome);
        if (passed) {
            done.setImageResource(R.drawable.ic_status_pass);
        } else if (failed) {
            done.setImageResource(R.drawable.ic_status_fail);

        } else {
            done.setImageResource(R.drawable.ic_status_inconclusive);
        }
        ((TextView) step.findViewById(R.id.stepSubtitle)).setText(subtitle);

        finishedSteps++;
        if (passed) {
            passedSteps++;
        }
        checkCount.setText(getString(R.string.checks_progress, passedSteps, CHECK_COUNT));
        checkCount.setTextColor(
                ContextCompat.getColor(
                        this,
                        passedSteps == finishedSteps
                                ? R.color.volte_m3_success
                                : R.color.badge_red));
    }

    private ColorStateList tint(@ColorRes int color) {
        return ColorStateList.valueOf(ContextCompat.getColor(this, color));
    }
}
