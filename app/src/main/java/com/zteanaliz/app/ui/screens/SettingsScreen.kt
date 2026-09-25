package com.zteanaliz.app.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.zteanaliz.app.data.model.AppProcessInfo
import com.zteanaliz.app.data.settings.CpuPowerProfile
import com.zteanaliz.app.ui.theme.AccentGreen
import com.zteanaliz.app.ui.theme.AccentOrange
import com.zteanaliz.app.ui.theme.BgCard
import com.zteanaliz.app.ui.theme.BgCardElevated
import com.zteanaliz.app.ui.theme.BorderColor
import com.zteanaliz.app.ui.theme.PrimaryNeon
import com.zteanaliz.app.ui.theme.PrimaryRed
import com.zteanaliz.app.ui.theme.TextMuted
import com.zteanaliz.app.ui.theme.TextPrimary
import com.zteanaliz.app.ui.theme.TextSecondary
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    isRoot: Boolean,
    isServiceRunning: Boolean = false,
    isOverlayRunning: Boolean = false,
    screenOffKillerEnabled: Boolean,
    screenOffDelayMinutes: Int,
    chargeLimitPercent: Int,
    cpuProfile: CpuPowerProfile,
    whitelistPackages: Set<String> = emptySet(),
    processes: List<AppProcessInfo> = emptyList(),
    onToggleService: (Boolean) -> Unit = {},
    onToggleOverlay: (Boolean) -> Unit = {},
    onToggleScreenOffKiller: (Boolean) -> Unit,
    onSelectScreenOffDelay: (Int) -> Unit,
    onSelectChargeLimit: (Int) -> Unit,
    onSelectCpuProfile: (CpuPowerProfile) -> Unit,
    onSetCpuGovernor: (policyIndex: Int, governor: String) -> Unit = { _, _ -> },
    onSetCoreOnline: (coreIndex: Int, online: Boolean) -> Unit = { _, _ -> },
    airplaneModeOnLockEnabled: Boolean = false,
    airplaneModeLockDelayMinutes: Int = 60,
    airplaneModeRestoreOnUnlock: Boolean = true,
    onToggleAirplaneModeOnLock: (Boolean) -> Unit = {},
    onSelectAirplaneModeDelay: (Int) -> Unit = {},
    onToggleAirplaneModeRestoreOnUnlock: (Boolean) -> Unit = {},
    onRequestRoot: () -> Unit,
    onToggleWhitelist: (packageName: String, appName: String) -> Unit = { _, _ -> },
    onExportCsv: () -> Unit = {},
    onExportReport: () -> Unit = {}
) {
    val scrollState = rememberScrollState()
    var showWhitelistDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 0. Фоновые службы
        ServiceControlsCard(
            isServiceRunning = isServiceRunning,
            isOverlayRunning = isOverlayRunning,
            onToggleService = onToggleService,
            onToggleOverlay = onToggleOverlay
        )

        // 1. Лимит заряда аккумулятора
        ChargeLimitCard(
            chargeLimitPercent = chargeLimitPercent,
            onSelectChargeLimit = onSelectChargeLimit
        )

        // 2. Профиль мощности CPU
        CpuPowerProfileCard(
            cpuProfile = cpuProfile,
            onSelectCpuProfile = onSelectCpuProfile
        )

        // 2.1. Расширенный тюнинг ядра и гувернёров (Root)
        if (isRoot) {
            KernelGovernorCard(
                onSetCpuGovernor = onSetCpuGovernor,
                onSetCoreOnline = onSetCoreOnline
            )
        }

        // 3. Авто-очистка при блокировке
        ScreenOffKillerCard(
            screenOffKillerEnabled = screenOffKillerEnabled,
            screenOffDelayMinutes = screenOffDelayMinutes,
            whitelistPackages = whitelistPackages,
            processes = processes,
            onToggleScreenOffKiller = onToggleScreenOffKiller,
            onSelectScreenOffDelay = onSelectScreenOffDelay,
            onToggleWhitelist = onToggleWhitelist,
            onOpenWhitelistDialog = { showWhitelistDialog = true }
        )

        // 4. Авто-режим полета при простое (Root)
        if (isRoot) {
            AirplaneModeCard(
                airplaneModeOnLockEnabled = airplaneModeOnLockEnabled,
                airplaneModeLockDelayMinutes = airplaneModeLockDelayMinutes,
                airplaneModeRestoreOnUnlock = airplaneModeRestoreOnUnlock,
                onToggleAirplaneModeOnLock = onToggleAirplaneModeOnLock,
                onSelectAirplaneModeDelay = onSelectAirplaneModeDelay,
                onToggleAirplaneModeRestoreOnUnlock = onToggleAirplaneModeRestoreOnUnlock
            )
        }

        // 5. Root статус
        RootStatusCard(
            isRoot = isRoot,
            onRequestRoot = onRequestRoot
        )

        // 6. О системе и экспорт
        AboutSystemCard(

            onExportCsv = onExportCsv,
            onExportReport = onExportReport
        )
    }

    if (showWhitelistDialog) {
        WhitelistManageDialog(
            processes = processes,
            whitelistPackages = whitelistPackages,
            onDismiss = { showWhitelistDialog = false },
            onToggleWhitelist = onToggleWhitelist
        )
    }
}

@Composable
private fun ServiceControlsCard(
    isServiceRunning: Boolean,
    isOverlayRunning: Boolean,
    onToggleService: (Boolean) -> Unit,
    onToggleOverlay: (Boolean) -> Unit
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(BgCard, RoundedCornerShape(12.dp))
            .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.NotificationsActive,
                contentDescription = null,
                tint = PrimaryNeon,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "ФОНОВЫЕ СЛУЖБЫ",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = TextSecondary,
                letterSpacing = 0.5.sp
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Уведомление в шторке",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White
                )
                Text(
                    text = "Монитор в строке состояния",
                    fontSize = 11.sp,
                    color = TextMuted
                )
            }

            Switch(
                checked = isServiceRunning,
                onCheckedChange = { onToggleService(it) },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.Black,
                    checkedTrackColor = PrimaryNeon
                )
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Плавающий оверлей",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White
                )
                Text(
                    text = "Мини-виджет поверх всех окон",
                    fontSize = 11.sp,
                    color = TextMuted
                )
            }

            Switch(
                checked = isOverlayRunning,
                onCheckedChange = { enable ->
                    if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !AndroidSettings.canDrawOverlays(context)) {
                        val intent = Intent(
                            AndroidSettings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        )
                        context.startActivity(intent)
                    } else {
                        onToggleOverlay(enable)
                    }
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.Black,
                    checkedTrackColor = AccentGreen
                )
            )
        }
    }
}

@Composable
private fun ChargeLimitCard(
    chargeLimitPercent: Int,
    onSelectChargeLimit: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(BgCard, RoundedCornerShape(12.dp))
            .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        val limitDisplay = when (chargeLimitPercent) {
            0, 100 -> "Выкл (100%)"
            80 -> "80% (Реком.)"
            else -> "$chargeLimitPercent%"
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.BatteryChargingFull,
                    contentDescription = null,
                    tint = AccentGreen,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "ЛИМИТ ЗАРЯДА",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextSecondary,
                    letterSpacing = 0.5.sp
                )
            }

            Text(
                text = limitDisplay,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = AccentGreen
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        val sliderValue = if (chargeLimitPercent == 0) 100f else chargeLimitPercent.toFloat()
        Slider(
            value = sliderValue,
            onValueChange = { newValue ->
                val rounded = ((newValue / 5).roundToInt() * 5)
                val finalPercent = if (rounded >= 100) 0 else rounded
                onSelectChargeLimit(finalPercent)
            },
            valueRange = 60f..100f,
            steps = 7,
            colors = SliderDefaults.colors(
                thumbColor = AccentGreen,
                activeTrackColor = AccentGreen,
                inactiveTrackColor = BgCardElevated
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("60%", fontSize = 9.sp, color = TextMuted)
            Text("80% (Реком.)", fontSize = 9.sp, color = if (chargeLimitPercent == 80) AccentGreen else TextMuted)
            Text("100% (Выкл)", fontSize = 9.sp, color = TextMuted)
        }
    }
}

@Composable
private fun CpuPowerProfileCard(
    cpuProfile: CpuPowerProfile,
    onSelectCpuProfile: (CpuPowerProfile) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(BgCard, RoundedCornerShape(12.dp))
            .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.Bolt,
                contentDescription = null,
                tint = AccentOrange,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "ПРОФИЛЬ CPU",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = TextSecondary,
                letterSpacing = 0.5.sp
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val profiles = listOf(
                CpuPowerProfile.BALANCED to "Баланс",
                CpuPowerProfile.GAMING to "Турбо",
                CpuPowerProfile.ECO to "Эко"
            )
            profiles.forEach { (profile, title) ->
                val isSelected = cpuProfile == profile
                val color = when (profile) {
                    CpuPowerProfile.GAMING -> PrimaryRed
                    CpuPowerProfile.ECO -> AccentGreen
                    CpuPowerProfile.BALANCED -> PrimaryNeon
                }
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectCpuProfile(profile) },
                    label = {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = color,
                        selectedLabelColor = if (profile == CpuPowerProfile.GAMING) Color.White else Color.Black,
                        containerColor = BgCardElevated,
                        labelColor = TextSecondary
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                )
            }
        }
    }
}

@Composable
private fun KernelGovernorCard(
    onSetCpuGovernor: (policyIndex: Int, governor: String) -> Unit,
    onSetCoreOnline: (coreIndex: Int, online: Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(BgCard, RoundedCornerShape(12.dp))
            .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.Security,
                contentDescription = null,
                tint = PrimaryNeon,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "ГУВЕРНЁРЫ ЯДРА (SNAPDRAGON 8 GEN 1)",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = TextSecondary,
                letterSpacing = 0.5.sp
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        var selectedGov by remember { mutableStateOf("schedutil") }
        val governors = listOf(
            "schedutil" to "Schedutil",
            "powersave" to "Powersave",
            "performance" to "Performance"
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            governors.forEach { (gov, title) ->
                val isSelected = selectedGov == gov
                val color = when (gov) {
                    "performance" -> PrimaryRed
                    "powersave" -> AccentGreen
                    else -> PrimaryNeon
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) color.copy(alpha = 0.18f) else BgCardElevated)
                        .border(
                            1.dp,
                            if (isSelected) color else BorderColor,
                            RoundedCornerShape(8.dp)
                        )
                        .clickable {
                            selectedGov = gov
                            onSetCpuGovernor(0, gov)
                            onSetCpuGovernor(4, gov)
                            onSetCpuGovernor(7, gov)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) color else TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        var isPrimeCoreDisabled by remember { mutableStateOf(false) }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Отключить Core #7 (Cortex-X2)",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White
                )
                Text(
                    text = "Устраняет ночные утечки тока на SD 8 Gen 1",
                    fontSize = 11.sp,
                    color = TextMuted
                )
            }

            Switch(
                checked = isPrimeCoreDisabled,
                onCheckedChange = { disabled ->
                    isPrimeCoreDisabled = disabled
                    onSetCoreOnline(7, !disabled)
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.Black,
                    checkedTrackColor = AccentOrange
                )
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScreenOffKillerCard(
    screenOffKillerEnabled: Boolean,
    screenOffDelayMinutes: Int,
    whitelistPackages: Set<String>,
    processes: List<AppProcessInfo>,
    onToggleScreenOffKiller: (Boolean) -> Unit,
    onSelectScreenOffDelay: (Int) -> Unit,
    onToggleWhitelist: (packageName: String, appName: String) -> Unit,
    onOpenWhitelistDialog: () -> Unit
) {
    val context = LocalContext.current
    val delayOptions = listOf(0, 1, 2, 3, 5, 10, 15, 30, 60)
    val currentDelayIndex = delayOptions.indexOf(screenOffDelayMinutes).coerceAtLeast(0)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(BgCard, RoundedCornerShape(12.dp))
            .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.PowerSettingsNew,
                    contentDescription = null,
                    tint = PrimaryRed,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "АВТО-ОЧИСТКА ПРИ БЛОКИРОВКЕ",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextSecondary,
                    letterSpacing = 0.5.sp,
                    maxLines = 1
                )
            }

            Switch(
                checked = screenOffKillerEnabled,
                onCheckedChange = onToggleScreenOffKiller,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.Black,
                    checkedTrackColor = PrimaryRed
                )
            )
        }

        if (screenOffKillerEnabled) {
            Spacer(modifier = Modifier.height(10.dp))

            val delayText = when (screenOffDelayMinutes) {
                0 -> "10 сек (сразу)"
                1 -> "1 мин"
                2 -> "2 мин"
                3 -> "3 мин"
                5 -> "5 мин"
                10 -> "10 мин"
                15 -> "15 мин"
                30 -> "30 мин"
                60 -> "1 час"
                else -> "$screenOffDelayMinutes мин"
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Задержка до закрытия:",
                    fontSize = 11.sp,
                    color = TextPrimary
                )
                Text(
                    text = delayText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = PrimaryRed
                )
            }

            Slider(
                value = currentDelayIndex.toFloat(),
                onValueChange = { newIdx ->
                    val idx = newIdx.roundToInt().coerceIn(0, delayOptions.lastIndex)
                    onSelectScreenOffDelay(delayOptions[idx])
                },
                valueRange = 0f..delayOptions.lastIndex.toFloat(),
                steps = delayOptions.size - 2,
                colors = SliderDefaults.colors(
                    thumbColor = PrimaryRed,
                    activeTrackColor = PrimaryRed,
                    inactiveTrackColor = BgCardElevated
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("10 сек", fontSize = 9.sp, color = TextMuted)
                Text("5 мин", fontSize = 9.sp, color = TextMuted)
                Text("1 час", fontSize = 9.sp, color = TextMuted)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Блок белого списка
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(BgCardElevated, RoundedCornerShape(8.dp))
                .border(1.dp, BorderColor, RoundedCornerShape(8.dp))
                .padding(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = AccentGreen,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "БЕЛЫЙ СПИСОК",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = AccentGreen
                    )
                }
                Text(
                    text = "${whitelistPackages.size} прил.",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (whitelistPackages.isEmpty()) TextMuted else AccentGreen
                )
            }

            if (whitelistPackages.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    whitelistPackages.forEach { pkg ->
                        val appName = processes.firstOrNull { it.packageName == pkg }?.appName ?: pkg.substringAfterLast('.')
                        val icon = remember(pkg, processes) {
                            processes.firstOrNull { it.packageName == pkg }?.appIcon ?: try {
                                val drawable = context.packageManager.getApplicationIcon(pkg)
                                val size = 128
                                val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                                val canvas = Canvas(bitmap)
                                drawable.setBounds(0, 0, canvas.width, canvas.height)
                                drawable.draw(canvas)
                                bitmap.asImageBitmap()
                            } catch (_: Exception) {
                                null
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF13221B))
                                .border(1.dp, AccentGreen.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                .clickable { onToggleWhitelist(pkg, appName) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (icon != null) {
                                Image(
                                    bitmap = icon,
                                    contentDescription = appName,
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .padding(2.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Apps,
                                    contentDescription = appName,
                                    tint = AccentGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(12.dp)
                                    .background(Color(0xDDE53935), RoundedCornerShape(topEnd = 7.dp, bottomStart = 4.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Удалить",
                                    tint = Color.White,
                                    modifier = Modifier.size(7.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            ElevatedButton(
                onClick = onOpenWhitelistDialog,
                colors = ButtonDefaults.elevatedButtonColors(
                    containerColor = AccentGreen.copy(alpha = 0.2f),
                    contentColor = AccentGreen
                ),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "НАСТРОИТЬ ИСКЛЮЧЕНИЯ",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun AirplaneModeCard(
    airplaneModeOnLockEnabled: Boolean,
    airplaneModeLockDelayMinutes: Int,
    airplaneModeRestoreOnUnlock: Boolean,
    onToggleAirplaneModeOnLock: (Boolean) -> Unit,
    onSelectAirplaneModeDelay: (Int) -> Unit,
    onToggleAirplaneModeRestoreOnUnlock: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(BgCard, RoundedCornerShape(12.dp))
            .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.Flight,
                    contentDescription = null,
                    tint = PrimaryNeon,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "АВТО-РЕЖИМ ПОЛЕТА ПРИ ПРОСТОЕ",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextSecondary,
                    letterSpacing = 0.5.sp,
                    maxLines = 1
                )
            }

            Switch(
                checked = airplaneModeOnLockEnabled,
                onCheckedChange = onToggleAirplaneModeOnLock,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.Black,
                    checkedTrackColor = PrimaryNeon
                )
            )
        }

        if (airplaneModeOnLockEnabled) {
            Spacer(modifier = Modifier.height(10.dp))

            val airplaneDelayOptions = listOf(0, 1, 15, 30, 45, 60, 90, 120, 180, 240, 360)
            val currentAirplaneIndex = airplaneDelayOptions.indexOf(airplaneModeLockDelayMinutes).coerceAtLeast(0)

            val delayAirplaneText = when (airplaneModeLockDelayMinutes) {
                0 -> "10 сек (тест)"
                1 -> "1 мин"
                15 -> "15 мин"
                30 -> "30 мин"
                45 -> "45 мин"
                60 -> "1 час (Реком.)"
                90 -> "1.5 часа"
                120 -> "2 часа"
                180 -> "3 часа"
                240 -> "4 часа"
                360 -> "6 часов"
                else -> "$airplaneModeLockDelayMinutes мин"
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Включать режим полета через:",
                    fontSize = 11.sp,
                    color = TextPrimary
                )
                Text(
                    text = delayAirplaneText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = PrimaryNeon
                )
            }

            Slider(
                value = currentAirplaneIndex.toFloat(),
                onValueChange = { newIdx ->
                    val idx = newIdx.roundToInt().coerceIn(0, airplaneDelayOptions.lastIndex)
                    onSelectAirplaneModeDelay(airplaneDelayOptions[idx])
                },
                valueRange = 0f..airplaneDelayOptions.lastIndex.toFloat(),
                steps = airplaneDelayOptions.size - 2,
                colors = SliderDefaults.colors(
                    thumbColor = PrimaryNeon,
                    activeTrackColor = PrimaryNeon,
                    inactiveTrackColor = BgCardElevated
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("10 сек", fontSize = 9.sp, color = TextMuted)
                Text("1 час (Реком.)", fontSize = 9.sp, color = if (airplaneModeLockDelayMinutes == 60) PrimaryNeon else TextMuted)
                Text("6 часов", fontSize = 9.sp, color = TextMuted)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Восстанавливать при разблокировке",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White
                    )
                    Text(
                        text = "Авто-выключение режима полета при включении экрана",
                        fontSize = 10.5.sp,
                        color = TextMuted
                    )
                }

                Switch(
                    checked = airplaneModeRestoreOnUnlock,
                    onCheckedChange = onToggleAirplaneModeRestoreOnUnlock,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.Black,
                        checkedTrackColor = AccentGreen
                    )
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "💡 Отключает радиомодем Snapdragon 5G и фоновые сетевые вейклоки, снижая ночной разряд до 1–3%.",
                fontSize = 10.5.sp,
                color = TextSecondary,
                lineHeight = 14.sp
            )
        }
    }
}


@Composable
private fun RootStatusCard(
    isRoot: Boolean,
    onRequestRoot: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(BgCard, RoundedCornerShape(12.dp))
            .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Security,
                    contentDescription = null,
                    tint = if (isRoot) AccentGreen else AccentOrange,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "ROOT СТАТУС",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextSecondary,
                    letterSpacing = 0.5.sp
                )
            }

            Text(
                text = if (isRoot) "АКТИВЕН" else "НЕ ОБНАРУЖЕН",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (isRoot) AccentGreen else AccentOrange
            )
        }

        if (!isRoot) {
            Spacer(modifier = Modifier.height(8.dp))
            ElevatedButton(
                onClick = onRequestRoot,
                colors = ButtonDefaults.elevatedButtonColors(
                    containerColor = PrimaryNeon,
                    contentColor = Color.Black
                ),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(32.dp)
            ) {
                Text("Запросить Root права (su)", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun AboutSystemCard(
    onExportCsv: () -> Unit,
    onExportReport: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(BgCard, RoundedCornerShape(12.dp))
            .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                tint = PrimaryNeon,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "О СИСТЕМЕ",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = TextSecondary,
                letterSpacing = 0.5.sp
            )
        }

        InfoRow(label = "Модель", value = "${Build.MANUFACTURER.uppercase()} ${Build.MODEL}")
        InfoRow(label = "Платформа", value = "Snapdragon 8 Gen 1")
        InfoRow(label = "Версия Android", value = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ElevatedButton(
                onClick = onExportCsv,
                colors = ButtonDefaults.elevatedButtonColors(
                    containerColor = BgCardElevated,
                    contentColor = PrimaryNeon
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
            ) {
                Text("Экспорт CSV", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }

            ElevatedButton(
                onClick = onExportReport,
                colors = ButtonDefaults.elevatedButtonColors(
                    containerColor = BgCardElevated,
                    contentColor = AccentGreen
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
            ) {
                Text("Отчет (TXT)", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun WhitelistManageDialog(
    processes: List<AppProcessInfo>,
    whitelistPackages: Set<String>,
    onDismiss: () -> Unit,
    onToggleWhitelist: (packageName: String, appName: String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }

    val userApps = remember(processes) {
        processes
            .filter { !it.isSystemApp && it.packageName != "com.zteanaliz.app" }
            .distinctBy { it.packageName }
            .sortedBy { it.appName.lowercase() }
    }

    val filteredApps = remember(userApps, searchQuery) {
        if (searchQuery.isBlank()) userApps
        else userApps.filter {
            it.appName.contains(searchQuery, ignoreCase = true) ||
                    it.packageName.contains(searchQuery, ignoreCase = true)
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = BgCard,
            border = androidx.compose.foundation.BorderStroke(1.dp, BorderColor),
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = AccentGreen,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Исключения из очистки",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Закрыть",
                            tint = TextMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .background(BgCardElevated, RoundedCornerShape(8.dp))
                        .border(1.dp, BorderColor, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(color = TextPrimary, fontSize = 12.sp),
                            cursorBrush = SolidColor(AccentGreen),
                            modifier = Modifier.weight(1f),
                            decorationBox = { inner ->
                                if (searchQuery.isEmpty()) {
                                    Text("Поиск приложений...", color = TextMuted, fontSize = 12.sp)
                                }
                                inner()
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filteredApps, key = { it.packageName }) { app ->
                        val isWhitelisted = whitelistPackages.contains(app.packageName)

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isWhitelisted) Color(0xFF13221B) else BgCardElevated)
                                .border(
                                    1.dp,
                                    if (isWhitelisted) AccentGreen.copy(alpha = 0.6f) else BorderColor,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { onToggleWhitelist(app.packageName, app.appName) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFF0F2436)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (app.appIcon != null) {
                                        Image(
                                            bitmap = app.appIcon,
                                            contentDescription = app.appName,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Apps,
                                            contentDescription = null,
                                            tint = PrimaryNeon,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.appName,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = app.packageName,
                                        fontSize = 9.sp,
                                        color = TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Checkbox(
                                checked = isWhitelisted,
                                onCheckedChange = { onToggleWhitelist(app.packageName, app.appName) },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = AccentGreen,
                                    checkmarkColor = Color.Black,
                                    uncheckedColor = TextMuted
                                )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                ElevatedButton(
                    onClick = onDismiss,
                    colors = ButtonDefaults.elevatedButtonColors(
                        containerColor = AccentGreen,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                ) {
                    Text(
                        text = "ГОТОВО (ВЫБРАНО: ${whitelistPackages.size})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
