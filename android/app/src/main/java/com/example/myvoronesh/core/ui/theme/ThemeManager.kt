package com.example.myvoronesh.core.ui.theme

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class ThemeManager(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    var isDarkTheme by mutableStateOf(prefs.getBoolean(KEY_DARK_THEME, false))
        private set

    fun toggle() {
        setDarkTheme(!isDarkTheme)
    }

    fun setDarkTheme(enabled: Boolean) {
        isDarkTheme = enabled
        prefs.edit().putBoolean(KEY_DARK_THEME, enabled).apply()
    }

    companion object {
        private const val PREFS_NAME = "app_prefs"
        private const val KEY_DARK_THEME = "dark_theme"
    }
}
