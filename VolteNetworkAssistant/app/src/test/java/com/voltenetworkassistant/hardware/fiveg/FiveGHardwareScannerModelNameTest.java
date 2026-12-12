package com.voltenetworkassistant.hardware.fiveg;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FiveGHardwareScannerModelNameTest {

    @Test
    public void detects5gInModel() {
        assertTrue(FiveGHardwareScanner.marketingModelIndicates5g("Galaxy A52 5G"));
        assertTrue(FiveGHardwareScanner.marketingModelIndicates5g("Redmi Note 11 5G"));
    }

    @Test
    public void rejectsNon5gModel() {
        assertFalse(FiveGHardwareScanner.marketingModelIndicates5g("SM-S911B"));
        assertFalse(FiveGHardwareScanner.marketingModelIndicates5g("Pixel 8"));
    }

    @Test
    public void rejectsWifi5ghz() {
        assertFalse(FiveGHardwareScanner.marketingModelIndicates5g("Wi-Fi 5GHz only"));
    }
}