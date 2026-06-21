package com.ryosoftware.screen_off_tile

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityEvent

@SuppressLint("AccessibilityPolicy")
class ScreenOffAccessibilityService : AccessibilityService() {

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            vibrateBriefly(intent.getBooleanExtra(EXTRA_FROM_TILE, false))
            performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
        }
    }

    private val prefs = lazy {
        getSharedPreferences(SettingsViewModel.PREFERENCES_NAME, Context.MODE_PRIVATE)
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    private fun vibrateBriefly(fromTile: Boolean) {
        if (!prefs.value.getBoolean(SettingsViewModel.PREF_VIBRATION_ENABLED, true)) return
        if (prefs.value.getBoolean(SettingsViewModel.PREF_VIBRATE_ONLY_FROM_TILE, false) && !fromTile) return

        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator
        } else {
            getSystemService(VIBRATOR_SERVICE) as Vibrator
        }
        val effect = VibrationEffect.createOneShot(20, VibrationEffect.DEFAULT_AMPLITUDE)
        vibrator.vibrate(effect)
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    override fun onServiceConnected() {
        super.onServiceConnected()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(receiver, IntentFilter(ACTION_TURN_SCREEN_OFF), Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnsafeRegisteredReceiver")
            registerReceiver(receiver, IntentFilter(ACTION_TURN_SCREEN_OFF))
        }
        Log.d(BuildConfig.TAG, "Accessibility service connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {
        Log.d(BuildConfig.TAG, "Accessibility service interrupted")
    }

    override fun onDestroy() {
        try { unregisterReceiver(receiver) } catch (_: Exception) {}
        super.onDestroy()
    }

    companion object {
        const val ACTION_TURN_SCREEN_OFF = BuildConfig.APPLICATION_ID + ".TURN_SCREEN_OFF"
        const val EXTRA_FROM_TILE = "from_tile"

        fun isAccessibilityServiceEnabled(context: Context): Boolean {
            val pref = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            return pref.contains("${context.packageName}/${ScreenOffAccessibilityService::class.java.name}")
        }

        fun turnScreenOff(context: Context, fromTile: Boolean = false) {
            context.sendBroadcast(Intent(ACTION_TURN_SCREEN_OFF).setPackage(context.packageName).apply {
                putExtra(EXTRA_FROM_TILE, fromTile)
            })
        }
    }
}
