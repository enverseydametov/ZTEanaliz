package com.zteanaliz.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zteanaliz.app.data.model.GpuMetrics
import com.zteanaliz.app.ui.theme.AccentGreen
import com.zteanaliz.app.ui.theme.AccentOrange
import com.zteanaliz.app.ui.theme.PrimaryNeon
import com.zteanaliz.app.ui.theme.PrimaryRed

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GpuCard(
    gpuMetrics: GpuMetrics,
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Заголовок карточки GPU
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Gamepad,
                        contentDescription = null,
                        tint = PrimaryNeon,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "GPU ADRENO 730",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (gpuMetrics.temperatureCelsius > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                if (gpuMetrics.temperatureCelsius > 55) PrimaryRed.copy(alpha = 0.15f)
                                else AccentOrange.copy(alpha = 0.15f)
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (gpuMetrics.temperatureCelsius > 55) PrimaryRed else AccentOrange)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${gpuMetrics.temperatureCelsius}°C",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (gpuMetrics.temperatureCelsius > 55) PrimaryRed else AccentOrange
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Текущая частота и загрузка
            Row(
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (gpuMetrics.currentFreqMhz > 0) "${gpuMetrics.currentFreqMhz} МГц" else "Сон / Low Power",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Black,
                        color = PrimaryNeon
                    )
                    Text(
                        text = "Гувернёр: ${gpuMetrics.governor}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${gpuMetrics.busyPercent.toInt()}%",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (gpuMetrics.busyPercent > 70) PrimaryRed else AccentGreen
                    )
                    Text(
                        text = "Загрузка GPU",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Прогресс загрузки
            LinearProgressIndicator(
                progress = { (gpuMetrics.busyPercent / 100f).toFloat() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = if (gpuMetrics.busyPercent > 70) PrimaryRed else AccentGreen,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            if (gpuMetrics.availableFreqsMhz.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Доступные частоты Adreno 730:",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    gpuMetrics.availableFreqsMhz.forEach { mhz ->
                        val isCurrent = mhz == gpuMetrics.currentFreqMhz
                        SuggestionChip(
                            onClick = {},
                            label = {
                                Text(
                                    text = "$mhz МГц",
                                    fontSize = 10.sp,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isCurrent) PrimaryNeon else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            colors = SuggestionChipDefaults.suggestionChipColors(
                                containerColor = if (isCurrent) PrimaryNeon.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            ),
                            border = SuggestionChipDefaults.suggestionChipBorder(
                                enabled = true,
                                borderColor = if (isCurrent) PrimaryNeon else Color.Transparent
                            )
                        )
                    }
                }
            }
        }
    }
}
