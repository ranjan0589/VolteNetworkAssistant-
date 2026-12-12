package com.voltenetworkassistant;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.RadioButton;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;

import com.google.android.material.appbar.MaterialToolbar;
import com.voltenetworkassistant.ui.NestedRadioGroup;
import com.voltenetworkassistant.ui.ResponsiveUi;

public class VolteDeviceSetupActivity extends AppCompatActivity {

    public static final String EXTRA_FOCUS = "volte_device_focus";
    public static final String FOCUS_SUPPORT = "support";
    public static final String FOCUS_CAPABILITY = "capability";
    public static final String FOCUS_COMPATIBILITY = "compatibility";

    private NestedRadioGroup setupOptions;
    private View supportOptionBody;
    private View capabilityOptionBody;
    private View compatibilityOptionBody;
    private AppCompatButton continueButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_volte_device_setup);
        ResponsiveUi.bind(this);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        setupOptions = findViewById(R.id.setupOptions);
        supportOptionBody = findViewById(R.id.supportOptionBody);
        capabilityOptionBody = findViewById(R.id.capabilityOptionBody);
        compatibilityOptionBody = findViewById(R.id.compatibilityOptionBody);
        continueButton = findViewById(R.id.continueButton);

        wireOption(findViewById(R.id.cardSupport), findViewById(R.id.radioSupport));
        wireOption(findViewById(R.id.cardCapability), findViewById(R.id.radioCapability));
        wireOption(findViewById(R.id.cardCompatibility), findViewById(R.id.radioCompatibility));

        setupOptions.setOnSelectionChangedListener(this::applySelection);
        applySelection(setupOptions.getCheckedRadioButtonId());
        continueButton.setOnClickListener(v -> openSelected());
    }

    @Override
    protected void onRestoreInstanceState(Bundle savedInstanceState) {
        super.onRestoreInstanceState(savedInstanceState);
        applySelection(setupOptions.syncFromHierarchy());
    }

    private void wireOption(View card, RadioButton radio) {
        card.setOnClickListener(v -> radio.setChecked(true));
    }

    private void applySelection(int checkedId) {
        supportOptionBody.setSelected(checkedId == R.id.radioSupport);
        capabilityOptionBody.setSelected(checkedId == R.id.radioCapability);
        compatibilityOptionBody.setSelected(checkedId == R.id.radioCompatibility);
        continueButton.setEnabled(checkedId != View.NO_ID);
    }

    private void openSelected() {
        int checkedId = setupOptions.getCheckedRadioButtonId();
        String focus;
        if (checkedId == R.id.radioSupport) {
            focus = FOCUS_SUPPORT;
        } else if (checkedId == R.id.radioCapability) {
            focus = FOCUS_CAPABILITY;
        } else if (checkedId == R.id.radioCompatibility) {
            focus = FOCUS_COMPATIBILITY;
        } else {
            return;
        }
        Intent intent = new Intent(this, VolteDeviceSupportActivity.class);
        intent.putExtra(EXTRA_FOCUS, focus);
        startActivity(intent);
    }
}
