package com.example.myvoronesh.core.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.myvoronesh.core.platform.KeyValueStorage

class ThemeManager(private val storage: KeyValueStorage) {

    private val _isDarkTheme = mutableStateOf(storage.getBoolean(KEY_DARK_THEME, true))
    val isDarkTheme: Boolean
        get() = _isDarkTheme.value

    fun toggle() {
        setDarkTheme(!isDarkTheme)
    }

    fun setDarkTheme(enabled: Boolean) {
        _isDarkTheme.value = enabled
        storage.putBoolean(KEY_DARK_THEME, enabled)
    }

    companion object {
        private const val KEY_DARK_THEME = "dark_theme"
    }
}
