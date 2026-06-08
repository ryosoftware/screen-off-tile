package com.ryosoftware.screen_off_tile

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val hasPermission = ScreenOffAccessibilityService.isAccessibilityServiceEnabled(this)

        if (hasPermission) {
            val fromTile = intent.getBooleanExtra(EXTRA_FROM_TILE, false)
            ScreenOffAccessibilityService.turnScreenOff(this, fromTile)
            finish()
        } else {
            val intent = Intent(this, SettingsActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            startActivity(intent)
            finish()
        }
    }

    companion object {
        const val EXTRA_FROM_TILE = ScreenOffAccessibilityService.EXTRA_FROM_TILE
    }
}
