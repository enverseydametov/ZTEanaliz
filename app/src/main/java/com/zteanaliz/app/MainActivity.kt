package com.zteanaliz.app

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DeviceThermostat
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zteanaliz.app.ui.screens.AppsScreen
import com.zteanaliz.app.ui.screens.BatteryDetailScreen
import com.zteanaliz.app.ui.screens.DashboardScreen
import com.zteanaliz.app.ui.screens.FullscreenChartScreen
import com.zteanaliz.app.ui.screens.SettingsScreen
import com.zteanaliz.app.ui.screens.ThermalScreen
import com.zteanaliz.app.ui.theme.AccentGreen
import com.zteanaliz.app.ui.theme.AccentOrange
import com.zteanaliz.app.ui.theme.BgCardElevated
import com.zteanaliz.app.ui.theme.BgDark
import com.zteanaliz.app.ui.theme.BorderColor
import com.zteanaliz.app.ui.theme.PrimaryNeon
import com.zteanaliz.app.ui.theme.PrimaryRed
import com.zteanaliz.app.ui.theme.TextMuted
import com.zteanaliz.app.ui.theme.ZTEanalizTheme
import com.zteanaliz.app.ui.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            ZTEanalizTheme {
                MainContent(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainContent(viewModel: MainViewModel) {
    val context = LocalContext.current
    val battery by viewModel.batteryMetrics.collectAsState()
    val thermals by viewModel.thermalSensors.collectAsState()
    val cpuMetrics by viewModel.cpuMetrics.collectAsState()
    val history by viewModel.history.collectAsState()
    val healthReport by viewModel.healthReport.collectAsState()
    val runningProcesses by viewModel.runningProcesses.collectAsState()
    val whitelistPackages by viewModel.whitelistPackages.collectAsState()
    val sessionReport by viewModel.batterySessionReport.collectAsState()
    val cleanupResult by viewModel.cleanupResult.collectAsState()

    val isRoot by viewModel.isRootGranted.collectAsState()
    val gpuMetrics by viewModel.gpuMetrics.collectAsState()
    val cpuTimeInState by viewModel.cpuTimeInState.collectAsState()
    val deepSleepStats by viewModel.deepSleepStats.collectAsState()
    val wakelocksReport by viewModel.wakelocksReport.collectAsState()
    val chargingSessionStats by viewModel.chargingSessionStats.collectAsState()
    val batteryHealthDetail by viewModel.batteryHealthDetail.collectAsState()

    val isServiceRunning by viewModel.isServiceRunning.collectAsState()
    val isOverlayRunning by viewModel.isOverlayRunning.collectAsState()
    val screenOffKillerEnabled by viewModel.screenOffKillerEnabled.collectAsState()
    val screenOffDelayMinutes by viewModel.screenOffDelayMinutes.collectAsState()
    val airplaneModeOnLockEnabled by viewModel.airplaneModeOnLockEnabled.collectAsState()
    val airplaneModeLockDelayMinutes by viewModel.airplaneModeLockDelayMinutes.collectAsState()
    val airplaneModeRestoreOnUnlock by viewModel.airplaneModeRestoreOnUnlock.collectAsState()
    val chargeLimitPercent by viewModel.chargeLimitPercent.collectAsState()
    val cpuProfile by viewModel.cpuProfile.collectAsState()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var isFullscreenChart by rememberSaveable { mutableStateOf(false) }

    val navTitles = listOf("Обзор системы", "Сенсоры и CPU", "Запущенные задачи", "Анализ батареи", "Настройки")

    if (isFullscreenChart) {
        // Полноэкранный горизонтальный режим без панелей и рамок
        FullscreenChartScreen(
            history = history,
            onClose = { isFullscreenChart = false }
        )
    } else {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "ZTE",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = PrimaryNeon,
                                letterSpacing = 1.sp
                            )
                            Text(
                                text = "ANALIZ",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                letterSpacing = 1.sp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "• ${navTitles[selectedTab]}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    actions = {
                        // Индикатор Root статуса
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isRoot) AccentGreen.copy(alpha = 0.15f) else AccentOrange.copy(alpha = 0.15f))
                                .border(1.dp, if (isRoot) AccentGreen.copy(alpha = 0.4f) else AccentOrange.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                                .clickable { if (!isRoot) viewModel.requestRoot() }
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (isRoot) AccentGreen else AccentOrange)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isRoot) "ROOT" else "NO ROOT",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isRoot) AccentGreen else AccentOrange
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                RedMagicBottomBar(
                    selectedTab = selectedTab,
                    onTabSelected = { selectedTab = it }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = {
                        if (targetState > initialState) {
                            (androidx.compose.animation.slideInHorizontally { it / 3 } + fadeIn(tween(180))) togetherWith
                                    (androidx.compose.animation.slideOutHorizontally { -it / 3 } + fadeOut(tween(150)))
                        } else {
                            (androidx.compose.animation.slideInHorizontally { -it / 3 } + fadeIn(tween(180))) togetherWith
                                    (androidx.compose.animation.slideOutHorizontally { it / 3 } + fadeOut(tween(150)))
                        }
                    },
                    label = "TabTransition"
                ) { targetTab ->
                    when (targetTab) {
                        0 -> DashboardScreen(
                            battery = battery,
                            thermals = thermals,
                            history = history,
                            healthReport = healthReport,
                            isRoot = isRoot,
                            onRequestRoot = { viewModel.requestRoot() },
                            onExecuteAction = { viewModel.executeAction(it) },
                            onOpenFullscreen = { isFullscreenChart = true },
                            onExportCsv = { viewModel.exportCsv(context) },
                            onExportReport = { viewModel.exportTextReport(context) }
                        )
                        1 -> ThermalScreen(
                            thermals = thermals,
                            cpuMetrics = cpuMetrics,
                            gpuMetrics = gpuMetrics,
                            cpuTimeInState = cpuTimeInState,
                            deepSleepStats = deepSleepStats,
                            onResetBaseline = { viewModel.resetTimeInState() }
                        )
                        2 -> AppsScreen(
                            processes = runningProcesses,
                            isRoot = isRoot,
                            whitelistPackages = whitelistPackages,
                            cleanupResult = cleanupResult,
                            onDismissCleanup = { viewModel.dismissCleanupResult() },
                            onForceStopApp = { pkg, name -> viewModel.forceStopApp(pkg, name) },
                            onKillAllApps = { viewModel.killAllUserApps() },
                            onToggleWhitelist = { pkg, name -> viewModel.toggleWhitelist(pkg, name) }
                        )
                        3 -> BatteryDetailScreen(
                            battery = battery,
                            sessionReport = sessionReport,
                            healthDetail = batteryHealthDetail,
                            chargingSessionStats = chargingSessionStats,
                            wakelocksReport = wakelocksReport,
                            onResetStats = { viewModel.resetBatteryStats() },
                            onRefreshWakelocks = { viewModel.refreshWakelocks() }
                        )
                        4 -> SettingsScreen(
                            isRoot = isRoot,
                            isServiceRunning = isServiceRunning,
                            isOverlayRunning = isOverlayRunning,
                            screenOffKillerEnabled = screenOffKillerEnabled,
                            screenOffDelayMinutes = screenOffDelayMinutes,
                            chargeLimitPercent = chargeLimitPercent,
                            cpuProfile = cpuProfile,
                            whitelistPackages = whitelistPackages,
                            processes = runningProcesses,
                            onToggleService = { viewModel.toggleForegroundService(it) },
                            onToggleOverlay = { viewModel.toggleOverlay(it) },
                            onToggleScreenOffKiller = { viewModel.setScreenOffKiller(it) },
                            onSelectScreenOffDelay = { viewModel.setScreenOffDelay(it) },
                            onSelectChargeLimit = { viewModel.setChargeLimitPercent(it) },
                            onSelectCpuProfile = { viewModel.setCpuProfile(it) },
                            onSetCpuGovernor = { policy, gov -> viewModel.setCpuGovernor(policy, gov) },
                            onSetCoreOnline = { core, online -> viewModel.setCoreOnline(core, online) },
                            airplaneModeOnLockEnabled = airplaneModeOnLockEnabled,
                            airplaneModeLockDelayMinutes = airplaneModeLockDelayMinutes,
                            airplaneModeRestoreOnUnlock = airplaneModeRestoreOnUnlock,
                            onToggleAirplaneModeOnLock = { viewModel.setAirplaneModeOnLock(it) },
                            onSelectAirplaneModeDelay = { viewModel.setAirplaneModeLockDelay(it) },
                            onToggleAirplaneModeRestoreOnUnlock = { viewModel.setAirplaneModeRestoreOnUnlock(it) },
                            onRequestRoot = { viewModel.requestRoot() },
                            onToggleWhitelist = { pkg, name -> viewModel.toggleWhitelist(pkg, name) },
                            onExportCsv = { viewModel.exportCsv(context) },
                            onExportReport = { viewModel.exportTextReport(context) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RedMagicBottomBar(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit
) {
    val items = listOf(
        Triple(0, "Главная", Icons.Default.Dashboard),
        Triple(1, "Датчики", Icons.Default.DeviceThermostat),
        Triple(2, "Задачи", Icons.Default.Memory),
        Triple(3, "Батарея", Icons.Default.BatteryChargingFull),
        Triple(4, "Опции", Icons.Default.Tune)
    )

    Surface(
        color = BgCardElevated,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                brush = Brush.horizontalGradient(
                    listOf(
                        BorderColor,
                        PrimaryRed.copy(alpha = 0.5f),
                        PrimaryNeon.copy(alpha = 0.5f),
                        BorderColor
                    )
                ),
                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
            )
            .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (index, title, icon) ->
                val isSelected = selectedTab == index
                val activeColor = if (index == 0 || index == 3) PrimaryNeon else PrimaryRed

                val iconColor by animateColorAsState(
                    targetValue = if (isSelected) activeColor else TextMuted,
                    animationSpec = tween(180),
                    label = "IconColor"
                )
                val iconScale by animateFloatAsState(
                    targetValue = if (isSelected) 1.12f else 1.0f,
                    animationSpec = spring(dampingRatio = 0.6f, stiffness = 400f),
                    label = "IconScale"
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            onTabSelected(index)
                        }
                        .padding(vertical = 2.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = iconColor,
                            modifier = Modifier
                                .size(20.dp)
                                .scale(iconScale)
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = title,
                        fontSize = 10.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = iconColor,
                        letterSpacing = if (isSelected) 0.5.sp else 0.sp
                    )

                    Spacer(modifier = Modifier.height(3.dp))

                    // Геймерский неоновый слот-индикатор
                    Box(
                        modifier = Modifier
                            .width(if (isSelected) 16.dp else 4.dp)
                            .height(2.dp)
                            .clip(RoundedCornerShape(1.dp))
                            .background(if (isSelected) activeColor else Color.Transparent)
                    )
                }
            }
        }
    }
}
