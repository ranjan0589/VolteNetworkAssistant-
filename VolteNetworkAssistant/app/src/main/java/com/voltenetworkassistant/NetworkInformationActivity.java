package com.voltenetworkassistant;

import com.voltenetworkassistant.data.DetailSection;
import com.voltenetworkassistant.data.LiveReadings;

import java.util.List;

public class NetworkInformationActivity extends InformationActivity {

    @Override
    protected int layoutResId() {
        return R.layout.activity_network_information;
    }

    @Override
    protected boolean needsPhonePermission() {
        return true;
    }

    @Override
    protected List<DetailSection> loadSections() {
        try {
            return LiveReadings.network(this);
        } catch (RuntimeException exception) {
            return LiveReadings.networkFallback(this);
        }
    }
}
