package com.zteanaliz.app.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeviceThermostat
import androidx.compose.material.icons.filled.ElectricMeter
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zteanaliz.app.data.advisor.ActionType
import com.zteanaliz.app.data.advisor.Recommendation
import com.zteanaliz.app.data.advisor.RecommendationPriority
import com.zteanaliz.app.data.advisor.SystemHealthReport
import com.zteanaliz.app.data.model.BatteryMetrics
import com.zteanaliz.app.data.model.SensorType
import com.zteanaliz.app.data.model.ThermalSensor
import com.zteanaliz.app.data.repository.HistoryPoint
import com.zteanaliz.app.ui.components.LiveDischargeChart
import com.zteanaliz.app.ui.components.MetricCard
import com.zteanaliz.app.ui.components.SpeedometerGauge
import com.zteanaliz.app.ui.theme.AccentGreen
import com.zteanaliz.app.ui.theme.AccentOrange
import com.zteanaliz.app.ui.theme.AccentYellow
import com.zteanaliz.app.ui.theme.BgCard
import com.zteanaliz.app.ui.theme.BgCardElevated
import com.zteanaliz.app.ui.theme.BorderColor
import com.zteanaliz.app.ui.theme.PrimaryNeon
import com.zteanaliz.app.ui.theme.PrimaryRed
import com.zteanaliz.app.ui.theme.TextMuted
import com.zteanaliz.app.ui.theme.TextPrimary
import com.zteanaliz.app.ui.theme.TextSecondary

@Composable
fun DashboardScreen(
    battery: BatteryMetrics,
    thermals: List<ThermalSensor>,
    history: List<HistoryPoint>,
    healthReport: SystemHealthReport,
    isRoot: Boolean,
    onRequestRoot: () -> Unit,
    onExecuteAction: (ActionType) -> Unit,
    onOpenFullscreen: () -> Unit = {},
    onExportCsv: () -> Unit = {},
    onExportReport: () -> Unit = {}
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    val cpuMaxTemp = thermals.filter { it.type == SensorType.CPU }
        .maxOfOrNull { it.temperature } ?: battery.temperatureCelsius

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Блок ИИ-советника и индекса здоровья системы
        SystemHealthCard(
            report = healthReport,
            onExecuteAction = onExecuteAction
        )

        // Главные круговые шкалы (Ток и Температура)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            SpeedometerGauge(
                value = Math.abs(battery.currentNowMa).toFloat(),
                minValue = 0f,
                maxValue = 5000f,
                unit = if (battery.isCharging) "+ мА (Заряд)" else "- мА (Разряд)",
                title = "Сила тока",
                size = 165.dp,
                startColor = if (battery.isCharging) AccentGreen else PrimaryRed,
                endColor = if (battery.isCharging) Color(0xFF69F0AE) else Color(0xFFFF1744)
            )

            val cpuColor = when {
                cpuMaxTemp >= 68.0 -> PrimaryRed
                cpuMaxTemp >= 55.0 -> AccentOrange
                else -> PrimaryNeon // Неоновый синий, когда в норме
            }

            SpeedometerGauge(
                value = cpuMaxTemp.toFloat(),
                minValue = 20f,
                maxValue = 90f,
                unit = "°C",
                title = "CPU Макс",
                size = 165.dp,
                startColor = cpuColor,
                endColor = cpuColor
            )
        }

        // Сетка ключевых параметров
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricCard(
                title = "Батарея",
                value = "${battery.levelPercentage}%",
                subtitle = "${battery.temperatureCelsius}°C (${battery.health})",
                icon = Icons.Default.BatteryChargingFull,
                accentColor = if (battery.levelPercentage < 20) PrimaryRed else PrimaryNeon,
                modifier = Modifier.weight(1f)
            )

            MetricCard(
                title = "Мощность",
                value = "${battery.powerWatts} Вт",
                subtitle = "${battery.voltageMv.toInt()} мВ",
                icon = Icons.Default.Bolt,
                accentColor = AccentOrange,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricCard(
                title = "Скорость разряда",
                value = if (battery.dischargeRatePerHour > 0) "${battery.dischargeRatePerHour}%/ч" else "-- %/ч",
                subtitle = battery.chargeType,
                icon = Icons.Default.Speed,
                accentColor = PrimaryRed,
                modifier = Modifier.weight(1f)
            )

            MetricCard(
                title = "Осталось времени",
                value = if (battery.timeRemainingMinutes > 0) {
                    val h = battery.timeRemainingMinutes / 60
                    val m = battery.timeRemainingMinutes % 60
                    if (h > 0) "${h}ч ${m}м" else "${m} мин"
                } else "--",
                subtitle = if (battery.isCharging) "до полной зарядки" else "до разряда",
                icon = Icons.Default.Timer,
                accentColor = AccentGreen,
                modifier = Modifier.weight(1f)
            )
        }

        // График истории
        LiveDischargeChart(
            history = history,
            onOpenFullscreen = onOpenFullscreen,
            onExportCsv = onExportCsv,
            onExportReport = onExportReport
        )
    }
}

@Composable
fun SystemHealthCard(
    report: SystemHealthReport,
    onExecuteAction: (ActionType) -> Unit
) {
    val targetScoreColor = when {
        report.score >= 85 -> AccentGreen
        report.score >= 60 -> AccentOrange
        else -> PrimaryRed
    }

    val animatedScoreProgress by androidx.compose.animation.core.animateFloatAsState(
        targetValue = (report.score / 100f).coerceIn(0f, 1f),
        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.7f, stiffness = 300f),
        label = "score_progress"
    )

    val animatedScoreColor by androidx.compose.animation.animateColorAsState(
        targetValue = targetScoreColor,
        animationSpec = androidx.compose.animation.core.tween(300),
        label = "score_color"
    )

    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                animatedScoreColor.copy(alpha = 0.25f),
                MaterialTheme.shapes.medium
            ),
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
                        imageVector = Icons.Default.Psychology,
                        contentDescription = null,
                        tint = animatedScoreColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "ЗДОРОВЬЕ СИСТЕМЫ",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${report.score}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                        color = animatedScoreColor
                    )
                    Text(
                        text = "/100",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Прогресс-бар здоровья
            LinearProgressIndicator(
                progress = { animatedScoreProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = animatedScoreColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = report.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (report.recommendations.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    report.recommendations.take(3).forEach { rec ->
                        RecommendationItem(recommendation = rec, onExecuteAction = onExecuteAction)
                    }
                }
            }
        }
    }
}

@Composable
fun RecommendationItem(
    recommendation: Recommendation,
    onExecuteAction: (ActionType) -> Unit
) {
    val (priorityColor, priorityIcon) = when (recommendation.priority) {
        RecommendationPriority.CRITICAL -> PrimaryRed to Icons.Default.Warning
        RecommendationPriority.WARNING -> AccentOrange to Icons.Default.Warning
        RecommendationPriority.INFO -> PrimaryNeon to Icons.Default.Info
        RecommendationPriority.OPTIMAL -> AccentGreen to Icons.Default.CheckCircle
    }

    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        border = androidx.compose.foundation.BorderStroke(1.dp, priorityColor.copy(alpha = 0.4f))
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
                Icon(
                    imageVector = priorityIcon,
                    contentDescription = null,
                    tint = priorityColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = recommendation.title,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    Text(
                        text = recommendation.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }

            if (recommendation.actionType != ActionType.NONE && recommendation.actionLabel != null) {
                Spacer(modifier = Modifier.width(6.dp))
                ElevatedButton(
                    onClick = { onExecuteAction(recommendation.actionType) },
                    colors = ButtonDefaults.elevatedButtonColors(
                        containerColor = priorityColor,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.height(28.dp)
                ) {
                    Text(
                        text = recommendation.actionLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
