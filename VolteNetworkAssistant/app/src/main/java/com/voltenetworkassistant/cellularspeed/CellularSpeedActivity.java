package com.voltenetworkassistant.cellularspeed;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;

import com.google.android.material.button.MaterialButton;
import com.voltenetworkassistant.R;
import com.voltenetworkassistant.ui.AppToolbar;
import com.voltenetworkassistant.ui.ResponsiveUi;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Tests the requested cellular network on entry and when the user starts a retest. */
public final class CellularSpeedActivity extends AppCompatActivity {
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private ConnectivityManager connectivity;
    private WifiManager wifi;
    private boolean awaitingWifiOff;
    private boolean receiverRegistered;
    private boolean wifiPromptShown;
    private AlertDialog wifiDialog;
    private final BroadcastReceiver wifiReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (WifiManager.WIFI_STATE_CHANGED_ACTION.equals(intent.getAction())) syncWifiState();
        }
    };
    private ConnectivityManager.NetworkCallback request;
    private Future<?> task;
    private TextView result;
    private TextView stateLabel, gaugeValue, downloadMetric, uploadMetric, latencyMetric;
    private SpeedGaugeView gauge;
    private ProgressBar progress;
    private MaterialButton button;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_cellular_speed);
        ResponsiveUi.bind(this);
        connectivity = getSystemService(ConnectivityManager.class);
        wifi = getApplicationContext().getSystemService(WifiManager.class);
        result = findViewById(R.id.speedResult);
        stateLabel = findViewById(R.id.speedState);
        gaugeValue = findViewById(R.id.gaugeValue);
        gauge = findViewById(R.id.speedGauge);
        downloadMetric = findViewById(R.id.downloadMetric);
        uploadMetric = findViewById(R.id.uploadMetric);
        latencyMetric = findViewById(R.id.latencyMetric);
        progress = findViewById(R.id.speedProgress);
        button = findViewById(R.id.startSpeedTest);
        AppToolbar toolbar = findViewById(R.id.appToolbar);
        toolbar.setOnNavigationClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        button.setOnClickListener(v -> {
            if (request == null) startTest();
            else finishTest(R.string.cellular_speed_stopped);
        });
        // Avoid consuming data again when Android recreates the screen after rotation.
        awaitingWifiOff = state == null;
    }

    private void startTest() {
        if (isWifiOn()) {
            waitForWifiOff();
            return;
        }
        awaitingWifiOff = false;
        if (connectivity == null) {
            finishTest(R.string.cellular_speed_unavailable);
            return;
        }
        NetworkRequest networkRequest = new NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build();
        request = new ConnectivityManager.NetworkCallback() {
            @Override public void onAvailable(Network network) {
                runOnUiThread(() -> {
                    if (request != this || task != null) return;
                    result.setText(R.string.cellular_speed_downloading);
                    task = worker.submit(() -> {
                        try {
                            CellularSpeedTest.Result speed = new CellularSpeedTest().run(network,
                                    () -> runOnUiThread(() -> {
                                        if (request == this) result.setText(R.string.cellular_speed_uploading);
                                    }));
                            runOnUiThread(() -> {
                                if (request != this) return;
                                finishTest(0);
                                stateLabel.setText(R.string.cellular_speed_complete);
                                result.setText(R.string.cellular_speed_done);
                                gauge.setSpeed(speed.downloadMbps);
                                gaugeValue.setText(String.format(java.util.Locale.getDefault(), "%.1f", speed.downloadMbps));
                                downloadMetric.setText(getString(R.string.cellular_speed_rate, speed.downloadMbps));
                                uploadMetric.setText(getString(R.string.cellular_speed_rate, speed.uploadMbps));
                                latencyMetric.setText(getString(R.string.cellular_speed_ms, speed.responseMs));
                            });
                        } catch (Exception ignored) {
                            runOnUiThread(() -> {
                                if (request == this) finishTest(R.string.cellular_speed_failed);
                            });
                        }
                    });
                });
            }

            @Override public void onUnavailable() {
                runOnUiThread(() -> {
                    if (request == this) finishTest(R.string.cellular_speed_unavailable);
                });
            }

            @Override public void onLost(Network network) {
                runOnUiThread(() -> {
                    if (request == this) finishTest(R.string.cellular_speed_unavailable);
                });
            }
        };
        result.setText(R.string.cellular_speed_connecting);
        stateLabel.setText(R.string.cellular_speed_testing);
        gauge.setSpeed(0);
        gauge.setRunning(true);
        gaugeValue.setText("—");
        downloadMetric.setText("—");
        uploadMetric.setText("—");
        latencyMetric.setText("—");
        progress.setVisibility(View.VISIBLE);
        button.setText(R.string.cellular_speed_stop);
        try {
            connectivity.requestNetwork(networkRequest, request, 15_000);
        } catch (RuntimeException e) {
            finishTest(R.string.cellular_speed_unavailable);
        }
    }

    private boolean isWifiOn() {
        if (wifi == null) return false;
        int state = wifi.getWifiState();
        return state == WifiManager.WIFI_STATE_ENABLED || state == WifiManager.WIFI_STATE_ENABLING
                || state == WifiManager.WIFI_STATE_DISABLING;
    }

    private void waitForWifiOff() {
        if (request != null) finishTest(R.string.cellular_speed_stopped);
        awaitingWifiOff = true;
        stateLabel.setText(R.string.cellular_speed_waiting);
        result.setText(R.string.cellular_speed_wifi_on);
        button.setEnabled(false);
        if (!wifiPromptShown && !isFinishing() && !isDestroyed()) {
            wifiPromptShown = true;
            wifiDialog = new AlertDialog.Builder(this)
                    .setTitle(R.string.cellular_speed_wifi_title)
                    .setMessage(R.string.cellular_speed_wifi_on)
                    .setPositiveButton(R.string.cellular_speed_wifi_settings, (dialog, which) -> {
                        try {
                            startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS));
                        } catch (android.content.ActivityNotFoundException ignored) {
                            // Some devices do not provide a Wi-Fi settings activity.
                        }
                    })
                    .setNegativeButton(R.string.cellular_speed_wifi_close, null)
                    .create();
            wifiDialog.show();
        }
    }

    private void syncWifiState() {
        if (isWifiOn()) {
            waitForWifiOff();
        } else {
            wifiPromptShown = false;
            if (wifiDialog != null) {
                wifiDialog.dismiss();
                wifiDialog = null;
            }
            button.setEnabled(true);
            if (awaitingWifiOff && request == null) startTest();
        }
    }

    @Override protected void onStart() {
        super.onStart();
        registerReceiver(wifiReceiver, new IntentFilter(WifiManager.WIFI_STATE_CHANGED_ACTION));
        receiverRegistered = true;
        syncWifiState();
    }

    private void finishTest(int message) {
        ConnectivityManager.NetworkCallback old = request;
        request = null;
        if (task != null) {
            task.cancel(true);
            task = null;
        }
        if (old != null && connectivity != null) {
            try { connectivity.unregisterNetworkCallback(old); }
            catch (RuntimeException ignored) { /* Already released or request failed. */ }
        }
        progress.setVisibility(View.GONE);
        gauge.setRunning(false);
        button.setText(R.string.cellular_speed_start);
        if (message != 0) {
            stateLabel.setText(R.string.cellular_speed_ended);
            result.setText(message);
        }
    }

    @Override protected void onStop() {
        if (wifiDialog != null) {
            wifiDialog.dismiss();
            wifiDialog = null;
        }
        wifiPromptShown = false;
        if (receiverRegistered) {
            unregisterReceiver(wifiReceiver);
            receiverRegistered = false;
        }
        if (request != null) finishTest(R.string.cellular_speed_stopped);
        super.onStop();
    }

    @Override protected void onDestroy() {
        worker.shutdownNow();
        super.onDestroy();
    }
}
