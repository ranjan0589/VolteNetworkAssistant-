package com.voltenetworkassistant;

import com.voltenetworkassistant.fivegcheck.FiveGCheckActivity;
import com.voltenetworkassistant.cellularspeed.CellularSpeedActivity;

import com.voltenetworkassistant.voltecheck.VolteCheckActivity;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.provider.Settings;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.GravityCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.navigation.NavigationView;
import com.voltenetworkassistant.ui.AppToolbar;
import com.voltenetworkassistant.ui.FeatureAdapter;
import com.voltenetworkassistant.ui.ResponsiveUi;

import java.util.Arrays;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private DrawerLayout drawerLayout;

    // READ_PHONE_STATE is the runtime permission used by SIM and carrier checks.
    private final ActivityResultLauncher<String> phonePermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                // The check screens handle denied permission as unavailable data.
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applyLightSystemBars();
        setContentView(R.layout.activity_main);
        ResponsiveUi.bind(this);

        // Ask once at launch. Users can still retry from the checker if access was denied.
        android.content.SharedPreferences permissions = getSharedPreferences("permission_requests", MODE_PRIVATE);
        if (savedInstanceState == null
                && checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED
                && !permissions.getBoolean("phone_requested", false)) {
            permissions.edit().putBoolean("phone_requested", true).apply();
            phonePermission.launch(Manifest.permission.READ_PHONE_STATE);
        }

        setupDrawer();

        RecyclerView list = findViewById(R.id.featureList);
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(new FeatureAdapter(features(), this::openFeature));
    }

    private void setupDrawer() {
        drawerLayout = findViewById(R.id.drawerLayout);
        NavigationView navigationView = findViewById(R.id.navigationView);

        // Plain white drawer (no Material tint or elevation overlay)
        navigationView.setBackgroundColor(ContextCompat.getColor(this, R.color.white));

        AppToolbar toolbar = findViewById(R.id.appToolbar);
        toolbar.setOnMenuClickListener(v -> drawerLayout.openDrawer(GravityCompat.START));

        navigationView.setNavigationItemSelectedListener(item -> {
            int id = item.getItemId();
            drawerLayout.closeDrawer(GravityCompat.START);
            if (id == R.id.nav_volte_check) {
                startActivity(new Intent(this, VolteCheckActivity.class));
            } else if (id == R.id.nav_5g_check) {
                startActivity(new Intent(this, FiveGCheckActivity.class));
            } else if (id == R.id.nav_settings) {
                startActivity(new Intent(Settings.ACTION_SETTINGS));
            } else if (id == R.id.nav_about) {
                new MaterialAlertDialogBuilder(this)
                        .setTitle(R.string.menu_about)
                        .setMessage(R.string.about_message)
                        .setPositiveButton(R.string.ok, null)
                        .show();
            }
            return false; // keep "Home" highlighted
        });

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
                    drawerLayout.closeDrawer(GravityCompat.START);
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });
    }

    private void openFeature(FeatureAdapter.Feature feature) {
        if (feature.destination == null) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle(feature.titleRes)
                    .setMessage(R.string.later_release_message)
                    .setPositiveButton(R.string.ok, null)
                    .show();
            return;
        }
        startActivity(new Intent(this, feature.destination));
    }

    private List<FeatureAdapter.Feature> features() {
        return Arrays.asList(
                new FeatureAdapter.Feature(
                        R.string.feature_status_title,
                        R.string.feature_status_subtitle,
                        R.drawable.ic_volte,
                        true,
                        VolteCheckActivity.class),
                new FeatureAdapter.Feature(
                        R.string.feature_5g_title,
                        R.string.feature_5g_subtitle,
                        R.drawable.ic_signal,
                        true,
                        FiveGCheckActivity.class),
                new FeatureAdapter.Feature(
                        R.string.cellular_speed_title,
                        R.string.cellular_speed_subtitle,
                        R.drawable.ic_speed,
                        true,
                        CellularSpeedActivity.class)
//                new FeatureAdapter.Feature(
//                        R.string.feature_sim_title,
//                        R.string.feature_sim_subtitle,
//                        R.drawable.ic_sim,
//                        false,
//                        SimInformationActivity.class)
//                        ,
//                new Feature(
//                        R.string.feature_device_title,
//                        R.string.feature_device_subtitle,
//                        R.drawable.ic_device,
//                        false,
//                        DeviceInformationActivity.class),
//                new Feature(
//                        R.string.feature_signal_title,
//                        R.string.feature_signal_subtitle,
//                        R.drawable.ic_signal,
//                        false,
//                        null),
//                new Feature(
//                        R.string.feature_troubleshoot_title,
//                        R.string.feature_troubleshoot_subtitle,
//                        R.drawable.ic_troubleshoot,
//                        false,
//                        null),
//                new Feature(
//                        R.string.feature_settings_title,
//                        R.string.feature_settings_subtitle,
//                        R.drawable.ic_settings,
//                        false,
//                        null)
        );
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyLightSystemBars();
    }

    private void applyLightSystemBars() {
        getWindow().setStatusBarColor(ContextCompat.getColor(this, R.color.surface));
        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(true);
        }
        getWindow().setNavigationBarColor(ContextCompat.getColor(this, R.color.white));
    }
}
