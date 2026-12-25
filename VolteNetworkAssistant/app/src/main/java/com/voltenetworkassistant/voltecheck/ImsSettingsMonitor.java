package com.voltenetworkassistant.voltecheck;

import android.content.Context;
import android.os.Build;
import android.telephony.SubscriptionManager;
import android.telephony.ims.ImsMmTelManager;
import android.telephony.ims.ImsReasonInfo;
import android.telephony.ims.RegistrationManager;
import android.telephony.ims.feature.MmTelFeature;

/** Observes privileged IMS registration and voice capability for the default voice SIM. */
final class ImsSettingsMonitor {
    private ImsMmTelManager manager;
    private RegistrationManager.RegistrationCallback registration;
    private ImsMmTelManager.CapabilityCallback capability;
    private boolean registrationAdded;
    private boolean capabilityAdded;
    private boolean active;

    /** Call on the main thread. Missing privileges leave the fields unknown. */
    void start(Context context, PhoneSettingsCheck.Snapshot snapshot, Runnable changed) {
        stop();
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return;
        int subId = SubscriptionManager.getDefaultVoiceSubscriptionId();
        if (!SubscriptionManager.isValidSubscriptionId(subId)
                || !PhoneSettingsCheck.canReadIms(context, subId)) return;
        try {
            manager = PhoneSettingsCheck.imsManager(context, subId);
            if (manager == null) return;
            active = true;
            registration = new RegistrationManager.RegistrationCallback() {
                @Override public void onRegistered(int transportType) {
                    if (active) { snapshot.imsRegistered = true; changed.run(); }
                }
                @Override public void onUnregistered(ImsReasonInfo info) {
                    if (active) { snapshot.imsRegistered = false; changed.run(); }
                }
                @Override public void onRegistering(int transportType) {
                    if (active) { snapshot.imsRegistered = false; changed.run(); }
                }
            };
            capability = new ImsMmTelManager.CapabilityCallback() {
                @Override public void onCapabilitiesStatusChanged(MmTelFeature.MmTelCapabilities caps) {
                    if (active) {
                        snapshot.voiceCapable = caps.isCapable(MmTelFeature.MmTelCapabilities.CAPABILITY_TYPE_VOICE);
                        changed.run();
                    }
                }
            };
            try {
                manager.registerImsRegistrationCallback(context.getMainExecutor(), registration);
                registrationAdded = true;
            } catch (Exception ignored) {
                // Registration may be unavailable on this device.
            }
            try {
                manager.registerMmTelCapabilityCallback(context.getMainExecutor(), capability);
                capabilityAdded = true;
            } catch (Exception ignored) {
                // Capability access may be unavailable independently of registration.
            }
        } catch (RuntimeException ignored) {
            active = false;
        }
    }

    /** Releases callbacks when the check is restarted or the screen is destroyed. */
    void stop() {
        active = false;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && manager != null) {
            if (registrationAdded) {
                try { manager.unregisterImsRegistrationCallback(registration); }
                catch (RuntimeException ignored) { }
            }
            if (capabilityAdded) {
                try { manager.unregisterMmTelCapabilityCallback(capability); }
                catch (RuntimeException ignored) { }
            }
        }
        registrationAdded = false;
        capabilityAdded = false;
        manager = null;
        registration = null;
        capability = null;
    }
}
