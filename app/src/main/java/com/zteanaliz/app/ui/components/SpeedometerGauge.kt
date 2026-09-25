package com.zteanaliz.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zteanaliz.app.ui.theme.PrimaryNeon
import com.zteanaliz.app.ui.theme.PrimaryRed
import java.util.Locale

@Composable
fun SpeedometerGauge(
    value: Float,
    minValue: Float,
    maxValue: Float,
    unit: String,
    title: String,
    modifier: Modifier = Modifier,
    size: Dp = 165.dp,
    startColor: Color = PrimaryNeon,
    endColor: Color = PrimaryRed
) {
    val clampedValue = value.coerceIn(minValue, maxValue)
    val progress = (clampedValue - minValue) / (maxValue - minValue)

    // Мягкая пружинная анимация стрелки спидометра
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 250f),
        label = "gauge_progress"
    )

    // Плавная анимация числа
    val animatedValue by animateFloatAsState(
        targetValue = clampedValue,
        animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
        label = "gauge_value"
    )

    // Пульсирующее неоновое дыхание
    val infiniteTransition = rememberInfiniteTransition(label = "pulse_transition")
    val pulseGlow by infiniteTransition.animateFloat(
        initialValue = 0.6f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_glow"
    )

    val animatedColor by androidx.compose.animation.animateColorAsState(
        targetValue = startColor,
        animationSpec = tween(350),
        label = "gauge_color"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 11.dp.toPx()
            val arcSize = size.toPx() - strokeWidth * 2
            val topLeft = Offset(strokeWidth, strokeWidth)
            val arcRectSize = Size(arcSize, arcSize)

            val startAngle = 135f
            val sweepAngle = 270f

            // Фоновая темная дуга спидометра
            drawArc(
                color = Color(0xFF131B26),
                startAngle = startAngle,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = topLeft,
                size = arcRectSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            // Активная неоновая дуга
            val activeSweep = sweepAngle * animatedProgress
            if (activeSweep > 0.5f) {
                // Внешнее неоновое свечение
                drawArc(
                    color = animatedColor.copy(alpha = 0.28f * pulseGlow),
                    startAngle = startAngle,
                    sweepAngle = activeSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcRectSize,
                    style = Stroke(width = strokeWidth + 6.dp.toPx(), cap = StrokeCap.Round)
                )

                // Основная линия спидометра
                drawArc(
                    color = animatedColor,
                    startAngle = startAngle,
                    sweepAngle = activeSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcRectSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.align(Alignment.Center)
        ) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(2.dp))

            val displayValue = if (animatedValue >= 100) {
                animatedValue.toInt().toString()
            } else {
                String.format(Locale.US, "%.1f", animatedValue)
            }

            Text(
                text = displayValue,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 20.sp
            )

            Text(
                text = unit,
                style = MaterialTheme.typography.labelSmall,
                color = animatedColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
