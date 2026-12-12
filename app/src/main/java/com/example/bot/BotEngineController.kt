package com.example.bot

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

/**
 * Shared reactive controller for CraftBot state, speedrun progression engine,
 * permission checks, calibration persistence, and live action logs.
 */
object BotEngineController {

    private const val PREFS_NAME = "craftbot_prefs"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val logIdCounter = AtomicLong(1L)
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

    private val _state = MutableStateFlow(BotUiSnapshot())
    val state: StateFlow<BotUiSnapshot> = _state.asStateFlow()

    private var botLoopJob: Job? = null
    private var timerJob: Job? = null
    private var appContext: Context? = null
    private var lastMinecraftPingMs = 0L

    fun initialize(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        loadPreferences(ctx)
        refreshSystemStatus(ctx)
        if (_state.value.logs.isEmpty()) {
            addLog(
                LogLevel.INFO,
                "CORE",
                "تم تجهيز محرك CraftBot — فعّل الصلاحيات ثم شغّل الشريط العائم"
            )
        }
    }

    fun refreshSystemStatus(context: Context) {
        val overlayGranted = Settings.canDrawOverlays(context)
        val accessibilityGranted = isAccessibilityServiceEnabled(context) ||
            BotAccessibilityService.instance != null
        val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val mcInstalled = isMinecraftInstalled(context)

        _state.update {
            it.copy(
                overlayPermissionGranted = overlayGranted,
                accessibilityEnabled = accessibilityGranted,
                notificationPermissionGranted = notifGranted,
                minecraftInstalled = mcInstalled,
            )
        }
    }

    private fun isAccessibilityServiceEnabled(context: Context): Boolean {
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
            ?: return false
        val enabledServices = am.getEnabledAccessibilityServiceList(
            AccessibilityServiceInfo.FEEDBACK_ALL_MASK
        )
        val expectedPkg = context.packageName
        return enabledServices.any { info ->
            val serviceInfo = info.resolveInfo?.serviceInfo
            serviceInfo?.packageName == expectedPkg &&
                serviceInfo.name.contains("BotAccessibilityService")
        }
    }

    private fun isMinecraftInstalled(context: Context): Boolean {
        val pm = context.packageManager
        val packages = listOf("com.mojang.minecraftpe", "com.mojang.minecrafttrialpe")
        return packages.any { pkg ->
            try {
                pm.getPackageInfo(pkg, 0)
                true
            } catch (_: PackageManager.NameNotFoundException) {
                false
            }
        }
    }

    fun launchMinecraft(context: Context): Boolean {
        val pm = context.packageManager
        val packages = listOf("com.mojang.minecraftpe", "com.mojang.minecrafttrialpe")
        for (pkg in packages) {
            val intent = pm.getLaunchIntentForPackage(pkg)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                addLog(LogLevel.INFO, "GAME", "تم فتح لعبة Minecraft — البوت جاهز فوق الشاشة")
                return true
            }
        }
        addLog(LogLevel.WARN, "GAME", "لم يتم العثور على Minecraft مثبتة على هذا الجهاز")
        return false
    }

    fun setAccessibilityEnabled(enabled: Boolean) {
        _state.update { it.copy(accessibilityEnabled = enabled) }
    }

    fun setOverlayRunning(running: Boolean) {
        _state.update { it.copy(overlayRunning = running) }
    }

    fun setVisionActive(active: Boolean) {
        _state.update {
            it.copy(
                visionActive = active,
                detectedBlock = if (active) it.detectedBlock else DetectedBlock.UNKNOWN,
                visionConfidence = if (active) it.visionConfidence else 0
            )
        }
    }

    fun updateVisionDetection(block: DetectedBlock, confidence: Int) {
        _state.update {
            it.copy(detectedBlock = block, visionConfidence = confidence)
        }
        if (block == DetectedBlock.LAVA && _state.value.runState == BotRunState.RUNNING &&
            _state.value.avoidLavaEnabled
        ) {
            addLog(LogLevel.WARN, "SAFETY", "تم رصد حمم أمام الشخصية! تم التراجع لتجنب الموت")
            performBackStepEscape()
        }
    }

    fun onMinecraftForegroundDetected() {
        val now = System.currentTimeMillis()
        if (now - lastMinecraftPingMs > 12000L) {
            lastMinecraftPingMs = now
            addLog(LogLevel.INFO, "GAME", "تم اكتشاف تشغيل Minecraft في الواجهة الأمامية")
        }
    }

    fun startSpeedrun(fromStage: SpeedrunStage? = null) {
        val current = _state.value
        val targetStage = fromStage ?: if (current.currentStage == SpeedrunStage.COMPLETE) {
            SpeedrunStage.SCAN_WORLD
        } else {
            current.currentStage
        }

        _state.update {
            it.copy(
                runState = BotRunState.RUNNING,
                currentStage = targetStage,
                stageActionProgress = if (fromStage != null || current.runState != BotRunState.PAUSED) {
                    0
                } else {
                    it.stageActionProgress
                },
                totalElapsedSeconds = if (current.runState == BotRunState.PAUSED && fromStage == null) {
                    it.totalElapsedSeconds
                } else {
                    0L
                },
                totalActionsExecuted = if (current.runState == BotRunState.PAUSED && fromStage == null) {
                    it.totalActionsExecuted
                } else {
                    0
                },
            )
        }

        val modeNote = if (BotAccessibilityService.instance != null) {
            "مع حقن لمس حقيقي"
        } else {
            "في وضع المحاكاة (فعّل صلاحية اللمس للتحكم الفعلي)"
        }
        addLog(LogLevel.SUCCESS, "BOT", "بدء السبيد رن من مرحلة: ${targetStage.titleAr} — $modeNote")

        startLoops()
    }

    fun togglePlayPause() {
        when (_state.value.runState) {
            BotRunState.RUNNING -> pauseSpeedrun()
            BotRunState.PAUSED -> startSpeedrun(fromStage = null)
            else -> startSpeedrun(fromStage = _state.value.currentStage)
        }
    }

    fun pauseSpeedrun() {
        botLoopJob?.cancel()
        timerJob?.cancel()
        _state.update { it.copy(runState = BotRunState.PAUSED) }
        addLog(LogLevel.WARN, "BOT", "تم إيقاف البوت مؤقتاً")
    }

    fun emergencyStop() {
        botLoopJob?.cancel()
        timerJob?.cancel()
        _state.update {
            it.copy(
                runState = BotRunState.STOPPED,
                lastGestureLabel = "إيقاف طوارئ فوري"
            )
        }
        addLog(LogLevel.WARN, "STOP", "تم تنفيذ إيقاف الطوارئ وإلغاء جميع الأوامر")
    }

    fun resetSpeedrun() {
        botLoopJob?.cancel()
        timerJob?.cancel()
        _state.update {
            it.copy(
                runState = BotRunState.IDLE,
                currentStage = SpeedrunStage.SCAN_WORLD,
                stageActionProgress = 0,
                totalElapsedSeconds = 0L,
                totalActionsExecuted = 0,
                lastGestureLabel = "جاهز لبدء جولة جديدة",
            )
        }
        addLog(LogLevel.INFO, "BOT", "تمت إعادة تعيين التقدم إلى المرحلة الأولى")
    }

    fun advanceToNextStage() {
        val current = _state.value.currentStage
        val stages = SpeedrunStage.entries
        val nextIndex = (stages.indexOf(current) + 1).coerceAtMost(stages.lastIndex)
        val nextStage = stages[nextIndex]

        if (nextStage == SpeedrunStage.COMPLETE) {
            completeSpeedrun()
        } else {
            _state.update {
                it.copy(
                    currentStage = nextStage,
                    stageActionProgress = 0,
                )
            }
            addLog(LogLevel.ACTION, "STAGE", "الانتقال إلى: ${nextStage.titleAr} (${nextStage.subtitleEn})")
        }
    }

    fun selectStage(stage: SpeedrunStage) {
        _state.update {
            it.copy(
                currentStage = stage,
                stageActionProgress = 0,
                runState = if (it.runState == BotRunState.COMPLETED) BotRunState.IDLE else it.runState
            )
        }
        addLog(LogLevel.INFO, "STAGE", "تم تحديد المرحلة: ${stage.titleAr}")
    }

    fun setSpeedProfile(profile: SpeedProfile) {
        _state.update { it.copy(speedProfile = profile) }
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()?.putString("speed_profile", profile.id)?.apply()
        addLog(LogLevel.INFO, "CFG", "تم ضبط سرعة البوت على: ${profile.labelAr}")
    }

    fun setAvoidLavaEnabled(enabled: Boolean) {
        _state.update { it.copy(avoidLavaEnabled = enabled) }
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()?.putBoolean("avoid_lava", enabled)?.apply()
    }

    fun setAutoReturnToMinecraft(enabled: Boolean) {
        _state.update { it.copy(autoReturnToMinecraft = enabled) }
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()?.putBoolean("auto_return_mc", enabled)?.apply()
    }

    fun updateCalibration(calibration: TouchCalibration) {
        _state.update { it.copy(calibration = calibration) }
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)?.edit()?.apply {
            putFloat("cal_move_x", calibration.moveForwardX)
            putFloat("cal_move_y", calibration.moveForwardY)
            putFloat("cal_jump_x", calibration.jumpX)
            putFloat("cal_jump_y", calibration.jumpY)
            putFloat("cal_mine_x", calibration.actionMineX)
            putFloat("cal_mine_y", calibration.actionMineY)
            putFloat("cal_inv_x", calibration.inventoryX)
            putFloat("cal_inv_y", calibration.inventoryY)
            putFloat("cal_craft_x", calibration.craftButtonX)
            putFloat("cal_craft_y", calibration.craftButtonY)
            putFloat("cal_look_dist", calibration.lookSwipeDistance)
            putString("cal_scheme", calibration.controlScheme)
            apply()
        }
    }

    fun resetCalibration() {
        updateCalibration(TouchCalibration())
        addLog(LogLevel.INFO, "CAL", "تمت استعادة الإحداثيات الافتراضية لأزرار Minecraft")
    }

    fun clearLogs() {
        _state.update { it.copy(logs = emptyList()) }
    }

    fun testGesture(name: String, normX: Float, normY: Float) {
        val service = BotAccessibilityService.instance
        if (service != null) {
            service.performTap(normX, normY, 120L)
            addLog(LogLevel.ACTION, "TEST", "تم إرسال نقرة اختبار: $name (${formatPct(normX)}, ${formatPct(normY)})")
        } else {
            addLog(LogLevel.WARN, "TEST", "لم يتم تفعيل خدمة اللمس — تعذر اختبار: $name")
        }
    }

    private fun startLoops() {
        botLoopJob?.cancel()
        timerJob?.cancel()

        timerJob = scope.launch {
            while (_state.value.runState == BotRunState.RUNNING) {
                delay(1000L)
                _state.update { it.copy(totalElapsedSeconds = it.totalElapsedSeconds + 1L) }
            }
        }

        botLoopJob = scope.launch {
            while (_state.value.runState == BotRunState.RUNNING) {
                val snap = _state.value
                val profile = snap.speedProfile
                executeStageAction(snap.currentStage, snap.calibration, profile)
                delay(profile.stepDelayMs)

                val latest = _state.value
                if (latest.runState != BotRunState.RUNNING) break

                val nextProgress = latest.stageActionProgress + 1
                if (nextProgress >= latest.currentStage.targetActions) {
                    advanceToNextStage()
                } else {
                    _state.update {
                        it.copy(
                            stageActionProgress = nextProgress,
                            totalActionsExecuted = it.totalActionsExecuted + 1
                        )
                    }
                }
            }
        }
    }

    private fun executeStageAction(
        stage: SpeedrunStage,
        cal: TouchCalibration,
        profile: SpeedProfile,
    ) {
        val a11y = BotAccessibilityService.instance
        val gestureLabel: String

        when (stage) {
            SpeedrunStage.SCAN_WORLD -> {
                gestureLabel = "مسح الأفق بحثاً عن شجرة"
                a11y?.performSwipe(0.55f, 0.45f, 0.55f + cal.lookSwipeDistance, 0.45f, 380L)
            }
            SpeedrunStage.GATHER_WOOD -> {
                gestureLabel = "ضغط مطول لكسر بلوك الخشب"
                a11y?.performHold(cal.actionMineX, cal.actionMineY, profile.mineHoldMs)
            }
            SpeedrunStage.CRAFT_BENCH -> {
                gestureLabel = "فتح الحقيبة وصناعة Crafting Table"
                a11y?.performTap(cal.inventoryX, cal.inventoryY, 90L)
                a11y?.performTap(cal.craftButtonX, cal.craftButtonY, 100L)
            }
            SpeedrunStage.WOOD_PICKAXE -> {
                gestureLabel = "وضع الطاولة وصناعة فأس خشبي"
                a11y?.performTap(cal.actionMineX, cal.actionMineY, 100L)
                a11y?.performTap(cal.craftButtonX, cal.craftButtonY, 100L)
            }
            SpeedrunStage.MINE_STONE -> {
                gestureLabel = "حفر متدرج لجمع الحجر"
                a11y?.performHold(cal.actionMineX, cal.actionMineY, profile.mineHoldMs)
                a11y?.performSwipe(cal.moveCenterX, cal.moveCenterY, cal.moveForwardX, cal.moveForwardY, 260L)
            }
            SpeedrunStage.SMELT_IRON -> {
                gestureLabel = "التنقيب عن الحديد وصهره في الفرن"
                a11y?.performHold(cal.actionMineX, cal.actionMineY, profile.mineHoldMs)
                a11y?.performTap(cal.jumpX, cal.jumpY, 90L)
            }
            SpeedrunStage.DIAMOND_HUNT -> {
                gestureLabel = "مسح وحفر نحو عرق الدايموند"
                a11y?.performHold(cal.actionMineX, cal.actionMineY, profile.mineHoldMs)
                a11y?.performSwipe(0.52f, 0.50f, 0.52f - (cal.lookSwipeDistance * 0.5f), 0.50f, 280L)
            }
            SpeedrunStage.COMPLETE -> {
                gestureLabel = "اكتملت رحلة السبيد رن"
            }
        }

        _state.update { it.copy(lastGestureLabel = gestureLabel) }
        addLog(LogLevel.ACTION, stage.subtitleEn.uppercase().take(6), gestureLabel)
    }

    private fun performBackStepEscape() {
        val a11y = BotAccessibilityService.instance
        val cal = _state.value.calibration
        // Reverse joystick swipe
        val backY = (cal.moveCenterY + (cal.moveCenterY - cal.moveForwardY)).coerceIn(0.1f, 0.95f)
        a11y?.performSwipe(cal.moveCenterX, cal.moveCenterY, cal.moveCenterX, backY, 450L)
    }

    private fun completeSpeedrun() {
        botLoopJob?.cancel()
        timerJob?.cancel()
        val elapsed = _state.value.totalElapsedSeconds
        val currentBest = _state.value.bestTimeSeconds
        val newBest = if (currentBest == null || elapsed < currentBest) elapsed else currentBest
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()?.putLong("best_time_sec", newBest)?.apply()

        _state.update {
            it.copy(
                runState = BotRunState.COMPLETED,
                currentStage = SpeedrunStage.COMPLETE,
                stageActionProgress = 1,
                bestTimeSeconds = newBest,
                lastGestureLabel = "تم الوصول إلى الدايموند بنجاح!",
            )
        }
        addLog(LogLevel.SUCCESS, "WIN", "مبروك! اكتمل السبيد رن في ${formatDuration(elapsed)}")
    }

    fun addLog(level: LogLevel, tag: String, message: String) {
        val entry = LogEntry(
            id = logIdCounter.getAndIncrement(),
            timeText = timeFormat.format(Date()),
            level = level,
            tag = tag,
            message = message,
        )
        _state.update { snap ->
            val updated = (listOf(entry) + snap.logs).take(120)
            snap.copy(logs = updated)
        }
    }

    private fun loadPreferences(ctx: Context) {
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val profileId = prefs.getString("speed_profile", SpeedProfile.BALANCED.id)
        val profile = SpeedProfile.entries.find { it.id == profileId } ?: SpeedProfile.BALANCED
        val avoidLava = prefs.getBoolean("avoid_lava", true)
        val autoReturn = prefs.getBoolean("auto_return_mc", true)
        val best = if (prefs.contains("best_time_sec")) prefs.getLong("best_time_sec", 0L) else null

        val cal = TouchCalibration(
            moveForwardX = prefs.getFloat("cal_move_x", 0.14f),
            moveForwardY = prefs.getFloat("cal_move_y", 0.62f),
            jumpX = prefs.getFloat("cal_jump_x", 0.88f),
            jumpY = prefs.getFloat("cal_jump_y", 0.76f),
            actionMineX = prefs.getFloat("cal_mine_x", 0.50f),
            actionMineY = prefs.getFloat("cal_mine_y", 0.50f),
            inventoryX = prefs.getFloat("cal_inv_x", 0.90f),
            inventoryY = prefs.getFloat("cal_inv_y", 0.90f),
            craftButtonX = prefs.getFloat("cal_craft_x", 0.74f),
            craftButtonY = prefs.getFloat("cal_craft_y", 0.42f),
            lookSwipeDistance = prefs.getFloat("cal_look_dist", 0.18f),
            controlScheme = prefs.getString("cal_scheme", "touch") ?: "touch",
        )

        _state.update {
            it.copy(
                speedProfile = profile,
                avoidLavaEnabled = avoidLava,
                autoReturnToMinecraft = autoReturn,
                bestTimeSeconds = best,
                calibration = cal,
            )
        }
    }

    private fun formatPct(value: Float): String = "${(value * 100).toInt()}%"
}
