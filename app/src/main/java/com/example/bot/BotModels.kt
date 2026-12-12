package com.example.bot

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.DiamondCyan
import com.example.ui.theme.DiamondGlow
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.GoldAmber
import com.example.ui.theme.IronSilver
import com.example.ui.theme.RedstoneRed
import com.example.ui.theme.StoneGrey
import com.example.ui.theme.WoodBrown

enum class BotRunState(val labelAr: String, val badgeColor: Color) {
    IDLE("جاهز للانطلاق", DiamondCyan),
    RUNNING("يعمل الآن", EmeraldGreen),
    PAUSED("متوقف مؤقتاً", GoldAmber),
    STOPPED("تم الإيقاف", RedstoneRed),
    COMPLETED("اكتمل السبيد رن!", EmeraldGreen),
}

enum class SpeedProfile(
    val id: String,
    val labelAr: String,
    val descriptionAr: String,
    val stepDelayMs: Long,
    val mineHoldMs: Long,
) {
    SAFE("safe", "آمن", "حركة أبطأ ودقة أعلى لتجنب الأخطاء", 1100L, 1800L),
    BALANCED("balanced", "متوازن", "توازن مثالي بين السرعة والتعرف على البلوكات", 750L, 1300L),
    TURBO("turbo", "سريع", "أسرع وتيرة لمحترفي السبيد رن", 450L, 950L),
}

enum class SpeedrunStage(
    val order: Int,
    val titleAr: String,
    val subtitleEn: String,
    val goalAr: String,
    val estimatedSeconds: Int,
    val targetActions: Int,
    val accentColor: Color,
    val tipAr: String,
) {
    SCAN_WORLD(
        order = 1,
        titleAr = "التعرف على العالم",
        subtitleEn = "World Scan",
        goalAr = "فحص الأفق وتحديد أقرب شجرة ونقطة ارتكاز",
        estimatedSeconds = 8,
        targetActions = 4,
        accentColor = DiamondCyan,
        tipAr = "تأكد أن الشخصية واقفة في مكان مفتوح داخل العالم",
    ),
    GATHER_WOOD(
        order = 2,
        titleAr = "جمع الخشب",
        subtitleEn = "Gather Wood",
        goalAr = "كسر 6 بلوكات خشب للتجهيز للطاولة والأدوات",
        estimatedSeconds = 25,
        targetActions = 6,
        accentColor = WoodBrown,
        tipAr = "يبحث البوت عن اللون البني لجذع الشجرة ثم يضغط باستمرار",
    ),
    CRAFT_BENCH(
        order = 3,
        titleAr = "صناعة طاولة العمل",
        subtitleEn = "Crafting Table",
        goalAr = "تحويل الخشب إلى ألواح ثم صناعة Crafting Table وعصي",
        estimatedSeconds = 15,
        targetActions = 4,
        accentColor = WoodBrown,
        tipAr = "يفتح الحقيبة ويضغط على زر الصناعة المحدد في المعايرة",
    ),
    WOOD_PICKAXE(
        order = 4,
        titleAr = "فأس الخشب",
        subtitleEn = "Wooden Pickaxe",
        goalAr = "وضع طاولة العمل وصناعة أول فأس خشبي للحفر",
        estimatedSeconds = 12,
        targetActions = 3,
        accentColor = GoldAmber,
        tipAr = "يتحول البوت بعدها تلقائياً لخانته الأولى في الهوت بار",
    ),
    MINE_STONE(
        order = 5,
        titleAr = "حفر الحجر وأدواته",
        subtitleEn = "Stone Tier",
        goalAr = "النزول لجمع 16 حجر وصناعة فأس وسيف وفرن حجري",
        estimatedSeconds = 45,
        targetActions = 8,
        accentColor = StoneGrey,
        tipAr = "يبدأ الحفر المتدرج (Staircase) لتجنب السقوط المفاجئ",
    ),
    SMELT_IRON(
        order = 6,
        titleAr = "البحث عن الحديد وصهره",
        subtitleEn = "Iron Pickaxe",
        goalAr = "جمع 3 خامات حديد وصهرها في الفرن لصناعة فأس حديدي",
        estimatedSeconds = 70,
        targetActions = 7,
        accentColor = IronSilver,
        tipAr = "لا يمكن جمع الدايموند بدون فأس حديدي جاهز ومجهز",
    ),
    DIAMOND_HUNT(
        order = 7,
        titleAr = "التعدين نحو الدايموند",
        subtitleEn = "Diamond Mining",
        goalAr = "الحفر على العمق المنخفض واكتشاف عرق الدايموند الأزرق",
        estimatedSeconds = 90,
        targetActions = 8,
        accentColor = DiamondGlow,
        tipAr = "يمسح مركز الشاشة بحثاً عن التوقيع اللوني السماوي للدايموند",
    ),
    COMPLETE(
        order = 8,
        titleAr = "اكتمال المهمة",
        subtitleEn = "Run Complete",
        goalAr = "تم تجهيز الأساسيات والوصول للدايموند بنجاح",
        estimatedSeconds = 0,
        targetActions = 1,
        accentColor = EmeraldGreen,
        tipAr = "يمكنك إعادة التشغيل أو حفظ وقتك القياسي ومشاركة التطبيق",
    ),
}

enum class DetectedBlock(
    val labelAr: String,
    val labelEn: String,
    val color: Color,
) {
    UNKNOWN("جاري المسح...", "Scanning", Color(0xFF64748B)),
    WOOD("خشب (Log)", "Wood Log", WoodBrown),
    FOLIAGE("أوراق / عشب", "Grass/Leaves", EmeraldGreen),
    STONE("حجر (Stone)", "Stone", StoneGrey),
    SKY("سماء / مفتوح", "Open Sky", Color(0xFF60A5FA)),
    IRON("خام حديد", "Iron Ore", IronSilver),
    DIAMOND("دايموند!", "Diamond Ore", DiamondCyan),
    LAVA("خطر: حمم!", "Lava Hazard", RedstoneRed),
}

enum class LogLevel { INFO, ACTION, VISION, WARN, SUCCESS }

data class LogEntry(
    val id: Long,
    val timeText: String,
    val level: LogLevel,
    val tag: String,
    val message: String,
)

/**
 * Normalized screen coordinates (0f..1f) for landscape Minecraft Bedrock touch controls.
 */
data class TouchCalibration(
    val moveForwardX: Float = 0.14f,
    val moveForwardY: Float = 0.62f,
    val moveCenterX: Float = 0.14f,
    val moveCenterY: Float = 0.74f,
    val jumpX: Float = 0.88f,
    val jumpY: Float = 0.76f,
    val actionMineX: Float = 0.50f,
    val actionMineY: Float = 0.50f,
    val inventoryX: Float = 0.90f,
    val inventoryY: Float = 0.90f,
    val craftButtonX: Float = 0.74f,
    val craftButtonY: Float = 0.42f,
    val lookSwipeDistance: Float = 0.18f,
    val controlScheme: String = "touch", // "touch" or "dpad"
)

data class BotUiSnapshot(
    val runState: BotRunState = BotRunState.IDLE,
    val currentStage: SpeedrunStage = SpeedrunStage.SCAN_WORLD,
    val stageActionProgress: Int = 0,
    val totalElapsedSeconds: Long = 0L,
    val totalActionsExecuted: Int = 0,
    val bestTimeSeconds: Long? = null,
    val overlayPermissionGranted: Boolean = false,
    val accessibilityEnabled: Boolean = false,
    val notificationPermissionGranted: Boolean = true,
    val overlayRunning: Boolean = false,
    val visionActive: Boolean = false,
    val minecraftInstalled: Boolean = false,
    val detectedBlock: DetectedBlock = DetectedBlock.UNKNOWN,
    val visionConfidence: Int = 0,
    val speedProfile: SpeedProfile = SpeedProfile.BALANCED,
    val autoReturnToMinecraft: Boolean = true,
    val avoidLavaEnabled: Boolean = true,
    val calibration: TouchCalibration = TouchCalibration(),
    val logs: List<LogEntry> = emptyList(),
    val lastGestureLabel: String = "لا توجد أوامر لمس بعد",
) {
    val allCorePermissionsReady: Boolean
        get() = overlayPermissionGranted && accessibilityEnabled

    val overallProgress: Float
        get() {
            val activeStages = SpeedrunStage.entries.size - 1 // exclude COMPLETE from denominator
            if (currentStage == SpeedrunStage.COMPLETE) return 1f
            val completedStages = (currentStage.order - 1).coerceAtLeast(0)
            val stageFraction = if (currentStage.targetActions > 0) {
                stageActionProgress.toFloat() / currentStage.targetActions.toFloat()
            } else {
                0f
            }
            return ((completedStages + stageFraction) / activeStages.toFloat()).coerceIn(0f, 1f)
        }
}
