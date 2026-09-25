package com.zteanaliz.app.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zteanaliz.app.data.model.CpuClusterTimeInState
import com.zteanaliz.app.data.model.CpuMetrics
import com.zteanaliz.app.data.model.DeepSleepStats
import com.zteanaliz.app.data.model.GpuMetrics
import com.zteanaliz.app.data.model.SensorType
import com.zteanaliz.app.data.model.ThermalSensor
import com.zteanaliz.app.ui.components.CpuTimeInStateCard
import com.zteanaliz.app.ui.components.GpuCard
import com.zteanaliz.app.ui.theme.AccentGreen
import com.zteanaliz.app.ui.theme.AccentOrange
import com.zteanaliz.app.ui.theme.PrimaryNeon
import com.zteanaliz.app.ui.theme.PrimaryRed

@Composable
fun ThermalScreen(
    thermals: List<ThermalSensor>,
    cpuMetrics: CpuMetrics,
    gpuMetrics: GpuMetrics = GpuMetrics(),
    cpuTimeInState: List<CpuClusterTimeInState> = emptyList(),
    deepSleepStats: DeepSleepStats = DeepSleepStats(),
    onResetBaseline: () -> Unit = {}
) {
    var selectedCategory by remember { mutableStateOf<SensorType?>(null) }

    val filteredSensors = if (selectedCategory == null) {
        thermals
    } else {
        thermals.filter { it.type == selectedCategory }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Блок процессора Snapdragon 8 Gen 1 (M3 ElevatedCard)
        item {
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
                                imageVector = Icons.Default.Memory,
                                contentDescription = null,
                                tint = PrimaryNeon,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "SNAPDRAGON 8 GEN 1",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val usage = cpuMetrics.overallUsagePercent.toInt()
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (usage > 70) PrimaryRed else PrimaryNeon)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Загрузка: $usage%",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (usage > 70) PrimaryRed else PrimaryNeon
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Ядра CPU (4x Little, 3x Mid, 1x Prime)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // 1. Энергоэффективные (Cortex-A510)
                        val littleFreq = ((cpuMetrics.cores.getOrNull(0)?.currentFreqKhz ?: 0L) / 1000L).toInt()
                        val littleLoad = if (littleFreq > 0) (littleFreq / 1800f).coerceIn(0f, 1f) else 0f
                        CpuClusterCard(
                            name = "4x A510",
                            tag = "ЭКО",
                            freqMhz = littleFreq,
                            maxMhz = 1800,
                            load = littleLoad,
                            color = AccentGreen,
                            modifier = Modifier.weight(1f)
                        )

                        // 2. Производительные (Cortex-A710)
                        val midFreq = ((cpuMetrics.cores.getOrNull(4)?.currentFreqKhz ?: 0L) / 1000L).toInt()
                        val midLoad = if (midFreq > 0) (midFreq / 2500f).coerceIn(0f, 1f) else 0f
                        CpuClusterCard(
                            name = "3x A710",
                            tag = "MID",
                            freqMhz = midFreq,
                            maxMhz = 2500,
                            load = midLoad,
                            color = AccentOrange,
                            modifier = Modifier.weight(1f)
                        )

                        // 3. Супер-ядро Cortex-X2 Prime
                        val primeFreq = ((cpuMetrics.cores.getOrNull(7)?.currentFreqKhz ?: 0L) / 1000L).toInt()
                        val primeLoad = if (primeFreq > 0) (primeFreq / 3000f).coerceIn(0f, 1f) else 0f
                        CpuClusterCard(
                            name = "1x X2",
                            tag = "PRIME",
                            freqMhz = primeFreq,
                            maxMhz = 3000,
                            load = primeLoad,
                            color = PrimaryRed,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 2. Блок графического процессора GPU Adreno 730
        item {
            GpuCard(gpuMetrics = gpuMetrics)
        }

        // 3. Блок состояний частот (Time in State) и Deep Sleep
        item {
            CpuTimeInStateCard(
                clusters = cpuTimeInState,
                deepSleepStats = deepSleepStats,
                onResetBaseline = onResetBaseline
            )
        }

        // 4. Фильтры по категориям датчиков температуры (M3 FilterChip)
        item {
            val categories = listOf(
                null to "Все (${thermals.size})",
                SensorType.CPU to "CPU",
                SensorType.GPU to "GPU",
                SensorType.BATTERY to "Батарея",
                SensorType.SKIN_SURFACE to "Корпус"
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(categories) { (cat, title) ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(title, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryNeon,
                            selectedLabelColor = Color.Black,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(32.dp)
                    )
                }
            }
        }

        // 5. Список температурных зон
        items(filteredSensors, key = { it.name }) { sensor ->
            ThermalSensorRow(sensor = sensor)
        }
    }
}

@Composable
fun CpuClusterCard(
    name: String,
    tag: String,
    freqMhz: Int,
    maxMhz: Int,
    load: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    OutlinedCard(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = tag,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    color = color
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = if (freqMhz > 0) "$freqMhz МГц" else "Спящий режим",
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                color = color
            )

            Spacer(modifier = Modifier.height(6.dp))

            LinearProgressIndicator(
                progress = { load },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = color,
                trackColor = MaterialTheme.colorScheme.surface
            )
        }
    }
}

@Composable
fun ThermalSensorRow(sensor: ThermalSensor) {
    val temp = sensor.temperature
    val tempColor = when {
        temp > 70 -> PrimaryRed
        temp > 50 -> AccentOrange
        temp > 40 -> PrimaryNeon
        else -> AccentGreen
    }

    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (temp > 70) PrimaryRed.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(tempColor)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = sensor.name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Зона #${sensor.id} • ${sensor.type.name}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${temp}°C",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = tempColor
                )
            }
        }
    }
}
