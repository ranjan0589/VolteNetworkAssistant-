package com.voltenetworkassistant.fivegcheck.capability;


import android.content.Context;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.os.Build;

import androidx.annotation.NonNull;

import com.voltenetworkassistant.hardware.ChipsetAnalyzer;

import java.util.ArrayList;
import java.util.List;

/**
 * Capability engine entry: connectivity, identification match, 5G matrix, camera/sensor exposure.
 * Separate from {@link com.voltenetworkassistant.hardware.DeviceHardwareScanner} (facts vs capabilities).
 */
public final class HardwareCapabilityDetector {

    private HardwareCapabilityDetector() {
    }

    @NonNull
    public static List<HardwareCapabilityResult> detectAll(@NonNull Context context) {
        Context app = context.getApplicationContext();
        DeviceVariantKey key = DeviceVariantKey.fromBuild();
        DeviceSpecificationRecord db = DeviceSpecificationDatabase.get(app).lookup(key);
        List<HardwareCapabilityResult> results = new ArrayList<>();
        results.addAll(identificationResults(key, db));
        results.addAll(connectivityResults(app, db));
        results.addAll(FiveGCapabilityDetector.detect(app, db));
        results.addAll(cameraResults(app));
        results.addAll(sensorResults(app));
        return results;
    }

    @NonNull
    public static List<com.voltenetworkassistant.data.DetailSection> buildDetailSections(@NonNull Context context) {
        return CapabilityUiMapper.toSections(context, detectAll(context));
    }

    @NonNull
    public static List<HardwareCapabilityResult> detectFiveGOnly(@NonNull Context context) {
        DeviceVariantKey key = DeviceVariantKey.fromBuild();
        DeviceSpecificationRecord db = DeviceSpecificationDatabase.get(context).lookup(key);
        return FiveGCapabilityDetector.detect(context, db);
    }

    private static List<HardwareCapabilityResult> identificationResults(
            DeviceVariantKey key, DeviceSpecificationRecord db) {
        List<HardwareCapabilityResult> list = new ArrayList<>();
        ChipsetAnalyzer.Result chipset = ChipsetAnalyzer.analyze();
        list.add(cap(
                "id_exact_variant",
                "Exact variant identification",
                db != null ? CapabilityStatus.SUPPORTED : CapabilityStatus.UNKNOWN,
                db != null ? db.displayName : "No verified DB match",
                "DeviceSpecificationDatabase",
                db != null ? "Matched offline record" : "Add variant to DB or update JSON"));
        list.add(cap(
                "id_fingerprint",
                "Build fingerprint",
                key.fingerprint.isEmpty() ? CapabilityStatus.UNKNOWN : CapabilityStatus.SUPPORTED,
                key.fingerprint.isEmpty() ? null : key.fingerprint,
                "Build.FINGERPRINT",
                "Used for variant disambiguation"));
        list.add(cap(
                "id_regional_hint",
                "Regional variant hint",
                key.regionalVariantHint().isEmpty() ? CapabilityStatus.UNKNOWN : CapabilityStatus.POSSIBLE,
                key.regionalVariantHint().isEmpty() ? null : key.regionalVariantHint(),
                "Build.FINGERPRINT parse",
                "Marketing/SKU hint only — not a capability proof"));
        list.add(cap(
                "id_soc",
                "SoC identification",
                chipset.socModel != null ? CapabilityStatus.SUPPORTED : CapabilityStatus.UNKNOWN,
                chipset.socModel != null
                        ? chipset.socManufacturer + " " + chipset.socModel
                        : chipset.cpuHardware,
                "Build.SOC_* / cpuinfo",
                "SoC name does not imply band or SA/NSA support"));
        return list;
    }

    private static List<HardwareCapabilityResult> connectivityResults(
            Context app, DeviceSpecificationRecord db) {
        List<HardwareCapabilityResult> list = new ArrayList<>();
        PackageManager pm = app.getPackageManager();
        list.add(feature(app, "conn_wifi", "Wi‑Fi", PackageManager.FEATURE_WIFI, db));
        list.add(feature(app, "conn_wifi_direct", "Wi‑Fi Direct",
                PackageManager.FEATURE_WIFI_DIRECT, db));
        list.add(feature(app, "conn_wifi_aware", "Wi‑Fi Aware",
                PackageManager.FEATURE_WIFI_AWARE, db));
        list.add(feature(app, "conn_wifi_rtt", "Wi‑Fi RTT",
                PackageManager.FEATURE_WIFI_RTT, db));
        list.add(feature(app, "conn_nfc", "NFC", PackageManager.FEATURE_NFC, db));
        list.add(feature(app, "conn_ble", "Bluetooth LE", PackageManager.FEATURE_BLUETOOTH_LE, db));
        list.add(feature(app, "conn_gps", "GPS", PackageManager.FEATURE_LOCATION_GPS, db));
        list.add(feature(app, "conn_gnss", "GNSS", PackageManager.FEATURE_LOCATION, db));
        list.add(feature(app, "conn_usb_host", "USB host", PackageManager.FEATURE_USB_HOST, db));
        list.add(feature(app, "conn_usb_accessory", "USB accessory",
                PackageManager.FEATURE_USB_ACCESSORY, db));
        list.add(feature(app, "conn_ethernet", "Ethernet", PackageManager.FEATURE_ETHERNET, db));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            list.add(feature(app, "conn_uwb", "Ultra-wideband (UWB)",
                    PackageManager.FEATURE_UWB, db));
        }
        if (db != null && !db.wifiStandards.isEmpty()) {
            list.add(cap(
                    "conn_wifi_standards_db",
                    "Wi‑Fi standards (verified variant)",
                    CapabilityStatus.SUPPORTED,
                    android.text.TextUtils.join(", ", db.wifiStandards),
                    "Device specification DB",
                    db.displayName));
        }
        if (db != null && db.bluetoothVersion != null) {
            list.add(cap(
                    "conn_bluetooth_db",
                    "Bluetooth version (verified variant)",
                    CapabilityStatus.SUPPORTED,
                    db.bluetoothVersion,
                    "Device specification DB",
                    db.displayName));
        }
        return list;
    }

    private static HardwareCapabilityResult feature(
            Context app,
            String id,
            String label,
            String feature,
            DeviceSpecificationRecord db) {
        boolean supported = pmHas(app, feature);
        if ("conn_nfc".equals(id) && db != null && db.nfc != null) {
            CapabilityStatus status = db.nfc ? CapabilityStatus.SUPPORTED : CapabilityStatus.NOT_SUPPORTED;
            return cap(id, label, status, db.nfc ? "Yes (DB)" : "No (DB)",
                    "Device specification DB", "Overrides feature flag when variant verified");
        }
        return cap(
                id,
                label,
                supported ? CapabilityStatus.SUPPORTED : CapabilityStatus.NOT_SUPPORTED,
                supported ? "System feature declared" : "Feature not declared",
                "PackageManager.hasSystemFeature",
                supported ? feature : "Absent in feature list");
    }

    private static boolean pmHas(Context app, String feature) {
        try {
            return app.getPackageManager().hasSystemFeature(feature);
        } catch (RuntimeException exception) {
            return false;
        }
    }

    private static List<HardwareCapabilityResult> cameraResults(Context app) {
        List<HardwareCapabilityResult> list = new ArrayList<>();
        try {
            CameraManager manager = (CameraManager) app.getSystemService(Context.CAMERA_SERVICE);
            if (manager == null) {
                list.add(cap("cam_availability", "Camera hardware", CapabilityStatus.UNKNOWN, null,
                        "CameraManager", "Service null"));
                return list;
            }
            String[] ids = manager.getCameraIdList();
            int rear = 0;
            int front = 0;
            boolean flash = false;
            boolean ois = false;
            for (String id : ids) {
                CameraCharacteristics chars = manager.getCameraCharacteristics(id);
                Integer facing = chars.get(CameraCharacteristics.LENS_FACING);
                if (facing != null && facing == CameraCharacteristics.LENS_FACING_BACK) {
                    rear++;
                }
                if (facing != null && facing == CameraCharacteristics.LENS_FACING_FRONT) {
                    front++;
                }
                Boolean hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (Boolean.TRUE.equals(hasFlash)) {
                    flash = true;
                }
                int[] modes = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION);
                if (modes != null && modes.length > 0) {
                    ois = true;
                }
            }
            list.add(cap(
                    "cam_availability",
                    "Camera hardware",
                    ids.length > 0 ? CapabilityStatus.SUPPORTED : CapabilityStatus.NOT_SUPPORTED,
                    ids.length + " camera(s); rear " + rear + ", front " + front,
                    "Camera2 CameraManager",
                    "IDs: " + ids.length));
            list.add(cap(
                    "cam_flash",
                    "Camera flash",
                    flash ? CapabilityStatus.SUPPORTED : CapabilityStatus.POSSIBLE,
                    flash ? "Available on at least one camera" : "No flash reported",
                    "CameraCharacteristics.FLASH_INFO_AVAILABLE",
                    null));
            list.add(cap(
                    "cam_ois",
                    "Optical stabilization",
                    ois ? CapabilityStatus.SUPPORTED : CapabilityStatus.UNKNOWN,
                    ois ? "OIS reported" : "Not reported by Camera2",
                    "LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION",
                    "Missing characteristic ≠ proven absence"));
        } catch (CameraAccessException exception) {
            list.add(cap(
                    "cam_availability",
                    "Camera hardware",
                    CapabilityStatus.RESTRICTED,
                    exception.getMessage(),
                    "Camera2",
                    "Camera access blocked"));
        } catch (RuntimeException exception) {
            list.add(cap(
                    "cam_availability",
                    "Camera hardware",
                    CapabilityStatus.RESTRICTED,
                    exception.getMessage(),
                    "Camera2",
                    "Policy or driver blocked access"));
        }
        return list;
    }

    private static List<HardwareCapabilityResult> sensorResults(Context app) {
        List<HardwareCapabilityResult> list = new ArrayList<>();
        SensorManager sm = (SensorManager) app.getSystemService(Context.SENSOR_SERVICE);
        if (sm == null) {
            list.add(cap("sensor_manager", "Sensors", CapabilityStatus.UNKNOWN, null, "SensorManager", null));
            return list;
        }
        List<Sensor> sensors = sm.getSensorList(Sensor.TYPE_ALL);
        list.add(cap(
                "sensor_count",
                "Sensors exposed to apps",
                sensors.isEmpty() ? CapabilityStatus.UNKNOWN : CapabilityStatus.SUPPORTED,
                String.valueOf(sensors.size()),
                "SensorManager.getSensorList(TYPE_ALL)",
                "Hidden sensors may exist at HAL level"));
        list.add(sensorType(sm, "sensor_accel", "Accelerometer", Sensor.TYPE_ACCELEROMETER));
        list.add(sensorType(sm, "sensor_gyro", "Gyroscope", Sensor.TYPE_GYROSCOPE));
        list.add(sensorType(sm, "sensor_magnetometer", "Magnetometer", Sensor.TYPE_MAGNETIC_FIELD));
        list.add(sensorType(sm, "sensor_proximity", "Proximity", Sensor.TYPE_PROXIMITY));
        list.add(sensorType(sm, "sensor_light", "Ambient light", Sensor.TYPE_LIGHT));
        return list;
    }

    private static HardwareCapabilityResult sensorType(
            SensorManager sm, String id, String label, int type) {
        List<Sensor> list = sm.getSensorList(type);
        CapabilityStatus status;
        String value;
        if (list == null || list.isEmpty()) {
            status = CapabilityStatus.UNKNOWN;
            value = "Not exposed to apps";
        } else {
            status = CapabilityStatus.SUPPORTED;
            Sensor s = list.get(0);
            value = s.getName() + " (" + s.getVendor() + ")";
        }
        return cap(id, label, status, value, "SensorManager", null);
    }

    private static HardwareCapabilityResult cap(
            String id,
            String label,
            CapabilityStatus status,
            String value,
            String source,
            String detail) {
        List<CapabilityEvidence> evidence = new ArrayList<>();
        evidence.add(new CapabilityEvidence(source, detail != null ? detail : "", status));
        return new HardwareCapabilityResult(id, label, status, value, evidence);
    }
}