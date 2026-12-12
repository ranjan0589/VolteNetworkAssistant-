package com.voltenetworkassistant.fiveg;

import android.content.Context;
import android.os.Build;
import android.telephony.ServiceState;
import android.telephony.TelephonyCallback;
import android.telephony.TelephonyDisplayInfo;
import android.telephony.TelephonyManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;

/**
 * Reads current RAT / display override and can listen for {@link TelephonyDisplayInfo} updates (API 31+).
 */
public final class FiveGNetworkMonitor {

    public interface Listener {
        void onDisplayInfoChanged();
    }

    public static final class Snapshot {
        @Nullable public final String dataNetworkLabel;
        @Nullable public final String voiceNetworkLabel;
        @Nullable public final String displayOverrideLabel;
        @Nullable public final String nrStateLabel;
        @Nullable public final String registrationLabel;
        @Nullable public final Boolean roaming;

        Snapshot(
                @Nullable String dataNetworkLabel,
                @Nullable String voiceNetworkLabel,
                @Nullable String displayOverrideLabel,
                @Nullable String nrStateLabel,
                @Nullable String registrationLabel,
                @Nullable Boolean roaming) {
            this.dataNetworkLabel = dataNetworkLabel;
            this.voiceNetworkLabel = voiceNetworkLabel;
            this.displayOverrideLabel = displayOverrideLabel;
            this.nrStateLabel = nrStateLabel;
            this.registrationLabel = registrationLabel;
            this.roaming = roaming;
        }
    }

    /** Empty snapshot when telephony is unavailable (permission, airplane mode, or no service). */
    @NonNull
    public static Snapshot emptySnapshot() {
        return new Snapshot(null, null, null, null, null, null);
    }

    @Nullable
    private TelephonyCallback callback;
    @Nullable
    private TelephonyManager telephony;

    public Snapshot capture(Context context, TelephonyManager forSub) {
        Context app = context.getApplicationContext();
        TelephonyManager tm = forSub != null ? forSub : telephony(app);
        if (tm == null) {
            return new Snapshot(null, null, null, null, null, null);
        }
        String data = networkTypeLabel(safeDataNetworkType(tm));
        String voice = networkTypeLabel(safeVoiceNetworkType(tm));
        String displayOverride = null;
        String nrState = null;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            displayOverride = overrideLabel(FiveGTelephonyCompat.readTelephonyDisplayOverride(tm));
            nrState = nrStateLabel(FiveGTelephonyCompat.readServiceNrState(readServiceState(tm)));
        }
        ServiceState state = readServiceState(tm);
        return new Snapshot(
                data,
                voice,
                displayOverride,
                nrState,
                registrationLabel(state),
                readRoaming(state, tm));
    }

    public void start(Context context, @Nullable TelephonyManager forSub, Listener listener) {
        stop();
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || listener == null) {
            return;
        }
        telephony = forSub != null ? forSub : telephony(context.getApplicationContext());
        if (telephony == null) {
            return;
        }
        callback = new DisplayInfoCallback(listener);
        try {
            telephony.registerTelephonyCallback(
                    context.getApplicationContext().getMainExecutor(), callback);
        } catch (RuntimeException ignored) {
            callback = null;
        }
    }

    public void stop() {
        if (telephony != null && callback != null) {
            try {
                telephony.unregisterTelephonyCallback(callback);
            } catch (RuntimeException ignored) {
                // ignore
            }
        }
        callback = null;
        telephony = null;
    }

    @RequiresApi(api = Build.VERSION_CODES.S)
    private static final class DisplayInfoCallback extends TelephonyCallback
            implements TelephonyCallback.DisplayInfoListener {
        private final Listener listener;

        DisplayInfoCallback(Listener listener) {
            this.listener = listener;
        }

        @Override
        public void onDisplayInfoChanged(TelephonyDisplayInfo telephonyDisplayInfo) {
            listener.onDisplayInfoChanged();
        }
    }

    @Nullable
    private static TelephonyManager telephony(Context context) {
        try {
            return (TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE);
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private static int safeDataNetworkType(TelephonyManager tm) {
        try {
            return tm.getDataNetworkType();
        } catch (RuntimeException exception) {
            return TelephonyManager.NETWORK_TYPE_UNKNOWN;
        }
    }

    @SuppressWarnings("deprecation")
    private static int safeVoiceNetworkType(TelephonyManager tm) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                return tm.getVoiceNetworkType();
            }
            return tm.getNetworkType();
        } catch (RuntimeException exception) {
            return TelephonyManager.NETWORK_TYPE_UNKNOWN;
        }
    }

    @Nullable
    private static ServiceState readServiceState(TelephonyManager tm) {
        try {
            return tm.getServiceState();
        } catch (RuntimeException exception) {
            return null;
        }
    }

    @Nullable
    private static Boolean readRoaming(@Nullable ServiceState state, TelephonyManager tm) {
        if (state != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                return state.getRoaming();
            } catch (RuntimeException ignored) {
                // fall through
            }
        }
        try {
            return tm.isNetworkRoaming();
        } catch (RuntimeException exception) {
            return null;
        }
    }

    static String networkTypeLabel(int type) {
        switch (type) {
            case FiveGTelephonyCompat.NETWORK_TYPE_NR:
                return "5G NR";
            case TelephonyManager.NETWORK_TYPE_LTE:
                return "4G LTE";
            case TelephonyManager.NETWORK_TYPE_HSPAP:
            case TelephonyManager.NETWORK_TYPE_HSPA:
            case TelephonyManager.NETWORK_TYPE_HSDPA:
            case TelephonyManager.NETWORK_TYPE_HSUPA:
            case TelephonyManager.NETWORK_TYPE_UMTS:
                return "3G";
            case TelephonyManager.NETWORK_TYPE_EDGE:
            case TelephonyManager.NETWORK_TYPE_GPRS:
            case TelephonyManager.NETWORK_TYPE_CDMA:
            case TelephonyManager.NETWORK_TYPE_1xRTT:
            case TelephonyManager.NETWORK_TYPE_EVDO_0:
            case TelephonyManager.NETWORK_TYPE_EVDO_A:
            case TelephonyManager.NETWORK_TYPE_EVDO_B:
            case TelephonyManager.NETWORK_TYPE_EHRPD:
                return "2G / legacy";
            case TelephonyManager.NETWORK_TYPE_UNKNOWN:
            default:
                return "Unknown";
        }
    }

    @Nullable
    static String overrideLabel(@Nullable Integer override) {
        if (override == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return null;
        }
        if (override == FiveGTelephonyCompat.OVERRIDE_NETWORK_TYPE_NONE) {
            return "None (raw RAT shown)";
        }
        if (override == FiveGTelephonyCompat.OVERRIDE_NETWORK_TYPE_NR_NSA) {
            return "LTE display with 5G NSA";
        }
        if (override == FiveGTelephonyCompat.OVERRIDE_NETWORK_TYPE_NR_NSA_MMWAVE) {
            return "LTE display with 5G NSA (mmWave)";
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && override == FiveGTelephonyCompat.OVERRIDE_NETWORK_TYPE_NR_ADVANCED) {
            return "5G Advanced indication";
        }
        return "Display override (" + override + ")";
    }

    @Nullable
    static String nrStateLabel(@Nullable Integer nrState) {
        if (nrState == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return null;
        }
        switch (nrState) {
            case FiveGTelephonyCompat.NR_STATE_CONNECTED:
                return "NR connected";
            case FiveGTelephonyCompat.NR_STATE_NOT_RESTRICTED:
                return "NR not restricted";
            case FiveGTelephonyCompat.NR_STATE_RESTRICTED:
                return "NR restricted";
            case FiveGTelephonyCompat.NR_STATE_NONE:
            default:
                return "NR none";
        }
    }

    static String registrationLabel(@Nullable ServiceState state) {
        if (state == null) {
            return null;
        }
        try {
            int code = state.getState();
            switch (code) {
                case ServiceState.STATE_IN_SERVICE:
                    return "In service";
                case ServiceState.STATE_OUT_OF_SERVICE:
                    return "Out of service";
                case ServiceState.STATE_EMERGENCY_ONLY:
                    return "Emergency only";
                case ServiceState.STATE_POWER_OFF:
                    return "Radio off";
                default:
                    return "State " + code;
            }
        } catch (RuntimeException exception) {
            return null;
        }
    }
}