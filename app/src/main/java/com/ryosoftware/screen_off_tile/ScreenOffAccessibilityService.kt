package com.ryosoftware.screen_off_tile

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.util.Log
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import androidx.annotation.RequiresApi
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

@SuppressLint("AccessibilityPolicy")
class ScreenOffAccessibilityService : AccessibilityService() {

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            dismissShade()
            vibrateBriefly(intent.getBooleanExtra(EXTRA_FROM_TILE, false))
            performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
        }
    }

    private val prefs = lazy { getSharedPreferences(SettingsViewModel.PREFERENCES_NAME, Context.MODE_PRIVATE) }

    private val crtRenderer = CrtOverlayRenderer(this)

    @RequiresApi(Build.VERSION_CODES.R)
    internal fun startCrtTurnOff(fromTile: Boolean) {
        crtRenderer.start(onFinished = { lockNow(fromTile) })
    }

    private fun lockNow(fromTile: Boolean) {
        vibrateBriefly(fromTile)
        performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
    }

    private fun dismissShade() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
        } else {
            performGlobalAction(GLOBAL_ACTION_BACK)
        }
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

        instance = this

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

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null

        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        crtRenderer.cancel()
        try { unregisterReceiver(receiver) } catch (_: Exception) {}
        super.onDestroy()
    }

    companion object {
        const val ACTION_TURN_SCREEN_OFF = BuildConfig.APPLICATION_ID + ".TURN_SCREEN_OFF"
        const val EXTRA_FROM_TILE = "from_tile"

        @Volatile
        private var instance: ScreenOffAccessibilityService? = null

        suspend fun captureScreen(): Bitmap? {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                Log.d(BuildConfig.TAG, "captureScreen: API < R, unavailable")
                return null
            }

            val service = instance ?: run {
                Log.d(BuildConfig.TAG, "captureScreen: no service instance")
                return null
            }

            val info = service.serviceInfo
            if (info == null) {
                Log.d(BuildConfig.TAG, "captureScreen: no serviceInfo")
                return null
            }

            if (info.capabilities and AccessibilityServiceInfo.CAPABILITY_CAN_TAKE_SCREENSHOT == 0) {
                Log.d(BuildConfig.TAG, "captureScreen: CAPABILITY_CAN_TAKE_SCREENSHOT missing")
                return null
            }

            val executor = Executors.newSingleThreadExecutor()
            return try {
                suspendCancellableCoroutine { cont ->
                    cont.invokeOnCancellation { executor.shutdownNow() }
                    try {
                        service.takeScreenshot(
                            Display.DEFAULT_DISPLAY,
                            executor,
                            object : TakeScreenshotCallback {
                                override fun onSuccess(result: ScreenshotResult) {
                                    val frame = result.hardwareBuffer.let { buffer ->
                                        try {
                                            Bitmap.wrapHardwareBuffer(buffer, result.colorSpace)
                                        } catch (t: Throwable) {
                                            Log.e(BuildConfig.TAG, "wrapHardwareBuffer failed", t)
                                            null
                                        } finally {
                                            buffer.close()
                                        }
                                    }
                                    if (frame == null) {
                                        Log.d(BuildConfig.TAG, "captureScreen: onSuccess but empty frame")
                                    } else {
                                        Log.d(BuildConfig.TAG, "captureScreen: ${frame.width}x${frame.height}")
                                    }
                                    cont.resume(frame)
                                }

                                override fun onFailure(errorCode: Int) {
                                    Log.e(BuildConfig.TAG, "takeScreenshot failed: $errorCode")
                                    cont.resume(null)
                                }
                            }
                        )
                    } catch (t: Throwable) {
                        Log.e(BuildConfig.TAG, "takeScreenshot failed", t)
                        cont.resume(null)
                    }
                }
            } finally {
                executor.shutdown()
            }
        }

        fun isAccessibilityServiceEnabled(context: Context): Boolean {
            val pref = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            return pref.contains("${context.packageName}/${ScreenOffAccessibilityService::class.java.name}")
        }

        private fun turnScreenOff(context: Context, fromTile: Boolean = false) {
            context.sendBroadcast(Intent(ACTION_TURN_SCREEN_OFF).setPackage(context.packageName).apply {
                putExtra(EXTRA_FROM_TILE, fromTile)
            })
        }

        private fun requestCrtTurnOff(context: Context, fromTile: Boolean = false) {
            val service = instance

            if ((service != null) && (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)) {
                service.startCrtTurnOff(fromTile)
            } else {
                turnScreenOff(context, fromTile)
            }
        }

        fun requestScreenOff(context: Context, fromTile: Boolean = false, prefs: SharedPreferences) {
            val animation = prefs.getString(SettingsViewModel.PREF_ANIMATION, SettingsViewModel.ANIMATION_NONE) ?: SettingsViewModel.ANIMATION_NONE

            if ((animation == SettingsViewModel.ANIMATION_CRT) && (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)) {
                requestCrtTurnOff(context, fromTile)
            } else {
                turnScreenOff(context, fromTile)
            }
        }
    }
}
