package com.zteanaliz.app.data.model

data class BatteryMetrics(
    val levelPercentage: Int = 0,
    val isCharging: Boolean = false,
    val chargeType: String = "Battery",
    val currentNowMa: Double = 0.0,      // Ток в реальном времени (отрицательный = разряд, положительный = заряд)
    val voltageMv: Double = 0.0,         // Напряжение батареи в мВ
    val powerWatts: Double = 0.0,        // Мгновенная мощность в Вт (V * I)
    val temperatureCelsius: Double = 0.0,// Температура батареи в °C
    val health: String = "Good",
    val technology: String = "Li-ion",
    val capacityMah: Double = 4500.0,    // Полная проектная ёмкость (для RedMagic 7 - 4500 mAh)
    val chargeCounterUah: Long = 0L,     // Текущий остаточный заряд в мкАч
    val cycleCount: Int = -1,            // Количество циклов зарядки
    val dischargeRatePerHour: Double = 0.0, // Расчетная скорость разряда (% / ч)
    val timeRemainingMinutes: Long = -1L,   // Расчетное оставшееся время
    val timestamp: Long = System.currentTimeMillis()
)

data class ThermalSensor(
    val id: Int,
    val name: String,
    val temperature: Double,
    val type: SensorType = SensorType.OTHER,
    val unit: String = "°C"
)

enum class SensorType {
    CPU,
    GPU,
    BATTERY,
    MODEM_SOC,
    CHARGER_PMIC,
    SKIN_SURFACE,
    FAN,
    OTHER
}

data class CpuCoreInfo(
    val coreIndex: Int,
    val currentFreqKhz: Long = 0L,
    val minFreqKhz: Long = 0L,
    val maxFreqKhz: Long = 0L,
    val clusterType: String = "" // "Little (A510)", "Big (A710)", "Prime (X2)"
)

data class CpuMetrics(
    val cores: List<CpuCoreInfo> = emptyList(),
    val overallUsagePercent: Double = 0.0,
    val fanSpeedRpm: Int = -1
)
