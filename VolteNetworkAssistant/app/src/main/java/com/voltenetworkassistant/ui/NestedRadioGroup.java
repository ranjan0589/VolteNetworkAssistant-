package com.voltenetworkassistant.ui;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.widget.RadioButton;
import android.widget.RadioGroup;

/**
 * RadioGroup that keeps a single selection when each RadioButton sits inside a card.
 * The platform RadioGroup only tracks RadioButtons that are direct children.
 */
public class NestedRadioGroup extends RadioGroup {
    public interface OnSelectionChangedListener {
        void onSelectionChanged(int checkedId);
    }

    private interface RadioAction {
        void apply(RadioButton button);
    }

    private int checkedId = View.NO_ID;
    private boolean protecting;
    private OnSelectionChangedListener selectionListener;

    public NestedRadioGroup(Context context) {
        super(context);
    }

    public NestedRadioGroup(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public void setOnSelectionChangedListener(OnSelectionChangedListener listener) {
        selectionListener = listener;
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        forEachRadio(this, button -> button.setOnCheckedChangeListener((compoundButton, isChecked) -> {
            if (protecting || !isChecked) {
                return;
            }
            select(compoundButton.getId());
        }));
    }

    @Override
    public void check(int id) {
        select(id);
    }

    @Override
    public void clearCheck() {
        select(View.NO_ID);
    }

    @Override
    public int getCheckedRadioButtonId() {
        return checkedId;
    }

    public int syncFromHierarchy() {
        final int[] found = new int[] {View.NO_ID};
        forEachRadio(this, button -> {
            if (button.isChecked() && found[0] == View.NO_ID) {
                found[0] = button.getId();
            }
        });
        checkedId = View.NO_ID;
        select(found[0]);
        return checkedId;
    }

    private void select(int id) {
        if (id == checkedId) {
            return;
        }
        checkedId = id;
        protecting = true;
        forEachRadio(this, button -> button.setChecked(id != View.NO_ID && button.getId() == id));
        protecting = false;
        if (selectionListener != null) {
            selectionListener.onSelectionChanged(id);
        }
    }

    private void forEachRadio(View view, RadioAction action) {
        if (view instanceof RadioButton) {
            action.apply((RadioButton) view);
        } else if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                forEachRadio(group.getChildAt(i), action);
            }
        }
    }
}
