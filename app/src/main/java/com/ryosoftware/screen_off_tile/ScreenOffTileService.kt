package com.ryosoftware.screen_off_tile

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class ScreenOffTileService : TileService() {
    private val prefs by lazy { getSharedPreferences(SettingsViewModel.PREFERENCES_NAME, Context.MODE_PRIVATE) }

    override fun onStartListening() {
        super.onStartListening()

        updateTile()
    }

    override fun onStopListening() {
        super.onStopListening()
    }

    override fun onClick() {
        runCatching {
            if (ScreenOffAccessibilityService.isAccessibilityServiceEnabled(this)) {
                ScreenOffAccessibilityService.requestScreenOff(this, true, prefs)
                return
            }

            val intent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION
                putExtra(MainActivity.EXTRA_FROM_TILE, true)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startActivityAndCollapse(
                    PendingIntent.getActivity(
                        this, 0, intent,
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                    )
                )
            } else {
                @SuppressLint("StartActivityAndCollapseDeprecated")
                startActivityAndCollapse(intent)
            }
        }
    }

    private fun updateTile() {
        val tile = qsTile
        tile.state = when {
            ScreenOffAccessibilityService.isAccessibilityServiceEnabled(this) ->
                if (prefs.getBoolean(SettingsViewModel.PREF_TILE_ACTIVE, true)) Tile.STATE_ACTIVE
                else Tile.STATE_INACTIVE

            else -> Tile.STATE_UNAVAILABLE
        }
        tile.updateTile()
    }

    companion object {
        fun requestListeningState(context: Context) {
            val component = ComponentName(context.packageName, ScreenOffTileService::class.java.name)

            requestListeningState(context, component)
        }
    }
}
