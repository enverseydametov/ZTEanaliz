package com.zteanaliz.app.data.repository

import android.content.Context
import com.zteanaliz.app.data.advisor.SmartAdvisor
import com.zteanaliz.app.data.advisor.SystemHealthReport
import com.zteanaliz.app.data.battery.BatteryMonitor
import com.zteanaliz.app.data.battery.BatterySessionReport
import com.zteanaliz.app.data.battery.BatteryStatsReader
import com.zteanaliz.app.data.model.AppProcessInfo
import com.zteanaliz.app.data.model.BatteryHealthDetail
import com.zteanaliz.app.data.model.BatteryMetrics
import com.zteanaliz.app.data.model.ChargingCurvePoint
import com.zteanaliz.app.data.model.ChargingSessionStats
import com.zteanaliz.app.data.model.CpuClusterTimeInState
import com.zteanaliz.app.data.model.CpuMetrics
import com.zteanaliz.app.data.model.DeepSleepStats
import com.zteanaliz.app.data.model.GpuMetrics
import com.zteanaliz.app.data.model.SensorType
import com.zteanaliz.app.data.model.ThermalSensor
import com.zteanaliz.app.data.model.WakelocksReport
import com.zteanaliz.app.data.root.ProcessResourceReader
import com.zteanaliz.app.data.root.RootSensorReader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class HistoryPoint(
    val timestamp: Long,
    val batteryTemp: Double,
    val cpuMaxTemp: Double,
    val currentMa: Double,
    val powerWatts: Double,
    val batteryPct: Int
)

class MonitorRepository private constructor(private val context: Context) {

    private val batteryMonitor = BatteryMonitor(context)
    private val processReader = ProcessResourceReader(context)
    private val statsReader = BatteryStatsReader(context)
    private val scope = CoroutineScope(Dispatchers.Default + Job())
    private var pollingJob: Job? = null

    private val _batteryMetrics = MutableStateFlow(BatteryMetrics())
    val batteryMetrics: StateFlow<BatteryMetrics> = _batteryMetrics.asStateFlow()

    private val _sessionReport = MutableStateFlow<BatterySessionReport?>(null)
    val sessionReport: StateFlow<BatterySessionReport?> = _sessionReport.asStateFlow()

    private val _thermalSensors = MutableStateFlow<List<ThermalSensor>>(emptyList())
    val thermalSensors: StateFlow<List<ThermalSensor>> = _thermalSensors.asStateFlow()

    private val _cpuMetrics = MutableStateFlow(CpuMetrics())
    val cpuMetrics: StateFlow<CpuMetrics> = _cpuMetrics.asStateFlow()

    private val _gpuMetrics = MutableStateFlow(GpuMetrics())
    val gpuMetrics: StateFlow<GpuMetrics> = _gpuMetrics.asStateFlow()

    private val _cpuTimeInState = MutableStateFlow<List<CpuClusterTimeInState>>(emptyList())
    val cpuTimeInState: StateFlow<List<CpuClusterTimeInState>> = _cpuTimeInState.asStateFlow()

    private val _deepSleepStats = MutableStateFlow(DeepSleepStats())
    val deepSleepStats: StateFlow<DeepSleepStats> = _deepSleepStats.asStateFlow()

    private val _wakelocksReport = MutableStateFlow(WakelocksReport())
    val wakelocksReport: StateFlow<WakelocksReport> = _wakelocksReport.asStateFlow()

    private val _chargingSessionStats = MutableStateFlow(ChargingSessionStats())
    val chargingSessionStats: StateFlow<ChargingSessionStats> = _chargingSessionStats.asStateFlow()

    private val _batteryHealthDetail = MutableStateFlow(BatteryHealthDetail())
    val batteryHealthDetail: StateFlow<BatteryHealthDetail> = _batteryHealthDetail.asStateFlow()

    private val _runningProcesses = MutableStateFlow<List<AppProcessInfo>>(emptyList())
    val runningProcesses: StateFlow<List<AppProcessInfo>> = _runningProcesses.asStateFlow()

    private val _healthReport = MutableStateFlow(SystemHealthReport(100, "Инициализация...", emptyList()))
    val healthReport: StateFlow<SystemHealthReport> = _healthReport.asStateFlow()

    private val _history = MutableStateFlow<List<HistoryPoint>>(emptyList())
    val history: StateFlow<List<HistoryPoint>> = _history.asStateFlow()

    private val _isRootGranted = MutableStateFlow(false)
    val isRootGranted: StateFlow<Boolean> = _isRootGranted.asStateFlow()

    private val historyFile = File(context.filesDir, "history_24h.csv")

    // Базовые точки отсчета для Time-In-State и Deep Sleep
    private var baselineTicks = mutableMapOf<Int, Map<Long, Long>>()
    private var baselineElapsedMs = 0L
    private var baselineAwakeMs = 0L
    private var baselineTimestamp = 0L

    // Накопитель точек текущей сессии зарядки
    private val chargingPoints = mutableListOf<ChargingCurvePoint>()
    private var chargingStartTimestamp = 0L
    private var chargingStartLevel = 0
    private var reached80Timestamp: Long? = null
    private var reached100Timestamp: Long? = null
    private var wasChargingLastTick = false

    init {
        checkRoot()
        loadPersistedHistory()
        resetTimeInStateBaseline()
        startPolling()
    }

    private fun loadPersistedHistory() {
        scope.launch(Dispatchers.IO) {
            try {
                if (!historyFile.exists()) return@launch
                val cutoff = System.currentTimeMillis() - (24 * 3600 * 1000L)
                val loaded = mutableListOf<HistoryPoint>()
                historyFile.bufferedReader().useLines { lines ->
                    for (line in lines) {
                        val parts = line.split(",")
                        if (parts.size >= 6) {
                            val time = parts[0].toLongOrNull() ?: continue
                            if (time >= cutoff) {
                                loaded.add(
                                    HistoryPoint(
                                        timestamp = time,
                                        batteryTemp = parts[1].toDoubleOrNull() ?: 0.0,
                                        cpuMaxTemp = parts[2].toDoubleOrNull() ?: 0.0,
                                        currentMa = parts[3].toDoubleOrNull() ?: 0.0,
                                        powerWatts = parts[4].toDoubleOrNull() ?: 0.0,
                                        batteryPct = parts[5].toIntOrNull() ?: 0
                                    )
                                )
                            }
                        }
                    }
                }
                if (loaded.isNotEmpty()) {
                    _history.value = loaded
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun persistHistory(points: List<HistoryPoint>) {
        scope.launch(Dispatchers.IO) {
            try {
                val cutoff = System.currentTimeMillis() - (24 * 3600 * 1000L)
                val recent = points.filter { it.timestamp >= cutoff }
                historyFile.bufferedWriter().use { writer ->
                    for (p in recent) {
                        writer.write("${p.timestamp},${p.batteryTemp},${p.cpuMaxTemp},${p.currentMa},${p.powerWatts},${p.batteryPct}\n")
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    var updateIntervalMs: Long = 5000L

    fun checkRoot() {
        scope.launch(Dispatchers.IO) {
            val hasRoot = RootSensorReader.isRootAvailable()
            _isRootGranted.value = hasRoot
        }
    }

    fun requestRoot() {
        scope.launch(Dispatchers.IO) {
            val hasRoot = RootSensorReader.requestRoot()
            _isRootGranted.value = hasRoot
        }
    }

    suspend fun updateMetrics() {
        pollOnce()
    }

    fun refreshBatterySessionReport() {
        scope.launch(Dispatchers.IO) {
            val batt = _batteryMetrics.value
            val isRoot = _isRootGranted.value
            val procs = _runningProcesses.value
            val report = statsReader.readBatteryStatsReport(batt.levelPercentage, batt.capacityMah, isRoot, procs)
            _sessionReport.value = report
        }
    }

    fun resetBatteryStats() {
        scope.launch(Dispatchers.IO) {
            statsReader.resetBatteryStats()
            _sessionReport.value = null
        }
    }

    /**
     * Сброс точки отсчета времени по частотам (Time In State) и Deep Sleep
     */
    fun resetTimeInStateBaseline() {
        scope.launch(Dispatchers.IO) {
            baselineElapsedMs = android.os.SystemClock.elapsedRealtime()
            baselineAwakeMs = android.os.SystemClock.uptimeMillis()
            baselineTimestamp = System.currentTimeMillis()

            // Считываем текущие абсолютные тики без дельты
            val currentClusters = RootSensorReader.readCpuTimeInState(emptyMap())
            val newBaselines = mutableMapOf<Int, Map<Long, Long>>()
            for (cluster in currentClusters) {
                newBaselines[cluster.policyIndex] = cluster.entries.associate { it.freqKhz to it.timeTicks }
            }
            baselineTicks = newBaselines

            // Обновляем состояние
            val resetClusters = RootSensorReader.readCpuTimeInState(baselineTicks)
            val resetDeepSleep = RootSensorReader.readDeepSleepStats(baselineElapsedMs, baselineAwakeMs, baselineTimestamp)
            _cpuTimeInState.value = resetClusters
            _deepSleepStats.value = resetDeepSleep
        }
    }

    fun refreshWakelocks() {
        scope.launch(Dispatchers.IO) {
            val isRoot = _isRootGranted.value
            val kernelLocks = RootSensorReader.readKernelWakelocks()
            val appLocks = statsReader.readPartialWakelocks(isRoot)
            val totalCount = kernelLocks.sumOf { it.wakeCount } + appLocks.sumOf { it.wakeCount }
            val totalTime = kernelLocks.sumOf { it.totalDurationMs } + appLocks.sumOf { it.totalDurationMs }

            _wakelocksReport.value = WakelocksReport(
                kernelWakelocks = kernelLocks,
                appWakelocks = appLocks,
                totalWakeCount = totalCount,
                totalWakeTimeMs = totalTime
            )
        }
    }

    fun startPolling() {
        if (pollingJob?.isActive == true) return
        pollingJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                pollOnce()
                delay(5000L) // По умолчанию интервал 5 секунд
            }
        }
    }

    fun stopPolling() {
        pollingJob?.cancel()
        pollingJob = null
    }

    private var reportTickCounter = 0

    private suspend fun pollOnce() {
        val isRoot = _isRootGranted.value
        val batt = batteryMonitor.getBatteryMetrics()
        val thermals = RootSensorReader.readThermalSensors()
        val cpu = RootSensorReader.readCpuMetrics()

        val gpuTemp = thermals.firstOrNull { it.type == SensorType.GPU }?.temperature ?: 0.0
        val gpu = RootSensorReader.readGpuMetrics(gpuTemp)

        val timeInState = RootSensorReader.readCpuTimeInState(baselineTicks)
        val deepSleep = RootSensorReader.readDeepSleepStats(baselineElapsedMs, baselineAwakeMs, baselineTimestamp)
        val healthDetail = RootSensorReader.readBatteryHealthDetail()
        val procs = processReader.readRunningProcesses(batt.currentNowMa, isRoot)

        _batteryMetrics.value = batt
        _thermalSensors.value = thermals
        _cpuMetrics.value = cpu
        _gpuMetrics.value = gpu
        _cpuTimeInState.value = timeInState
        _deepSleepStats.value = deepSleep
        _batteryHealthDetail.value = healthDetail
        _runningProcesses.value = procs

        // Логика отслеживания сессии зарядки
        updateChargingSession(batt)

        // Обновляем отчет расхода батареи приложениями каждые 2 тика (10 сек)
        reportTickCounter++
        if (reportTickCounter % 2 == 0 || _sessionReport.value == null || _sessionReport.value?.topApps?.isEmpty() == true) {
            val report = statsReader.readBatteryStatsReport(batt.levelPercentage, batt.capacityMah, isRoot, procs)
            _sessionReport.value = report
        }

        // Обновляем вейклоки каждые 4 тика (20 сек)
        if (reportTickCounter % 4 == 0 || _wakelocksReport.value.kernelWakelocks.isEmpty()) {
            val kernelLocks = RootSensorReader.readKernelWakelocks()
            val appLocks = statsReader.readPartialWakelocks(isRoot)
            val totalCount = kernelLocks.sumOf { it.wakeCount } + appLocks.sumOf { it.wakeCount }
            val totalTime = kernelLocks.sumOf { it.totalDurationMs } + appLocks.sumOf { it.totalDurationMs }

            _wakelocksReport.value = WakelocksReport(
                kernelWakelocks = kernelLocks,
                appWakelocks = appLocks,
                totalWakeCount = totalCount,
                totalWakeTimeMs = totalTime
            )
        }

        // Анализ и генерация рекомендаций в реальном времени
        val report = SmartAdvisor.analyze(batt, thermals, cpu, isRoot)
        _healthReport.value = report

        val maxCpuTemp = thermals.filter { it.type == SensorType.CPU }
            .maxOfOrNull { it.temperature } ?: batt.temperatureCelsius

        val point = HistoryPoint(
            timestamp = System.currentTimeMillis(),
            batteryTemp = batt.temperatureCelsius,
            cpuMaxTemp = maxCpuTemp,
            currentMa = batt.currentNowMa,
            powerWatts = batt.powerWatts,
            batteryPct = batt.levelPercentage
        )

        val currentHistory = _history.value.toMutableList()
        currentHistory.add(point)
        // Храним историю за последние 24 часа (до 17280 точек при тике 5 сек)
        val maxPoints = (24 * 3600 / 5)
        while (currentHistory.size > maxPoints) {
            currentHistory.removeAt(0)
        }
        _history.value = currentHistory

        // Сбрасываем на диск каждую минуту (каждые 12 тиков)
        if (reportTickCounter % 12 == 0) {
            persistHistory(currentHistory)
        }
    }

    private fun updateChargingSession(batt: BatteryMetrics) {
        val now = System.currentTimeMillis()
        if (batt.isCharging) {
            if (!wasChargingLastTick) {
                // Старт новой сессии зарядки
                chargingPoints.clear()
                chargingStartTimestamp = now
                chargingStartLevel = batt.levelPercentage
                reached80Timestamp = null
                reached100Timestamp = null
            }

            if (batt.levelPercentage >= 80 && reached80Timestamp == null) {
                reached80Timestamp = now
            }
            if (batt.levelPercentage >= 100 && reached100Timestamp == null) {
                reached100Timestamp = now
            }

            val p = ChargingCurvePoint(
                timestamp = now,
                currentMa = Math.abs(batt.currentNowMa),
                voltageMv = batt.voltageMv,
                powerWatts = batt.powerWatts,
                tempCelsius = batt.temperatureCelsius,
                batteryPct = batt.levelPercentage
            )
            chargingPoints.add(p)
            if (chargingPoints.size > 2000) {
                chargingPoints.removeAt(0)
            }

            val peakPower = chargingPoints.maxOfOrNull { it.powerWatts } ?: batt.powerWatts
            val peakCur = chargingPoints.maxOfOrNull { it.currentMa } ?: Math.abs(batt.currentNowMa)
            val avgCur = if (chargingPoints.isNotEmpty()) chargingPoints.map { it.currentMa }.average() else Math.abs(batt.currentNowMa)
            val maxT = chargingPoints.maxOfOrNull { it.tempCelsius } ?: batt.temperatureCelsius
            val durationMin = if (chargingStartTimestamp > 0) (now - chargingStartTimestamp) / (60 * 1000L) else 0L

            val chargedMah = if (durationMin > 0 && avgCur > 0) Math.round((avgCur * (durationMin / 60.0)) * 10.0) / 10.0 else 0.0

            val timeTo80 = if (reached80Timestamp != null && chargingStartTimestamp > 0) {
                (reached80Timestamp!! - chargingStartTimestamp) / (60 * 1000L)
            } else null

            val timeToFull = if (reached100Timestamp != null && chargingStartTimestamp > 0) {
                (reached100Timestamp!! - chargingStartTimestamp) / (60 * 1000L)
            } else null

            _chargingSessionStats.value = ChargingSessionStats(
                isCharging = true,
                points = chargingPoints.toList(),
                startLevel = chargingStartLevel,
                currentLevel = batt.levelPercentage,
                peakPowerWatts = Math.round(peakPower * 100.0) / 100.0,
                peakCurrentMa = Math.round(peakCur * 10.0) / 10.0,
                avgCurrentMa = Math.round(avgCur * 10.0) / 10.0,
                maxTempCelsius = Math.round(maxT * 10.0) / 10.0,
                durationMinutes = durationMin,
                chargedMahEstimated = chargedMah,
                timeTo80Min = timeTo80,
                timeToFullMin = timeToFull
            )
        } else {
            if (wasChargingLastTick && _chargingSessionStats.value.points.isNotEmpty()) {
                // Завершили сессию зарядки, сохраняем статус isCharging = false, но точки оставляем для просмотра
                _chargingSessionStats.value = _chargingSessionStats.value.copy(isCharging = false)
            }
        }
        wasChargingLastTick = batt.isCharging
    }

    companion object {
        @Volatile
        private var INSTANCE: MonitorRepository? = null

        fun getInstance(context: Context): MonitorRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: MonitorRepository(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
