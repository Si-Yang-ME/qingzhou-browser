package com.siyang.qingzhou;

import android.app.Application;

import com.google.android.material.color.DynamicColors;

public final class QingzhouApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        UiUtils.applyThemeMode(new Prefs(this).themeMode());
        // Material You colors on Android 12+, brand palette fallback on older releases.
        DynamicColors.applyToActivitiesIfAvailable(this);
    }
}
