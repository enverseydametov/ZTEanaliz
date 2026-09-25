package com.zteanaliz.app.data.model

import androidx.compose.ui.graphics.ImageBitmap

/**
 * Метрики графического ускорителя Adreno (Adreno 730 в Snapdragon 8 Gen 1)
 */
data class GpuMetrics(
    val currentFreqMhz: Long = 0L,
    val minFreqMhz: Long = 0L,
    val maxFreqMhz: Long = 0L,
    val busyPercent: Double = 0.0,
    val governor: String = "msm-adreno-tz",
    val availableFreqsMhz: List<Long> = emptyList(),
    val temperatureCelsius: Double = 0.0
)

/**
 * Время на конкретной частоте процессора
 */
data class FreqTimeEntry(
    val freqKhz: Long,
    val freqMhz: Long,
    val timeTicks: Long,
    val timeFormatted: String,
    val percentOfClusterTime: Double
)

/**
 * Распределение времени по частотам для одного кластера ядер
 */
data class CpuClusterTimeInState(
    val clusterName: String,
    val policyIndex: Int,
    val coreRange: String,
    val totalClusterTimeTicks: Long,
    val entries: List<FreqTimeEntry> = emptyList()
)

/**
 * Статистика глубокого сна (Deep Sleep vs Awake)
 */
data class DeepSleepStats(
    val totalUptimeMs: Long = 0L,
    val awakeTimeMs: Long = 0L,
    val deepSleepMs: Long = 0L,
    val deepSleepPercent: Double = 0.0,
    val awakePercent: Double = 0.0,
    val formattedTotalTime: String = "0м",
    val formattedDeepSleepTime: String = "0м",
    val formattedAwakeTime: String = "0м",
    val sinceTimestamp: Long = System.currentTimeMillis()
)

/**
 * Элемент блокировки сна (Wakelock)
 */
data class WakelockItem(
    val name: String,
    val humanName: String = name,
    val packageName: String? = null,
    val wakeCount: Long = 0L,
    val totalDurationMs: Long = 0L,
    val formattedDuration: String = "0с",
    val percentOfTotalSleepTime: Double = 0.0,
    val isKernel: Boolean = false,
    val iconBitmap: ImageBitmap? = null
)

/**
 * Сводный отчет блокировок сна ядра и приложений
 */
data class WakelocksReport(
    val kernelWakelocks: List<WakelockItem> = emptyList(),
    val appWakelocks: List<WakelockItem> = emptyList(),
    val totalWakeCount: Long = 0L,
    val totalWakeTimeMs: Long = 0L
)

/**
 * Точка на графике кривой зарядки
 */
data class ChargingCurvePoint(
    val timestamp: Long,
    val currentMa: Double,
    val voltageMv: Double,
    val powerWatts: Double,
    val tempCelsius: Double,
    val batteryPct: Int
)

/**
 * Статистика текущей или последней сессии зарядки
 */
data class ChargingSessionStats(
    val isCharging: Boolean = false,
    val points: List<ChargingCurvePoint> = emptyList(),
    val startLevel: Int = 0,
    val currentLevel: Int = 0,
    val peakPowerWatts: Double = 0.0,
    val peakCurrentMa: Double = 0.0,
    val avgCurrentMa: Double = 0.0,
    val maxTempCelsius: Double = 0.0,
    val durationMinutes: Long = 0L,
    val chargedMahEstimated: Double = 0.0,
    val timeTo80Min: Long? = null,
    val timeToFullMin: Long? = null
)

/**
 * Детальная оценка здоровья и износа аккумулятора (PMIC BMS + расчет)
 */
data class BatteryHealthDetail(
    val designCapacityMah: Double = 4500.0,
    val reportedCapacityMah: Double = 4500.0,
    val calculatedHealthPercent: Double = 100.0,
    val cycleCount: Int = -1,
    val sohPercent: Int? = null,
    val batteryHealthState: String = "Good",
    val estimatedLossMah: Double = 0.0
)
