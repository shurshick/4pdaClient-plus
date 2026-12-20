package org.softeg.slartus.forpdaplus.common.data

import android.content.SharedPreferences
import ru.softeg.slartus.common.api.*
import javax.inject.Inject

class AppThemeImpl @Inject constructor(private val preferences: SharedPreferences) : AppTheme {
    override fun getStyle(): AppStyle {
        return preferences.getString(APP_STYLE_OLD_SETTINGS_KEY, null)
            ?.let { AppStyle.of(it) } ?: AppStyle.Light
    }

    override fun putStyle(appStyle: AppStyle) {
        preferences.edit().putString(APP_STYLE_OLD_SETTINGS_KEY, appStyle.prefsValue).apply()
    }

    override fun getAccentColor(): AppAccentColor {
        val saved = preferences.getString(APP_STYLE_ACCENT_COLOR, null)
        return AppAccentColor.values().firstOrNull { it.name.equals(saved, ignoreCase = true) } ?: AppAccentColor.Blue
    }

    override fun putAccentColor(color: AppAccentColor) {
        preferences.edit().putString(APP_STYLE_ACCENT_COLOR, color.name.lowercase()).apply()
    }

    private companion object {
        const val APP_STYLE_OLD_SETTINGS_KEY = "appstyle"
        const val APP_STYLE_ACCENT_COLOR = "mainAccentColor"
    }
}
