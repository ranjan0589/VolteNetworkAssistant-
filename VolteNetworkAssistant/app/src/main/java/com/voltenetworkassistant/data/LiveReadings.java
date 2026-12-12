package com.voltenetworkassistant.data;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.provider.Settings;
import android.telephony.CarrierConfigManager;
import android.telephony.ServiceState;
import android.telephony.SubscriptionInfo;
import android.telephony.SubscriptionManager;
import android.telephony.TelephonyManager;

import com.voltenetworkassistant.R;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Live device, SIM and network readings. Phone number, IMSI, ICCID and IMEI are never read.
 * A value Android does not expose is returned as null so the screen shows Unknown.
 */
public final class LiveReadings {
    private LiveReadings() {
    }

    public static boolean phoneGranted(Context context) {
        return context.checkSelfPermission(Manifest.permission.READ_PHONE_STATE)
                == PackageManager.PERMISSION_GRANTED;
    }

    public static List<DetailSection> device(Context context) {
        return Arrays.asList(DetailSection.of(
                row(context, R.string.label_device_model, text(Build.MODEL)),
                row(context, R.string.label_manufacturer, displayName(Build.MANUFACTURER)),
                row(context, R.string.label_brand, displayName(Build.BRAND)),
                row(context, R.string.label_android_version, text(Build.VERSION.RELEASE)),
                row(context, R.string.label_sdk, Integer.toString(Build.VERSION.SDK_INT)),
                row(context, R.string.label_device_name, deviceName(context)),
                row(context, R.string.label_build, text(Build.DISPLAY)),
                row(context, R.string.label_hardware, text(Build.HARDWARE))
        ));
    }

    /** "Identity" card for the VoLTE check screen. Every row is read live from this phone. */
    public static DetailSection deviceIdentity(Context context) {
        Context app = context.getApplicationContext();
        return DetailSection.titled(
                app.getString(R.string.identity_title),
                row(app, R.string.identity_label_device_name, deviceName(app)),
                row(app, R.string.identity_label_brand, displayName(Build.BRAND)),
                row(app, R.string.identity_label_model, text(Build.MODEL)),
                row(app, R.string.identity_label_manufacturer, displayName(Build.MANUFACTURER)),
                row(app, R.string.identity_label_region, regionLabel(app)),
                row(app, R.string.identity_label_code_name, text(Build.DEVICE)),
                row(app, R.string.identity_label_product, text(Build.PRODUCT)));
    }

    /** e.g. "United Kingdom (GB)": phone region setting, then SIM, then network country. */
    private static String regionLabel(Context context) {
        String iso = text(Locale.getDefault().getCountry());
        if (iso == null) {
            TelephonyManager telephony = telephony(context);
            if (telephony != null) {
                iso = text(telephony.getSimCountryIso());
                if (iso == null) {
                    iso = text(telephony.getNetworkCountryIso());
                }
            }
        }
        if (iso == null) {
            return null;
        }
        String code = iso.toUpperCase(Locale.ROOT);
        String name = countryName(iso);
        if (name == null || name.equalsIgnoreCase(code)) {
            return code;
        }
        return name + " (" + code + ")";
    }

    public static List<DetailSection> sim(Context context) {
        int modems = modemCount(context);
        if (!phoneGranted(context)) {
            return unknownSim(context, modems);
        }
        try {
            return readSim(context, modems);
        } catch (SecurityException exception) {
            return unknownSim(context, modems);
        }
    }

    /**
     * Compact SIM + operator card: default / first active SIM only.
     */
    public static SimOperatorInfo simOperatorInfo(Context context) {
        Context app = context.getApplicationContext();
        if (!phoneGranted(app)) {
            return null;
        }
        try {
            return readSimOperatorInfo(app);
        } catch (SecurityException exception) {
            return null;
        } catch (RuntimeException exception) {
            return null;
        }
    }

    public static List<DetailSection> network(Context context) {
        try {
            return buildVolte(context.getApplicationContext());
        } catch (Exception exception) {
            return networkFallback(context);
        }
    }

    /**
     * Full animated-check report: device support, phone settings, and per-SIM slot info.
     */
    public static List<DetailSection> fullVolteReport(Context context) {
        try {
            return buildFullVolteReport(context.getApplicationContext());
        } catch (Exception exception) {
            return networkFallback(context);
        }
    }

    /**
     * Single entry for the VoLTE Check screen: three booleans for UI steps + extra hardware/software flags.
     * Values are live from telephony; {@code null} means Unknown. Documented in {@code docs/VOLTE_LIVE_CHECK.md}.
     */
    public static CheckOutcomes checkOutcomes(Context context) {
        try {
            Context app = context.getApplicationContext();
            boolean cellular = hasCellular(app);
            TelephonyManager telephony = telephony(app);
            Boolean voice = safeVoiceCapable(telephony);
            Boolean ims = imsFeature(app);
            Boolean capability = volteCapability(cellular, voice, ims, app, telephony);
            Boolean hardwareOk = cellular && !Boolean.FALSE.equals(voice);
            Boolean softwareOk = softwareCompatible(ims, capability);
            Boolean settingsOk = phoneSettingsSupport(app, telephony, ims, capability);
            Boolean simNetworkOk = simNetworkSupport(app);
            Boolean deviceOk = deviceVolteSupported(cellular, voice, ims, capability, softwareOk);
            return new CheckOutcomes(deviceOk, simNetworkOk, settingsOk, hardwareOk, softwareOk);
        } catch (Exception exception) {
            return new CheckOutcomes(null, null, null, null, null);
        }
    }

    public static final class CheckOutcomes {
        /** Step 1: cellular + voice + IMS/carrier capability ({@link #deviceVolteSupported}). */
        public final Boolean deviceSupported;
        /** Step 2: active SIM ready, on network, carrier/IMS VoLTE signals ({@link #simNetworkSupport}). */
        public final Boolean simNetworkSupported;
        /**
         * Step 3 (UI: "Phone settings"): network registered + positive VoLTE/IMS/carrier signals —
         * not the Enhanced 4G toggle in Settings ({@link #phoneSettingsSupport}).
         */
        public final Boolean phoneSettingsSupported;
        public final Boolean hardwareOk;
        public final Boolean softwareOk;

        public CheckOutcomes(
                Boolean deviceSupported,
                Boolean simNetworkSupported,
                Boolean phoneSettingsSupported,
                Boolean hardwareOk,
                Boolean softwareOk) {
            this.deviceSupported = deviceSupported;
            this.simNetworkSupported = simNetworkSupported;
            this.phoneSettingsSupported = phoneSettingsSupported;
            this.hardwareOk = hardwareOk;
            this.softwareOk = softwareOk;
        }
    }

    /** Step 3 signal: ready SIM, registered network, IMS/capability/carrier — see docs/VOLTE_LIVE_CHECK.md. */
    private static Boolean phoneSettingsSupport(
            Context context,
            TelephonyManager telephony,
            Boolean ims,
            Boolean capability) {
        if (airplaneModeOn(context)) {
            return false;
        }
        if (!phoneGranted(context)) {
            return null;
        }
        TelephonyManager active = activeSimTelephony(context);
        if (active == null) {
            return null;
        }
        if (safeSimState(telephony(context), pickActiveSlot(context)) != TelephonyManager.SIM_STATE_READY) {
            return false;
        }
        ServiceState serviceState = serviceState(active);
        if (radioBlockedForVolte(serviceState)) {
            return false;
        }
        if (!networkRegisteredForVolte(serviceState, active)) {
            return false;
        }
        if (Boolean.FALSE.equals(capability) && Boolean.FALSE.equals(ims)) {
            return false;
        }
        if (Boolean.TRUE.equals(ims) || Boolean.TRUE.equals(capability)) {
            return true;
        }
        Boolean carrier = carrierFlag(
                context, active, CarrierConfigManager.KEY_CARRIER_VOLTE_AVAILABLE_BOOL);
        if (Boolean.TRUE.equals(carrier)) {
            return true;
        }
        if (Boolean.FALSE.equals(carrier)) {
            return false;
        }
        return null;
    }

    private static int pickActiveSlot(Context context) {
        TelephonyManager base = telephony(context);
        if (base == null) {
            return 0;
        }
        return pickDisplaySimSlot(modemCount(context), subscriptionsBySlot(context), base);
    }

    /** Step 1: phone has cellular, voice, and VoLTE-capable software/carrier/IMS signals. */
    private static Boolean deviceVolteSupported(
            boolean cellular,
            Boolean voice,
            Boolean ims,
            Boolean capability,
            Boolean softwareOk) {
        if (!cellular) {
            return false;
        }
        if (Boolean.FALSE.equals(voice)) {
            return false;
        }
        if (Boolean.FALSE.equals(softwareOk)) {
            return false;
        }
        if (Boolean.FALSE.equals(capability) && Boolean.FALSE.equals(ims)) {
            return false;
        }
        if (Boolean.TRUE.equals(capability)) {
            return true;
        }
        if (Boolean.TRUE.equals(ims)) {
            return true;
        }
        if (Boolean.FALSE.equals(capability)) {
            return false;
        }
        if (Boolean.FALSE.equals(ims)) {
            return false;
        }
        return null;
    }

    private static TelephonyManager activeSimTelephony(Context context) {
        TelephonyManager base = telephony(context);
        if (base == null) {
            return null;
        }
        int modems = modemCount(context);
        Map<Integer, SubscriptionInfo> bySlot = subscriptionsBySlot(context);
        int slot = pickDisplaySimSlot(modems, bySlot, base);
        SubscriptionInfo info = bySlot.get(slot);
        TelephonyManager sim = info == null
                ? (slot == 0 ? base : null)
                : forSubscription(base, info.getSubscriptionId());
        return sim != null ? sim : base;
    }

    /** Step 2 gate: permission, no airplane mode, then {@link #simNetworkVolteReady}. */
    private static Boolean simNetworkSupport(Context context) {
        if (!phoneGranted(context)) {
            return null;
        }
        if (airplaneModeOn(context)) {
            return false;
        }
        return simNetworkVolteReady(context);
    }

    /**
     * True only when the active SIM is on a live mobile network and carrier VoLTE signals look OK.
     * A ready SIM alone (or cached operator name in airplane mode) is not enough.
     */
    private static Boolean simNetworkVolteReady(Context context) {
        try {
            if (!hasCellular(context)) {
                return false;
            }
            TelephonyManager base = telephony(context);
            if (base == null) {
                return null;
            }
            int modems = modemCount(context);
            Map<Integer, SubscriptionInfo> bySlot = subscriptionsBySlot(context);
            int slot = pickDisplaySimSlot(modems, bySlot, base);
            int simState = safeSimState(base, slot);
            if (simState != TelephonyManager.SIM_STATE_READY) {
                return false;
            }
            SubscriptionInfo info = bySlot.get(slot);
            TelephonyManager simTelephony = info == null
                    ? (slot == 0 ? base : null)
                    : forSubscription(base, info.getSubscriptionId());
            if (simTelephony == null) {
                simTelephony = base;
            }
            ServiceState serviceState = serviceState(simTelephony);
            if (radioBlockedForVolte(serviceState)) {
                return false;
            }
            if (!networkRegisteredForVolte(serviceState, simTelephony)) {
                return false;
            }

            Boolean ims = imsFeature(context);
            Boolean voice = safeVoiceCapable(base);
            Boolean capability = volteCapability(true, voice, ims, context, simTelephony);
            Boolean carrierAvailable = carrierFlag(
                    context, simTelephony, CarrierConfigManager.KEY_CARRIER_VOLTE_AVAILABLE_BOOL);
            if (Boolean.FALSE.equals(carrierAvailable) && !Boolean.TRUE.equals(ims)) {
                return false;
            }
            if (Boolean.TRUE.equals(carrierAvailable)
                    || Boolean.TRUE.equals(ims)
                    || Boolean.TRUE.equals(capability)) {
                return true;
            }

            Verdict volte = volteAvailability(context, simTelephony, simState, serviceState);
            if (volte.badge == StatusBadge.AVAILABLE) {
                return true;
            }
            if ("Not supported by carrier".equals(volte.value)) {
                return false;
            }
            if ("Radio off".equals(volte.value) || "Emergency calls only".equals(volte.value)) {
                return false;
            }
            // "Not provisioned" is unreliable on many phones — use live network + device signals instead.
            if (isLteOrBetterNetwork(networkType(simTelephony))
                    && (Boolean.TRUE.equals(capability) || Boolean.TRUE.equals(ims))) {
                return true;
            }
            return null;
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private static boolean radioBlockedForVolte(ServiceState serviceState) {
        Integer code = serviceCode(serviceState);
        return code != null
                && (code == ServiceState.STATE_POWER_OFF
                || code == ServiceState.STATE_EMERGENCY_ONLY);
    }

    private static boolean networkRegisteredForVolte(ServiceState serviceState, TelephonyManager telephony) {
        if (radioBlockedForVolte(serviceState)) {
            return false;
        }
        Integer code = serviceCode(serviceState);
        if (code != null && code == ServiceState.STATE_IN_SERVICE) {
            return true;
        }
        int data = dataState(telephony);
        if (data == TelephonyManager.DATA_CONNECTED || data == TelephonyManager.DATA_CONNECTING) {
            return true;
        }
        if (isLteOrBetterNetwork(networkType(telephony))) {
            return true;
        }
        if (code != null && code == ServiceState.STATE_OUT_OF_SERVICE) {
            return false;
        }
        return text(operatorName(telephony)) != null && networkType(telephony) != null;
    }

    private static boolean isLteOrBetterNetwork(String type) {
        if (type == null) {
            return false;
        }
        String normalized = type.toUpperCase(Locale.ROOT);
        return normalized.contains("LTE")
                || normalized.contains("5G")
                || normalized.contains("NR")
                || normalized.contains("IWLAN");
    }

    private static boolean airplaneModeOn(Context context) {
        try {
            return Settings.Global.getInt(
                    context.getContentResolver(),
                    Settings.Global.AIRPLANE_MODE_ON,
                    0) != 0;
        } catch (RuntimeException exception) {
            return false;
        }
    }

    @SuppressWarnings("deprecation")
    private static List<DetailSection> buildFullVolteReport(Context context) {
        List<DetailSection> sections = new ArrayList<>();
        boolean cellular = hasCellular(context);
        TelephonyManager telephony = telephony(context);
        Boolean voice = safeVoiceCapable(telephony);
        Boolean ims = imsFeature(context);
        Boolean capability = volteCapability(cellular, voice, ims, context, telephony);
        Boolean settingsOk = phoneSettingsSupport(context, telephony, ims, capability);

        sections.add(DetailSection.titled(
                context.getString(R.string.check_device_title),
                status(context, R.string.label_mobile_volte_support, yesNoUnknown(capability), supportBadge(capability)),
                row(context, R.string.label_manufacturer_model, manufacturerModel()),
                row(context, R.string.label_android_build, androidBuild()),
                row(context, R.string.label_cellular_hardware, cellular ? "Present" : "Not present"),
                yesNo(context, R.string.label_voice_capable, voice),
                yesNoFeature(context, ims),
                status(context, R.string.label_volte_capability, supportLabel(capability), supportBadge(capability))
        ));

        sections.add(DetailSection.titled(
                context.getString(R.string.section_phone_settings),
                status(context, R.string.label_volte_setting_signal, yesNoUnknown(settingsOk), supportBadge(settingsOk)),
                yesNoFeature(context, ims),
                status(context, R.string.label_carrier_volte,
                        supportText(carrierFlag(context, telephony, CarrierConfigManager.KEY_CARRIER_VOLTE_AVAILABLE_BOOL),
                                "Supported by carrier", "Not supported by carrier"),
                        supportBadge(carrierFlag(context, telephony, CarrierConfigManager.KEY_CARRIER_VOLTE_AVAILABLE_BOOL))),
                status(context, R.string.label_volte_provisioning,
                        supportText(carrierFlag(context, telephony, CarrierConfigManager.KEY_CARRIER_VOLTE_PROVISIONED_BOOL),
                                "Provisioned", "Not provisioned"),
                        supportBadge(carrierFlag(context, telephony, CarrierConfigManager.KEY_CARRIER_VOLTE_PROVISIONED_BOOL)))
        ));

        if (!phoneGranted(context)) {
            sections.add(DetailSection.titled(
                    context.getString(R.string.check_sim_network_title),
                    status(context, R.string.label_sim_slot, null, StatusBadge.UNKNOWN),
                    row(context, R.string.label_sim_operator, null),
                    row(context, R.string.label_network_operator, null),
                    row(context, R.string.label_network_type, null)
            ));
            return sections;
        }

        int modems = modemCount(context);
        Map<Integer, SubscriptionInfo> bySlot = subscriptionsBySlot(context);
        sections.add(DetailSection.of(row(
                context,
                R.string.label_dual_sim,
                modems >= 2 ? "Available" : "Unavailable")));

        TelephonyManager base = telephony;
        for (int slot = 0; slot < modems; slot++) {
            SubscriptionInfo info = bySlot.get(slot);
            int simState = safeSimState(base, slot);
            TelephonyManager simTelephony = info == null
                    ? (slot == 0 ? base : null)
                    : forSubscription(base, info.getSubscriptionId());
            if (simTelephony == null && simState == TelephonyManager.SIM_STATE_ABSENT) {
                sections.add(DetailSection.titled(
                        context.getString(R.string.section_sim_n, slot + 1),
                        row(context, R.string.label_sim_slot, "SIM " + (slot + 1)),
                        row(context, R.string.label_sim_state, simStateLabel(simState)),
                        row(context, R.string.label_sim_operator, null),
                        row(context, R.string.label_network_operator, null),
                        row(context, R.string.label_network_type, null)
                ));
                continue;
            }
            if (simTelephony == null) {
                simTelephony = base;
            }
            ServiceState serviceState = serviceState(simTelephony);
            Boolean roaming = roaming(simTelephony, serviceState);
            sections.add(DetailSection.titled(
                    context.getString(R.string.section_sim_n, slot + 1),
                    row(context, R.string.label_sim_slot, "SIM " + (slot + 1)),
                    row(context, R.string.label_sim_operator, simOperator(simTelephony, info)),
                    row(context, R.string.label_network_operator, operatorName(simTelephony)),
                    row(context, R.string.label_network_type, networkType(simTelephony)),
                    row(context, R.string.label_sim_state, simStateLabel(simState)),
                    row(context, R.string.label_sim_country, simCountry(simTelephony, info)),
                    row(context, R.string.label_sim_ready, readyLabel(simState)),
                    status(context, R.string.label_network_connection, connectionLabel(serviceState), connectionBadge(serviceState)),
                    status(context, R.string.label_data_connection, dataLabel(simTelephony), dataBadge(simTelephony)),
                    status(context, R.string.label_roaming, roamingLabel(roaming), roamingBadge(roaming)),
                    row(context, R.string.label_network_country, networkCountry(simTelephony)),
                    status(context, R.string.label_volte_capability, supportLabel(capability), supportBadge(capability)),
                    status(context, R.string.label_volte_availability,
                            volteAvailability(context, simTelephony, simState, serviceState).value,
                            volteAvailability(context, simTelephony, simState, serviceState).badge)
            ));
        }
        return sections;
    }

    public static List<DetailSection> networkFallback(Context context) {
        return Arrays.asList(unknownNetwork(context));
    }

    /**
     * Device-only VoLTE support answers. No phone permission is required.
     * focus: support | capability | compatibility
     */
    public static List<DetailSection> deviceVolteSupport(Context context, String focus) {
        try {
            return buildDeviceVolteSupport(context.getApplicationContext(), focus);
        } catch (Exception exception) {
            return deviceVolteSupportFallback(context, focus);
        }
    }

    public static VolteSupportSummary deviceVolteSupportSummary(Context context, String focus) {
        try {
            return buildDeviceVolteSupportSummary(context.getApplicationContext(), focus);
        } catch (Exception exception) {
            return unknownSummary(context, focus);
        }
    }

    private static VolteSupportSummary unknownSummary(Context context, String focus) {
        String selected = focus == null ? "support" : focus;
        String question;
        if ("capability".equals(selected)) {
            question = context.getString(R.string.option_volte_capability_description);
        } else if ("compatibility".equals(selected)) {
            question = context.getString(R.string.option_volte_compatibility_description);
        } else {
            question = context.getString(R.string.option_volte_support_description);
        }
        return new VolteSupportSummary(
                question,
                context.getString(R.string.badge_unknown),
                context.getString(R.string.result_msg_unknown),
                manufacturerModel(),
                androidBuild(),
                StatusBadge.UNKNOWN,
                null,
                null,
                null,
                false,
                null,
                null);
    }

    private static VolteSupportSummary buildDeviceVolteSupportSummary(Context context, String focus) {
        boolean cellular = hasCellular(context);
        TelephonyManager telephony = telephony(context);
        Boolean voice = safeVoiceCapable(telephony);
        Boolean ims = imsFeature(context);
        Boolean capability = volteCapability(cellular, voice, ims, context, telephony);
        Boolean hardwareOk = cellular && !Boolean.FALSE.equals(voice);
        Boolean softwareOk = softwareCompatible(ims, capability);
        Boolean overall = overallCompatible(hardwareOk, softwareOk, capability);
        String selected = focus == null ? "support" : focus;
        String device = manufacturerModel();
        String build = androidBuild();

        if ("capability".equals(selected)) {
            return new VolteSupportSummary(
                    context.getString(R.string.option_volte_capability_description),
                    displayOrUnknown(context, yesNoUnknown(capability)),
                    Boolean.TRUE.equals(capability)
                            ? context.getString(R.string.result_msg_capability_yes)
                            : Boolean.FALSE.equals(capability)
                            ? context.getString(R.string.result_msg_capability_no)
                            : context.getString(R.string.result_msg_unknown),
                    device,
                    build,
                    supportBadge(capability),
                    hardwareOk,
                    softwareOk,
                    capability,
                    cellular,
                    voice,
                    ims);
        }
        if ("compatibility".equals(selected)) {
            return new VolteSupportSummary(
                    context.getString(R.string.option_volte_compatibility_description),
                    displayOrUnknown(context, compatibilityLabel(overall)),
                    Boolean.TRUE.equals(overall)
                            ? context.getString(R.string.result_msg_compat_yes)
                            : Boolean.FALSE.equals(overall)
                            ? context.getString(R.string.result_msg_compat_no)
                            : context.getString(R.string.result_msg_unknown),
                    device,
                    build,
                    supportBadge(overall),
                    hardwareOk,
                    softwareOk,
                    capability,
                    cellular,
                    voice,
                    ims);
        }
        return new VolteSupportSummary(
                context.getString(R.string.option_volte_support_description),
                displayOrUnknown(context, yesNoUnknown(capability)),
                Boolean.TRUE.equals(capability)
                        ? context.getString(R.string.result_msg_yes)
                        : Boolean.FALSE.equals(capability)
                        ? context.getString(R.string.result_msg_no)
                        : context.getString(R.string.result_msg_unknown),
                device,
                build,
                supportBadge(capability),
                hardwareOk,
                softwareOk,
                capability,
                cellular,
                voice,
                ims);
    }

    private static String displayOrUnknown(Context context, String value) {
        if (value == null || value.trim().isEmpty()) {
            return context.getString(R.string.badge_unknown);
        }
        return value;
    }

    public static List<DetailSection> deviceVolteSupportFallback(Context context, String focus) {
        String selected = focus == null ? "support" : focus;
        if ("capability".equals(selected)) {
            return Arrays.asList(DetailSection.titled(
                    context.getString(R.string.section_volte_capability),
                    status(context, R.string.label_device_volte_capability, null, StatusBadge.UNKNOWN)
            ));
        }
        if ("compatibility".equals(selected)) {
            return Arrays.asList(DetailSection.titled(
                    context.getString(R.string.section_hw_sw_compatibility),
                    status(context, R.string.label_overall_compatibility, null, StatusBadge.UNKNOWN)
            ));
        }
        return Arrays.asList(DetailSection.titled(
                context.getString(R.string.section_mobile_volte_support),
                status(context, R.string.label_mobile_volte_support, null, StatusBadge.UNKNOWN)
        ));
    }

    private static List<DetailSection> buildDeviceVolteSupport(Context context, String focus) {
        boolean cellular = hasCellular(context);
        TelephonyManager telephony = telephony(context);
        Boolean voice = safeVoiceCapable(telephony);
        Boolean ims = imsFeature(context);
        Boolean capability = volteCapability(cellular, voice, ims, context, telephony);
        Boolean hardwareOk = cellular && !Boolean.FALSE.equals(voice);
        Boolean softwareOk = softwareCompatible(ims, capability);
        Boolean overall = overallCompatible(hardwareOk, softwareOk, capability);

        String selected = focus == null ? "support" : focus;
        if ("capability".equals(selected)) {
            return Arrays.asList(DetailSection.titled(
                    context.getString(R.string.section_volte_capability),
                    status(context, R.string.label_device_volte_capability,
                            yesNoUnknown(capability), supportBadge(capability)),
                    row(context, R.string.label_cellular_hardware, cellular ? "Present" : "Not present"),
                    yesNo(context, R.string.label_voice_capable, voice),
                    yesNoFeature(context, ims),
                    status(context, R.string.label_volte_capability, supportLabel(capability), supportBadge(capability))
            ));
        }
        if ("compatibility".equals(selected)) {
            return Arrays.asList(DetailSection.titled(
                    context.getString(R.string.section_hw_sw_compatibility),
                    status(context, R.string.label_overall_compatibility,
                            compatibilityLabel(overall), compatibilityBadge(overall)),
                    status(context, R.string.label_hw_compatibility,
                            hardwareLabel(hardwareOk), supportBadge(hardwareOk)),
                    status(context, R.string.label_sw_compatibility,
                            softwareLabel(softwareOk), supportBadge(softwareOk)),
                    row(context, R.string.label_manufacturer_model, manufacturerModel()),
                    row(context, R.string.label_android_build, androidBuild()),
                    row(context, R.string.label_cellular_hardware, cellular ? "Present" : "Not present"),
                    yesNoFeature(context, ims)
            ));
        }
        return Arrays.asList(DetailSection.titled(
                context.getString(R.string.section_mobile_volte_support),
                status(context, R.string.label_mobile_volte_support,
                        yesNoUnknown(capability), supportBadge(capability)),
                status(context, R.string.label_device_volte_capability,
                        yesNoUnknown(capability), supportBadge(capability)),
                status(context, R.string.label_overall_compatibility,
                        compatibilityLabel(overall), compatibilityBadge(overall)),
                row(context, R.string.label_manufacturer_model, manufacturerModel()),
                row(context, R.string.label_android_build, androidBuild()),
                row(context, R.string.label_cellular_hardware, cellular ? "Present" : "Not present"),
                yesNo(context, R.string.label_voice_capable, voice),
                yesNoFeature(context, ims)
        ));
    }

    /** Device software stack: IMS and/or carrier VoLTE capability flags agree. */
    private static Boolean softwareCompatible(Boolean ims, Boolean capability) {
        if (Boolean.TRUE.equals(ims) || Boolean.TRUE.equals(capability)) {
            return true;
        }
        if (Boolean.FALSE.equals(ims) && Boolean.FALSE.equals(capability)) {
            return false;
        }
        if (ims != null) {
            return ims;
        }
        return capability;
    }

    private static Boolean overallCompatible(Boolean hardwareOk, Boolean softwareOk, Boolean capability) {
        if (Boolean.FALSE.equals(hardwareOk)) {
            return false;
        }
        if (Boolean.TRUE.equals(capability)) {
            return true;
        }
        if (Boolean.TRUE.equals(hardwareOk) && Boolean.TRUE.equals(softwareOk)) {
            return true;
        }
        if (Boolean.FALSE.equals(softwareOk) && Boolean.FALSE.equals(capability)) {
            return false;
        }
        if (hardwareOk != null && softwareOk != null && hardwareOk && softwareOk) {
            return true;
        }
        return capability;
    }

    private static String manufacturerModel() {
        String manufacturer = displayName(Build.MANUFACTURER);
        String model = text(Build.MODEL);
        if (manufacturer == null && model == null) {
            return null;
        }
        if (manufacturer == null) {
            return model;
        }
        if (model == null) {
            return manufacturer;
        }
        return manufacturer + " / " + model;
    }

    private static String androidBuild() {
        String release = text(Build.VERSION.RELEASE);
        String display = text(Build.DISPLAY);
        if (release == null && display == null) {
            return null;
        }
        if (release == null) {
            return display;
        }
        if (display == null) {
            return "Android " + release;
        }
        return "Android " + release + " / " + display;
    }

    private static String yesNoUnknown(Boolean value) {
        if (value == null) {
            return null;
        }
        return value ? "Yes" : "No";
    }

    private static String hardwareLabel(Boolean value) {
        if (value == null) {
            return null;
        }
        return value ? "Compatible" : "Not compatible";
    }

    private static String softwareLabel(Boolean value) {
        if (value == null) {
            return null;
        }
        return value ? "Compatible" : "Not compatible";
    }

    private static String compatibilityLabel(Boolean value) {
        if (value == null) {
            return null;
        }
        return value ? "Compatible" : "Not compatible";
    }

    private static StatusBadge compatibilityBadge(Boolean value) {
        return supportBadge(value);
    }

    private static SimOperatorInfo readSimOperatorInfo(Context context) {
        TelephonyManager base = telephony(context);
        int modems = modemCount(context);
        Map<Integer, SubscriptionInfo> bySlot = subscriptionsBySlot(context);
        int slot = pickDisplaySimSlot(modems, bySlot, base);
        SubscriptionInfo info = bySlot.get(slot);
        TelephonyManager simTelephony = info == null || base == null
                ? base
                : base.createForSubscriptionId(info.getSubscriptionId());
        if (simTelephony == null) {
            simTelephony = base;
        }
        return new SimOperatorInfo("SIM " + (slot + 1), simOperator(simTelephony, info));
    }

    private static int pickDisplaySimSlot(
            int modems,
            Map<Integer, SubscriptionInfo> bySlot,
            TelephonyManager base) {
        int defaultSub = SubscriptionManager.getDefaultDataSubscriptionId();
        if (defaultSub != SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
            for (int slot = 0; slot < modems; slot++) {
                SubscriptionInfo info = bySlot.get(slot);
                if (info != null && info.getSubscriptionId() == defaultSub) {
                    return slot;
                }
            }
        }
        for (int slot = 0; slot < modems; slot++) {
            if (safeSimState(base, slot) == TelephonyManager.SIM_STATE_READY) {
                return slot;
            }
        }
        return 0;
    }

    private static List<DetailSection> readSim(Context context, int modems) {
        TelephonyManager telephony = telephony(context);
        Map<Integer, SubscriptionInfo> bySlot = subscriptionsBySlot(context);
        List<DetailSection> sections = new ArrayList<>();
        sections.add(DetailSection.of(row(
                context,
                R.string.label_dual_sim,
                modems >= 2 ? "Available" : "Unavailable")));
        for (int slot = 0; slot < modems; slot++) {
            SubscriptionInfo info = bySlot.get(slot);
            TelephonyManager simTelephony = info == null || telephony == null
                    ? telephony
                    : telephony.createForSubscriptionId(info.getSubscriptionId());
            int simState = telephony == null
                    ? TelephonyManager.SIM_STATE_UNKNOWN
                    : telephony.getSimState(slot);
            sections.add(DetailSection.titled(
                    context.getString(R.string.section_sim_n, slot + 1),
                    row(context, R.string.label_sim_operator, simOperator(simTelephony, info)),
                    row(context, R.string.label_sim_country, simCountry(simTelephony, info)),
                    row(context, R.string.label_sim_state, simStateLabel(simState)),
                    row(context, R.string.label_sim_slot, "SIM " + (slot + 1)),
                    row(context, R.string.label_network_operator, operatorName(simTelephony)),
                    row(context, R.string.label_mobile_network_type, networkType(simTelephony)),
                    row(context, R.string.label_sim_ready, readyLabel(simState))
            ));
        }
        return sections;
    }

    private static List<DetailSection> buildVolte(Context context) {
        List<DetailSection> sections = new ArrayList<>();
        boolean cellular = hasCellular(context);
        Boolean voice = safeVoiceCapable(telephony(context));
        Boolean ims = imsFeature(context);
        Boolean capability = volteCapability(cellular, voice, ims, context, telephony(context));
        sections.add(DetailSection.titled(
                context.getString(R.string.section_device_volte),
                row(context, R.string.label_cellular_hardware, cellular ? "Present" : "Not present"),
                yesNo(context, R.string.label_voice_capable, voice),
                yesNoFeature(context, ims),
                status(context, R.string.label_volte_capability, supportLabel(capability), supportBadge(capability))
        ));
        if (!cellular) {
            sections.add(slotSection(context, 1, noRadioRows(context, capability)));
            return sections;
        }
        int modems = modemCount(context);
        Map<Integer, SubscriptionInfo> bySlot = phoneGranted(context)
                ? subscriptionsBySlot(context)
                : new HashMap<Integer, SubscriptionInfo>();
        TelephonyManager base = telephony(context);
        for (int slot = 0; slot < modems; slot++) {
            sections.add(simVolteSection(context, slot, base, bySlot.get(slot), capability));
        }
        return sections;
    }

    private static DetailSection simVolteSection(
            Context context,
            int slot,
            TelephonyManager base,
            SubscriptionInfo info,
            Boolean capability) {
        if (!phoneGranted(context)) {
            return slotSection(context, slot + 1, permissionRows(context, capability));
        }
        int simState = safeSimState(base, slot);
        if (simState == TelephonyManager.SIM_STATE_ABSENT) {
            return slotSection(context, slot + 1, absentRows(context, simState, capability));
        }
        TelephonyManager simTelephony = info == null ? null : forSubscription(base, info.getSubscriptionId());
        if (simTelephony == null && (info != null || slot == 0)) {
            simTelephony = base;
        }
        if (simTelephony == null) {
            return slotSection(context, slot + 1, absentRows(context, simState, capability));
        }
        ServiceState serviceState = serviceState(simTelephony);
        Boolean roaming = roaming(simTelephony, serviceState);
        Verdict availability = volteAvailability(context, simTelephony, simState, serviceState);
        return slotSection(context, slot + 1, Arrays.asList(
                row(context, R.string.label_sim_state, simStateLabel(simState)),
                row(context, R.string.label_network_operator, operatorName(simTelephony)),
                row(context, R.string.label_network_type, networkType(simTelephony)),
                status(context, R.string.label_network_connection, connectionLabel(serviceState), connectionBadge(serviceState)),
                status(context, R.string.label_data_connection, dataLabel(simTelephony), dataBadge(simTelephony)),
                status(context, R.string.label_roaming, roamingLabel(roaming), roamingBadge(roaming)),
                row(context, R.string.label_network_country, networkCountry(simTelephony)),
                status(context, R.string.label_network_availability, availabilityLabel(serviceState), connectionBadge(serviceState)),
                status(context, R.string.label_carrier_volte, carrierSupportLabel(context, simTelephony), carrierSupportBadge(context, simTelephony)),
                status(context, R.string.label_volte_provisioning, provisioningLabel(context, simTelephony), provisioningBadge(context, simTelephony)),
                status(context, R.string.label_volte_capability, supportLabel(capability), supportBadge(capability)),
                status(context, R.string.label_volte_availability, availability.value, availability.badge)
        ));
    }

    private static DetailSection slotSection(Context context, int slotNumber, List<DetailRow> rows) {
        return new DetailSection(context.getString(R.string.section_sim_n, slotNumber), rows);
    }

    private static List<DetailRow> noRadioRows(Context context, Boolean capability) {
        return Arrays.asList(
                status(context, R.string.label_network_availability, "No cellular radio", StatusBadge.UNAVAILABLE),
                status(context, R.string.label_volte_capability, supportLabel(capability), supportBadge(capability)),
                status(context, R.string.label_volte_availability, "No cellular radio", StatusBadge.UNAVAILABLE)
        );
    }

    private static List<DetailRow> permissionRows(Context context, Boolean capability) {
        return Arrays.asList(
                row(context, R.string.label_network_operator, null),
                row(context, R.string.label_network_type, null),
                status(context, R.string.label_network_connection, null, StatusBadge.UNKNOWN),
                status(context, R.string.label_data_connection, null, StatusBadge.UNKNOWN),
                status(context, R.string.label_roaming, null, StatusBadge.UNKNOWN),
                row(context, R.string.label_network_country, null),
                status(context, R.string.label_network_availability, null, StatusBadge.UNKNOWN),
                status(context, R.string.label_volte_capability, supportLabel(capability), supportBadge(capability)),
                status(context, R.string.label_volte_availability, null, StatusBadge.UNKNOWN)
        );
    }

    private static List<DetailRow> absentRows(Context context, int simState, Boolean capability) {
        String state = simStateLabel(simState);
        String availability = simState == TelephonyManager.SIM_STATE_ABSENT ? "No SIM" : state;
        StatusBadge badge = simState == TelephonyManager.SIM_STATE_ABSENT
                ? StatusBadge.UNAVAILABLE
                : StatusBadge.UNKNOWN;
        return Arrays.asList(
                row(context, R.string.label_sim_state, state),
                row(context, R.string.label_network_operator, null),
                row(context, R.string.label_network_type, null),
                status(context, R.string.label_network_connection, null, StatusBadge.UNKNOWN),
                status(context, R.string.label_data_connection, null, StatusBadge.UNKNOWN),
                status(context, R.string.label_roaming, null, StatusBadge.UNKNOWN),
                row(context, R.string.label_network_country, null),
                status(context, R.string.label_network_availability, availability, badge),
                status(context, R.string.label_volte_capability, supportLabel(capability), supportBadge(capability)),
                status(context, R.string.label_volte_availability, availability, badge)
        );
    }

    private static List<DetailSection> unknownSim(Context context, int modems) {
        List<DetailSection> sections = new ArrayList<>();
        sections.add(DetailSection.of(row(
                context,
                R.string.label_dual_sim,
                modems >= 2 ? "Available" : "Unavailable")));
        for (int slot = 0; slot < modems; slot++) {
            sections.add(DetailSection.titled(
                    context.getString(R.string.section_sim_n, slot + 1),
                    row(context, R.string.label_sim_operator, null),
                    row(context, R.string.label_sim_country, null),
                    row(context, R.string.label_sim_state, null),
                    row(context, R.string.label_sim_slot, "SIM " + (slot + 1)),
                    row(context, R.string.label_network_operator, null),
                    row(context, R.string.label_mobile_network_type, null),
                    row(context, R.string.label_sim_ready, null)
            ));
        }
        return sections;
    }

    private static DetailSection unknownNetwork(Context context) {
        return DetailSection.of(
                row(context, R.string.label_network_operator, null),
                row(context, R.string.label_network_type, null),
                status(context, R.string.label_network_connection, null, StatusBadge.UNKNOWN),
                status(context, R.string.label_data_connection, null, StatusBadge.UNKNOWN),
                status(context, R.string.label_roaming, null, StatusBadge.UNKNOWN),
                row(context, R.string.label_network_country, null),
                status(context, R.string.label_network_availability, null, StatusBadge.UNKNOWN),
                status(context, R.string.label_volte_capability, null, StatusBadge.UNKNOWN),
                status(context, R.string.label_volte_availability, null, StatusBadge.UNKNOWN)
        );
    }

    private static TelephonyManager telephony(Context context) {
        try {
            return (TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE);
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private static boolean hasCellular(Context context) {
        try {
            return context.getPackageManager().hasSystemFeature(PackageManager.FEATURE_TELEPHONY);
        } catch (RuntimeException exception) {
            return false;
        }
    }

    /** Android 11+ system feature {@link PackageManager#FEATURE_TELEPHONY_IMS}; else null. */
    private static Boolean imsFeature(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return null;
        }
        try {
            return context.getPackageManager().hasSystemFeature(PackageManager.FEATURE_TELEPHONY_IMS);
        } catch (RuntimeException exception) {
            return null;
        }
    }

    @SuppressWarnings("deprecation")
    private static Boolean safeVoiceCapable(TelephonyManager telephony) {
        if (telephony == null) {
            return null;
        }
        try {
            return telephony.isVoiceCapable();
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private static TelephonyManager forSubscription(TelephonyManager base, int subId) {
        if (base == null
                || subId == SubscriptionManager.INVALID_SUBSCRIPTION_ID
                || subId == SubscriptionManager.DEFAULT_SUBSCRIPTION_ID) {
            return base;
        }
        try {
            return base.createForSubscriptionId(subId);
        } catch (RuntimeException exception) {
            return base;
        }
    }

    private static int safeSimState(TelephonyManager telephony, int slot) {
        if (telephony == null) {
            return TelephonyManager.SIM_STATE_UNKNOWN;
        }
        try {
            return telephony.getSimState(slot);
        } catch (RuntimeException exception) {
            return TelephonyManager.SIM_STATE_UNKNOWN;
        }
    }

    private static DetailRow yesNo(Context context, int labelRes, Boolean value) {
        if (value == null) {
            return row(context, labelRes, null);
        }
        return row(context, labelRes, value ? "Yes" : "No");
    }

    private static DetailRow yesNoFeature(Context context, Boolean declared) {
        if (declared == null) {
            return row(context, R.string.label_ims_feature, null);
        }
        return row(context, R.string.label_ims_feature, declared ? "Declared" : "Not declared");
    }

    @SuppressWarnings("deprecation")
    private static int modemCount(Context context) {
        try {
            TelephonyManager telephony = telephony(context);
            if (telephony == null) {
                return 1;
            }
            int count = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                    ? telephony.getActiveModemCount()
                    : telephony.getPhoneCount();
            if (count < 1) {
                return 1;
            }
            return Math.min(count, 3);
        } catch (RuntimeException exception) {
            return 1;
        }
    }

    private static Map<Integer, SubscriptionInfo> subscriptionsBySlot(Context context) {
        Map<Integer, SubscriptionInfo> bySlot = new HashMap<>();
        SubscriptionManager manager = context.getSystemService(SubscriptionManager.class);
        if (manager == null) {
            return bySlot;
        }
        List<SubscriptionInfo> infos;
        try {
            infos = manager.getActiveSubscriptionInfoList();
        } catch (RuntimeException exception) {
            return bySlot;
        }
        if (infos == null) {
            return bySlot;
        }
        for (SubscriptionInfo info : infos) {
            if (info != null && info.getSimSlotIndex() >= 0) {
                bySlot.put(info.getSimSlotIndex(), info);
            }
        }
        return bySlot;
    }

    private static String deviceName(Context context) {
        try {
            String configured = Settings.Global.getString(context.getContentResolver(), Settings.Global.DEVICE_NAME);
            if (text(configured) != null) {
                return configured.trim();
            }
        } catch (SecurityException exception) {
            return text(Build.DEVICE);
        }
        return text(Build.DEVICE);
    }

    private static String simOperator(TelephonyManager telephony, SubscriptionInfo info) {
        if (telephony != null) {
            try {
                String fromRadio = text(telephony.getSimOperatorName());
                if (fromRadio != null) {
                    return fromRadio;
                }
            } catch (RuntimeException ignored) {
                // Fall through to the subscription carrier name.
            }
        }
        try {
            if (info != null && info.getCarrierName() != null) {
                return text(info.getCarrierName().toString());
            }
        } catch (RuntimeException ignored) {
            return null;
        }
        return null;
    }

    private static String simCountry(TelephonyManager telephony, SubscriptionInfo info) {
        String iso = null;
        try {
            if (info != null) {
                iso = info.getCountryIso();
            }
            if (text(iso) == null && telephony != null) {
                iso = telephony.getSimCountryIso();
            }
        } catch (RuntimeException exception) {
            return null;
        }
        return countryName(iso);
    }

    private static String operatorName(TelephonyManager telephony) {
        if (telephony == null) {
            return null;
        }
        try {
            return text(telephony.getNetworkOperatorName());
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private static String networkCountry(TelephonyManager telephony) {
        if (telephony == null) {
            return null;
        }
        try {
            return countryName(telephony.getNetworkCountryIso());
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private static String networkType(TelephonyManager telephony) {
        if (telephony == null) {
            return null;
        }
        try {
            String data = networkTypeLabel(telephony.getDataNetworkType());
            if (data != null) {
                return data;
            }
        } catch (RuntimeException ignored) {
            // Voice network type is the fallback below.
        }
        try {
            return networkTypeLabel(telephony.getVoiceNetworkType());
        } catch (RuntimeException exception) {
            return null;
        }
    }

    @SuppressWarnings("deprecation")
    static String networkTypeLabel(int type) {
        switch (type) {
            case TelephonyManager.NETWORK_TYPE_GSM:
            case TelephonyManager.NETWORK_TYPE_GPRS:
            case TelephonyManager.NETWORK_TYPE_EDGE:
            case TelephonyManager.NETWORK_TYPE_CDMA:
            case TelephonyManager.NETWORK_TYPE_1xRTT:
            case TelephonyManager.NETWORK_TYPE_IDEN:
                return "2G";
            case TelephonyManager.NETWORK_TYPE_UMTS:
            case TelephonyManager.NETWORK_TYPE_EVDO_0:
            case TelephonyManager.NETWORK_TYPE_EVDO_A:
            case TelephonyManager.NETWORK_TYPE_EVDO_B:
            case TelephonyManager.NETWORK_TYPE_HSDPA:
            case TelephonyManager.NETWORK_TYPE_HSUPA:
            case TelephonyManager.NETWORK_TYPE_HSPA:
            case TelephonyManager.NETWORK_TYPE_EHRPD:
            case TelephonyManager.NETWORK_TYPE_HSPAP:
            case TelephonyManager.NETWORK_TYPE_TD_SCDMA:
                return "3G";
            case TelephonyManager.NETWORK_TYPE_LTE:
            case 19:
                return "4G LTE";
            case TelephonyManager.NETWORK_TYPE_NR:
                return "5G";
            case TelephonyManager.NETWORK_TYPE_IWLAN:
                return "Wi-Fi calling";
            default:
                return null;
        }
    }

    private static ServiceState serviceState(TelephonyManager telephony) {
        if (telephony == null) {
            return null;
        }
        try {
            return telephony.getServiceState();
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private static Integer serviceCode(ServiceState serviceState) {
        if (serviceState == null) {
            return null;
        }
        try {
            return serviceState.getState();
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private static String connectionLabel(ServiceState serviceState) {
        Integer state = serviceCode(serviceState);
        if (state == null) {
            return null;
        }
        switch (state) {
            case ServiceState.STATE_IN_SERVICE:
                return "In service";
            case ServiceState.STATE_OUT_OF_SERVICE:
                return "Out of service";
            case ServiceState.STATE_EMERGENCY_ONLY:
                return "Emergency calls only";
            case ServiceState.STATE_POWER_OFF:
                return "Radio off";
            default:
                return null;
        }
    }

    private static StatusBadge connectionBadge(ServiceState serviceState) {
        Integer state = serviceCode(serviceState);
        if (state == null) {
            return StatusBadge.UNKNOWN;
        }
        return state == ServiceState.STATE_IN_SERVICE
                ? StatusBadge.AVAILABLE
                : StatusBadge.UNAVAILABLE;
    }

    private static String availabilityLabel(ServiceState serviceState) {
        Integer state = serviceCode(serviceState);
        if (state == null) {
            return null;
        }
        return state == ServiceState.STATE_IN_SERVICE ? "Available" : "Unavailable";
    }

    private static int dataState(TelephonyManager telephony) {
        if (telephony == null) {
            return Integer.MIN_VALUE;
        }
        try {
            return telephony.getDataState();
        } catch (RuntimeException exception) {
            return Integer.MIN_VALUE;
        }
    }

    private static String dataLabel(TelephonyManager telephony) {
        switch (dataState(telephony)) {
            case TelephonyManager.DATA_CONNECTED:
                return "Connected";
            case TelephonyManager.DATA_CONNECTING:
                return "Connecting";
            case TelephonyManager.DATA_SUSPENDED:
                return "Suspended";
            case TelephonyManager.DATA_DISCONNECTED:
                return "Disconnected";
            default:
                return null;
        }
    }

    private static StatusBadge dataBadge(TelephonyManager telephony) {
        switch (dataState(telephony)) {
            case TelephonyManager.DATA_CONNECTED:
                return StatusBadge.AVAILABLE;
            case TelephonyManager.DATA_CONNECTING:
            case TelephonyManager.DATA_SUSPENDED:
                return StatusBadge.UNKNOWN;
            case TelephonyManager.DATA_DISCONNECTED:
                return StatusBadge.UNAVAILABLE;
            default:
                return StatusBadge.UNKNOWN;
        }
    }

    @SuppressWarnings("deprecation")
    private static Boolean roaming(TelephonyManager telephony, ServiceState serviceState) {
        if (serviceState != null) {
            try {
                return serviceState.getRoaming();
            } catch (RuntimeException exception) {
                return null;
            }
        }
        if (telephony == null) {
            return null;
        }
        try {
            return telephony.isNetworkRoaming();
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private static String roamingLabel(Boolean roaming) {
        if (roaming == null) {
            return null;
        }
        return roaming ? "Roaming" : "Not roaming";
    }

    private static StatusBadge roamingBadge(Boolean roaming) {
        if (roaming == null) {
            return StatusBadge.UNKNOWN;
        }
        return roaming ? StatusBadge.AVAILABLE : StatusBadge.UNAVAILABLE;
    }

    /** Combines cellular, voice, IMS feature, and carrier {@code CARRIER_VOLTE_AVAILABLE_BOOL}. */
    private static Boolean volteCapability(
            boolean cellular,
            Boolean voice,
            Boolean ims,
            Context context,
            TelephonyManager telephony) {
        if (!cellular || Boolean.FALSE.equals(voice)) {
            return false;
        }
        Boolean carrier = carrierFlag(context, telephony, CarrierConfigManager.KEY_CARRIER_VOLTE_AVAILABLE_BOOL);
        if (Boolean.TRUE.equals(ims) || Boolean.TRUE.equals(carrier)) {
            return true;
        }
        if (Boolean.FALSE.equals(ims) && Boolean.FALSE.equals(carrier)) {
            return false;
        }
        if (ims != null) {
            return ims;
        }
        return carrier;
    }

    @SuppressWarnings("deprecation")
    private static Verdict volteAvailability(
            Context context,
            TelephonyManager telephony,
            int simState,
            ServiceState serviceState) {
        if (simState == TelephonyManager.SIM_STATE_PIN_REQUIRED
                || simState == TelephonyManager.SIM_STATE_PUK_REQUIRED
                || simState == TelephonyManager.SIM_STATE_NETWORK_LOCKED) {
            return Verdict.of("SIM locked", StatusBadge.UNKNOWN);
        }
        Integer state = serviceCode(serviceState);
        if (state != null && state == ServiceState.STATE_POWER_OFF) {
            return Verdict.of("Radio off", StatusBadge.UNAVAILABLE);
        }
        if (state != null && state == ServiceState.STATE_EMERGENCY_ONLY) {
            return Verdict.of("Emergency calls only", StatusBadge.UNAVAILABLE);
        }
        Boolean provisioned = carrierFlag(context, telephony, CarrierConfigManager.KEY_CARRIER_VOLTE_PROVISIONED_BOOL);
        if (provisioned != null) {
            return Verdict.of(
                    provisioned ? "Provisioned" : "Not provisioned",
                    provisioned ? StatusBadge.AVAILABLE : StatusBadge.UNAVAILABLE);
        }
        Boolean available = carrierFlag(context, telephony, CarrierConfigManager.KEY_CARRIER_VOLTE_AVAILABLE_BOOL);
        if (available != null) {
            return Verdict.of(
                    available ? "Supported by carrier" : "Not supported by carrier",
                    available ? StatusBadge.AVAILABLE : StatusBadge.UNAVAILABLE);
        }
        return Verdict.of(null, StatusBadge.UNKNOWN);
    }

    private static String carrierSupportLabel(Context context, TelephonyManager telephony) {
        return supportText(carrierFlag(context, telephony, CarrierConfigManager.KEY_CARRIER_VOLTE_AVAILABLE_BOOL),
                "Supported by carrier", "Not supported by carrier");
    }

    private static StatusBadge carrierSupportBadge(Context context, TelephonyManager telephony) {
        return supportBadge(carrierFlag(context, telephony, CarrierConfigManager.KEY_CARRIER_VOLTE_AVAILABLE_BOOL));
    }

    @SuppressWarnings("deprecation")
    private static String provisioningLabel(Context context, TelephonyManager telephony) {
        return supportText(carrierFlag(context, telephony, CarrierConfigManager.KEY_CARRIER_VOLTE_PROVISIONED_BOOL),
                "Provisioned", "Not provisioned");
    }

    @SuppressWarnings("deprecation")
    private static StatusBadge provisioningBadge(Context context, TelephonyManager telephony) {
        return supportBadge(carrierFlag(context, telephony, CarrierConfigManager.KEY_CARRIER_VOLTE_PROVISIONED_BOOL));
    }

    private static String supportText(Boolean value, String yes, String no) {
        if (value == null) {
            return null;
        }
        return value ? yes : no;
    }

    @SuppressWarnings("deprecation")
    private static Boolean carrierFlag(Context context, TelephonyManager telephony, String key) {
        CarrierConfigManager manager = (CarrierConfigManager) context.getSystemService(Context.CARRIER_CONFIG_SERVICE);
        if (manager == null) {
            return null;
        }
        try {
            int subId = SubscriptionManager.INVALID_SUBSCRIPTION_ID;
            if (telephony != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                subId = telephony.getSubscriptionId();
            }
            if (subId == SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
                subId = SubscriptionManager.getDefaultDataSubscriptionId();
            }
            android.os.PersistableBundle config = subId == SubscriptionManager.INVALID_SUBSCRIPTION_ID
                    ? manager.getConfig()
                    : manager.getConfigForSubId(subId);
            if (config == null || !config.containsKey(key)) {
                return null;
            }
            return config.getBoolean(key);
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private static final class Verdict {
        final String value;
        final StatusBadge badge;

        private Verdict(String value, StatusBadge badge) {
            this.value = value;
            this.badge = badge;
        }

        static Verdict of(String value, StatusBadge badge) {
            return new Verdict(value, badge);
        }
    }

    private static String supportLabel(Boolean supported) {
        if (supported == null) {
            return null;
        }
        return supported ? "Supported" : "Not supported";
    }

    private static String provisionLabel(Boolean provisioned) {
        if (provisioned == null) {
            return null;
        }
        return provisioned ? "Provisioned" : "Not provisioned";
    }

    private static StatusBadge supportBadge(Boolean supported) {
        if (supported == null) {
            return StatusBadge.UNKNOWN;
        }
        return supported ? StatusBadge.AVAILABLE : StatusBadge.UNAVAILABLE;
    }

    private static String simStateLabel(int state) {
        switch (state) {
            case TelephonyManager.SIM_STATE_READY:
                return "Ready";
            case TelephonyManager.SIM_STATE_ABSENT:
                return "Absent";
            case TelephonyManager.SIM_STATE_PIN_REQUIRED:
                return "PIN required";
            case TelephonyManager.SIM_STATE_PUK_REQUIRED:
                return "PUK required";
            case TelephonyManager.SIM_STATE_NETWORK_LOCKED:
                return "Network locked";
            case TelephonyManager.SIM_STATE_NOT_READY:
                return "Not ready";
            case TelephonyManager.SIM_STATE_PERM_DISABLED:
                return "Permanently disabled";
            case TelephonyManager.SIM_STATE_CARD_IO_ERROR:
                return "Card error";
            case TelephonyManager.SIM_STATE_CARD_RESTRICTED:
                return "Restricted";
            default:
                return null;
        }
    }

    private static String readyLabel(int state) {
        if (state == TelephonyManager.SIM_STATE_UNKNOWN) {
            return null;
        }
        return state == TelephonyManager.SIM_STATE_READY ? "Ready" : "Not ready";
    }

    private static String countryName(String iso) {
        if (text(iso) == null) {
            return null;
        }
        Locale locale = new Locale("", iso);
        String name = locale.getDisplayCountry(Locale.getDefault());
        if (text(name) == null) {
            return iso.toUpperCase(Locale.ROOT);
        }
        return name;
    }

    private static String displayName(String value) {
        String clean = text(value);
        if (clean == null) {
            return null;
        }
        if (clean.equals(clean.toLowerCase(Locale.ROOT)) && clean.length() > 1) {
            return Character.toUpperCase(clean.charAt(0)) + clean.substring(1);
        }
        return clean;
    }

    private static DetailRow row(Context context, int labelRes, String value) {
        return new DetailRow(context.getString(labelRes), text(value));
    }

    private static DetailRow status(Context context, int labelRes, String value, StatusBadge badge) {
        return new DetailRow(context.getString(labelRes), text(value), badge);
    }

    private static String text(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty() || trimmed.equalsIgnoreCase("unknown") || trimmed.equalsIgnoreCase("null")) {
            return null;
        }
        return trimmed;
    }
}
