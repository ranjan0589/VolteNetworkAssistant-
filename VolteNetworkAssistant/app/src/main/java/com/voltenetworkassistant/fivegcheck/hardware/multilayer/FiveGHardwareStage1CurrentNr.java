package com.voltenetworkassistant.fivegcheck.hardware.multilayer;

import android.content.Context;
import android.os.Build;
import android.telephony.TelephonyManager;

import androidx.annotation.NonNull;

import com.voltenetworkassistant.fivegcheck.capability.FiveGNetworkStepEvaluator;
import com.voltenetworkassistant.data.LiveReadings;
import com.voltenetworkassistant.fivegcheck.FiveGDetectionResult;
import com.voltenetworkassistant.fivegcheck.FiveGDetectionStatus;
import com.voltenetworkassistant.fivegcheck.FiveGNetworkMonitor;
import com.voltenetworkassistant.fivegcheck.FiveGTelephonyCompat;
import com.voltenetworkassistant.fivegcheck.hardware.FiveGHardwareApiReference;
import com.voltenetworkassistant.fivegcheck.hardware.FiveGHardwareEvidence;

import java.util.ArrayList;
import java.util.List;

/**
 * Stage 1 — live NR registration (strong radio evidence when positive; LTE now is not negative).
 *
 * <p>Does not read SIM eligibility or operator plan. Not used alone for {@code 4G_ONLY}.
 */
public final class FiveGHardwareStage1CurrentNr {

    private FiveGHardwareStage1CurrentNr() {
    }

    public static final class NrSnapshot {
        public final boolean nrRegistered;
        @NonNull public final String networkLabel;

        NrSnapshot(boolean nrRegistered, @NonNull String networkLabel) {
            this.nrRegistered = nrRegistered;
            this.networkLabel = networkLabel;
        }
    }

    @NonNull
    public static List<FiveGHardwareEvidence> collect(@NonNull Context context, boolean phoneGranted) {
        List<FiveGHardwareEvidence> out = new ArrayList<>();
        if (!phoneGranted) {
            out.add(
                    new FiveGHardwareEvidence(
                            "S1",
                            FiveGHardwareEvidence.Kind.RESTRICTED,
                            "Live NR check needs phone permission",
                            "TelephonyManager / ServiceState",
                            "Does not imply 4G-only hardware"));
            return out;
        }
        NrSnapshot snap = snapshot(context);
        if (snap.nrRegistered) {
            out.add(
                    new FiveGHardwareEvidence(
                            "S1",
                            FiveGHardwareEvidence.Kind.POSITIVE,
                            FiveGHardwareEvidence.Strength.STRONG,
                            "Device registered on 5G NR now (NSA/SA)",
                            "TelephonyDisplayInfo / ServiceState / data RAT",
                            snap.networkLabel,
                            FiveGHardwareApiReference.H1_FEATURE_TELEPHONY_NR,
                            true,
                            snap.networkLabel));
        } else {
            out.add(
                    new FiveGHardwareEvidence(
                            "S1",
                            FiveGHardwareEvidence.Kind.INCONCLUSIVE,
                            "Not on 5G NR right now",
                            "Live network",
                            "LTE now does not mean LTE-only phone — "
                                    + (snap.networkLabel.isEmpty() ? "unknown RAT" : snap.networkLabel)));
        }
        return out;
    }

    @NonNull
    public static NrSnapshot snapshot(@NonNull Context context) {
        Context app = context.getApplicationContext();
        if (!LiveReadings.phoneGranted(app)) {
            return new NrSnapshot(false, "");
        }
        TelephonyManager tm = telephony(app);
        if (tm == null) {
            return new NrSnapshot(false, "");
        }
        FiveGNetworkMonitor monitor = new FiveGNetworkMonitor();
        FiveGNetworkMonitor.Snapshot net = monitor.capture(app, tm);
        FiveGDetectionResult eval =
                FiveGNetworkStepEvaluator.evaluate(true, false, tm, net);
        boolean onNr = eval.status == FiveGDetectionStatus.CONFIRMED;
        String label =
                eval.displayValue != null
                        ? eval.displayValue
                        : net.dataNetworkLabel != null ? net.dataNetworkLabel : "";
        if (!onNr && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Integer nrState =
                    FiveGTelephonyCompat.readServiceNrState(readServiceState(tm));
            if (nrState != null
                    && nrState == FiveGTelephonyCompat.NR_STATE_CONNECTED) {
                onNr = true;
                label = "NR connected (ServiceState)";
            }
        }
        return new NrSnapshot(onNr, label == null ? "" : label);
    }

    @androidx.annotation.Nullable
    private static TelephonyManager telephony(Context context) {
        try {
            return (TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE);
        } catch (RuntimeException exception) {
            return null;
        }
    }

    @androidx.annotation.Nullable
    private static android.telephony.ServiceState readServiceState(TelephonyManager tm) {
        try {
            return tm.getServiceState();
        } catch (SecurityException exception) {
            return null;
        } catch (RuntimeException exception) {
            return null;
        }
    }
}