package com.zteanaliz.app.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zteanaliz.app.data.advisor.ActionType
import com.zteanaliz.app.data.advisor.SystemHealthReport
import com.zteanaliz.app.data.advisor.SystemOptimizer
import com.zteanaliz.app.data.model.BatteryHealthDetail
import com.zteanaliz.app.data.model.BatteryMetrics
import com.zteanaliz.app.data.model.ChargingSessionStats
import com.zteanaliz.app.data.model.CpuClusterTimeInState
import com.zteanaliz.app.data.model.CpuMetrics
import com.zteanaliz.app.data.model.DeepSleepStats
import com.zteanaliz.app.data.model.GpuMetrics
import com.zteanaliz.app.data.model.ThermalSensor
import com.zteanaliz.app.data.model.WakelocksReport
import com.zteanaliz.app.data.repository.HistoryPoint
import com.zteanaliz.app.data.repository.MonitorRepository
import com.zteanaliz.app.service.MonitorForegroundService
import com.zteanaliz.app.service.OverlayService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = MonitorRepository.getInstance(application)

    val batteryMetrics: StateFlow<BatteryMetrics> = repository.batteryMetrics
    val thermalSensors: StateFlow<List<ThermalSensor>> = repository.thermalSensors
    val cpuMetrics: StateFlow<CpuMetrics> = repository.cpuMetrics
    val gpuMetrics: StateFlow<GpuMetrics> = repository.gpuMetrics
    val cpuTimeInState: StateFlow<List<CpuClusterTimeInState>> = repository.cpuTimeInState
    val deepSleepStats: StateFlow<DeepSleepStats> = repository.deepSleepStats
    val wakelocksReport: StateFlow<WakelocksReport> = repository.wakelocksReport
    val chargingSessionStats: StateFlow<ChargingSessionStats> = repository.chargingSessionStats
    val batteryHealthDetail: StateFlow<BatteryHealthDetail> = repository.batteryHealthDetail

    val runningProcesses: StateFlow<List<com.zteanaliz.app.data.model.AppProcessInfo>> = repository.runningProcesses
    val history: StateFlow<List<HistoryPoint>> = repository.history
    private val settings = com.zteanaliz.app.data.settings.AppSettings.getInstance(application)

    val isRootGranted: StateFlow<Boolean> = repository.isRootGranted
    val healthReport: StateFlow<SystemHealthReport> = repository.healthReport
    val batterySessionReport = repository.sessionReport

    val screenOffKillerEnabled: StateFlow<Boolean> = settings.screenOffKillerEnabled
    val screenOffDelayMinutes: StateFlow<Int> = settings.screenOffDelayMinutes
    val nightModeEnabled: StateFlow<Boolean> = settings.nightModeEnabled
    val airplaneModeOnLockEnabled: StateFlow<Boolean> = settings.airplaneModeOnLockEnabled
    val airplaneModeLockDelayMinutes: StateFlow<Int> = settings.airplaneModeLockDelayMinutes
    val airplaneModeRestoreOnUnlock: StateFlow<Boolean> = settings.airplaneModeRestoreOnUnlock
    val whitelistPackages: StateFlow<Set<String>> = settings.whitelistPackages
    val smartFanEnabled: StateFlow<Boolean> = settings.smartFanEnabled
    val smartFanThresholdTemp: StateFlow<Int> = settings.smartFanThresholdTemp
    val chargeLimitPercent: StateFlow<Int> = settings.chargeLimitPercent
    val cpuProfile: StateFlow<com.zteanaliz.app.data.settings.CpuPowerProfile> = settings.cpuProfile

    private val _isServiceRunning = MutableStateFlow(false)
    val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

    private val _isOverlayRunning = MutableStateFlow(false)
    val isOverlayRunning: StateFlow<Boolean> = _isOverlayRunning.asStateFlow()

    private val _updateIntervalMs = MutableStateFlow(1000L)
    val updateIntervalMs: StateFlow<Long> = _updateIntervalMs.asStateFlow()

    init {
        repository.refreshBatterySessionReport()
        if (settings.screenOffKillerEnabled.value || settings.nightModeEnabled.value || settings.smartFanEnabled.value || settings.chargeLimitPercent.value > 0) {
            val context = getApplication<Application>()
            MonitorForegroundService.startService(context)
            _isServiceRunning.value = true
        }
    }



    fun testFan(speed: Int) {
        viewModelScope.launch {
            SystemOptimizer.setFanSpeed(speed)
        }
    }

    fun setSmartFan(enabled: Boolean) {
        settings.setSmartFan(enabled)
        val context = getApplication<Application>()
        if (enabled) {
            MonitorForegroundService.startService(context)
            _isServiceRunning.value = true
        } else {
            viewModelScope.launch {
                SystemOptimizer.setFanSpeed(0)
            }
        }
    }

    fun setSmartFanThreshold(temp: Int) {
        settings.setSmartFanThreshold(temp)
    }

    fun setChargeLimitPercent(percent: Int) {
        settings.setChargeLimitPercent(percent)
        val context = getApplication<Application>()
        val currentLevel = repository.batteryMetrics.value.levelPercentage
        if (percent > 0) {
            MonitorForegroundService.startService(context)
            _isServiceRunning.value = true
            viewModelScope.launch {
                if (currentLevel >= percent) {
                    SystemOptimizer.setChargingEnabled(false)
                }
            }
        } else {
            viewModelScope.launch {
                SystemOptimizer.setChargingEnabled(true)
            }
        }
    }

    fun setCpuProfile(profile: com.zteanaliz.app.data.settings.CpuPowerProfile) {
        settings.setCpuProfile(profile)
        viewModelScope.launch {
            SystemOptimizer.applyCpuProfile(profile)
        }
    }

    fun setCpuGovernor(policyIndex: Int, governor: String) {
        viewModelScope.launch {
            SystemOptimizer.setCpuGovernor(policyIndex, governor)
        }
    }

    fun setGpuGovernor(governor: String) {
        viewModelScope.launch {
            SystemOptimizer.setGpuGovernor(governor)
        }
    }

    fun setCoreOnline(coreIndex: Int, online: Boolean) {
        viewModelScope.launch {
            SystemOptimizer.setCoreOnline(coreIndex, online)
        }
    }

    fun resetTimeInState() {
        repository.resetTimeInStateBaseline()
    }

    fun refreshWakelocks() {
        repository.refreshWakelocks()
    }

    fun toggleWhitelist(packageName: String, appName: String) {
        settings.toggleWhitelistPackage(packageName)
    }

    fun setScreenOffKiller(enabled: Boolean) {
        settings.setScreenOffKiller(enabled)
        val context = getApplication<Application>()
        if (enabled) {
            MonitorForegroundService.startService(context)
            _isServiceRunning.value = true
        }
    }

    fun setScreenOffDelay(minutes: Int) {
        settings.setScreenOffDelayMinutes(minutes)
    }

    fun setAirplaneModeOnLock(enabled: Boolean) {
        settings.setAirplaneModeOnLock(enabled)
        val context = getApplication<Application>()
        if (enabled) {
            MonitorForegroundService.startService(context)
            _isServiceRunning.value = true
        }
    }

    fun setAirplaneModeLockDelay(minutes: Int) {
        settings.setAirplaneModeLockDelayMinutes(minutes)
    }

    fun setAirplaneModeRestoreOnUnlock(restore: Boolean) {
        settings.setAirplaneModeRestoreOnUnlock(restore)
    }

    fun setNightMode(enabled: Boolean) {



        settings.setNightMode(enabled)
        val context = getApplication<Application>()
        if (enabled) {
            MonitorForegroundService.startService(context)
            _isServiceRunning.value = true
        }
    }


    fun refreshBatteryStats() {
        repository.refreshBatterySessionReport()
    }

    fun resetBatteryStats() {
        viewModelScope.launch {
            repository.resetBatteryStats()
        }
    }

    fun requestRoot() {
        repository.requestRoot()
    }

    fun setUpdateInterval(intervalMs: Long) {
        _updateIntervalMs.value = intervalMs
        repository.updateIntervalMs = intervalMs
    }

    fun toggleForegroundService(enable: Boolean) {
        _isServiceRunning.value = enable
        val context = getApplication<Application>()
        if (enable) {
            MonitorForegroundService.startService(context)
        } else {
            MonitorForegroundService.stopService(context)
        }
    }

    fun toggleOverlay(enable: Boolean) {
        _isOverlayRunning.value = enable
        val context = getApplication<Application>()
        if (enable) {
            OverlayService.startOverlay(context)
        } else {
            OverlayService.stopOverlay(context)
        }
    }

    fun executeAction(actionType: ActionType) {
        viewModelScope.launch {
            when (actionType) {
                ActionType.ENABLE_MAX_FAN -> {
                    SystemOptimizer.enableMaxFan()
                }
                ActionType.KILL_BACKGROUND_TASKS -> {
                    SystemOptimizer.killBackgroundTasks()
                }
                else -> {}
            }
        }
    }

    fun forceStopApp(packageName: String, appName: String) {
        viewModelScope.launch {
            SystemOptimizer.forceStopApp(packageName)
        }
    }

    private val _cleanupResult = MutableStateFlow<com.zteanaliz.app.data.advisor.RamCleanupResult?>(null)
    val cleanupResult: StateFlow<com.zteanaliz.app.data.advisor.RamCleanupResult?> = _cleanupResult.asStateFlow()

    fun dismissCleanupResult() {
        _cleanupResult.value = null
    }

    fun killAllUserApps() {
        viewModelScope.launch {
            val context = getApplication<Application>()
            val userPkgs = runningProcesses.value
                .filter { !it.isSystemApp && it.packageName != "com.zteanaliz.app" }
                .map { it.packageName }
                .distinct()

            val result = SystemOptimizer.killAllUserAppsWithResult(context, userPkgs)
            _cleanupResult.value = result
        }
    }

    fun exportCsv(context: Context) {
        val historyList = repository.history.value
        if (historyList.isEmpty()) return
        val file = com.zteanaliz.app.data.export.LogExporter.exportToCsv(context, historyList)
        if (file != null) {
            com.zteanaliz.app.data.export.LogExporter.shareFile(context, file, "text/csv", "Экспорт логов ZTEanaliz (CSV)")
        }
    }

    fun exportTextReport(context: Context) {
        val file = com.zteanaliz.app.data.export.LogExporter.exportToTextReport(
            context = context,
            battery = repository.batteryMetrics.value,
            cpu = repository.cpuMetrics.value,
            thermals = repository.thermalSensors.value,
            history = repository.history.value,
            sessionReport = repository.sessionReport.value
        )
        if (file != null) {
            com.zteanaliz.app.data.export.LogExporter.shareFile(context, file, "text/plain", "Отчет диагностики ZTEanaliz (TXT)")
        }
    }
}
