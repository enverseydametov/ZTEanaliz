package com.zteanaliz.app.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zteanaliz.app.data.repository.HistoryPoint
import com.zteanaliz.app.ui.components.ChartCanvas
import com.zteanaliz.app.ui.components.ChartMetricType
import com.zteanaliz.app.ui.theme.AccentGreen
import com.zteanaliz.app.ui.theme.AccentOrange
import com.zteanaliz.app.ui.theme.BgCardElevated
import com.zteanaliz.app.ui.theme.PrimaryNeon
import com.zteanaliz.app.ui.theme.PrimaryRed
import com.zteanaliz.app.ui.theme.TextMuted
import com.zteanaliz.app.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun Context.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

@Composable
fun FullscreenChartScreen(
    history: List<HistoryPoint>,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    BackHandler { onClose() }

    DisposableEffect(Unit) {
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Временные окна: 15 минут, 1 час, 6 часов, 24 часа
    val timeWindows = listOf(
        (15 * 60 * 1000L) to "15м",
        (60 * 60 * 1000L) to "1ч",
        (6 * 3600 * 1000L) to "6ч",
        (24 * 3600 * 1000L) to "24ч"
    )
    var selectedDurationMs by rememberSaveable { mutableStateOf(24 * 3600 * 1000L) } // По умолчанию 24 часа
    var selectedMetricType by rememberSaveable { mutableStateOf(ChartMetricType.THERMAL) }
    var inspectIndex by remember { mutableStateOf<Int?>(null) }

    val now = System.currentTimeMillis()
    val windowStart = now - selectedDurationMs
    val visibleHistory = history.filter { it.timestamp >= windowStart }

    val latestPoint = visibleHistory.lastOrNull() ?: history.lastOrNull()
    val inspectedPoint = inspectIndex?.let { visibleHistory.getOrNull(it) } ?: latestPoint
    val timeFormatFull = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF070E17))
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { onClose() })
            }
            .padding(start = 32.dp, end = 32.dp, top = 8.dp, bottom = 8.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1-я строка: Заголовок, переключение режима и кнопка закрыть
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "REDMAGIC 7 • ПОЛНЫЙ МОНИТОРИНГ",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryNeon
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "• 2x клик для выхода",
                        fontSize = 10.sp,
                        color = TextMuted
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Переключение метрик (Нагрев / Ток)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        ChartMetricType.values().forEach { type ->
                            val isSelected = selectedMetricType == type
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isSelected) PrimaryNeon.copy(alpha = 0.25f) else BgCardElevated)
                                    .border(1.dp, if (isSelected) PrimaryNeon else Color.Transparent, RoundedCornerShape(6.dp))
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

                    Spacer(modifier = Modifier.width(10.dp))

                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Закрыть",
                            tint = Color.White
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // 2-я строка: Телеметрия точки слева и Выбор временного диапазона справа
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Телеметрия
                if (inspectedPoint != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("🕒 ${timeFormatFull.format(Date(inspectedPoint.timestamp))}", fontSize = 10.sp, color = TextMuted)
                        Text("🔥 CPU: ${String.format(Locale.US, "%.1f", inspectedPoint.cpuMaxTemp)}°C", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = PrimaryRed)
                        Text("🔋 АКБ: ${String.format(Locale.US, "%.1f", inspectedPoint.batteryTemp)}°C", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = PrimaryNeon)
                        val sign = if (inspectedPoint.currentMa >= 0) "+${inspectedPoint.currentMa.toInt()}" else "${inspectedPoint.currentMa.toInt()}"
                        Text("⚡ Ток: $sign мА (${String.format(Locale.US, "%.2f", inspectedPoint.powerWatts)} Вт)", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (inspectedPoint.currentMa >= 0) AccentGreen else AccentOrange)
                        Text("📊 Заряд: ${inspectedPoint.batteryPct}%", fontSize = 10.sp, color = Color.White)
                    }
                } else {
                    Text("Нет данных за этот период", fontSize = 10.sp, color = TextMuted)
                }

                // Кнопки диапазона (15м, 1ч, 6ч, 24ч)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    timeWindows.forEach { (durationMs, title) ->
                        val isSelected = selectedDurationMs == durationMs
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isSelected) MaterialTheme.colorScheme.primary else BgCardElevated)
                                .clickable { selectedDurationMs = durationMs }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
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

            Spacer(modifier = Modifier.height(6.dp))

            // Основной горизонтальный график на всю высоту экрана
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                // Шкала Y слева
                Column(
                    modifier = Modifier
                        .width(42.dp)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    if (selectedMetricType == ChartMetricType.THERMAL) {
                        Text("85°C", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = PrimaryRed)
                        Text("70°C", fontSize = 9.sp, color = AccentOrange)
                        Text("55°C", fontSize = 9.sp, color = TextMuted)
                        Text("40°C", fontSize = 9.sp, color = TextMuted)
                        Text("25°C", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = PrimaryNeon)
                    } else {
                        Text("+3.5A", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = AccentGreen)
                        Text("+1.5A", fontSize = 9.sp, color = AccentGreen)
                        Text("0A", fontSize = 9.sp, color = TextMuted)
                        Text("-1.5A", fontSize = 9.sp, color = PrimaryNeon)
                        Text("-3.5A", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = PrimaryRed)
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Холст графика с привязкой к абсолютному окну времени и разрывами (Gaps)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .pointerInput(visibleHistory.size) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    val fraction = (offset.x / size.width).coerceIn(0f, 1f)
                                    val targetTime = windowStart + (fraction * selectedDurationMs).toLong()
                                    inspectIndex = visibleHistory.indexOfMinByOrNull { Math.abs(it.timestamp - targetTime) }
                                },
                                onDrag = { change, _ ->
                                    val fraction = (change.position.x / size.width).coerceIn(0f, 1f)
                                    val targetTime = windowStart + (fraction * selectedDurationMs).toLong()
                                    inspectIndex = visibleHistory.indexOfMinByOrNull { Math.abs(it.timestamp - targetTime) }
                                },
                                onDragEnd = {}
                            )
                        }
                ) {
                    ChartCanvas(
                        visibleHistory = visibleHistory,
                        selectedMetricType = selectedMetricType,
                        latestPoint = latestPoint,
                        windowStartTime = windowStart,
                        windowDurationMs = selectedDurationMs,
                        isExpanded = true,
                        inspectIndex = inspectIndex,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Шкала времени X снизу: строгие деления выбранного окна (24ч / 6ч / 1ч / 15м)
            val timeFormatter = SimpleDateFormat("HH:mm", Locale.getDefault())
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 48.dp, top = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val steps = 5
                for (i in 0..steps) {
                    val stepTime = windowStart + (selectedDurationMs * i / steps)
                    val label = if (i == 0 && selectedDurationMs >= 24 * 3600 * 1000L) {
                        "-24ч (${timeFormatter.format(Date(stepTime))})"
                    } else if (i == steps) {
                        "Сейчас (${timeFormatter.format(Date(now))})"
                    } else {
                        timeFormatter.format(Date(stepTime))
                    }
                    Text(label, fontSize = 8.sp, color = TextMuted)
                }
            }
        }
    }
}

private inline fun <T> List<T>.indexOfMinByOrNull(selector: (T) -> Long): Int? {
    if (isEmpty()) return null
    var minValue = selector(get(0))
    var minIndex = 0
    for (i in 1 until size) {
        val v = selector(get(i))
        if (v < minValue) {
            minValue = v
            minIndex = i
        }
    }
    return minIndex
}
