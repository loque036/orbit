package com.orbit.app.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class ThemeMode { SYSTEM, LIGHT, DARK }

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(
        runCatching { ThemeMode.valueOf(sp.getString("theme", null) ?: "") }.getOrDefault(ThemeMode.SYSTEM)
    )
    val themeMode: StateFlow<ThemeMode> = _themeMode

    private val _dynamicColor = MutableStateFlow(sp.getBoolean("dynamic_color", false))
    val dynamicColor: StateFlow<Boolean> = _dynamicColor

    private val _currency = MutableStateFlow(sp.getString("currency", null) ?: "EUR")
    val currency: StateFlow<String> = _currency

    private val _diaryLock = MutableStateFlow(sp.getBoolean("diary_lock", true))
    val diaryLock: StateFlow<Boolean> = _diaryLock

    fun setCurrency(code: String) {
        sp.edit { putString("currency", code) }
        _currency.value = code
    }

    fun setDiaryLock(enabled: Boolean) {
        sp.edit { putBoolean("diary_lock", enabled) }
        _diaryLock.value = enabled
    }

    var askedNotificationPermission: Boolean
        get() = sp.getBoolean("asked_notifications", false)
        set(value) = sp.edit { putBoolean("asked_notifications", value) }

    fun setThemeMode(mode: ThemeMode) {
        sp.edit { putString("theme", mode.name) }
        _themeMode.value = mode
    }

    fun setDynamicColor(enabled: Boolean) {
        sp.edit { putBoolean("dynamic_color", enabled) }
        _dynamicColor.value = enabled
    }

    companion object {
        const val FILE = "settings"
    }
}
