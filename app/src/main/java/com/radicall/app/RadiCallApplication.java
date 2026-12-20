package com.radicall.app;

import android.app.Application;

import com.radicall.app.data.local.preferences.UserPreferences;
import com.radicall.app.ui.util.ThemeManager;

import dagger.hilt.android.HiltAndroidApp;

/**
 * Application class bootstrapping Hilt dependency injection and initial appearance mode.
 */
@HiltAndroidApp
public class RadiCallApplication extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        var preferences = new UserPreferences(this);
        ThemeManager.applyAppearanceMode(this, preferences.getAppearanceMode());
    }
}
