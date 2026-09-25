package com.zteanaliz.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.zteanaliz.app.data.repository.HistoryPoint
import com.zteanaliz.app.ui.theme.AccentGreen
import com.zteanaliz.app.ui.theme.AccentOrange
import com.zteanaliz.app.ui.theme.BgCardElevated
import com.zteanaliz.app.ui.theme.BorderColor
import com.zteanaliz.app.ui.theme.PrimaryNeon
import com.zteanaliz.app.ui.theme.PrimaryRed
import com.zteanaliz.app.ui.theme.TextMuted
import com.zteanaliz.app.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ChartMetricType(val title: String) {
    THERMAL("Температура (°C)"),
    CURRENT("Ток и Заряд (мА / %)")
}

@Composable
fun LiveDischargeChart(
    history: List<HistoryPoint>,
    onOpenFullscreen: () -> Unit = {},
    onExportCsv: (() -> Unit)? = null,
    onExportReport: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val timeWindows = listOf(
        (15 * 60 * 1000L) to "15м",
        (60 * 60 * 1000L) to "1ч",
        (6 * 3600 * 1000L) to "6ч",
        (24 * 3600 * 1000L) to "24ч"
    )
    var selectedDurationMs by rememberSaveable { mutableStateOf(6 * 3600 * 1000L) }
    var selectedMetricType by rememberSaveable { mutableStateOf(ChartMetricType.THERMAL) }

    val now = System.currentTimeMillis()
    val windowStart = now - selectedDurationMs
    val visibleHistory = history.filter { it.timestamp >= windowStart }

    val maxCpuTemp = visibleHistory.maxOfOrNull { it.cpuMaxTemp } ?: 0.0
    val latestPoint = visibleHistory.lastOrNull() ?: history.lastOrNull()

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { onOpenFullscreen() })
            },
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Верхняя строка: Заголовок и пик
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (selectedDurationMs >= 24 * 3600 * 1000L) "ИСТОРИЯ (24 ЧАСА)" else "ИСТОРИЯ (6 ЧАСОВ)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (selectedMetricType == ChartMetricType.THERMAL && visibleHistory.isNotEmpty()) {
                        Text(
                            text = "Пик CPU: ${String.format(Locale.US, "%.1f", maxCpuTemp)}°C",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryRed,
                            maxLines = 1
                        )
                    } else if (latestPoint != null) {
                        val currentSign = if (latestPoint.currentMa >= 0) "+${latestPoint.currentMa.toInt()}" else "${latestPoint.currentMa.toInt()}"
                        Text(
                            text = "$currentSign мА (${latestPoint.batteryPct}%)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (latestPoint.currentMa >= 0) AccentGreen else PrimaryNeon,
                            maxLines = 1
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Icon(
                        imageVector = Icons.Default.Fullscreen,
                        contentDescription = "Развернуть",
                        tint = TextMuted,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { onOpenFullscreen() }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Переключатели режимов метрик и временного окна
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ChartMetricType.values().forEach { type ->
                        val isSelected = selectedMetricType == type
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isSelected) PrimaryNeon.copy(alpha = 0.2f) else BgCardElevated)
                                .border(
                                    1.dp,
                                    if (isSelected) PrimaryNeon else Color.Transparent,
                                    RoundedCornerShape(6.dp)
                                )
                                .clickable { selectedMetricType = type }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (type == ChartMetricType.THERMAL) "Нагрев (°C)" else "Ток/Заряд",
                                fontSize = 10.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) PrimaryNeon else TextSecondary
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    timeWindows.forEach { (durationMs, title) ->
                        val isSelected = selectedDurationMs == durationMs
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isSelected) MaterialTheme.colorScheme.primary else BgCardElevated)
                                .clickable { selectedDurationMs = durationMs }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = title,
                                fontSize = 10.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) Color.Black else TextMuted
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Холст графика
            if (visibleHistory.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Сбор точек телеметрии в реальном времени...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                ) {
                    // Шкала Y
                    Column(
                        modifier = Modifier
                            .width(36.dp)
                            .height(130.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.End
                    ) {
                        if (selectedMetricType == ChartMetricType.THERMAL) {
                            Text("80°C", fontSize = 8.sp, color = TextMuted)
                            Text("60°C", fontSize = 8.sp, color = TextMuted)
                            Text("40°C", fontSize = 8.sp, color = TextMuted)
                            Text("20°C", fontSize = 8.sp, color = TextMuted)
                        } else {
                            Text("+3A", fontSize = 8.sp, color = AccentGreen)
                            Text("0A", fontSize = 8.sp, color = TextMuted)
                            Text("-1.5A", fontSize = 8.sp, color = PrimaryNeon)
                            Text("-3A", fontSize = 8.sp, color = PrimaryRed)
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    ChartCanvas(
                        visibleHistory = visibleHistory,
                        selectedMetricType = selectedMetricType,
                        latestPoint = latestPoint,
                        windowStartTime = windowStart,
                        windowDurationMs = selectedDurationMs,
                        modifier = Modifier
                            .weight(1f)
                            .height(130.dp)
                    )
                }

                val timeFormatter = SimpleDateFormat("HH:mm", Locale.getDefault())
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 42.dp, top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(timeFormatter.format(Date(windowStart)), fontSize = 8.sp, color = TextMuted)
                    Text("2x клик — горизонтальный экран", fontSize = 8.sp, color = TextMuted)
                    Text("Сейчас (${timeFormatter.format(Date(now))})", fontSize = 8.sp, color = TextMuted)
                }
            }

            // Легенда графика
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selectedMetricType == ChartMetricType.THERMAL) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(PrimaryRed))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("CPU Snapdragon", style = MaterialTheme.typography.labelSmall, color = PrimaryRed)

                    Spacer(modifier = Modifier.width(14.dp))

                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(PrimaryNeon))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Батарея (°C)", style = MaterialTheme.typography.labelSmall, color = PrimaryNeon)
                } else {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(PrimaryNeon))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Ток (мА)", style = MaterialTheme.typography.labelSmall, color = PrimaryNeon)

                    Spacer(modifier = Modifier.width(14.dp))

                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color.White))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Уровень заряда (%)", style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
            }

            // Кнопки экспорта CSV / Отчета
            if (onExportCsv != null || onExportReport != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onExportCsv != null) {
                        ElevatedButton(
                            onClick = onExportCsv,
                            colors = ButtonDefaults.elevatedButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = PrimaryNeon
                            ),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Экспорт CSV",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }

                    if (onExportReport != null) {
                        ElevatedButton(
                            onClick = onExportReport,
                            colors = ButtonDefaults.elevatedButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = AccentGreen
                            ),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Description,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Отчет (TXT)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChartCanvas(
    visibleHistory: List<HistoryPoint>,
    selectedMetricType: ChartMetricType,
    latestPoint: HistoryPoint?,
    windowStartTime: Long = 0L,
    windowDurationMs: Long = 0L,
    isExpanded: Boolean = false,
    inspectIndex: Int? = null,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Горизонтальные линии координатной сетки
        val gridLines = if (isExpanded) 5 else 3
        for (i in 0..gridLines) {
            val y = h * i / gridLines
            drawLine(
                color = Color(0x20FFFFFF),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1f
            )
        }

        if (visibleHistory.isEmpty()) return@Canvas

        val effectiveDuration = if (windowDurationMs > 0) windowDurationMs.toDouble() else 1.0
        val effectiveStart = if (windowStartTime > 0) windowStartTime else visibleHistory.first().timestamp

        if (selectedMetricType == ChartMetricType.THERMAL) {
            val minTemp = 20.0
            val maxTemp = 85.0

            val battPath = Path()
            val cpuPath = Path()
            val cpuFillPath = Path()

            var isSegmentStarted = false
            var lastTimestamp = 0L

            visibleHistory.forEachIndexed { index, point ->
                val fraction = ((point.timestamp - effectiveStart) / effectiveDuration).coerceIn(0.0, 1.0)
                val x = (fraction * w).toFloat()

                val battNorm = ((point.batteryTemp - minTemp) / (maxTemp - minTemp)).coerceIn(0.0, 1.0)
                val battY = (h - battNorm * h).toFloat()

                val cpuNorm = ((point.cpuMaxTemp - minTemp) / (maxTemp - minTemp)).coerceIn(0.0, 1.0)
                val cpuY = (h - cpuNorm * h).toFloat()

                // Проверка разрыва во времени: если пауза больше 45 секунд — начинаем новый сегмент линии
                val isGap = lastTimestamp > 0 && (point.timestamp - lastTimestamp > 45000L)

                if (!isSegmentStarted || isGap) {
                    if (isSegmentStarted) {
                        // Закрываем предыдущую область заливки
                        val prevX = (((lastTimestamp - effectiveStart) / effectiveDuration).coerceIn(0.0, 1.0) * w).toFloat()
                        cpuFillPath.lineTo(prevX, h)
                        cpuFillPath.close()
                    }
                    battPath.moveTo(x, battY)
                    cpuPath.moveTo(x, cpuY)
                    cpuFillPath.moveTo(x, h)
                    cpuFillPath.lineTo(x, cpuY)
                    isSegmentStarted = true
                } else {
                    battPath.lineTo(x, battY)
                    cpuPath.lineTo(x, cpuY)
                    cpuFillPath.lineTo(x, cpuY)
                }

                lastTimestamp = point.timestamp

                if (index == visibleHistory.lastIndex && isSegmentStarted) {
                    cpuFillPath.lineTo(x, h)
                    cpuFillPath.close()
                }
            }

            // Градиентная заливка CPU
            drawPath(
                path = cpuFillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(PrimaryRed.copy(alpha = if (isExpanded) 0.35f else 0.22f), Color.Transparent)
                )
            )

            // Линия АКБ
            drawPath(
                path = battPath,
                color = PrimaryNeon,
                style = Stroke(width = (if (isExpanded) 2.5.dp else 2.dp).toPx(), cap = StrokeCap.Round)
            )

            // Линия CPU
            drawPath(
                path = cpuPath,
                color = PrimaryRed,
                style = Stroke(width = (if (isExpanded) 3.dp else 2.2.dp).toPx(), cap = StrokeCap.Round)
            )
        } else {
            val minMa = -3500.0
            val maxMa = 3500.0

            val zeroNorm = ((0.0 - minMa) / (maxMa - minMa)).coerceIn(0.0, 1.0)
            val zeroY = (h - zeroNorm * h).toFloat()

            // Центральная нулевая линия
            drawLine(
                color = Color(0x4000E5FF),
                start = Offset(0f, zeroY),
                end = Offset(w, zeroY),
                strokeWidth = 1.5f
            )

            val currentPath = Path()
            val pctPath = Path()
            var isSegmentStarted = false
            var lastTimestamp = 0L

            visibleHistory.forEachIndexed { _, point ->
                val fraction = ((point.timestamp - effectiveStart) / effectiveDuration).coerceIn(0.0, 1.0)
                val x = (fraction * w).toFloat()

                val currentNorm = ((point.currentMa - minMa) / (maxMa - minMa)).coerceIn(0.0, 1.0)
                val curY = (h - currentNorm * h).toFloat()

                val pctNorm = (point.batteryPct / 100.0).coerceIn(0.0, 1.0)
                val pctY = (h - pctNorm * h).toFloat()

                val isGap = lastTimestamp > 0 && (point.timestamp - lastTimestamp > 45000L)

                if (!isSegmentStarted || isGap) {
                    currentPath.moveTo(x, curY)
                    pctPath.moveTo(x, pctY)
                    isSegmentStarted = true
                } else {
                    currentPath.lineTo(x, curY)
                    pctPath.lineTo(x, pctY)
                }

                lastTimestamp = point.timestamp
            }

            drawPath(
                path = pctPath,
                color = Color(0x88FFFFFF),
                style = Stroke(width = (if (isExpanded) 2.dp else 1.5.dp).toPx(), cap = StrokeCap.Round)
            )

            drawPath(
                path = currentPath,
                color = if (latestPoint?.currentMa ?: 0.0 >= 0) AccentGreen else PrimaryNeon,
                style = Stroke(width = (if (isExpanded) 3.dp else 2.2.dp).toPx(), cap = StrokeCap.Round)
            )
        }

        // Интерактивная вертикальная линия-визир при перемещении пальца
        if (inspectIndex != null && inspectIndex in visibleHistory.indices) {
            val point = visibleHistory[inspectIndex]
            val fraction = ((point.timestamp - effectiveStart) / effectiveDuration).coerceIn(0.0, 1.0)
            val inspectX = (fraction * w).toFloat()

            drawLine(
                color = PrimaryNeon,
                start = Offset(inspectX, 0f),
                end = Offset(inspectX, h),
                strokeWidth = 1.5f
            )
            drawCircle(
                color = Color.White,
                radius = 4.dp.toPx(),
                center = Offset(inspectX, 20f)
            )
        }
    }
}
