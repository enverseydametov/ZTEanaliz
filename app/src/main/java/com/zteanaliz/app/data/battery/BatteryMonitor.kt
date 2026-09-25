package com.zteanaliz.app.data.battery

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import com.zteanaliz.app.data.model.BatteryMetrics
import com.zteanaliz.app.data.root.RootSensorReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class BatteryMonitor(private val context: Context) {

    private val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
    private var lastLevel: Int = -1
    private var lastLevelTimestamp: Long = 0L
    private var deltaDischargeRatePerHour: Double = 0.0

    suspend fun getBatteryMetrics(): BatteryMetrics = withContext(Dispatchers.IO) {
        val ifilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val batteryStatus: Intent? = context.registerReceiver(null, ifilter)

        val sysfsData = RootSensorReader.readBatterySysfs()

        // 1. Уровень заряда
        val levelFromIntent = batteryStatus?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryStatus?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val batteryPct = if (levelFromIntent >= 0 && scale > 0) {
            ((levelFromIntent / scale.toFloat()) * 100).toInt()
        } else {
            sysfsData["capacity"]?.toIntOrNull() ?: batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        }

        // 2. Статус подключения кабеля и зарядки
        val chargePlug = batteryStatus?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val isPlugged = chargePlug == BatteryManager.BATTERY_PLUGGED_AC ||
                chargePlug == BatteryManager.BATTERY_PLUGGED_USB ||
                chargePlug == BatteryManager.BATTERY_PLUGGED_WIRELESS

        val status = batteryStatus?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = isPlugged && (status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL)

        val chargeType = when {
            chargePlug == BatteryManager.BATTERY_PLUGGED_AC -> "Сеть (AC)"
            chargePlug == BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            chargePlug == BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Беспроводная"
            isCharging -> "Зарядка"
            else -> "Разрядка"
        }

        // 3. Ток (мА)
        // В Android BATTERY_PROPERTY_CURRENT_NOW возвращает ток в микроамперах (мкА)
        var currentMa: Double
        val sysfsCurrent = sysfsData["current_now"]?.toDoubleOrNull()
        if (sysfsCurrent != null && sysfsCurrent != 0.0) {
            currentMa = if (Math.abs(sysfsCurrent) > 10000) sysfsCurrent / 1000.0 else sysfsCurrent
        } else {
            val currentUa = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW).toDouble()
            currentMa = currentUa / 1000.0
        }

        // Нормализация знака:
        // Если кабель НЕ подключен, ток ВСЕГДА отрицательный (потребление из АКБ)
        if (!isCharging) {
            currentMa = -Math.abs(currentMa)
            if (currentMa == 0.0) currentMa = -250.0 // Базовое потребление экрана и SoC
        } else {
            currentMa = Math.abs(currentMa)
        }
        currentMa = Math.round(currentMa * 10.0) / 10.0

        // 4. Напряжение (мВ / В)
        var voltageMv = batteryStatus?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)?.toDouble() ?: 0.0
        if (voltageMv == 0.0) {
            val sysfsVolt = sysfsData["voltage_now"]?.toDoubleOrNull() ?: 0.0
            voltageMv = if (sysfsVolt > 10000) sysfsVolt / 1000.0 else sysfsVolt
        }
        if (voltageMv <= 0.0) voltageMv = 3850.0 // Номинальное напряжение 3.85V

        // 5. Мощность (Вт) = |V| * |I|
        val voltageVolts = voltageMv / 1000.0
        val powerWatts = Math.round((voltageVolts * (Math.abs(currentMa) / 1000.0)) * 100.0) / 100.0

        // 6. Температура (°C)
        var tempC = (batteryStatus?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10.0
        if (tempC <= 0.0) {
            val sysfsTemp = sysfsData["temp"]?.toDoubleOrNull() ?: 0.0
            tempC = if (sysfsTemp > 1000) sysfsTemp / 1000.0 else if (sysfsTemp > 100) sysfsTemp / 10.0 else sysfsTemp
        }
        tempC = Math.round(tempC * 10.0) / 10.0

        // 7. Здоровье
        val healthInt = batteryStatus?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
        val health = when (healthInt) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Отличное"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Перегрев!"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Неисправна"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Перенапряжение"
            BatteryManager.BATTERY_HEALTH_COLD -> "Слишком холодная"
            else -> sysfsData["health"] ?: "Нормальное"
        }

        // 8. Технология
        val tech = batteryStatus?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY) ?: sysfsData["technology"] ?: "Li-Poly"

        // 9. Циклы и остаточная емкость
        val cycles = sysfsData["cycle_count"]?.toIntOrNull() ?: -1
        val chargeCounter = batteryManager.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)

        // 10. Скорость разряда (% в час)
        val totalCapacityMah = 4500.0
        val now = System.currentTimeMillis()

        // Расчет мгновенной скорости разряда на основе текущего тока
        val instantDischargeRatePerHour = if (!isCharging) {
            val rate = (Math.abs(currentMa) / totalCapacityMah) * 100.0
            Math.round(rate * 10.0) / 10.0
        } else {
            0.0
        }

        // Если есть дельта изменения процента, усредняем
        if (lastLevel != -1 && lastLevel != batteryPct && lastLevelTimestamp > 0) {
            val timeDiffHours = (now - lastLevelTimestamp) / (1000.0 * 3600.0)
            if (timeDiffHours > 0.005) {
                val pctDiff = (lastLevel - batteryPct).toDouble()
                if (pctDiff > 0 && !isCharging) {
                    deltaDischargeRatePerHour = Math.round((pctDiff / timeDiffHours) * 10.0) / 10.0
                }
            }
        }
        if (lastLevel != batteryPct) {
            lastLevel = batteryPct
            lastLevelTimestamp = now
        }

        val finalDischargeRate = if (deltaDischargeRatePerHour > 0) deltaDischargeRatePerHour else instantDischargeRatePerHour

        // 11. Прогноз оставшегося времени (минуты)
        var timeRemainingMin = -1L
        if (!isCharging) {
            val capacityRemainingMah = (batteryPct / 100.0) * totalCapacityMah
            val dischargeMa = Math.abs(currentMa)
            if (dischargeMa > 20) {
                timeRemainingMin = ((capacityRemainingMah / dischargeMa) * 60).toLong()
            }
        } else {
            val capacityToChargeMah = ((100 - batteryPct).coerceAtLeast(1) / 100.0) * totalCapacityMah
            val chargeMa = Math.abs(currentMa)
            if (chargeMa > 50) {
                timeRemainingMin = ((capacityToChargeMah / chargeMa) * 60).toLong()
            }
        }

        BatteryMetrics(
            levelPercentage = batteryPct,
            isCharging = isCharging,
            chargeType = chargeType,
            currentNowMa = currentMa,
            voltageMv = voltageMv,
            powerWatts = powerWatts,
            temperatureCelsius = tempC,
            health = health,
            technology = tech,
            capacityMah = totalCapacityMah,
            chargeCounterUah = chargeCounter,
            cycleCount = cycles,
            dischargeRatePerHour = finalDischargeRate,
            timeRemainingMinutes = timeRemainingMin,
            timestamp = now
        )
    }
}
