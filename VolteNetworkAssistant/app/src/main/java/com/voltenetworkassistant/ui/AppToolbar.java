package com.voltenetworkassistant.ui;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.StringRes;

import com.voltenetworkassistant.R;

/**
 * Reusable toolbar. Attach it in any layout:
 *
 * <pre>
 * &lt;com.voltenetworkassistant.ui.AppToolbar
 *     android:layout_width="match_parent"
 *     android:layout_height="wrap_content"
 *     app:title="@string/title_sim_information"
 *     app:showNavigation="true"
 *     app:showAction="false" /&gt;
 * </pre>
 *
 * Back icon is shown by default; the action icon is hidden by default.
 * Both can be changed from code at any time.
 */
public class AppToolbar extends FrameLayout {

    private final ImageButton backButton;
    private final ImageButton menuButton;
    private final TextView titleView;
    private final ImageButton actionButton;

    public AppToolbar(Context context) {
        this(context, null);
    }

    public AppToolbar(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public AppToolbar(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        LayoutInflater.from(context).inflate(R.layout.view_app_toolbar, this, true);
        backButton = findViewById(R.id.appToolbarBack);
        menuButton = findViewById(R.id.appToolbarMenu);
        titleView = findViewById(R.id.appToolbarTitle);
        actionButton = findViewById(R.id.appToolbarAction);

        boolean showNavigation = true;
        boolean showMenu = false;
        boolean showAction = false;
        CharSequence title = null;
        int actionIcon = 0;
        CharSequence actionDescription = null;

        if (attrs != null) {
            TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.AppToolbar, defStyleAttr, 0);
            try {
                title = a.getText(R.styleable.AppToolbar_title);
                showNavigation = a.getBoolean(R.styleable.AppToolbar_showNavigation, true);
                showMenu = a.getBoolean(R.styleable.AppToolbar_showMenu, false);
                showAction = a.getBoolean(R.styleable.AppToolbar_showAction, false);
                actionIcon = a.getResourceId(R.styleable.AppToolbar_actionIcon, 0);
                actionDescription = a.getText(R.styleable.AppToolbar_actionContentDescription);
            } finally {
                a.recycle();
            }
        }

        if (title != null) setTitle(title);
        setNavigationVisible(showNavigation);
        setMenuVisible(showMenu);
        if (actionIcon != 0) setActionIcon(actionIcon);
        if (actionDescription != null) actionButton.setContentDescription(actionDescription);
        setActionVisible(showAction);
    }

    public void setTitle(CharSequence title) {
        titleView.setText(title);
    }

    public void setTitle(@StringRes int titleRes) {
        titleView.setText(titleRes);
    }

    public void setNavigationVisible(boolean visible) {
        backButton.setVisibility(visible ? VISIBLE : GONE);
    }

    public void setMenuVisible(boolean visible) {
        menuButton.setVisibility(visible ? VISIBLE : GONE);
    }

    public void setOnMenuClickListener(View.OnClickListener listener) {
        menuButton.setOnClickListener(listener);
    }

    public void setActionVisible(boolean visible) {
        actionButton.setVisibility(visible ? VISIBLE : GONE);
    }

    public void setActionIcon(@DrawableRes int iconRes) {
        actionButton.setImageResource(iconRes);
    }

    public void setActionContentDescription(@StringRes int descriptionRes) {
        actionButton.setContentDescription(getContext().getString(descriptionRes));
    }

    public void setActionEnabled(boolean enabled) {
        actionButton.setEnabled(enabled);
    }

    public void setOnNavigationClickListener(View.OnClickListener listener) {
        backButton.setOnClickListener(listener);
    }

    public void setOnActionClickListener(View.OnClickListener listener) {
        actionButton.setOnClickListener(listener);
    }

    public ImageButton getActionButton() {
        return actionButton;
    }
}
