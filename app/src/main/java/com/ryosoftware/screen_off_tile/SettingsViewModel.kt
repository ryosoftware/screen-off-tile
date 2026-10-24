package com.ryosoftware.screen_off_tile

import android.app.Application
import android.content.Context
import android.os.PowerManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application
    private val prefs = app.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    var hasPermission by mutableStateOf(false)
        private set
    var isIgnoringBatteryOptimizations by mutableStateOf(false)
        private set
    var vibrationEnabled by mutableStateOf(true)
        private set
    var vibrationOnlyFromTile by mutableStateOf(false)
        private set
    var tileActive by mutableStateOf(true)
        private set
    var turnOffAnimation by mutableStateOf(ANIMATION_NONE)
        private set

    var turnOffAnimationFromTile by mutableStateOf(ANIMATION_NONE)
        private set

    fun refresh() {
        hasPermission = ScreenOffAccessibilityService.isAccessibilityServiceEnabled(app)
        isIgnoringBatteryOptimizations = checkIgnoringBatteryOptimizations()
        vibrationEnabled = prefs.getBoolean(PREF_VIBRATION_ENABLED, true)
        vibrationOnlyFromTile = prefs.getBoolean(PREF_VIBRATE_ONLY_FROM_TILE, false)
        tileActive = prefs.getBoolean(PREF_TILE_ACTIVE, true)
        turnOffAnimation = prefs.getString(PREF_ANIMATION, ANIMATION_NONE) ?: ANIMATION_NONE
        turnOffAnimationFromTile = prefs.getString(PREF_ANIMATION_FROM_TILE, ANIMATION_NONE) ?: ANIMATION_NONE
    }

    fun updateVibrationEnabled(enabled: Boolean) {
        vibrationEnabled = enabled
        prefs.edit { putBoolean(PREF_VIBRATION_ENABLED, enabled) }
    }

    fun updateVibrationOnlyFromTile(onlyFromTile: Boolean) {
        vibrationOnlyFromTile = onlyFromTile
        prefs.edit { putBoolean(PREF_VIBRATE_ONLY_FROM_TILE, onlyFromTile) }
    }

    fun updateTileActive(active: Boolean) {
        tileActive = active
        prefs.edit {
            putBoolean(PREF_TILE_ACTIVE, active)
            commit()
        }
        ScreenOffTileService.requestListeningState(app)
    }

    fun updateTurnOffAnimation(value: String) {
        turnOffAnimation = value
        prefs.edit { putString(PREF_ANIMATION, value) }
    }

    fun updateTurnOffAnimationFromTile(value: String) {
        turnOffAnimationFromTile = value
        prefs.edit { putString(PREF_ANIMATION_FROM_TILE, value) }
    }

    private fun checkIgnoringBatteryOptimizations(): Boolean {
        val pm = app.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return pm.isIgnoringBatteryOptimizations(app.packageName)
    }

    companion object {
        const val PREFERENCES_NAME = "screen_off_prefs"
        const val PREF_VIBRATION_ENABLED = "vibration_enabled"
        const val PREF_VIBRATE_ONLY_FROM_TILE = "vibrate_only_from_tile"
        const val PREF_TILE_ACTIVE = "tile_active"
        const val PREF_ANIMATION = "turn_off_animation"
        const val PREF_ANIMATION_FROM_TILE = "turn_off_animation_from_tile"
        const val ANIMATION_NONE = "none"
        const val ANIMATION_CRT = "crt"
    }
}
