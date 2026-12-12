package com.voltenetworkassistant.hardware.fiveg;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.voltenetworkassistant.capability.DeviceVariantKey;

import org.junit.Test;

public class FiveGDeviceDatabaseTest {

    @Test
    public void modelKeyNormalization() {
        assertTrue(
                FiveGSupportedDevicesCatalog.modelKey("  XT2427-3 ")
                        .equals(FiveGSupportedDevicesCatalog.modelKey("xt2427-3")));
    }

    @Test
    public void patternMatchIsExactKey() {
        assertTrue(FiveGDeviceDatabase.patternMatch("xt2427-3", "XT2427-3"));
        assertFalse(FiveGDeviceDatabase.patternMatch("XT2427-30", "XT2427-3"));
        assertFalse(FiveGDeviceDatabase.patternMatch("XT2427-2", "XT2427-3"));
    }

    @Test
    public void modelFieldMatchUsesBuildModelOnly() {
        DeviceVariantKey key =
                new DeviceVariantKey(
                        "motorola", "motorola", "XT2427-3", "penang", "other", "", "", "", "", "", "");
        assertTrue(FiveGDeviceDatabase.modelFieldMatch(key, "XT2427-3"));
        assertFalse(FiveGDeviceDatabase.modelFieldMatch(key, "other"));
    }
}