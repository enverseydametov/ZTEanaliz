package com.zteanaliz.app.data.settings

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Calendar

enum class CpuPowerProfile(val title: String, val description: String) {
    BALANCED("Баланс", "Стандартная динамическая регулировка Qualcomm"),
    GAMING("Игровой (Beast)", "Максимальные частоты ядер Snapdragon и Adreno GPU"),
    ECO("Эко (Энергосбережение)", "Ограничение верхних частот для макс. автономности")
}

class AppSettings(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences("zte_settings", Context.MODE_PRIVATE)

    // Авто-очистка при выключении экрана
    private val _screenOffKillerEnabled = MutableStateFlow(prefs.getBoolean("screen_off_killer", false))
    val screenOffKillerEnabled: StateFlow<Boolean> = _screenOffKillerEnabled.asStateFlow()

    private val _screenOffDelayMinutes = MutableStateFlow(prefs.getInt("screen_off_delay_min", 3))
    val screenOffDelayMinutes: StateFlow<Int> = _screenOffDelayMinutes.asStateFlow()

    // Ночной режим глубокого сна
    private val _nightModeEnabled = MutableStateFlow(prefs.getBoolean("night_mode", false))
    val nightModeEnabled: StateFlow<Boolean> = _nightModeEnabled.asStateFlow()

    private val _nightModeHours = MutableStateFlow(prefs.getInt("night_mode_hours", 8))
    val nightModeHours: StateFlow<Int> = _nightModeHours.asStateFlow()

    // Белый список приложений
    private val _whitelistPackages = MutableStateFlow<Set<String>>(prefs.getStringSet("whitelist_pkgs", emptySet()) ?: emptySet())
    val whitelistPackages: StateFlow<Set<String>> = _whitelistPackages.asStateFlow()

    // 1. Умный автоматический кулер (Smart Thermal Fan)
    private val _smartFanEnabled = MutableStateFlow(prefs.getBoolean("smart_fan_enabled", false))
    val smartFanEnabled: StateFlow<Boolean> = _smartFanEnabled.asStateFlow()

    private val _smartFanThresholdTemp = MutableStateFlow(prefs.getInt("smart_fan_threshold", 42))
    val smartFanThresholdTemp: StateFlow<Int> = _smartFanThresholdTemp.asStateFlow()

    // 2. Лимит заряда батареи (0 = Выкл/100%, 80 = 80%, 85 = 85%)
    private val _chargeLimitPercent = MutableStateFlow(prefs.getInt("charge_limit_percent", 0))
    val chargeLimitPercent: StateFlow<Int> = _chargeLimitPercent.asStateFlow()

    // 3. Профиль мощности процессора
    private val _cpuProfile = MutableStateFlow(
        try {
            CpuPowerProfile.valueOf(prefs.getString("cpu_profile", CpuPowerProfile.BALANCED.name) ?: CpuPowerProfile.BALANCED.name)
        } catch (_: Exception) {
            CpuPowerProfile.BALANCED
        }
    )
    val cpuProfile: StateFlow<CpuPowerProfile> = _cpuProfile.asStateFlow()

    // 4. Авто-режим полета при простое экрана
    private val _airplaneModeOnLockEnabled = MutableStateFlow(prefs.getBoolean("airplane_mode_on_lock", false))
    val airplaneModeOnLockEnabled: StateFlow<Boolean> = _airplaneModeOnLockEnabled.asStateFlow()

    private val _airplaneModeLockDelayMinutes = MutableStateFlow(prefs.getInt("airplane_mode_lock_delay", 60))
    val airplaneModeLockDelayMinutes: StateFlow<Int> = _airplaneModeLockDelayMinutes.asStateFlow()

    private val _airplaneModeRestoreOnUnlock = MutableStateFlow(prefs.getBoolean("airplane_mode_restore_unlock", true))
    val airplaneModeRestoreOnUnlock: StateFlow<Boolean> = _airplaneModeRestoreOnUnlock.asStateFlow()

    fun setScreenOffKiller(enabled: Boolean) {

        _screenOffKillerEnabled.value = enabled
        prefs.edit().putBoolean("screen_off_killer", enabled).apply()
    }

    fun setScreenOffDelayMinutes(minutes: Int) {
        _screenOffDelayMinutes.value = minutes
        prefs.edit().putInt("screen_off_delay_min", minutes).apply()
    }

    fun setNightMode(enabled: Boolean) {
        _nightModeEnabled.value = enabled
        prefs.edit().putBoolean("night_mode", enabled).apply()
    }

    fun setNightModeHours(hours: Int) {
        _nightModeHours.value = hours
        prefs.edit().putInt("night_mode_hours", hours).apply()
    }

    fun setSmartFan(enabled: Boolean) {
        _smartFanEnabled.value = enabled
        prefs.edit().putBoolean("smart_fan_enabled", enabled).apply()
    }

    fun setSmartFanThreshold(tempCelsius: Int) {
        _smartFanThresholdTemp.value = tempCelsius
        prefs.edit().putInt("smart_fan_threshold", tempCelsius).apply()
    }

    fun setChargeLimitPercent(percent: Int) {
        _chargeLimitPercent.value = percent
        prefs.edit().putInt("charge_limit_percent", percent).apply()
    }

    fun setCpuProfile(profile: CpuPowerProfile) {
        _cpuProfile.value = profile
        prefs.edit().putString("cpu_profile", profile.name).apply()
    }

    fun setAirplaneModeOnLock(enabled: Boolean) {
        _airplaneModeOnLockEnabled.value = enabled
        prefs.edit().putBoolean("airplane_mode_on_lock", enabled).apply()
    }

    fun setAirplaneModeLockDelayMinutes(minutes: Int) {
        _airplaneModeLockDelayMinutes.value = minutes
        prefs.edit().putInt("airplane_mode_lock_delay", minutes).apply()
    }

    fun setAirplaneModeRestoreOnUnlock(restore: Boolean) {
        _airplaneModeRestoreOnUnlock.value = restore
        prefs.edit().putBoolean("airplane_mode_restore_unlock", restore).apply()
    }

    fun toggleWhitelistPackage(packageName: String): Boolean {

        val current = _whitelistPackages.value.toMutableSet()
        val isAdded: Boolean
        if (current.contains(packageName)) {
            current.remove(packageName)
            isAdded = false
        } else {
            current.add(packageName)
            isAdded = true
        }
        _whitelistPackages.value = current
        prefs.edit().putStringSet("whitelist_pkgs", current).apply()
        return isAdded
    }

    fun isWhitelisted(packageName: String): Boolean {
        return _whitelistPackages.value.contains(packageName)
    }

    /**
     * Проверка, попадает ли текущее время в ночной интервал (например 23:00 - 07:00 при 8 часах)
     */
    fun isCurrentTimeInNightInterval(): Boolean {
        if (!_nightModeEnabled.value) return false
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return hour >= 23 || hour < 7
    }

    companion object {
        @Volatile
        private var INSTANCE: AppSettings? = null

        fun getInstance(context: Context): AppSettings {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AppSettings(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
