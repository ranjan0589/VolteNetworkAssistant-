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

public class DeviceSetupActivity extends AppCompatActivity {

    private NestedRadioGroup setupOptions;
    private View deviceOptionBody;
    private View simOptionBody;
    private View networkOptionBody;
    private AppCompatButton continueButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_device_setup);
        ResponsiveUi.bind(this);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        setupOptions = findViewById(R.id.setupOptions);
        deviceOptionBody = findViewById(R.id.deviceOptionBody);
        simOptionBody = findViewById(R.id.simOptionBody);
        networkOptionBody = findViewById(R.id.networkOptionBody);
        continueButton = findViewById(R.id.continueButton);

        wireOption(findViewById(R.id.cardDevice), findViewById(R.id.radioDevice));
        wireOption(findViewById(R.id.cardSim), findViewById(R.id.radioSim));
        wireOption(findViewById(R.id.cardNetwork), findViewById(R.id.radioNetwork));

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
        deviceOptionBody.setSelected(checkedId == R.id.radioDevice);
        simOptionBody.setSelected(checkedId == R.id.radioSim);
        networkOptionBody.setSelected(checkedId == R.id.radioNetwork);
        continueButton.setEnabled(checkedId != View.NO_ID);
    }

    private void openSelected() {
        int checkedId = setupOptions.getCheckedRadioButtonId();
        Class<?> destination;
        if (checkedId == R.id.radioDevice) {
            destination = DeviceInformationActivity.class;
        } else if (checkedId == R.id.radioSim) {
            destination = SimInformationActivity.class;
        } else if (checkedId == R.id.radioNetwork) {
            destination = NetworkInformationActivity.class;
        } else {
            return;
        }
        startActivity(new Intent(this, destination));
    }
}
