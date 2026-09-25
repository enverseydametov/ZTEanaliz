package com.zteanaliz.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ElectricMeter
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Power
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zteanaliz.app.data.battery.BatterySessionReport
import com.zteanaliz.app.data.model.BatteryHealthDetail
import com.zteanaliz.app.data.model.BatteryMetrics
import com.zteanaliz.app.data.model.ChargingSessionStats
import com.zteanaliz.app.data.model.WakelocksReport
import com.zteanaliz.app.ui.components.BatteryHealthCard
import com.zteanaliz.app.ui.components.ChargingCurveChart
import com.zteanaliz.app.ui.components.MetricCard
import com.zteanaliz.app.ui.components.WakelocksCard
import com.zteanaliz.app.ui.theme.AccentGreen
import com.zteanaliz.app.ui.theme.AccentOrange
import com.zteanaliz.app.ui.theme.PrimaryNeon
import com.zteanaliz.app.ui.theme.PrimaryRed

@Composable
fun BatteryDetailScreen(
    battery: BatteryMetrics,
    sessionReport: BatterySessionReport? = null,
    healthDetail: BatteryHealthDetail = BatteryHealthDetail(),
    chargingSessionStats: ChargingSessionStats = ChargingSessionStats(),
    wakelocksReport: WakelocksReport = WakelocksReport(),
    onResetStats: () -> Unit = {},
    onRefreshWakelocks: () -> Unit = {}
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Карточка статуса заряда (M3 ElevatedCard)
        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (battery.isCharging) Icons.Default.Bolt else Icons.Default.Power,
                            contentDescription = null,
                            tint = if (battery.isCharging) AccentGreen else PrimaryNeon,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (battery.isCharging) "ЗАРЯДКА (${battery.chargeType})" else "РАЗРЯДКА",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Text(
                        text = "${battery.voltageMv.toInt()} мВ",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${battery.levelPercentage}%",
                        style = MaterialTheme.typography.displayLarge,
                        color = if (battery.levelPercentage < 20) PrimaryRed else PrimaryNeon
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.padding(bottom = 6.dp)) {
                        val sign = if (battery.currentNowMa > 0) "+" else ""
                        Text(
                            text = "$sign${battery.currentNowMa} мА • ${battery.powerWatts} Вт",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (battery.isCharging) AccentGreen else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (battery.timeRemainingMinutes > 0) {
                                val h = battery.timeRemainingMinutes / 60
                                val m = battery.timeRemainingMinutes % 60
                                if (h > 0) "Осталось: ${h}ч ${m}м" else "Осталось: ${m} мин"
                            } else "Время работы: расчет...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Прогресс-бар заряда
                LinearProgressIndicator(
                    progress = { battery.levelPercentage / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (battery.levelPercentage < 20) PrimaryRed else PrimaryNeon,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }
        }

        // 2. Блок Здоровья и Износа АКБ (Battery Health & Cycles)
        BatteryHealthCard(healthDetail = healthDetail)

        // 3. График кривой зарядки (Charging Curve)
        ChargingCurveChart(sessionStats = chargingSessionStats)

        // 4. Блок блокировок сна (Wakelocks Monitor)
        WakelocksCard(
            report = wakelocksReport,
            onRefresh = onRefreshWakelocks
        )

        // 5. Сетка характеристик аккумулятора
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricCard(
                title = "Температура АКБ",
                value = "${battery.temperatureCelsius}°C",
                subtitle = "Состояние: ${battery.health}",
                icon = Icons.Default.Thermostat,
                accentColor = if (battery.temperatureCelsius > 42) PrimaryRed else AccentGreen,
                modifier = Modifier.weight(1f)
            )

            MetricCard(
                title = "Емкость батареи",
                value = "${battery.capacityMah.toInt()} мАч",
                subtitle = "Технология: Li-Poly",
                icon = Icons.Default.BatteryChargingFull,
                accentColor = PrimaryNeon,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricCard(
                title = "Сила тока (PMIC)",
                value = "${Math.abs(battery.currentNowMa)} мА",
                subtitle = if (battery.isCharging) "Входной ток ЗУ" else "Потребление системы",
                icon = Icons.Default.ElectricMeter,
                accentColor = if (battery.isCharging) AccentGreen else AccentOrange,
                modifier = Modifier.weight(1f)
            )

            MetricCard(
                title = "Контроллер питания",
                value = "PM8350B",
                subtitle = "Qualcomm QuickCharge / PPS",
                icon = Icons.Default.HealthAndSafety,
                accentColor = AccentGreen,
                modifier = Modifier.weight(1f)
            )
        }

        // 6. Сессионный отчет расхода батареи приложениями
        if (sessionReport != null) {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "РАСХОД ЗА СЕССИЮ",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "-${sessionReport.totalDrainPercent}%",
                                style = MaterialTheme.typography.titleSmall,
                                color = PrimaryRed
                            )
                        }

                        IconButton(
                            onClick = onResetStats,
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Сброс",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    if (sessionReport.topApps.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            sessionReport.topApps.take(8).forEach { appDrain ->
                                AppDrainRow(appDrain = appDrain)
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Сбор данных расхода по приложениям продолжается...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AppDrainRow(appDrain: com.zteanaliz.app.data.battery.AppDrainStat) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF0F1B28)),
                    contentAlignment = Alignment.Center
                ) {
                    if (appDrain.icon != null) {
                        Image(
                            bitmap = appDrain.icon,
                            contentDescription = appDrain.appName,
                            modifier = Modifier.size(22.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (appDrain.isSystem) Icons.Default.Android else Icons.Default.Apps,
                            contentDescription = null,
                            tint = if (appDrain.isSystem) MaterialTheme.colorScheme.onSurfaceVariant else PrimaryNeon,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = appDrain.appName,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val pctStr = if (appDrain.drainPercent.isNaN() || appDrain.drainPercent.isInfinite()) "0.1" else String.format(java.util.Locale.US, "%.1f", appDrain.drainPercent)
            Text(
                text = "$pctStr% (${appDrain.drainMah.toInt()} мАч)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = PrimaryRed
            )
        }
    }
}
