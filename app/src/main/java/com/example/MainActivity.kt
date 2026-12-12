package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.bot.BotEngineController
import com.example.bot.LogLevel
import com.example.bot.OverlayHudService
import com.example.bot.ScreenVisionService
import com.example.ui.screens.CalibrationScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.LogsScreen
import com.example.ui.screens.StagesScreen
import com.example.ui.theme.CraftBotTheme
import com.example.ui.theme.DiamondCyan
import com.example.ui.theme.EmeraldGreen

enum class CraftBotTab(
    val route: String,
    val labelAr: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    DASHBOARD("dashboard", "الرئيسية", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    STAGES("stages", "المراحل", Icons.Rounded.Route, Icons.Outlined.Route),
    CALIBRATE("calibrate", "المعايرة", Icons.Rounded.Tune, Icons.Outlined.Tune),
    LOGS("logs", "السجل", Icons.Rounded.Terminal, Icons.Outlined.Terminal),
}

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        BotEngineController.initialize(this)

        setContent {
            CraftBotTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    CraftBotApp()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        BotEngineController.refreshSystemStatus(this)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CraftBotApp() {
    val context = LocalContext.current
    val snapshot by BotEngineController.state.collectAsStateWithLifecycle()
    var currentTab by remember { mutableStateOf(CraftBotTab.DASHBOARD) }

    // Back from secondary tabs returns to Dashboard
    BackHandler(enabled = currentTab != CraftBotTab.DASHBOARD) {
        currentTab = CraftBotTab.DASHBOARD
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        BotEngineController.refreshSystemStatus(context)
        if (!granted) {
            BotEngineController.addLog(
                LogLevel.WARN,
                "PERM",
                "لم يتم منح إذن الإشعارات — قد يقيّد النظام الشريط العائم في الخلفية"
            )
        }
    }

    val mediaProjectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val serviceIntent = Intent(context, ScreenVisionService::class.java).apply {
                putExtra(ScreenVisionService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(ScreenVisionService.EXTRA_RESULT_DATA, result.data)
            }
            ContextCompat.startForegroundService(context, serviceIntent)
        } else {
            BotEngineController.addLog(
                LogLevel.WARN,
                "VISION",
                "تم إلغاء إذن التقاط الشاشة"
            )
        }
    }

    fun requestNotificationIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    fun openOverlayPermissionSettings() {
        if (Settings.canDrawOverlays(context)) {
            Toast.makeText(context, "صلاحية الظهور فوق الشاشة مفعّلة بالفعل", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        )
        context.startActivity(intent)
    }

    fun openAccessibilitySettings() {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        context.startActivity(intent)
        Toast.makeText(
            context,
            "فعّل خدمة CraftBot من قائمة الخدمات المثبتة",
            Toast.LENGTH_LONG
        ).show()
    }

    fun toggleOverlayService() {
        if (snapshot.overlayRunning) {
            context.stopService(Intent(context, OverlayHudService::class.java))
        } else {
            if (!Settings.canDrawOverlays(context)) {
                Toast.makeText(
                    context,
                    "فعّل أولاً صلاحية الظهور فوق الشاشة",
                    Toast.LENGTH_SHORT
                ).show()
                openOverlayPermissionSettings()
                return
            }
            requestNotificationIfNeeded()
            val intent = Intent(context, OverlayHudService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }
    }

    fun toggleVisionService() {
        if (snapshot.visionActive) {
            context.stopService(Intent(context, ScreenVisionService::class.java))
        } else {
            requestNotificationIfNeeded()
            val mgr = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            mediaProjectionLauncher.launch(mgr.createScreenCaptureIntent())
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(DiamondCyan.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Diamond,
                                contentDescription = null,
                                tint = DiamondCyan,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "CraftBot",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                },
                actions = {
                    Surface(
                        color = if (snapshot.allCorePermissionsReady) {
                            EmeraldGreen.copy(alpha = 0.16f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.padding(end = 12.dp),
                    ) {
                        Text(
                            text = if (snapshot.allCorePermissionsReady) "جاهز للعب" else "أكمل الصلاحيات",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (snapshot.allCorePermissionsReady) EmeraldGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                windowInsets = WindowInsets.navigationBars,
            ) {
                CraftBotTab.entries.forEach { tab ->
                    val selected = currentTab == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { currentTab = tab },
                        modifier = Modifier.testTag("nav_${tab.route}"),
                        icon = {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = tab.labelAr,
                            )
                        },
                        label = {
                            Text(
                                text = tab.labelAr,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = DiamondCyan,
                            selectedTextColor = DiamondCyan,
                            indicatorColor = DiamondCyan.copy(alpha = 0.16f),
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color.Transparent),
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
            ) {
                Crossfade(targetState = currentTab, label = "tab_crossfade") { tab ->
                    when (tab) {
                        CraftBotTab.DASHBOARD -> DashboardScreen(
                            snapshot = snapshot,
                            onRequestOverlayPermission = ::openOverlayPermissionSettings,
                            onRequestAccessibilityPermission = ::openAccessibilitySettings,
                            onToggleVisionService = ::toggleVisionService,
                            onToggleOverlayService = ::toggleOverlayService,
                            onPlayPause = { BotEngineController.togglePlayPause() },
                            onEmergencyStop = { BotEngineController.emergencyStop() },
                            onResetRun = { BotEngineController.resetSpeedrun() },
                            onLaunchMinecraft = {
                                val opened = BotEngineController.launchMinecraft(context)
                                if (!opened) {
                                    Toast.makeText(
                                        context,
                                        "لم يتم العثور على Minecraft مثبتة على هذا الجهاز",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            onSelectSpeedProfile = { BotEngineController.setSpeedProfile(it) },
                            onToggleAvoidLava = { BotEngineController.setAvoidLavaEnabled(it) },
                        )

                        CraftBotTab.STAGES -> StagesScreen(
                            snapshot = snapshot,
                            onStartFromStage = { stage ->
                                BotEngineController.startSpeedrun(fromStage = stage)
                                currentTab = CraftBotTab.DASHBOARD
                            },
                        )

                        CraftBotTab.CALIBRATE -> CalibrationScreen(
                            snapshot = snapshot,
                            onUpdateCalibration = { BotEngineController.updateCalibration(it) },
                            onResetCalibration = { BotEngineController.resetCalibration() },
                            onTestTap = { name, x, y ->
                                BotEngineController.testGesture(name, x, y)
                                Toast.makeText(
                                    context,
                                    if (snapshot.accessibilityEnabled) "تم إرسال لمسة الاختبار: $name"
                                    else "فعّل صلاحية اللمس أولاً لاختبار النقر",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                        )

                        CraftBotTab.LOGS -> LogsScreen(
                            snapshot = snapshot,
                            onClearLogs = { BotEngineController.clearLogs() },
                        )
                    }
                }
            }
        }
    }
}
