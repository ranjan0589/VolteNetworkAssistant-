package com.voltenetworkassistant;

import com.voltenetworkassistant.data.DetailSection;
import com.voltenetworkassistant.data.LiveReadings;

import java.util.List;

public class SimInformationActivity extends InformationActivity {

    @Override
    protected int layoutResId() {
        return R.layout.activity_sim_information;
    }

    @Override
    protected boolean needsPhonePermission() {
        return true;
    }

    @Override
    protected List<DetailSection> loadSections() {
        return LiveReadings.sim(this);
    }
}
