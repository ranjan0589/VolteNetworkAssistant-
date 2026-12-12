package com.voltenetworkassistant;

import android.Manifest;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.LayoutRes;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.snackbar.Snackbar;
import com.voltenetworkassistant.data.DetailSection;
import com.voltenetworkassistant.data.LiveReadings;
import com.voltenetworkassistant.ui.DetailList;
import com.voltenetworkassistant.ui.ResponsiveUi;

import java.util.List;

public abstract class InformationActivity extends AppCompatActivity {

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ActivityResultLauncher<String> permissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> reload());

    private ImageButton refreshButton;
    private View progress;
    private View content;
    private View emptyState;
    private View screenBody;
    private boolean refreshInFlight;
    private boolean permissionPrompted;
    private boolean skipNextResume;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(layoutResId());
        ResponsiveUi.bind(this);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        refreshButton = findViewById(R.id.refreshButton);
        progress = findViewById(R.id.progress);
        content = findViewById(R.id.content);
        emptyState = findViewById(R.id.emptyState);
        screenBody = findViewById(R.id.screenBody);
        refreshButton.setOnClickListener(v -> refresh());

        MaterialButton grantButton = findViewById(R.id.grantPermissionButton);
        if (grantButton != null) {
            grantButton.setOnClickListener(v -> requestPhonePermission());
        }

        permissionPrompted = savedInstanceState != null
                && savedInstanceState.getBoolean("permission_prompted");
        if (needsPhonePermission() && !LiveReadings.phoneGranted(this) && savedInstanceState == null) {
            permissionPrompted = true;
            permissionLauncher.launch(Manifest.permission.READ_PHONE_STATE);
        }
        presentContent();
        skipNextResume = true;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (skipNextResume) {
            skipNextResume = false;
            return;
        }
        reload();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean("permission_prompted", permissionPrompted);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    @LayoutRes
    protected abstract int layoutResId();

    protected abstract List<DetailSection> loadSections();

    protected boolean needsPhonePermission() {
        return false;
    }

    private void requestPhonePermission() {
        if (LiveReadings.phoneGranted(this)) {
            reload();
            return;
        }
        if (!permissionPrompted || shouldShowRequestPermissionRationale(Manifest.permission.READ_PHONE_STATE)) {
            permissionPrompted = true;
            permissionLauncher.launch(Manifest.permission.READ_PHONE_STATE);
            return;
        }
        Intent settings = new Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + getPackageName()));
        startActivity(settings);
    }

    private void reload() {
        presentContent();
    }

    private void presentContent() {
        if (isDestroyed()) {
            return;
        }
        try {
            updateBanner();
            showContent(loadSections());
        } catch (RuntimeException exception) {
            showContent(null);
        }
    }

    private void updateBanner() {
        TextView title = findViewById(R.id.bannerTitle);
        TextView body = findViewById(R.id.bannerBody);
        View grantButton = findViewById(R.id.grantPermissionButton);
        if (title == null || body == null) {
            return;
        }
        boolean blocked = needsPhonePermission() && !LiveReadings.phoneGranted(this);
        title.setText(blocked ? R.string.permission_banner_title : R.string.sample_banner_title);
        body.setText(blocked ? R.string.permission_banner_body : R.string.sample_banner_body);
        if (grantButton != null) {
            grantButton.setVisibility(blocked ? View.VISIBLE : View.GONE);
        }
    }

    private void refresh() {
        if (refreshInFlight) {
            return;
        }
        refreshInFlight = true;
        refreshButton.setEnabled(false);
        progress.setVisibility(View.VISIBLE);
        content.setVisibility(View.INVISIBLE);
        emptyState.setVisibility(View.GONE);
        handler.postDelayed(() -> {
            refreshInFlight = false;
            if (isDestroyed()) {
                return;
            }
            refreshButton.setEnabled(true);
            reload();
            Snackbar.make(screenBody, R.string.sample_refreshed, Snackbar.LENGTH_SHORT).show();
        }, 400);
    }

    private void showContent(List<DetailSection> sections) {
        boolean hasRows = false;
        if (sections != null) {
            for (DetailSection section : sections) {
                if (section.rows != null && !section.rows.isEmpty()) {
                    hasRows = true;
                    break;
                }
            }
        }
        progress.setVisibility(View.GONE);
        LinearLayout container = findViewById(R.id.cardContainer);
        if (!hasRows) {
            container.removeAllViews();
            content.setVisibility(View.GONE);
            emptyState.setVisibility(View.VISIBLE);
            return;
        }
        renderSections(container, sections);
        emptyState.setVisibility(View.GONE);
        content.setVisibility(View.VISIBLE);
        onContentRendered(sections);
    }

    protected void renderSections(LinearLayout container, List<DetailSection> sections) {
        DetailList.render(container, sections);
    }

    protected void onContentRendered(List<DetailSection> sections) {
    }
}
