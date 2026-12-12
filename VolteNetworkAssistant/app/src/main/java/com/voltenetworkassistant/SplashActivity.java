package com.voltenetworkassistant;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;

/** Brand splash: logo eases in, then hands over to the home screen. */
public class SplashActivity extends AppCompatActivity {

    private static final long LOGO_IN_MS = 600L;
    private static final long SPLASH_HOLD_MS = 1800L;

    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }

        View logo = findViewById(R.id.splashLogo);
        View progress = findViewById(R.id.splashProgress);
        View footer = findViewById(R.id.splashFooter);

        logo.setAlpha(0f);
        logo.setScaleX(0.9f);
        logo.setScaleY(0.9f);
        progress.setAlpha(0f);
        footer.setAlpha(0f);

        DecelerateInterpolator ease = new DecelerateInterpolator(1.6f);
        logo.animate().alpha(1f).scaleX(1f).scaleY(1f)
                .setDuration(LOGO_IN_MS).setInterpolator(ease).start();
        progress.animate().alpha(1f)
                .setStartDelay(350L).setDuration(400L).start();
        footer.animate().alpha(1f)
                .setStartDelay(500L).setDuration(500L).start();

        handler.postDelayed(this::openHome, SPLASH_HOLD_MS);
    }

    private void openHome() {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        startActivity(new Intent(this, MainActivity.class));
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
