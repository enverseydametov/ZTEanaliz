package com.zteanaliz.app.data.root

import com.topjohnwu.superuser.Shell
import com.zteanaliz.app.data.model.BatteryHealthDetail
import com.zteanaliz.app.data.model.CpuClusterTimeInState
import com.zteanaliz.app.data.model.CpuCoreInfo
import com.zteanaliz.app.data.model.CpuMetrics
import com.zteanaliz.app.data.model.DeepSleepStats
import com.zteanaliz.app.data.model.FreqTimeEntry
import com.zteanaliz.app.data.model.GpuMetrics
import com.zteanaliz.app.data.model.SensorType
import com.zteanaliz.app.data.model.ThermalSensor
import com.zteanaliz.app.data.model.WakelockItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object RootSensorReader {

    private var isRootAvailableCache: Boolean? = null
    private var detectedZonesCache: List<Pair<Int, String>>? = null

    suspend fun isRootAvailable(): Boolean = withContext(Dispatchers.IO) {
        if (isRootAvailableCache == null) {
            requestRoot()
        }
        isRootAvailableCache ?: false
    }

    suspend fun requestRoot(): Boolean = withContext(Dispatchers.IO) {
        try {
            val result = Shell.cmd("id").exec()
            val granted = result.isSuccess && result.out.any { it.contains("uid=0") }
            isRootAvailableCache = granted
            granted
        } catch (e: Exception) {
            isRootAvailableCache = false
            false
        }
    }

    /**
     * Считывание всех термальных зон (/sys/class/thermal/thermal_zone*)
     */
    suspend fun readThermalSensors(): List<ThermalSensor> = withContext(Dispatchers.IO) {
        val sensors = mutableListOf<ThermalSensor>()
        val hasRoot = isRootAvailable()

        try {
            if (hasRoot) {
                // Пакетное считывание через su для максимальной скорости (1 вызов шелла)
                val cmd = "for z in /sys/class/thermal/thermal_zone*; do " +
                        "if [ -f \"\$z/type\" ] && [ -f \"\$z/temp\" ]; then " +
                        "echo \"\$(basename \$z)|\$(cat \$z/type)|\$(cat \$z/temp)\"; " +
                        "fi; done"
                val result = Shell.cmd(cmd).exec()
                if (result.isSuccess) {
                    result.out.forEach { line ->
                        parseThermalLine(line)?.let { sensors.add(it) }
                    }
                }
            } else {
                // Без root пытаемся прочитать доступные зоны напрямую через Java File IO
                val thermalDir = File("/sys/class/thermal")
                if (thermalDir.exists() && thermalDir.isDirectory) {
                    val zones = thermalDir.listFiles { file -> file.name.startsWith("thermal_zone") }
                    zones?.forEach { zoneDir ->
                        try {
                            val id = zoneDir.name.removePrefix("thermal_zone").toIntOrNull() ?: 0
                            val typeFile = File(zoneDir, "type")
                            val tempFile = File(zoneDir, "temp")
                            if (typeFile.canRead() && tempFile.canRead()) {
                                val type = typeFile.readText().trim()
                                val tempRaw = tempFile.readText().trim().toDoubleOrNull() ?: 0.0
                                val temp = normalizeTemperature(tempRaw)
                                if (temp in -20.0..130.0) {
                                    sensors.add(
                                        ThermalSensor(
                                            id = id,
                                            name = formatSensorName(type, id),
                                            temperature = temp,
                                            type = classifySensorType(type)
                                        )
                                    )
                                }
                            }
                        } catch (_: Exception) {}
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // Сортируем: CPU, GPU, Battery, затем остальные
        sensors.sortedWith(compareBy({ it.type.ordinal }, { it.name }))
    }

    private fun parseThermalLine(line: String): ThermalSensor? {
        val parts = line.split("|")
        if (parts.size >= 3) {
            val zoneName = parts[0].trim()
            val id = zoneName.removePrefix("thermal_zone").toIntOrNull() ?: 0
            val type = parts[1].trim()
            val tempRaw = parts[2].trim().toDoubleOrNull() ?: return null
            val temp = normalizeTemperature(tempRaw)

            if (temp in -30.0..140.0) {
                return ThermalSensor(
                    id = id,
                    name = formatSensorName(type, id),
                    temperature = temp,
                    type = classifySensorType(type)
                )
            }
        }
        return null
    }

    private fun normalizeTemperature(raw: Double): Double {
        return when {
            raw > 10000.0 -> Math.round((raw / 1000.0) * 10.0) / 10.0 // миллиградусы в °C (например, 42000 -> 42.0)
            raw > 1000.0 -> Math.round((raw / 100.0) * 10.0) / 10.0
            else -> Math.round(raw * 10.0) / 10.0
        }
    }

    private fun classifySensorType(rawType: String): SensorType {
        val lower = rawType.lowercase()
        return when {
            lower.contains("cpu") || lower.contains("cluster") || lower.contains("gold") ||
                    lower.contains("silver") || lower.contains("prime") || lower.contains("kryo") ||
                    lower.contains("core") -> SensorType.CPU
            lower.contains("gpu") || lower.contains("adreno") || lower.contains("gpuss") -> SensorType.GPU
            lower.contains("batt") || lower.contains("bms") || lower.contains("battery") -> SensorType.BATTERY
            lower.contains("chg") || lower.contains("pmic") || lower.contains("charger") ||
                    lower.contains("smb") -> SensorType.CHARGER_PMIC
            lower.contains("modem") || lower.contains("pa-therm") || lower.contains("wlan") ||
                    lower.contains("soc") || lower.contains("tsens") -> SensorType.MODEM_SOC
            lower.contains("skin") || lower.contains("quiet") || lower.contains("surface") ||
                    lower.contains("back") -> SensorType.SKIN_SURFACE
            lower.contains("fan") || lower.contains("cooler") -> SensorType.FAN
            else -> SensorType.OTHER
        }
    }

    private fun formatSensorName(rawType: String, id: Int): String {
        val lower = rawType.lowercase()
        return when {
            lower.contains("cpu-1-7") || lower.contains("prime") -> "CPU Prime (Cortex-X2)"
            lower.contains("cpu-1-4") || lower.contains("cpu-1-5") || lower.contains("cpu-1-6") || lower.contains("gold") -> "CPU Gold (A710 #$id)"
            lower.contains("cpu-1-0") || lower.contains("cpu-1-1") || lower.contains("cpu-1-2") || lower.contains("cpu-1-3") || lower.contains("silver") -> "CPU Silver (A510 #$id)"
            lower.contains("gpu") -> "GPU Adreno 730"
            lower.contains("battery") || lower.contains("bms") -> "Аккумулятор (Sysfs)"
            lower.contains("skin") -> "Корпус (Skin)"
            lower.contains("pmic") || lower.contains("chg") -> "Контроллер питания PMIC"
            rawType.isNotBlank() -> rawType
            else -> "Zone #$id"
        }
    }

    /**
     * Считывание метрик ядер процессора Snapdragon 8 Gen 1 (8 ядер)
     */
    suspend fun readCpuMetrics(): CpuMetrics = withContext(Dispatchers.IO) {
        val cores = mutableListOf<CpuCoreInfo>()
        val hasRoot = isRootAvailable()

        try {
            for (i in 0..7) {
                val clusterType = when (i) {
                    in 0..3 -> "Silver (Cortex-A510)"
                    in 4..6 -> "Gold (Cortex-A710)"
                    7 -> "Prime (Cortex-X2)"
                    else -> "Core $i"
                }

                var curFreq = 0L
                var minFreq = 0L
                var maxFreq = 0L

                val curFreqFile = File("/sys/devices/system/cpu/cpu$i/cpufreq/scaling_cur_freq")
                val minFreqFile = File("/sys/devices/system/cpu/cpu$i/cpufreq/cpuinfo_min_freq")
                val maxFreqFile = File("/sys/devices/system/cpu/cpu$i/cpufreq/cpuinfo_max_freq")

                if (curFreqFile.canRead()) {
                    curFreq = curFreqFile.readText().trim().toLongOrNull() ?: 0L
                } else if (hasRoot) {
                    val out = Shell.cmd("cat /sys/devices/system/cpu/cpu$i/cpufreq/scaling_cur_freq").exec()
                    if (out.isSuccess) {
                        curFreq = out.out.firstOrNull()?.trim()?.toLongOrNull() ?: 0L
                    }
                }

                if (maxFreqFile.canRead()) {
                    maxFreq = maxFreqFile.readText().trim().toLongOrNull() ?: 0L
                    minFreq = minFreqFile.readText().trim().toLongOrNull() ?: 0L
                } else if (hasRoot) {
                    val maxOut = Shell.cmd("cat /sys/devices/system/cpu/cpu$i/cpufreq/cpuinfo_max_freq").exec()
                    if (maxOut.isSuccess) maxFreq = maxOut.out.firstOrNull()?.trim()?.toLongOrNull() ?: 0L
                    val minOut = Shell.cmd("cat /sys/devices/system/cpu/cpu$i/cpufreq/cpuinfo_min_freq").exec()
                    if (minOut.isSuccess) minFreq = minOut.out.firstOrNull()?.trim()?.toLongOrNull() ?: 0L
                }

                cores.add(
                    CpuCoreInfo(
                        coreIndex = i,
                        currentFreqKhz = curFreq,
                        minFreqKhz = minFreq,
                        maxFreqKhz = maxFreq,
                        clusterType = clusterType
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // Попытка считывания оборотов кулера RedMagic (RPM)
        val fanSpeed = readRedMagicFanSpeed(hasRoot)

        CpuMetrics(
            cores = cores,
            overallUsagePercent = 0.0,
            fanSpeedRpm = fanSpeed
        )
    }

    private fun readRedMagicFanSpeed(hasRoot: Boolean): Int {
        val fanPaths = listOf(
            "/sys/kernel/fan/fan_speed",
            "/sys/class/fan/fan_speed",
            "/sys/devices/platform/soc/soc:fan/fan_speed",
            "/sys/devices/platform/soc/fan/fan_speed",
            "/sys/kernel/nubia_fan/fan_speed"
        )

        for (path in fanPaths) {
            try {
                val file = File(path)
                if (file.exists() && file.canRead()) {
                    val speed = file.readText().trim().toIntOrNull()
                    if (speed != null) return speed
                }
            } catch (_: Exception) {}
        }

        if (hasRoot) {
            val allPaths = fanPaths + "/sys/class/leds/fan/brightness"
            for (path in allPaths) {
                try {
                    val out = Shell.cmd("cat $path 2>/dev/null").exec()
                    if (out.isSuccess) {
                        val speed = out.out.firstOrNull()?.trim()?.toIntOrNull()
                        if (speed != null && speed >= 0) return speed
                    }
                } catch (_: Exception) {}
            }
        }
        return -1
    }

    /**
     * Считывание глубоких параметров батареи из /sys/class/power_supply/battery/
     */
    suspend fun readBatterySysfs(): Map<String, String> = withContext(Dispatchers.IO) {
        val result = mutableMapOf<String, String>()
        val hasRoot = isRootAvailable()

        val keys = listOf(
            "current_now",
            "voltage_now",
            "temp",
            "capacity",
            "charge_counter",
            "charge_full",
            "cycle_count",
            "status",
            "health",
            "technology"
        )

        if (hasRoot) {
            val cmd = keys.joinToString(";") { "echo -n \"$it:\"; cat /sys/class/power_supply/battery/$it 2>/dev/null || echo \"\"" }
            val exec = Shell.cmd(cmd).exec()
            if (exec.isSuccess) {
                exec.out.forEach { line ->
                    val idx = line.indexOf(':')
                    if (idx != -1) {
                        val key = line.substring(0, idx).trim()
                        val value = line.substring(idx + 1).trim()
                        if (value.isNotBlank()) {
                            result[key] = value
                        }
                    }
                }
            }
        } else {
            keys.forEach { key ->
                val f = File("/sys/class/power_supply/battery/$key")
                if (f.canRead()) {
                    try {
                        val v = f.readText().trim()
                        if (v.isNotBlank()) result[key] = v
                    } catch (_: Exception) {}
                }
            }
        }
        result
    }

    /**
     * Считывание метрик графического процессора Adreno (GPU Adreno 730)
     */
    suspend fun readGpuMetrics(gpuTemp: Double = 0.0): GpuMetrics = withContext(Dispatchers.IO) {
        val hasRoot = isRootAvailable()
        var curFreqHz = 0L
        var minFreqHz = 0L
        var maxFreqHz = 0L
        var busyPct = 0.0
        var governor = "msm-adreno-tz"
        val availableFreqs = mutableListOf<Long>()

        try {
            if (hasRoot) {
                val script = """
                    echo -n "cur:"; cat /sys/class/kgsl/kgsl-3d0/devfreq/cur_freq 2>/dev/null || cat /sys/class/kgsl/kgsl-3d0/gpuclk 2>/dev/null
                    echo -n "min:"; cat /sys/class/kgsl/kgsl-3d0/devfreq/min_freq 2>/dev/null || echo ""
                    echo -n "max:"; cat /sys/class/kgsl/kgsl-3d0/devfreq/max_freq 2>/dev/null || cat /sys/class/kgsl/kgsl-3d0/max_gpuclk 2>/dev/null
                    echo -n "busy:"; cat /sys/class/kgsl/kgsl-3d0/gpu_busy_percentage 2>/dev/null || echo ""
                    echo -n "gpubusy:"; cat /sys/class/kgsl/kgsl-3d0/gpubusy 2>/dev/null || echo ""
                    echo -n "gov:"; cat /sys/class/kgsl/kgsl-3d0/devfreq/governor 2>/dev/null || echo ""
                    echo -n "avail:"; cat /sys/class/kgsl/kgsl-3d0/devfreq/available_frequencies 2>/dev/null || cat /sys/class/kgsl/kgsl-3d0/gpu_available_frequencies 2>/dev/null
                """.trimIndent()

                val result = Shell.cmd(script).exec()
                if (result.isSuccess) {
                    for (line in result.out) {
                        val idx = line.indexOf(':')
                        if (idx == -1) continue
                        val key = line.substring(0, idx).trim()
                        val value = line.substring(idx + 1).trim()
                        when (key) {
                            "cur" -> curFreqHz = value.toLongOrNull() ?: 0L
                            "min" -> minFreqHz = value.toLongOrNull() ?: 0L
                            "max" -> maxFreqHz = value.toLongOrNull() ?: 0L
                            "busy" -> {
                                val b = value.replace("%", "").trim().toDoubleOrNull()
                                if (b != null) busyPct = b
                            }
                            "gpubusy" -> {
                                if (busyPct == 0.0 && value.isNotBlank()) {
                                    val parts = value.split("\\s+".toRegex())
                                    if (parts.size >= 2) {
                                        val busyTime = parts[0].toDoubleOrNull() ?: 0.0
                                        val totalTime = parts[1].toDoubleOrNull() ?: 0.0
                                        if (totalTime > 0) {
                                            busyPct = Math.round((busyTime / totalTime) * 1000.0) / 10.0
                                        }
                                    }
                                }
                            }
                            "gov" -> if (value.isNotBlank()) governor = value
                            "avail" -> {
                                if (value.isNotBlank()) {
                                    val freqs = value.split("\\s+".toRegex()).mapNotNull { it.trim().toLongOrNull() }
                                    freqs.forEach { hz ->
                                        val mhz = if (hz > 1000000) hz / 1000000 else if (hz > 1000) hz / 1000 else hz
                                        if (mhz > 0 && !availableFreqs.contains(mhz)) availableFreqs.add(mhz)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                val curFile = File("/sys/class/kgsl/kgsl-3d0/devfreq/cur_freq")
                if (curFile.canRead()) {
                    curFreqHz = curFile.readText().trim().toLongOrNull() ?: 0L
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // Преобразуем Гц в МГц
        val curMhz = if (curFreqHz > 1000000) curFreqHz / 1000000 else if (curFreqHz > 1000) curFreqHz / 1000 else curFreqHz
        val minMhz = if (minFreqHz > 1000000) minFreqHz / 1000000 else if (minFreqHz > 1000) minFreqHz / 1000 else minFreqHz
        val maxMhz = if (maxFreqHz > 1000000) maxFreqHz / 1000000 else if (maxFreqHz > 1000) maxFreqHz / 1000 else (if (curMhz > 0) 818L else 0L)

        GpuMetrics(
            currentFreqMhz = curMhz,
            minFreqMhz = minMhz,
            maxFreqMhz = maxMhz,
            busyPercent = busyPct.coerceIn(0.0, 100.0),
            governor = governor,
            availableFreqsMhz = availableFreqs.sorted(),
            temperatureCelsius = gpuTemp
        )
    }

    /**
     * Считывание времени процессора по частотам (CPU Time-in-State)
     * baselines: сохраненные снимки тиков для отображения относительной дельты
     */
    suspend fun readCpuTimeInState(
        baselines: Map<Int, Map<Long, Long>> = emptyMap()
    ): List<CpuClusterTimeInState> = withContext(Dispatchers.IO) {
        val clusters = listOf(
            Triple(0, "Silver (Cortex-A510)", "Cores 0-3"),
            Triple(4, "Gold (Cortex-A710)", "Cores 4-6"),
            Triple(7, "Prime (Cortex-X2)", "Core 7")
        )
        val result = mutableListOf<CpuClusterTimeInState>()
        val hasRoot = isRootAvailable()

        for ((policy, name, cores) in clusters) {
            val path = "/sys/devices/system/cpu/cpufreq/policy$policy/stats/time_in_state"
            var rawLines: List<String> = emptyList()

            val f = File(path)
            if (f.canRead()) {
                try {
                    rawLines = f.readLines()
                } catch (_: Exception) {}
            } else if (hasRoot) {
                val out = Shell.cmd("cat $path").exec()
                if (out.isSuccess) {
                    rawLines = out.out
                }
            }

            val baselineMap = baselines[policy] ?: emptyMap()
            val entriesRaw = mutableListOf<Pair<Long, Long>>()
            var totalClusterTicks = 0L

            for (line in rawLines) {
                val parts = line.trim().split("\\s+".toRegex())
                if (parts.size >= 2) {
                    val freqKhz = parts[0].toLongOrNull() ?: continue
                    val ticks = parts[1].toLongOrNull() ?: continue
                    val baseTicks = baselineMap[freqKhz] ?: 0L
                    val deltaTicks = (ticks - baseTicks).coerceAtLeast(0L)
                    entriesRaw.add(Pair(freqKhz, deltaTicks))
                    totalClusterTicks += deltaTicks
                }
            }

            val entries = entriesRaw.map { (freqKhz, ticks) ->
                val freqMhz = freqKhz / 1000
                val pct = if (totalClusterTicks > 0) (ticks.toDouble() / totalClusterTicks) * 100.0 else 0.0
                // 1 тик обычно равен 10 мс
                val durationSec = ticks / 100
                val formatted = formatDurationSec(durationSec)

                FreqTimeEntry(
                    freqKhz = freqKhz,
                    freqMhz = freqMhz,
                    timeTicks = ticks,
                    timeFormatted = formatted,
                    percentOfClusterTime = Math.round(pct * 10.0) / 10.0
                )
            }

            result.add(
                CpuClusterTimeInState(
                    clusterName = name,
                    policyIndex = policy,
                    coreRange = cores,
                    totalClusterTimeTicks = totalClusterTicks,
                    entries = entries.sortedByDescending { it.freqKhz }
                )
            )
        }

        result
    }

    /**
     * Считывание статистики глубокого сна (Deep Sleep vs Awake)
     */
    fun readDeepSleepStats(
        baselineElapsedMs: Long = 0L,
        baselineAwakeMs: Long = 0L,
        baselineTimestamp: Long = 0L
    ): DeepSleepStats {
        val currentElapsed = android.os.SystemClock.elapsedRealtime()
        val currentAwake = android.os.SystemClock.uptimeMillis()

        val deltaElapsed = (currentElapsed - baselineElapsedMs).coerceAtLeast(1L)
        val deltaAwake = (currentAwake - baselineAwakeMs).coerceAtLeast(0L).coerceAtMost(deltaElapsed)
        val deltaDeepSleep = (deltaElapsed - deltaAwake).coerceAtLeast(0L)

        val deepSleepPct = (deltaDeepSleep.toDouble() / deltaElapsed) * 100.0
        val awakePct = (deltaAwake.toDouble() / deltaElapsed) * 100.0

        return DeepSleepStats(
            totalUptimeMs = deltaElapsed,
            awakeTimeMs = deltaAwake,
            deepSleepMs = deltaDeepSleep,
            deepSleepPercent = Math.round(deepSleepPct * 10.0) / 10.0,
            awakePercent = Math.round(awakePct * 10.0) / 10.0,
            formattedTotalTime = formatDurationSec(deltaElapsed / 1000),
            formattedDeepSleepTime = formatDurationSec(deltaDeepSleep / 1000),
            formattedAwakeTime = formatDurationSec(deltaAwake / 1000),
            sinceTimestamp = if (baselineTimestamp > 0) baselineTimestamp else (System.currentTimeMillis() - deltaElapsed)
        )
    }

    /**
     * Считывание блокировок сна ядра (Kernel Wakelocks / Wakesources)
     */
    suspend fun readKernelWakelocks(): List<WakelockItem> = withContext(Dispatchers.IO) {
        val items = mutableListOf<WakelockItem>()
        val hasRoot = isRootAvailable()
        if (!hasRoot) return@withContext emptyList()

        try {
            val cmd = "cat /sys/kernel/debug/wakeup_sources 2>/dev/null || cat /d/wakeup_sources 2>/dev/null"
            val exec = Shell.cmd(cmd).exec()
            if (exec.isSuccess && exec.out.isNotEmpty()) {
                val lines = exec.out
                // Пропускаем заголовок
                for (i in 1 until lines.size) {
                    val line = lines[i].trim()
                    if (line.isEmpty()) continue
                    val parts = line.split("\\s+".toRegex())
                    if (parts.size >= 8) {
                        val name = parts[0].trim()
                        val totalTimeMs = parts[2].toLongOrNull() ?: 0L
                        val wakeCount = parts[7].toLongOrNull() ?: parts[6].toLongOrNull() ?: 0L

                        if (totalTimeMs > 100 || wakeCount > 0) {
                            val humanName = mapKernelWakelockName(name)
                            items.add(
                                WakelockItem(
                                    name = name,
                                    humanName = humanName,
                                    wakeCount = wakeCount,
                                    totalDurationMs = totalTimeMs,
                                    formattedDuration = formatDurationSec(totalTimeMs / 1000),
                                    isKernel = true
                                )
                            )
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        items.sortedByDescending { it.totalDurationMs }.take(25)
    }

    /**
     * Детальная оценка емкости и износа батареи
     */
    suspend fun readBatteryHealthDetail(): BatteryHealthDetail = withContext(Dispatchers.IO) {
        val sysfs = readBatterySysfs()
        val designMah = 4500.0
        var reportedMah = 4500.0

        val chargeFullUah = sysfs["charge_full"]?.toDoubleOrNull()
        if (chargeFullUah != null && chargeFullUah > 100000) {
            reportedMah = chargeFullUah / 1000.0
        }

        val cycleCount = sysfs["cycle_count"]?.toIntOrNull() ?: -1
        val soh = sysfs["soh"]?.toIntOrNull()

        val healthPct = if (soh != null && soh in 1..100) {
            soh.toDouble()
        } else {
            Math.round((reportedMah / designMah) * 1000.0) / 10.0
        }.coerceIn(0.0, 100.0)

        val healthState = sysfs["health"] ?: "Отличное"
        val lossMah = (designMah - reportedMah).coerceAtLeast(0.0)

        BatteryHealthDetail(
            designCapacityMah = designMah,
            reportedCapacityMah = Math.round(reportedMah * 10.0) / 10.0,
            calculatedHealthPercent = healthPct,
            cycleCount = cycleCount,
            sohPercent = soh,
            batteryHealthState = healthState,
            estimatedLossMah = Math.round(lossMah * 10.0) / 10.0
        )
    }

    private fun mapKernelWakelockName(raw: String): String {
        val lower = raw.lowercase()
        return when {
            lower.contains("wlan") || lower.contains("wifi") -> "Wi-Fi (WLAN Wake)"
            lower.contains("modem") || lower.contains("smp2p") || lower.contains("ipa") -> "Модем связи (Cellular/Modem)"
            lower.contains("alarmtimer") || lower.contains("timer") -> "Системные таймеры (AlarmTimer)"
            lower.contains("touch") || lower.contains("goodix") || lower.contains("synaptics") -> "Сенсорный экран / Триггеры"
            lower.contains("spmi") || lower.contains("pmic") -> "Контроллер питания PMIC"
            lower.contains("power_supply") || lower.contains("battery") -> "Драйвер зарядки / АКБ"
            lower.contains("qcom_rx") || lower.contains("soc") -> "Qualcomm SoC Interconnect"
            lower.contains("display") || lower.contains("drm") -> "Контроллер дисплея"
            lower.contains("audio") || lower.contains("sound") -> "Аудиочип / Кодек"
            else -> raw
        }
    }

    private fun formatDurationSec(totalSeconds: Long): String {
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return when {
            hours > 0 -> "${hours}ч ${minutes}м"
            minutes > 0 -> "${minutes}м ${seconds}с"
            else -> "${seconds}с"
        }
    }
}

