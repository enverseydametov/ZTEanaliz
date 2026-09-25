package com.zteanaliz.app.data.advisor

import com.zteanaliz.app.data.model.BatteryMetrics
import com.zteanaliz.app.data.model.CpuMetrics
import com.zteanaliz.app.data.model.SensorType
import com.zteanaliz.app.data.model.ThermalSensor

enum class RecommendationPriority {
    CRITICAL, // Красный (срочно требуется действие)
    WARNING,  // Оранжевый (желательно исправить)
    INFO,     // Голубой (совет по улучшению)
    OPTIMAL   // Зеленый (система в идеальном состоянии)
}

enum class ActionType {
    ENABLE_MAX_FAN,         // Включить кулер на максимум
    KILL_BACKGROUND_TASKS,  // Очистить фоновые процессы
    ENABLE_POWERSAVE,       // Включить режим энергосбережения
    LIMIT_CHARGING_SPEED,   // Охладить при быстрой зарядке
    SWITCH_REFRESH_RATE,    // Снизить частоту экрана
    NONE
}

data class Recommendation(
    val id: String,
    val title: String,
    val description: String,
    val priority: RecommendationPriority,
    val actionType: ActionType = ActionType.NONE,
    val actionLabel: String? = null
)

data class SystemHealthReport(
    val score: Int, // 0 - 100
    val summary: String,
    val recommendations: List<Recommendation>
)

object SmartAdvisor {

    fun analyze(
        battery: BatteryMetrics,
        thermals: List<ThermalSensor>,
        cpu: CpuMetrics,
        isRoot: Boolean
    ): SystemHealthReport {
        val recommendations = mutableListOf<Recommendation>()
        var penalty = 0

        val maxCpuTemp = thermals.filter { it.type == SensorType.CPU }.maxOfOrNull { it.temperature }
            ?: battery.temperatureCelsius

        // 1. Анализ температуры CPU
        when {
            maxCpuTemp >= 80.0 -> {
                penalty += 35
                recommendations.add(
                    Recommendation(
                        id = "cpu_critical_heat",
                        title = "Перегрев CPU: ${maxCpuTemp.toInt()}°C",
                        description = "Критическая температура процессора",
                        priority = RecommendationPriority.CRITICAL
                    )
                )
            }
            maxCpuTemp >= 68.0 -> {
                penalty += 18
                recommendations.add(
                    Recommendation(
                        id = "cpu_high_temp",
                        title = "Нагрев CPU: ${maxCpuTemp.toInt()}°C",
                        description = "Высокая нагрузка на ядра",
                        priority = RecommendationPriority.WARNING
                    )
                )
            }
        }

        // 2. Анализ температуры батареи
        when {
            battery.temperatureCelsius >= 45.0 -> {
                penalty += 30
                recommendations.add(
                    Recommendation(
                        id = "battery_critical_heat",
                        title = "Перегрев АКБ: ${battery.temperatureCelsius}°C",
                        description = "Опасный нагрев аккумулятора",
                        priority = RecommendationPriority.CRITICAL
                    )
                )
            }
            battery.temperatureCelsius >= 40.0 -> {
                penalty += 15
                recommendations.add(
                    Recommendation(
                        id = "battery_warm",
                        title = "Батарея нагрета: ${battery.temperatureCelsius}°C",
                        description = "Рекомендуется дать остыть",
                        priority = RecommendationPriority.WARNING
                    )
                )
            }
        }

        // 3. Анализ тока разряда батареи
        val dischargeMa = Math.abs(battery.currentNowMa)
        if (!battery.isCharging) {
            when {
                dischargeMa >= 1500 -> {
                    penalty += 25
                    recommendations.add(
                        Recommendation(
                            id = "heavy_drain",
                            title = "Высокий разряд: ${dischargeMa.toInt()} мА",
                            description = "Повышенное потребление энергии",
                            priority = RecommendationPriority.WARNING
                        )
                    )
                }
                dischargeMa >= 800 && battery.dischargeRatePerHour >= 20.0 -> {
                    penalty += 15
                    recommendations.add(
                        Recommendation(
                            id = "moderate_drain",
                            title = "Расход: ${battery.dischargeRatePerHour.toInt()}%/ч",
                            description = "Фоновые процессы разряжают АКБ",
                            priority = RecommendationPriority.INFO
                        )
                    )
                }
            }
        }

        // 4. Анализ процесса зарядки
        if (battery.isCharging) {
            if (battery.temperatureCelsius >= 41.0 && dischargeMa > 2000) {
                penalty += 20
                recommendations.add(
                    Recommendation(
                        id = "hot_fast_charge",
                        title = "Нагрев при зарядке: ${battery.temperatureCelsius}°C",
                        description = "Быстрая зарядка нагревает АКБ",
                        priority = RecommendationPriority.WARNING
                    )
                )
            }

            if (battery.levelPercentage >= 85) {
                recommendations.add(
                    Recommendation(
                        id = "battery_charge_limit",
                        title = "Заряд: ${battery.levelPercentage}%",
                        description = "Достаточный уровень заряда",
                        priority = RecommendationPriority.INFO
                    )
                )
            }
        }

        // 5. Анализ состояния при глубоком разряде
        if (!battery.isCharging && battery.levelPercentage <= 15) {
            penalty += 15
            recommendations.add(
                Recommendation(
                    id = "low_battery",
                    title = "Низкий заряд: ${battery.levelPercentage}%",
                    description = "Подключите зарядное устройство",
                    priority = RecommendationPriority.WARNING
                )
            )
        }

        // 6. Если все в порядке
        if (recommendations.isEmpty()) {
            recommendations.add(
                Recommendation(
                    id = "system_optimal",
                    title = "Система в норме",
                    description = "Температура и ток в порядке",
                    priority = RecommendationPriority.OPTIMAL
                )
            )
        }

        val calculatedScore = (100 - penalty).coerceIn(10, 100)
        val summary = when {
            calculatedScore >= 85 -> "Отличное состояние"
            calculatedScore >= 65 -> "Требуется внимание"
            else -> "Критический перегрев"
        }

        return SystemHealthReport(
            score = calculatedScore,
            summary = summary,
            recommendations = recommendations
        )
    }
}
