package com.example.bot

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.util.DisplayMetrics
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent

/**
 * Real Android AccessibilityService that injects touch gestures (tap, long-press mine,
 * joystick walk, and camera look swipes) inside Minecraft when enabled by the user.
 */
class BotAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        BotEngineController.setAccessibilityEnabled(true)
        BotEngineController.addLog(
            LogLevel.SUCCESS,
            "TOUCH",
            "تم تفعيل خدمة اللمس التلقائي (Accessibility) بنجاح"
        )
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return
        if (pkg == "com.mojang.minecraftpe" || pkg == "com.mojang.minecrafttrialpe") {
            BotEngineController.onMinecraftForegroundDetected()
        }
    }

    override fun onInterrupt() {
        BotEngineController.addLog(LogLevel.WARN, "TOUCH", "تمت مقاطعة خدمة اللمس مؤقتاً")
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        BotEngineController.setAccessibilityEnabled(false)
        BotEngineController.addLog(LogLevel.WARN, "TOUCH", "تم فصل خدمة اللمس التلقائي")
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) {
            instance = null
        }
        BotEngineController.setAccessibilityEnabled(false)
    }

    private fun getScreenDimensions(): Pair<Int, Int> {
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            val bounds = wm.currentWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(metrics)
            metrics.widthPixels to metrics.heightPixels
        }
    }

    fun performTap(normX: Float, normY: Float, durationMs: Long = 85L): Boolean {
        val (w, h) = getScreenDimensions()
        val x = (normX.coerceIn(0.02f, 0.98f) * w)
        val y = (normY.coerceIn(0.02f, 0.98f) * h)
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs.coerceAtLeast(40L))
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    fun performHold(normX: Float, normY: Float, durationMs: Long = 1200L): Boolean {
        val (w, h) = getScreenDimensions()
        val x = (normX.coerceIn(0.02f, 0.98f) * w)
        val y = (normY.coerceIn(0.02f, 0.98f) * h)
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs.coerceIn(150L, 4500L))
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    fun performSwipe(
        startNormX: Float,
        startNormY: Float,
        endNormX: Float,
        endNormY: Float,
        durationMs: Long = 400L,
    ): Boolean {
        val (w, h) = getScreenDimensions()
        val x1 = (startNormX.coerceIn(0.02f, 0.98f) * w)
        val y1 = (startNormY.coerceIn(0.02f, 0.98f) * h)
        val x2 = (endNormX.coerceIn(0.02f, 0.98f) * w)
        val y2 = (endNormY.coerceIn(0.02f, 0.98f) * h)
        val path = Path().apply {
            moveTo(x1, y1)
            lineTo(x2, y2)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs.coerceIn(120L, 2500L))
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    companion object {
        @Volatile
        var instance: BotAccessibilityService? = null
            private set
    }
}
