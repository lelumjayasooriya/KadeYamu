package com.geniusbuild.kadeyamu.utils

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

// Dark/light mode is a device-local preference, deliberately not synced to the user's
// account/Firestore — it stays with the device (SharedPreferences), not the login, so it
// works offline and doesn't change when a different account signs in on the same device.
object ThemePreferences {
    private const val PREFS_NAME = "theme_prefs"
    private const val KEY_THEME_MODE = "theme_mode"
    const val DEFAULT_THEME_MODE = "system" // system, light, dark

    private lateinit var prefs: SharedPreferences

    private val _themeMode = MutableStateFlow(DEFAULT_THEME_MODE)
    val themeMode: StateFlow<String> = _themeMode

    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _themeMode.value = prefs.getString(KEY_THEME_MODE, DEFAULT_THEME_MODE) ?: DEFAULT_THEME_MODE
    }

    fun setThemeMode(mode: String) {
        _themeMode.value = mode
        prefs.edit { putString(KEY_THEME_MODE, mode) }
    }
}
