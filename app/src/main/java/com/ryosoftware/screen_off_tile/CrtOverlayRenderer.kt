package com.ryosoftware.screen_off_tile

/**
 * Developed using OpenCode and based on electronBeamOffAnimationImplLocked() at
 * https://android.googlesource.com/platform/frameworks/native/+/a67e418e1fda219f6cc0a7e420bcf5cc4f9fe710/services/surfaceflinger/SurfaceFlinger.cpp
**/

import android.accessibilityservice.AccessibilityService
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.util.Log
import android.view.View
import android.view.WindowManager
import android.view.animation.LinearInterpolator
import androidx.annotation.RequiresApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.exp
import kotlin.time.Duration.Companion.milliseconds

const val CRT_ANIMATION_DURATION_MS = 500L

/**
 * Fraction of the whole animation that is spent collapsing the leftover scan
 * line horizontally; everything before that collapses the frame vertically.
 * Mirrors AOSP ElectronBeam.HSTRETCH_DURATION.
 */
private const val HORIZONTAL_STRETCH_DURATION = 0.5f
private const val VERTICAL_STRETCH_DURATION = 1.0f - HORIZONTAL_STRETCH_DURATION

/** How long to wait, after dismissing the shade, before grabbing the screen. */
private const val CAPTURE_SETTLE_MS = 300L

/**
 * How long to keep the black overlay after the display reports ACTION_SCREEN_OFF.
 * Removing it too early, while the system is still playing its own screen-off
 * transition, makes the underlying keyguard flash back into view.
 */
private const val SCREEN_OFF_GRACE_MS = 150L

/** Failsafe: tear the overlay down if the screen never reports OFF. */
private const val TEARDOWN_WATCHDOG_MS = 2500L

/**
 * Renders the AOSP "ElectronBeam" CRT screen-off animation on a full-screen
 * [WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY] window coming from
 * the accessibility service, so the turn-off never launches an activity (whose
 * window would flash while the system plays the un-overridable task-open
 * transition).
 *
 * Sequence: a transparent overlay is placed, the notification shade is
 * dismissed, the current display is captured through the accessibility
 * screenshot API and then drawn on the overlay, additively, collapsing onto a
 * horizontal scan line and finally off to black. The caller's [onFinished] is
 * invoked when the animation completes (typically to lock the screen).
 */
class CrtOverlayRenderer(private val service: AccessibilityService) {

    /** Runs on the main thread: window add/remove plus the capture hop. */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val windowManager by lazy {
        service.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    }

    private val view by lazy { CrtOverlayView(service) }

    private var running = false

    private var animator: ValueAnimator? = null

    private var teardownJob: Job? = null

    @RequiresApi(Build.VERSION_CODES.R)
    fun start(onFinished: () -> Unit) {
        if (running) return
        running = true
        scope.launch { animateTurnOff(onFinished) }
    }

    /** Stops the animation and tears the overlay down (service destroyed). */
    fun cancel() {
        teardown()
        scope.cancel()
    }

    /**
     * The display finished turning off. Keep the black overlay a little longer
     * so it does not uncover the keyguard mid-transition, then remove it.
     */
    fun onScreenOff() {
        if (!running) return

        teardownJob?.cancel()
        teardownJob = scope.launch {
            delay(SCREEN_OFF_GRACE_MS.milliseconds)
            teardown()
        }
    }

    /** The display is on again: make sure no stale overlay is left behind. */
    fun onScreenOn() {
        if (running) teardown()
    }

    private fun teardown() {
        teardownJob?.cancel()
        teardownJob = null

        animator?.removeAllListeners()
        animator?.cancel()
        animator = null

        removeView()
        view.clearFrame()
        running = false
    }

    @RequiresApi(Build.VERSION_CODES.R)
    @SuppressLint("WrongThread")
    private suspend fun animateTurnOff(onFinished: () -> Unit) {
        dismissShade()

        // Let the shade fully retract before capturing what is behind it. The
        // overlay is added AFTER the capture: a freshly added window has an
        // undrawn surface that otherwise shows up as black in the screenshot.
        delay(CAPTURE_SETTLE_MS.milliseconds)

        val frame = withContext(Dispatchers.Main) { ScreenOffAccessibilityService.captureScreen() }?.copy(Bitmap.Config.ARGB_8888, false)
        if (frame == null) {
            Log.d(BuildConfig.TAG, "Screenshot unavailable; using synthetic phosphor")
        }

        try {
            windowManager.addView(view, overlayLayoutParams())
        } catch (t: Throwable) {
            Log.e(BuildConfig.TAG, "Overlay addView failed", t)
            view.clearFrame()
            running = false
            return
        }

        // Paint the first frame immediately so the surface is never black.
        view.setFrame(frame)
        view.setLevel(1f)

        animator = ValueAnimator.ofFloat(1f, 0f).apply {
            duration = CRT_ANIMATION_DURATION_MS.toLong()
            interpolator = LinearInterpolator()
            addUpdateListener { view.setLevel(it.animatedValue as Float) }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    finish(onFinished)
                }
            })
            start()
        }
    }

    private fun dismissShade() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
        } else {
            service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
        }
    }

    /**
     * Locks the screen while the black overlay stays on top. The overlay is not
     * removed here: it waits for [onScreenOff] (or [onScreenOn]) so the display
     * has fully transitioned to OFF before the keyguard can be briefly exposed.
     */
    private fun finish(onFinished: () -> Unit) {
        view.setLevel(0f)
        scope.launch {
            onFinished()

            teardownJob?.cancel()
            teardownJob = launch {
                delay(TEARDOWN_WATCHDOG_MS.milliseconds)
                teardown()
            }
        }
    }

    private fun removeView() {
        try {
            windowManager.removeView(view)
        } catch (_: Throwable) {
            // Already detached.
        }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun overlayLayoutParams() = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
        PixelFormat.TRANSLUCENT
    ).apply {
        // Cover the whole display, including the area behind the status and
        // navigation bars, so the CRT animation hides every system window.
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        fitInsetsTypes = 0
    }
}

/**
 * Draws one frame of the CRT effect, mirroring the AOSP ElectronBeam math that
 * was previously implemented in Compose.
 */
internal class CrtOverlayView(context: Context) : View(context) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            blendMode = BlendMode.PLUS
        } else {
            @Suppress("DEPRECATION")
            xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
        }
    }

    private val srcRect = Rect()
    private val dstRect = RectF()

    var frame: Bitmap? = null
        private set

    private var level = 1f

    fun setFrame(bitmap: Bitmap?) {
        frame?.recycle()
        frame = bitmap
    }

    fun clearFrame() {
        frame?.recycle()
        frame = null
    }

    fun setLevel(value: Float) {
        level = value
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(Color.BLACK)
        val dw = width.toFloat()
        val dh = height.toFloat()
        if (dw <= 0f || dh <= 0f) return

        // AOSP draw(): while the beam is still above half the screen goes
        // through the vertical collapse, afterwards the horizontal one.
        if (level < HORIZONTAL_STRETCH_DURATION) {
            drawHStretch(canvas, 1f - level / HORIZONTAL_STRETCH_DURATION, dw, dh)
        } else {
            drawVStretch(canvas, 1f - (level - HORIZONTAL_STRETCH_DURATION) / VERTICAL_STRETCH_DURATION, dw, dh)
        }
    }

    /**
     * Vertical stage: the captured frame collapses onto a horizontal line, each
     * RGB channel at its own speed so the colors fan out while the overlap
     * builds into a bright white scan line. The final un-filtered pass is the
     * AOSP "white highlight".
     */
    private fun drawVStretch(canvas: Canvas, stretch: Float, dw: Float, dh: Float) {
        val bitmap = frame
        if (bitmap == null) {
            drawSynthetic(canvas, stretch, dw, dh)
            return
        }

        val ar = scurve(stretch, 7.5f)
        val ag = scurve(stretch, 8.0f)
        val ab = scurve(stretch, 8.5f)
        drawQuad(canvas, bitmap, vStretchQuad(ar, dw, dh), RED_ONLY)
        drawQuad(canvas, bitmap, vStretchQuad(ag, dw, dh), GREEN_ONLY)
        drawQuad(canvas, bitmap, vStretchQuad(ab, dw, dh), BLUE_ONLY)
        drawQuad(canvas, bitmap, vStretchQuad(ab, dw, dh), null)
    }

    private fun drawQuad(
        canvas: Canvas,
        bitmap: Bitmap,
        quad: RectF,
        filter: ColorMatrixColorFilter?
    ) {
        srcRect.set(0, 0, bitmap.width, bitmap.height)
        dstRect.set(quad)
        paint.colorFilter = filter
        canvas.drawBitmap(bitmap, srcRect, dstRect, paint)
    }

    /** Horizontal stage: the thin white line left behind collapses sideways. */
    private fun drawHStretch(canvas: Canvas, stretch: Float, dw: Float, dh: Float) {
        val ag = scurve(stretch, 8.0f)
        val w = 2f * dw * (1f - ag)
        val h = 1f
        val x = (dw - w) / 2f
        val y = (dh - h) / 2f
        val c = (1f - ag * 0.75f) * 255f
        paint.colorFilter = null
        paint.color = Color.rgb(c.toInt(), c.toInt(), c.toInt())
        canvas.drawRect(x, y, x + w, y + h, paint)
    }

    /** Fallback for devices that cannot produce a real screenshot. */
    private fun drawSynthetic(canvas: Canvas, stretch: Float, dw: Float, dh: Float) {
        val shrink = 1f - scurve(stretch, 4.0f)
        val bandHeight = 6f
        val totalHeight = dh * shrink
        val top = (dh - totalHeight) / 2f
        val count = (totalHeight / bandHeight).toInt().coerceAtLeast(0)
        paint.colorFilter = null
        for (i in 0 until count) {
            paint.color = PHOSPHOR_COLORS[i % PHOSPHOR_COLORS.size]
            canvas.drawRect(0f, top + i * bandHeight, dw, top + (i + 1) * bandHeight, paint)
        }
        paint.color = Color.WHITE
        canvas.drawRect(0f, dh / 2f - 1f, dw, dh / 2f + 1f, paint)
    }

    companion object {
        /** The AOSP "vertical stretch" quad: grows horizontally while sinking vertically. */
        private fun vStretchQuad(a: Float, dw: Float, dh: Float): RectF {
            val w = dw + dw * a
            val h = dh - dh * a
            val x = (dw - w) / 2f
            val y = (dh - h) / 2f
            return RectF(x, y, x + w, y + h)
        }

        /** AOSP ElectronBeam.scurve: sigmoid remap with scurve(0)=0, scurve(.5)=.5, scurve(1)=1. */
        private fun scurve(value: Float, s: Float): Float {
            val x = value - 0.5f
            val y = sigmoid(x, s) - 0.5f
            val v = sigmoid(0.5f, s) - 0.5f
            return y / v * 0.5f + 0.5f
        }

        private fun sigmoid(x: Float, s: Float): Float = 1f / (1f + exp(-x * s))

        private val RED_ONLY = ColorMatrixColorFilter(
            ColorMatrix(floatArrayOf(
                1f, 0f, 0f, 0f, 0f,
                0f, 0f, 0f, 0f, 0f,
                0f, 0f, 0f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            ))
        )

        private val GREEN_ONLY = ColorMatrixColorFilter(
            ColorMatrix(floatArrayOf(
                0f, 0f, 0f, 0f, 0f,
                0f, 1f, 0f, 0f, 0f,
                0f, 0f, 0f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            ))
        )

        private val BLUE_ONLY = ColorMatrixColorFilter(
            ColorMatrix(floatArrayOf(
                0f, 0f, 0f, 0f, 0f,
                0f, 0f, 0f, 0f, 0f,
                0f, 0f, 1f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            ))
        )

        private val PHOSPHOR_COLORS = intArrayOf(
            0xFFFF3B30.toInt(),
            0xFF34C759.toInt(),
            0xFF007AFF.toInt()
        )
    }
}