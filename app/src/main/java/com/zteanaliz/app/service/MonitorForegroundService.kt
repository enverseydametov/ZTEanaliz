package com.zteanaliz.app.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import com.zteanaliz.app.MainActivity
import com.zteanaliz.app.R
import com.zteanaliz.app.ZTEAnalizApp
import com.zteanaliz.app.data.advisor.SystemOptimizer
import com.zteanaliz.app.data.model.SensorType
import com.zteanaliz.app.data.repository.MonitorRepository
import com.zteanaliz.app.data.root.ProcessResourceReader
import com.zteanaliz.app.data.settings.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class MonitorForegroundService : Service() {

    private val serviceScope = CoroutineScope(Dispatchers.Main + Job())
    private var job: Job? = null
    private var screenOffJob: Job? = null
    private var airplaneModeJob: Job? = null
    private var wasAirplaneModeSetByService = false
    private lateinit var repository: MonitorRepository
    private lateinit var processReader: ProcessResourceReader
    private lateinit var settings: AppSettings
    private lateinit var notificationManager: NotificationManager
    private lateinit var powerManager: PowerManager
    private var wakeLock: PowerManager.WakeLock? = null
    private var isScreenOffReceiverRegistered = false

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    handleScreenOff()
                }
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                    handleScreenOn()
                }
            }
        }
    }

    companion object {
        const val NOTIFICATION_ID = 1001
        const val ACTION_START = "ACTION_START_MONITOR"
        const val ACTION_STOP = "ACTION_STOP_MONITOR"
        private const val TAG = "MonitorService"

        fun startService(context: Context) {
            val intent = Intent(context, MonitorForegroundService::class.java).apply {
                action = ACTION_START
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopService(context: Context) {
            val intent = Intent(context, MonitorForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }

    override fun onCreate() {
        super.onCreate()
        repository = MonitorRepository.getInstance(this)
        processReader = ProcessResourceReader(this)
        settings = AppSettings.getInstance(this)
        powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        registerScreenReceiver()
    }

    private fun registerScreenReceiver() {
        if (!isScreenOffReceiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(screenReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                registerReceiver(screenReceiver, filter)
            }
            isScreenOffReceiverRegistered = true
        }
    }


    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        startForeground(NOTIFICATION_ID, buildNotification("Инициализация сенсоров...", "Сбор данных"))
        startObserving()
        return START_STICKY
    }

    private fun handleScreenOff() {
        val isScreenOffKiller = settings.screenOffKillerEnabled.value
        val isNightMode = settings.nightModeEnabled.value && settings.isCurrentTimeInNightInterval()

        if (isScreenOffKiller || isNightMode) {
            val delayMin = if (isNightMode) 1 else settings.screenOffDelayMinutes.value
            val delayMillis = if (delayMin == 0) 10_000L else delayMin * 60_000L

            Log.d(TAG, "handleScreenOff: экран выключен, запуск таймера очистки на $delayMillis мс")

            // Захватываем WakeLock, чтобы процессор не уснул раньше времени
            try {
                if (wakeLock?.isHeld == true) {
                    wakeLock?.release()
                }
                wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ZTEanaliz:ScreenOffCleanWakeLock").apply {
                    setReferenceCounted(false)
                    acquire(delayMillis + 5000L)
                }
            } catch (_: Exception) {}


            screenOffJob?.cancel()
            screenOffJob = serviceScope.launch(Dispatchers.IO) {
                delay(delayMillis)

                Log.d(TAG, "handleScreenOff: таймер очистки истек, выполняем авто-очистку")

                val running = processReader.readRunningProcesses(0.0, true)
                val userPkgs = running
                    .filter { !it.isSystemApp && it.packageName != "com.zteanaliz.app" }
                    .map { it.packageName }
                    .distinct()

                if (userPkgs.isNotEmpty()) {
                    val killed = SystemOptimizer.killAllUserApps(this@MonitorForegroundService, userPkgs)
                    Log.d(TAG, "handleScreenOff: закрыто $killed приложений в спящем режиме")
                }

                try {
                    if (wakeLock?.isHeld == true) {
                        wakeLock?.release()
                    }
                } catch (_: Exception) {}
            }
        }

        // Авто-режим полета при простое
        val isAirplaneOnLock = settings.airplaneModeOnLockEnabled.value
        if (isAirplaneOnLock) {
            val airplaneDelayMin = settings.airplaneModeLockDelayMinutes.value
            val airplaneDelayMillis = if (airplaneDelayMin == 0) 10_000L else airplaneDelayMin * 60_000L

            Log.d(TAG, "handleScreenOff: запуск таймера режима полета на ${if (airplaneDelayMin == 0) "10 сек" else "$airplaneDelayMin мин"} ($airplaneDelayMillis мс)")


            airplaneModeJob?.cancel()
            airplaneModeJob = serviceScope.launch(Dispatchers.IO) {
                delay(airplaneDelayMillis)
                Log.d(TAG, "handleScreenOff: телефон заблокирован $airplaneDelayMin мин, активация режима полета")
                val success = SystemOptimizer.setAirplaneMode(true)
                if (success) {
                    wasAirplaneModeSetByService = true
                    Log.d(TAG, "handleScreenOff: режим полета успешно включен")
                }
            }
        }
    }

    private fun handleScreenOn() {
        Log.d(TAG, "handleScreenOn: экран включен/разблокирован")
        screenOffJob?.cancel()
        screenOffJob = null
        airplaneModeJob?.cancel()
        airplaneModeJob = null

        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (_: Exception) {}

        // Если режим полета был включен нашей службой, выключаем его при пробуждении
        if (wasAirplaneModeSetByService && settings.airplaneModeRestoreOnUnlock.value) {
            wasAirplaneModeSetByService = false
            serviceScope.launch(Dispatchers.IO) {
                Log.d(TAG, "handleScreenOn: отключение режима полета и восстановление связи")
                SystemOptimizer.setAirplaneMode(false)
            }
        }

        serviceScope.launch(Dispatchers.IO) {
            repository.updateMetrics()
        }
    }

    private var isChargeSuspended = false

    private fun startObserving() {
        job?.cancel()
        job = serviceScope.launch {
            // Применяем текущий CPU профиль
            SystemOptimizer.applyCpuProfile(settings.cpuProfile.value)



            repository.batteryMetrics.collectLatest { batt ->
                val thermals = repository.thermalSensors.value
                val health = repository.healthReport.value
                val cpuMax = thermals.filter { it.type == SensorType.CPU }.maxOfOrNull { it.temperature } ?: 0.0
                com.zteanaliz.app.widget.CpuTempWidgetProvider.updateWithTemp(this@MonitorForegroundService, cpuMax.toFloat())

                // Логика Лимита заряда (ползунок)
                val limitPercent = settings.chargeLimitPercent.value
                if (limitPercent in 50..95) {
                    if (batt.levelPercentage >= limitPercent) {
                        if (!isChargeSuspended) {
                            isChargeSuspended = true
                            SystemOptimizer.setChargingEnabled(false)
                            Log.d(TAG, "ChargeLimit: достигнут лимит $limitPercent% (${batt.levelPercentage}%), зарядка приостановлена")
                        }
                    } else if (batt.levelPercentage <= limitPercent - 3) {
                        if (isChargeSuspended) {
                            isChargeSuspended = false
                            SystemOptimizer.setChargingEnabled(true)
                            Log.d(TAG, "ChargeLimit: батарея опустилась до ${batt.levelPercentage}%, возобновление зарядки")
                        }
                    }
                } else if (isChargeSuspended) {
                    isChargeSuspended = false
                    SystemOptimizer.setChargingEnabled(true)
                }

                val topRec = health.recommendations.firstOrNull { it.priority != com.zteanaliz.app.data.advisor.RecommendationPriority.OPTIMAL }
                val recNote = if (topRec != null) " • ${topRec.title}" else ""
                val limitInfo = if (isChargeSuspended) " • 🔒 Защита $limitPercent%" else ""

                val title = "${batt.levelPercentage}% | ${batt.temperatureCelsius}°C АКБ | ${cpuMax.toInt()}°C CPU"
                val currentSign = if (batt.currentNowMa > 0) "+" else ""
                val text = "Ток: $currentSign${batt.currentNowMa} мА • ${batt.powerWatts} Вт$limitInfo$recNote"

                notificationManager.notify(NOTIFICATION_ID, buildNotification(title, text))
            }
        }
    }

    private fun buildNotification(title: String, text: String): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, ZTEAnalizApp.NOTIFICATION_CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        job?.cancel()
        screenOffJob?.cancel()
        airplaneModeJob?.cancel()
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (_: Exception) {}
        if (isScreenOffReceiverRegistered) {
            try {
                unregisterReceiver(screenReceiver)
            } catch (_: Exception) {}
            isScreenOffReceiverRegistered = false
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
