package com.ryosoftware.screen_off_tile

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {

    private val prefs by lazy { getSharedPreferences(SettingsViewModel.PREFERENCES_NAME, Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!ScreenOffAccessibilityService.isAccessibilityServiceEnabled(this)) {
            startActivity(Intent(this, SettingsActivity::class.java))
            finish()
            return
        }

        val fromTile = intent.getBooleanExtra(EXTRA_FROM_TILE, false)

        ScreenOffAccessibilityService.requestScreenOff(this, fromTile, prefs)

        finish()
    }

    companion object {
        const val EXTRA_FROM_TILE = ScreenOffAccessibilityService.EXTRA_FROM_TILE
    }
}