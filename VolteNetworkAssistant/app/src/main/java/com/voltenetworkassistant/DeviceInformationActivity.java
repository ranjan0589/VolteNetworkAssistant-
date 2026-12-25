package com.voltenetworkassistant;

import com.voltenetworkassistant.fivegcheck.capability.HardwareCapabilityDetector;
import com.voltenetworkassistant.data.DetailSection;
import com.voltenetworkassistant.hardware.DeviceHardwareScanner;

import java.util.ArrayList;
import java.util.List;

public class DeviceInformationActivity extends InformationActivity {

    @Override
    protected int layoutResId() {
        return R.layout.activity_device_information;
    }

    @Override
    protected List<DetailSection> loadSections() {
        List<DetailSection> sections = new ArrayList<>();
        sections.addAll(DeviceHardwareScanner.buildDetailSections(this));
        sections.addAll(HardwareCapabilityDetector.buildDetailSections(this));
        return sections;
    }
}
