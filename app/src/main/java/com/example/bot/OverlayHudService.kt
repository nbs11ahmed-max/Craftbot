package com.example.bot

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Floating draggable HUD overlay rendered directly above Minecraft using SYSTEM_ALERT_WINDOW.
 * Built with lightweight native Views for rock-solid WindowManager stability.
 */
class OverlayHudService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var windowManager: WindowManager? = null
    private var rootView: LinearLayout? = null
    private var params: WindowManager.LayoutParams? = null
    private var isExpanded = false

    private var collapsedBadge: LinearLayout? = null
    private var expandedPanel: LinearLayout? = null
    private var stageText: TextView? = null
    private var visionText: TextView? = null
    private var statusDot: View? = null
    private var playPauseBtn: TextView? = null
    private var progressBar: ProgressBar? = null
    private var timerText: TextView? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        if (!Settings.canDrawOverlays(this)) {
            BotEngineController.addLog(
                LogLevel.WARN,
                "HUD",
                "صلاحية الظهور فوق التطبيقات غير مفعّلة"
            )
            stopSelf()
            return
        }

        setupOverlayView()
        BotEngineController.setOverlayRunning(true)
        BotEngineController.addLog(
            LogLevel.SUCCESS,
            "HUD",
            "تم تشغيل الشريط العائم فوق الشاشة — افتح Minecraft الآن"
        )

        serviceScope.launch {
            BotEngineController.state.collectLatest { snapshot ->
                updateHudUi(snapshot)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_OVERLAY -> {
                BotEngineController.emergencyStop()
                stopSelf()
            }
            ACTION_EMERGENCY_STOP -> {
                BotEngineController.emergencyStop()
            }
        }
        return START_STICKY
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics
    ).toInt()

    @SuppressLint("ClickableViewAccessibility")
    private fun setupOverlayView() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(14)
            y = dp(120)
        }
        params = lp

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        // --- Collapsed Floating Bubble ---
        val bubble = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(9), dp(14), dp(9))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#E60D141E"))
                cornerRadius = dp(24).toFloat()
                setStroke(dp(1), Color.parseColor("#00E5FF"))
            }
        }
        val dot = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(10), dp(10)).apply {
                marginEnd = dp(8)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#00E5FF"))
            }
        }
        statusDot = dot
        val bubbleLabel = TextView(this).apply {
            text = "CraftBot"
            setTextColor(Color.parseColor("#F1F5F9"))
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
        }
        bubble.addView(dot)
        bubble.addView(bubbleLabel)
        collapsedBadge = bubble

        // --- Expanded Control Panel ---
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(dp(230), LinearLayout.LayoutParams.WRAP_CONTENT)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F00A0E14"))
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), Color.parseColor("#2C3B52"))
            }
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleTv = TextView(this).apply {
            text = "◆ CraftBot HUD"
            setTextColor(Color.parseColor("#00E5FF"))
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val timerTv = TextView(this).apply {
            text = "00:00"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setPadding(0, 0, dp(8), 0)
        }
        timerText = timerTv
        val collapseBtn = makePillButton("—", "#1E293B", "#F1F5F9").apply {
            setPadding(dp(10), dp(3), dp(10), dp(3))
            setOnClickListener { toggleExpanded(false) }
        }
        headerRow.addView(titleTv)
        headerRow.addView(timerTv)
        headerRow.addView(collapseBtn)

        val stageTv = TextView(this).apply {
            text = "المرحلة: التعرف على العالم"
            setTextColor(Color.parseColor("#F1F5F9"))
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(8), 0, dp(2))
        }
        stageText = stageTv

        val visionTv = TextView(this).apply {
            text = "الرؤية: جاري المسح..."
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 11f
            setPadding(0, 0, 0, dp(6))
        }
        visionText = visionTv

        val pBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(6)
            ).apply {
                bottomMargin = dp(10)
            }
        }
        progressBar = pBar

        val actionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val playBtn = makePillButton("تشغيل", "#22C55E", "#04210E").apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(4)
            }
            setOnClickListener { BotEngineController.togglePlayPause() }
        }
        playPauseBtn = playBtn
        val nextBtn = makePillButton("التالي", "#00363E", "#00E5FF").apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(4)
            }
            setOnClickListener { BotEngineController.advanceToNextStage() }
        }
        val stopBtn = makePillButton("إيقاف", "#EF4444", "#FFFFFF").apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { BotEngineController.emergencyStop() }
        }
        actionRow.addView(playBtn)
        actionRow.addView(nextBtn)
        actionRow.addView(stopBtn)

        val footerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, 0)
        }
        val openAppBtn = makePillButton("فتح التطبيق", "#182230", "#E2E8F0").apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(4)
            }
            setOnClickListener {
                val i = Intent(this@OverlayHudService, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                startActivity(i)
            }
        }
        val closeHudBtn = makePillButton("إغلاق الشريط", "#182230", "#94A3B8").apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { stopSelf() }
        }
        footerRow.addView(openAppBtn)
        footerRow.addView(closeHudBtn)

        panel.addView(headerRow)
        panel.addView(stageTv)
        panel.addView(visionTv)
        panel.addView(pBar)
        panel.addView(actionRow)
        panel.addView(footerRow)
        expandedPanel = panel

        // Drag handler on both bubble and header
        val touchListener = object : View.OnTouchListener {
            var initialX = 0
            var initialY = 0
            var touchX = 0f
            var touchY = 0f
            var moved = false

            override fun onTouch(v: View?, event: MotionEvent): Boolean {
                val layoutParams = params ?: return false
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = layoutParams.x
                        initialY = layoutParams.y
                        touchX = event.rawX
                        touchY = event.rawY
                        moved = false
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (event.rawX - touchX).toInt()
                        val dy = (event.rawY - touchY).toInt()
                        if (kotlin.math.abs(dx) > 6 || kotlin.math.abs(dy) > 6) {
                            moved = true
                        }
                        layoutParams.x = initialX + dx
                        layoutParams.y = initialY + dy
                        windowManager?.updateViewLayout(container, layoutParams)
                        return true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (!moved && v === bubble) {
                            toggleExpanded(true)
                        }
                        return true
                    }
                }
                return false
            }
        }

        bubble.setOnTouchListener(touchListener)
        headerRow.setOnTouchListener(touchListener)

        container.addView(bubble)
        container.addView(panel)
        rootView = container

        try {
            windowManager?.addView(container, lp)
        } catch (e: Exception) {
            BotEngineController.addLog(
                LogLevel.WARN,
                "HUD",
                "تعذر إضافة الشريط العائم: ${e.message ?: "خطأ"}"
            )
            stopSelf()
        }
    }

    private fun makePillButton(label: String, bgHex: String, textHex: String): TextView {
        return TextView(this).apply {
            text = label
            gravity = Gravity.CENTER
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(textHex))
            setPadding(dp(8), dp(7), dp(8), dp(7))
            background = GradientDrawable().apply {
                setColor(Color.parseColor(bgHex))
                cornerRadius = dp(10).toFloat()
            }
        }
    }

    private fun toggleExpanded(expand: Boolean) {
        isExpanded = expand
        collapsedBadge?.visibility = if (expand) View.GONE else View.VISIBLE
        expandedPanel?.visibility = if (expand) View.VISIBLE else View.GONE
    }

    private fun updateHudUi(snapshot: BotUiSnapshot) {
        stageText?.text = "${snapshot.currentStage.order}/7 • ${snapshot.currentStage.titleAr}"
        val visionLabel = if (snapshot.visionActive) {
            "${snapshot.detectedBlock.labelAr} (${snapshot.visionConfidence}%)"
        } else {
            "محلل الشاشة متوقف"
        }
        visionText?.text = "الرؤية: $visionLabel"
        progressBar?.progress = (snapshot.overallProgress * 100).toInt()
        timerText?.text = formatDuration(snapshot.totalElapsedSeconds)

        val dotColor = when (snapshot.runState) {
            BotRunState.RUNNING -> "#22C55E"
            BotRunState.PAUSED -> "#F59E0B"
            BotRunState.STOPPED -> "#EF4444"
            else -> "#00E5FF"
        }
        (statusDot?.background as? GradientDrawable)?.setColor(Color.parseColor(dotColor))

        playPauseBtn?.apply {
            if (snapshot.runState == BotRunState.RUNNING) {
                text = "إيقاف مؤقت"
                (background as? GradientDrawable)?.setColor(Color.parseColor("#F59E0B"))
            } else {
                text = "تشغيل"
                (background as? GradientDrawable)?.setColor(Color.parseColor("#22C55E"))
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
        rootView?.let {
            try {
                windowManager?.removeView(it)
            } catch (_: Exception) {
            }
        }
        rootView = null
        BotEngineController.setOverlayRunning(false)
        BotEngineController.addLog(LogLevel.INFO, "HUD", "تم إغلاق الشريط العائم")
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_bot_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_bot_desc)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val openPending = PendingIntent.getActivity(
            this, 0, openIntent, PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = Intent(this, OverlayHudService::class.java).apply {
            action = ACTION_STOP_OVERLAY
        }
        val stopPending = PendingIntent.getService(
            this, 1, stopIntent, PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.notification_overlay_title))
            .setContentText(getString(R.string.notification_overlay_text))
            .setContentIntent(openPending)
            .setOngoing(true)
            .addAction(0, getString(R.string.action_stop_bot), stopPending)
            .build()
    }

    companion object {
        const val ACTION_STOP_OVERLAY = "com.example.bot.STOP_OVERLAY"
        const val ACTION_EMERGENCY_STOP = "com.example.bot.EMERGENCY_STOP"
        private const val CHANNEL_ID = "craftbot_overlay_channel"
        private const val NOTIFICATION_ID = 2001
    }
}

fun formatDuration(totalSeconds: Long): String {
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format("%02d:%02d", minutes, seconds)
}
