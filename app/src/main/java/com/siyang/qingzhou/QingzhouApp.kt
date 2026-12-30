package com.siyang.qingzhou

import android.app.Application
import android.content.Context
import android.content.Intent
import com.google.android.material.color.DynamicColors
import com.siyang.qingzhou.core.data.Prefs
import com.siyang.qingzhou.core.design.UiUtils
import com.siyang.qingzhou.core.navigation.FeatureIntentProvider
import com.siyang.qingzhou.core.navigation.NavContracts
import com.siyang.qingzhou.core.navigation.Navigator
import com.siyang.qingzhou.feature.library.LibraryActivity
import com.siyang.qingzhou.feature.settings.SettingsActivity

class QingzhouApp : Application() {

    override fun onCreate() {
        super.onCreate()
        UiUtils.applyThemeMode(Prefs(this).themeMode())
        // Material You colors on Android 12+, brand palette fallback on older releases.
        DynamicColors.applyToActivitiesIfAvailable(this)
        Navigator.register(object : FeatureIntentProvider {
            override fun libraryIntent(context: Context, tab: String): Intent =
                Intent(context, LibraryActivity::class.java).putExtra(NavContracts.EXTRA_TAB, tab)

            override fun settingsIntent(context: Context): Intent =
                Intent(context, SettingsActivity::class.java)
        })
    }
}
