package com.example.bot

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R

/**
 * Foreground service using MediaProjection to capture screen frames and perform
 * lightweight color/HSV block signature recognition at the center crosshair.
 */
class ScreenVisionService : Service() {

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var lastAnalysisMs = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        ensureNotificationChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
            ?: Activity.RESULT_CANCELED
        val dataIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent?.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra(EXTRA_RESULT_DATA)
        }

        if (resultCode == Activity.RESULT_OK && dataIntent != null) {
            startProjection(resultCode, dataIntent)
        } else {
            BotEngineController.addLog(
                LogLevel.WARN,
                "VISION",
                "لم يتم منح إذن التقاط الشاشة — يعمل البوت بدون رؤية مباشرة"
            )
            stopSelf()
        }

        return START_NOT_STICKY
    }

    private fun startProjection(resultCode: Int, data: Intent) {
        try {
            val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val projection = mgr.getMediaProjection(resultCode, data) ?: return
            mediaProjection = projection

            projection.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    stopSelf()
                }
            }, mainHandler)

            val metrics = resources.displayMetrics
            // Downscale for fast, battery-friendly pixel classification
            val width = (metrics.widthPixels / 4).coerceIn(160, 480)
            val height = (metrics.heightPixels / 4).coerceIn(120, 320)
            val density = metrics.densityDpi

            val reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
            imageReader = reader
            reader.setOnImageAvailableListener({ r ->
                val now = System.currentTimeMillis()
                val image = r.acquireLatestImage() ?: return@setOnImageAvailableListener
                try {
                    if (now - lastAnalysisMs >= ANALYSIS_INTERVAL_MS) {
                        lastAnalysisMs = now
                        analyzeCenterRegion(image.planes[0], image.width, image.height)
                    }
                } finally {
                    image.close()
                }
            }, mainHandler)

            virtualDisplay = projection.createVirtualDisplay(
                "CraftBotVisionDisplay",
                width,
                height,
                density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface,
                null,
                mainHandler
            )

            BotEngineController.setVisionActive(true)
            BotEngineController.addLog(
                LogLevel.SUCCESS,
                "VISION",
                "تم تفعيل محلل الشاشة الفوري (${width}x${height})"
            )
        } catch (e: Exception) {
            BotEngineController.setVisionActive(false)
            BotEngineController.addLog(
                LogLevel.WARN,
                "VISION",
                "تعذر بدء محلل الشاشة: ${e.message ?: "خطأ غير معروف"}"
            )
            stopSelf()
        }
    }

    private fun analyzeCenterRegion(
        plane: android.media.Image.Plane,
        width: Int,
        height: Int,
    ) {
        val buffer = plane.buffer
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride

        val cx = width / 2
        val cy = height / 2
        val radius = 12

        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var count = 0

        for (y in (cy - radius).coerceAtLeast(0) until (cy + radius).coerceAtMost(height)) {
            for (x in (cx - radius).coerceAtLeast(0) until (cx + radius).coerceAtMost(width)) {
                val offset = y * rowStride + x * pixelStride
                if (offset + 2 < buffer.limit()) {
                    val r = buffer.get(offset).toInt() and 0xFF
                    val g = buffer.get(offset + 1).toInt() and 0xFF
                    val b = buffer.get(offset + 2).toInt() and 0xFF
                    rSum += r
                    gSum += g
                    bSum += b
                    count++
                }
            }
        }
        if (count == 0) return

        val avgR = (rSum / count).toInt()
        val avgG = (gSum / count).toInt()
        val avgB = (bSum / count).toInt()
        val hsv = FloatArray(3)
        Color.RGBToHSV(avgR, avgG, avgB, hsv)
        val hue = hsv[0]
        val sat = hsv[1]
        val value = hsv[2]

        val (block, confidence) = classifyBlock(hue, sat, value)
        BotEngineController.updateVisionDetection(block, confidence)
    }

    private fun classifyBlock(hue: Float, sat: Float, value: Float): Pair<DetectedBlock, Int> {
        return when {
            // Lava hazard: very bright saturated orange/red
            (hue < 28f || hue > 345f) && sat > 0.65f && value > 0.55f ->
                DetectedBlock.LAVA to 88
            // Diamond ore signature: glowing cyan/turquoise
            hue in 168f..202f && sat > 0.45f && value > 0.45f ->
                DetectedBlock.DIAMOND to 84
            // Open sky: bright blue/light blue
            hue in 195f..235f && sat > 0.25f && value > 0.62f ->
                DetectedBlock.SKY to 81
            // Wood log / bark: warm brown mid-low brightness
            hue in 18f..45f && sat in 0.25f..0.72f && value in 0.16f..0.58f ->
                DetectedBlock.WOOD to 78
            // Grass / Leaves: green band
            hue in 75f..150f && sat > 0.25f && value in 0.18f..0.72f ->
                DetectedBlock.FOLIAGE to 76
            // Iron ore: warm light grey / peach undertone
            sat in 0.10f..0.28f && value in 0.45f..0.76f && hue in 15f..42f ->
                DetectedBlock.IRON to 68
            // Stone: low saturation neutral grey
            sat < 0.16f && value in 0.22f..0.68f ->
                DetectedBlock.STONE to 74
            else -> DetectedBlock.UNKNOWN to 40
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        virtualDisplay?.release()
        virtualDisplay = null
        imageReader?.close()
        imageReader = null
        mediaProjection?.stop()
        mediaProjection = null
        BotEngineController.setVisionActive(false)
        BotEngineController.addLog(LogLevel.INFO, "VISION", "تم إيقاف محلل الشاشة")
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_bot_name),
                NotificationManager.IMPORTANCE_LOW
            )
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val openPending = PendingIntent.getActivity(
            this, 0, openIntent, PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("CraftBot — محلل العالم نشط")
            .setContentText("يتم تحليل مركز الشاشة للتعرف على البلوكات")
            .setContentIntent(openPending)
            .setOngoing(true)
            .build()
    }

    companion object {
        const val ACTION_STOP = "com.example.bot.VISION_STOP"
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"
        private const val CHANNEL_ID = "craftbot_vision_channel"
        private const val NOTIFICATION_ID = 2002
        private const val ANALYSIS_INTERVAL_MS = 450L
    }
}
