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

    private val _waterGoalMl = MutableStateFlow(sp.getInt("water_goal_ml", 2000))
    /** Daily water goal in millilitres. */
    val waterGoalMl: StateFlow<Int> = _waterGoalMl

    private val _glassMl = MutableStateFlow(sp.getInt("glass_ml", 250))
    /** How much one tap on "+ glass" adds. */
    val glassMl: StateFlow<Int> = _glassMl

    fun setWaterGoal(ml: Int) {
        sp.edit { putInt("water_goal_ml", ml) }
        _waterGoalMl.value = ml
    }

    fun setGlass(ml: Int) {
        sp.edit { putInt("glass_ml", ml) }
        _glassMl.value = ml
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
