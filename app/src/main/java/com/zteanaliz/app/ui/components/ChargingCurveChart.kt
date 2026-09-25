package com.zteanaliz.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ElectricMeter
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zteanaliz.app.data.model.ChargingCurvePoint
import com.zteanaliz.app.data.model.ChargingSessionStats
import com.zteanaliz.app.ui.theme.AccentGreen
import com.zteanaliz.app.ui.theme.AccentOrange
import com.zteanaliz.app.ui.theme.PrimaryNeon
import com.zteanaliz.app.ui.theme.PrimaryRed
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ChargingMetricType(val title: String, val unit: String, val color: Color) {
    POWER("Мощн (Вт)", "Вт", PrimaryNeon),
    CURRENT("Ток (мА)", "мА", AccentGreen),
    VOLTAGE("Напр (мВ)", "мВ", AccentOrange),
    TEMPERATURE("Темп (°C)", "°C", PrimaryRed)
}

@Composable
fun ChargingCurveChart(
    sessionStats: ChargingSessionStats,
    modifier: Modifier = Modifier
) {
    var selectedMetric by remember { mutableStateOf(ChargingMetricType.POWER) }
    var selectedPointIndex by remember { mutableStateOf<Int?>(null) }

    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Заголовок карточки
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null,
                        tint = AccentGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (sessionStats.isCharging) "СЕССИЯ ЗАРЯДКИ (АКТИВНА)" else "ПОСЛЕДНЯЯ СЕССИЯ ЗАРЯДКИ",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (sessionStats.durationMinutes > 0) {
                    Text(
                        text = "${sessionStats.durationMinutes} мин",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Метрики сессии (Пиковая мощность, средний ток, макс темп)
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                MetricMiniBadge(
                    title = "Пик мощности",
                    value = "${sessionStats.peakPowerWatts} Вт",
                    color = PrimaryNeon,
                    modifier = Modifier.weight(1f)
                )
                MetricMiniBadge(
                    title = "Ср. ток",
                    value = "${sessionStats.avgCurrentMa.toInt()} мА",
                    color = AccentGreen,
                    modifier = Modifier.weight(1f)
                )
                MetricMiniBadge(
                    title = "Макс. темп",
                    value = "${sessionStats.maxTempCelsius}°C",
                    color = if (sessionStats.maxTempCelsius > 42) PrimaryRed else AccentOrange,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Переключатель метрики графика
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                ChargingMetricType.values().forEach { metric ->
                    val isSelected = metric == selectedMetric
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(28.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isSelected) metric.color.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                            .border(
                                1.dp,
                                if (isSelected) metric.color else Color.Transparent,
                                RoundedCornerShape(6.dp)
                            )
                            .clickable {
                                selectedMetric = metric
                                selectedPointIndex = null
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = metric.title,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) metric.color else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                }
            }


            Spacer(modifier = Modifier.height(8.dp))

            val points = sessionStats.points

            if (points.size < 2) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (sessionStats.isCharging) "Накопление данных графика зарядки..."
                        else "Подключите зарядное устройство для построения графика",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                // Отрисовка интерактивного графика через Canvas
                val values = points.map { pt ->
                    when (selectedMetric) {
                        ChargingMetricType.POWER -> pt.powerWatts
                        ChargingMetricType.CURRENT -> pt.currentMa
                        ChargingMetricType.VOLTAGE -> pt.voltageMv
                        ChargingMetricType.TEMPERATURE -> pt.tempCelsius
                    }
                }

                val minVal = (values.minOrNull() ?: 0.0).coerceAtLeast(0.0)
                val maxVal = (values.maxOrNull() ?: 1.0).coerceAtLeast(minVal + 0.1)

                val selectedPt = selectedPointIndex?.let { points.getOrNull(it) }

                if (selectedPt != null) {
                    val selVal = when (selectedMetric) {
                        ChargingMetricType.POWER -> "${selectedPt.powerWatts} Вт"
                        ChargingMetricType.CURRENT -> "${selectedPt.currentMa.toInt()} мА"
                        ChargingMetricType.VOLTAGE -> "${selectedPt.voltageMv.toInt()} мВ"
                        ChargingMetricType.TEMPERATURE -> "${selectedPt.tempCelsius}°C"
                    }
                    val timeStr = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(selectedPt.timestamp))
                    Text(
                        text = "$timeStr: $selVal (${selectedPt.batteryPct}%)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = selectedMetric.color,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                        .pointerInput(points) {
                            detectTapGestures { offset ->
                                val stepX = size.width / (points.size - 1).coerceAtLeast(1)
                                val idx = (offset.x / stepX).toInt().coerceIn(0, points.size - 1)
                                selectedPointIndex = idx
                            }
                        }
                ) {
                    val width = size.width
                    val height = size.height
                    val padding = 16f
                    val chartHeight = height - padding * 2

                    val stepX = width / (points.size - 1).coerceAtLeast(1)
                    val range = (maxVal - minVal).coerceAtLeast(0.001)

                    val linePath = Path()
                    val fillPath = Path()

                    points.forEachIndexed { index, pt ->
                        val v = values[index]
                        val norm = ((v - minVal) / range).toFloat()
                        val x = index * stepX
                        val y = height - padding - (norm * chartHeight)

                        if (index == 0) {
                            linePath.moveTo(x, y)
                            fillPath.moveTo(x, height)
                            fillPath.lineTo(x, y)
                        } else {
                            linePath.lineTo(x, y)
                            fillPath.lineTo(x, y)
                        }
                    }

                    fillPath.lineTo(width, height)
                    fillPath.close()

                    // Градиентная заливка
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                selectedMetric.color.copy(alpha = 0.35f),
                                Color.Transparent
                            )
                        )
                    )

                    // Линия графика
                    drawPath(
                        path = linePath,
                        color = selectedMetric.color,
                        style = Stroke(width = 3f, cap = StrokeCap.Round)
                    )

                    // Маркер выбранной точки
                    selectedPointIndex?.let { selIdx ->
                        if (selIdx in points.indices) {
                            val v = values[selIdx]
                            val norm = ((v - minVal) / range).toFloat()
                            val x = selIdx * stepX
                            val y = height - padding - (norm * chartHeight)

                            drawLine(
                                color = selectedMetric.color.copy(alpha = 0.5f),
                                start = Offset(x, 0f),
                                end = Offset(x, height),
                                strokeWidth = 2f
                            )
                            drawCircle(
                                color = selectedMetric.color,
                                radius = 6f,
                                center = Offset(x, y)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricMiniBadge(
    title: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .padding(6.dp)
    ) {
        Text(
            text = title,
            fontSize = 9.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}
