package com.zteanaliz.app.data.advisor

import android.app.ActivityManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.util.Log
import com.topjohnwu.superuser.Shell
import com.zteanaliz.app.data.settings.CpuPowerProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

data class RamCleanupResult(
    val killedAppsCount: Int,
    val ramFreedMb: Long,
    val ramUsedBeforeMb: Long,
    val ramUsedAfterMb: Long,
    val ramAvailAfterMb: Long,
    val totalRamMb: Long
)

object SystemOptimizer {

    private const val TAG = "SystemOptimizer"

    /**
     * Установка скорости встроенного кулера RedMagic через Root
     * level: 0 = Выкл, 1 = Средний, 2 = Турбо (Максимум)
     */
    suspend fun setFanSpeed(level: Int): Boolean = withContext(Dispatchers.IO) {
        val speedVal = when (level) {
            2 -> 2
            1 -> 1
            else -> 0
        }
        val pwmVal = when (level) {
            2 -> 255
            1 -> 130
            else -> 0
        }
        val enableVal = if (speedVal > 0) 1 else 0

        val script = """
            settings put global nubia_fan_level $speedVal
            settings put system nubia_fan_level $speedVal
            settings put global fan_speed $speedVal
            settings put system fan_speed $speedVal
            settings put global fan_status $enableVal
            settings put system fan_status $enableVal
            setprop persist.sys.nubia.fan.level $speedVal
            setprop sys.nubia.fan.level $speedVal
            setprop sys.nubia.fan_level $speedVal
            setprop debug.nubia.fan.level $speedVal
            
            for f in /sys/class/leds/*fan*/brightness /sys/class/leds/*cooling*/brightness; do
                chmod 666 ${'$'}f 2>/dev/null
                echo $pwmVal > ${'$'}f 2>/dev/null
                echo $speedVal > ${'$'}f 2>/dev/null
            done
            
            for f in /sys/class/thermal/cooling_device*/type; do
                if grep -qi "fan" "${'$'}f" 2>/dev/null; then
                    d=${'$'}(dirname "${'$'}f")
                    chmod 666 "${'$'}d/cur_state" 2>/dev/null
                    echo $speedVal > "${'$'}d/cur_state" 2>/dev/null
                fi
            done
            
            for path in /sys/kernel/fan /sys/class/fan /sys/devices/platform/soc/soc:fan /sys/devices/platform/nubia_fan /sys/devices/platform/soc/soc:nubia_fan; do
                if [ -d "${'$'}path" ]; then
                    chmod 666 ${'$'}path/* 2>/dev/null
                    echo $enableVal > ${'$'}path/fan_enable 2>/dev/null
                    echo $enableVal > ${'$'}path/enable 2>/dev/null
                    echo $speedVal > ${'$'}path/fan_speed 2>/dev/null
                    echo $speedVal > ${'$'}path/speed 2>/dev/null
                    echo $speedVal > ${'$'}path/fan_mode 2>/dev/null
                    echo $speedVal > ${'$'}path/mode 2>/dev/null
                    echo $speedVal > ${'$'}path/fan_level 2>/dev/null
                    echo $pwmVal > ${'$'}path/fan_speed 2>/dev/null
                fi
            done
            
            am broadcast -a cn.nubia.intent.action.FAN_LEVEL_CHANGED --ei level $speedVal 2>/dev/null
            am broadcast -a cn.nubia.gameassist.FAN_STATUS --ei status $enableVal --ei speed $speedVal 2>/dev/null
            am broadcast -a cn.nubia.gameassist.action.FAN_SPEED --ei fan_speed $speedVal 2>/dev/null
            am broadcast -a cn.nubia.intent.action.SET_FAN_SPEED --ei speed $speedVal 2>/dev/null
            am broadcast -a cn.nubia.intent.action.OPEN_FAN --ei level $speedVal 2>/dev/null
        """.trimIndent()

        try {
            val result = Shell.cmd(script).exec()
            result.isSuccess
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Включение встроенного кулера RedMagic на максимум через Root
     */
    suspend fun enableMaxFan(): Boolean = setFanSpeed(2)

    /**
     * Управление контроллером зарядки (Ограничение заряда / Обходная зарядка)
     * enabled = true (Зарядка разрешена), enabled = false (Зарядка остановлена)
     */
    suspend fun setChargingEnabled(enabled: Boolean): Boolean = withContext(Dispatchers.IO) {
        val chargeVal = if (enabled) "1" else "0"
        val suspendVal = if (enabled) "0" else "1"
        val androidCmd = if (enabled) "dumpsys battery reset; cmd battery reset" else "dumpsys battery unplug; cmd battery unplug"

        val sepVal = if (enabled) "0" else "1"
        val commands = listOf(
            "settings put global charge_separation_switch $sepVal",
            "settings put global charge_separation_function_flag $sepVal",
            "chmod 666 /sys/class/power_supply/battery/* /sys/class/power_supply/main/* /sys/class/power_supply/usb/* 2>/dev/null",
            "echo $chargeVal > /sys/class/power_supply/battery/charging_enabled",
            "echo $suspendVal > /sys/class/power_supply/battery/input_suspend",
            "echo $suspendVal > /sys/class/power_supply/usb/input_suspend",
            "echo $suspendVal > /sys/class/power_supply/main/input_suspend",
            "echo $chargeVal > /sys/class/power_supply/main/charging_enabled",
            "echo $chargeVal > /sys/class/power_supply/battery/battery_charging_enabled",
            "echo $suspendVal > /sys/class/power_supply/battery/charger_suspend",
            "echo $suspendVal > /sys/class/power_supply/battery/charge_disable",
            "echo $chargeVal > /sys/devices/platform/soc/soc:qcom,pmic_glink/soc:qcom,pmic_glink:qcom,battery_charger/power_supply/battery/charging_enabled",
            "echo $suspendVal > /sys/devices/platform/soc/soc:qcom,pmic_glink/soc:qcom,pmic_glink:qcom,battery_charger/power_supply/battery/input_suspend",
            androidCmd
        )
        try {
            val cmd = commands.joinToString("; ")
            val result = Shell.cmd(cmd).exec()
            result.isSuccess
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Применение профилей мощности процессора (CPU Governors & GPU boost)
     */
    suspend fun applyCpuProfile(profile: CpuPowerProfile): Boolean = withContext(Dispatchers.IO) {
        val commands = when (profile) {
            CpuPowerProfile.GAMING -> listOf(
                "chmod 644 /sys/devices/system/cpu/cpu*/cpufreq/scaling_governor",
                "echo performance > /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor",
                "echo performance > /sys/devices/system/cpu/cpu4/cpufreq/scaling_governor",
                "echo performance > /sys/devices/system/cpu/cpu7/cpufreq/scaling_governor",
                "echo 1 > /sys/class/kgsl/kgsl-3d0/force_bus_on",
                "echo 1 > /sys/class/kgsl/kgsl-3d0/force_clk_on",
                "echo 1 > /sys/class/kgsl/kgsl-3d0/force_rail_on"
            )
            CpuPowerProfile.ECO -> listOf(
                "chmod 644 /sys/devices/system/cpu/cpu*/cpufreq/scaling_governor",
                "echo powersave > /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor",
                "echo powersave > /sys/devices/system/cpu/cpu4/cpufreq/scaling_governor",
                "echo powersave > /sys/devices/system/cpu/cpu7/cpufreq/scaling_governor",
                "echo 0 > /sys/class/kgsl/kgsl-3d0/force_bus_on",
                "echo 0 > /sys/class/kgsl/kgsl-3d0/force_clk_on",
                "echo 0 > /sys/class/kgsl/kgsl-3d0/force_rail_on"
            )
            CpuPowerProfile.BALANCED -> listOf(
                "chmod 644 /sys/devices/system/cpu/cpu*/cpufreq/scaling_governor",
                "echo schedutil > /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor || echo walt > /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor",
                "echo schedutil > /sys/devices/system/cpu/cpu4/cpufreq/scaling_governor || echo walt > /sys/devices/system/cpu/cpu4/cpufreq/scaling_governor",
                "echo schedutil > /sys/devices/system/cpu/cpu7/cpufreq/scaling_governor || echo walt > /sys/devices/system/cpu/cpu7/cpufreq/scaling_governor",
                "echo 0 > /sys/class/kgsl/kgsl-3d0/force_bus_on",
                "echo 0 > /sys/class/kgsl/kgsl-3d0/force_clk_on",
                "echo 0 > /sys/class/kgsl/kgsl-3d0/force_rail_on"
            )
        }

        try {
            val cmd = commands.joinToString("; ")
            val result = Shell.cmd(cmd).exec()
            result.isSuccess
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Установка гувернёра для конкретного кластера CPU (policy 0, 4, 7)
     */
    suspend fun setCpuGovernor(policyIndex: Int, governor: String): Boolean = withContext(Dispatchers.IO) {
        val cmd = "chmod 644 /sys/devices/system/cpu/cpufreq/policy$policyIndex/scaling_governor 2>/dev/null; " +
                "echo $governor > /sys/devices/system/cpu/cpufreq/policy$policyIndex/scaling_governor"
        try {
            val result = Shell.cmd(cmd).exec()
            result.isSuccess
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Установка диапазона частот (Min / Max) для кластера
     */
    suspend fun setClusterFreqLimits(policyIndex: Int, minKhz: Long, maxKhz: Long): Boolean = withContext(Dispatchers.IO) {
        val cmds = mutableListOf<String>()
        if (minKhz > 0) {
            cmds.add("echo $minKhz > /sys/devices/system/cpu/cpufreq/policy$policyIndex/scaling_min_freq")
        }
        if (maxKhz > 0) {
            cmds.add("echo $maxKhz > /sys/devices/system/cpu/cpufreq/policy$policyIndex/scaling_max_freq")
        }
        try {
            val result = Shell.cmd(cmds.joinToString("; ")).exec()
            result.isSuccess
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Включение / Отключение ядра процессора (например Core 7 Prime Cortex-X2 для ночной экономии)
     */
    suspend fun setCoreOnline(coreIndex: Int, online: Boolean): Boolean = withContext(Dispatchers.IO) {
        val valStr = if (online) "1" else "0"
        val cmd = "chmod 644 /sys/devices/system/cpu/cpu$coreIndex/online 2>/dev/null; " +
                "echo $valStr > /sys/devices/system/cpu/cpu$coreIndex/online"
        try {
            val result = Shell.cmd(cmd).exec()
            result.isSuccess
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Установка гувернёра GPU Adreno
     */
    suspend fun setGpuGovernor(governor: String): Boolean = withContext(Dispatchers.IO) {
        val cmd = "echo $governor > /sys/class/kgsl/kgsl-3d0/devfreq/governor"
        try {
            val result = Shell.cmd(cmd).exec()
            result.isSuccess
        } catch (e: Exception) {
            false
        }
    }


    /**
     * Быстрая очистка фоновых кэшей и тяжелых задач
     */
    suspend fun killBackgroundTasks(): Boolean = withContext(Dispatchers.IO) {
        val cmds = listOf(
            "sync",
            "echo 3 > /proc/sys/vm/drop_caches",
            "am kill-all"
        )
        try {
            val result = Shell.cmd(cmds.joinToString("; ")).exec()
            result.isSuccess
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Принудительная остановка конкретного приложения через Root (am force-stop)
     */
    suspend fun forceStopApp(packageName: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val cleanPkg = packageName.substringBefore(':').trim()
            if (isProtectedPackage(cleanPkg)) return@withContext false
            val result = Shell.cmd("am force-stop $cleanPkg", "pkill -9 -f $cleanPkg").exec()
            result.isSuccess
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Проверка, защищен ли пакет от закрытия (системные службы, драйверы, лаунчер)
     */
    private fun isProtectedPackage(pkg: String): Boolean {
        if (pkg.isBlank() || pkg == "com.zteanaliz.app") return true
        if (pkg.startsWith("vendor.") || pkg.startsWith("media.") || pkg.startsWith("android") ||
            pkg.startsWith("com.android.") || pkg.startsWith("com.google.android.") ||
            pkg.startsWith("cn.nubia.") || pkg.startsWith("com.qualcomm.") ||
            pkg.startsWith("qccsyshal") || pkg.startsWith("sensors.") ||
            pkg.startsWith("org.codeaurora") || pkg.contains("service") || pkg.contains("hal")) {
            return true
        }
        return false
    }

    /**
     * Надежное закрытие ТОЛЬКО сторонних пользовательских приложений (с учетом белого списка исключений)
     */
    suspend fun killAllUserApps(context: Context, userPackages: List<String>): Int = withContext(Dispatchers.IO) {
        var killedCount = 0
        val myPkg = "com.zteanaliz.app"
        val settings = com.zteanaliz.app.data.settings.AppSettings.getInstance(context)
        val whitelist = settings.whitelistPackages.value

        // Получаем точный белый список реально установленных пользовательских пакетов
        val installedUserPkgs = try {
            context.packageManager.getInstalledApplications(0)
                .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 && it.packageName != myPkg }
                .map { it.packageName }
                .toSet()
        } catch (_: Exception) {
            emptySet()
        }

        // Фильтруем список: берем только те, которые точно есть в установленных пользовательских пакетах и НЕ в белом списке
        val validPkgs = userPackages
            .map { it.substringBefore(':').trim() }
            .filter { pkg ->
                (installedUserPkgs.contains(pkg) || (!isProtectedPackage(pkg) && pkg.contains("."))) &&
                        pkg != myPkg &&
                        !whitelist.contains(pkg)
            }
            .distinct()

        Log.d(TAG, "killAllUserApps: закрываем ${validPkgs.size} пользовательских приложений (в белом списке: ${whitelist.size}): $validPkgs")

        if (validPkgs.isNotEmpty()) {
            val scripts = mutableListOf<String>()
            for (pkg in validPkgs) {
                scripts.add("am force-stop $pkg")
                scripts.add("pkill -9 -f $pkg")
                killedCount++
            }
            scripts.add("sync")
            scripts.add("echo 3 > /proc/sys/vm/drop_caches")
            scripts.add("am kill-all")

            try {
                Shell.cmd(scripts.joinToString("\n")).exec()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        killedCount
    }

    /**
     * Получение текущих метрик оперативной памяти
     */
    fun getMemoryInfo(context: Context): ActivityManager.MemoryInfo {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        return memInfo
    }

    /**
     * Закрытие всех приложений с точным подсчетом освобожденной памяти
     */
    suspend fun killAllUserAppsWithResult(context: Context, userPackages: List<String>): RamCleanupResult = withContext(Dispatchers.IO) {
        val before = getMemoryInfo(context)
        val ramUsedBeforeMb = (before.totalMem - before.availMem) / (1024 * 1024)

        val killedCount = killAllUserApps(context, userPackages)

        // Даем ядру 700 мс на освобождение страниц RAM
        delay(700)

        val after = getMemoryInfo(context)
        val ramUsedAfterMb = (after.totalMem - after.availMem) / (1024 * 1024)
        val ramAvailAfterMb = after.availMem / (1024 * 1024)
        val totalRamMb = after.totalMem / (1024 * 1024)
        val freedMb = if (ramUsedBeforeMb > ramUsedAfterMb) ramUsedBeforeMb - ramUsedAfterMb else 0L

        RamCleanupResult(
            killedAppsCount = killedCount,
            ramFreedMb = freedMb,
            ramUsedBeforeMb = ramUsedBeforeMb,
            ramUsedAfterMb = ramUsedAfterMb,
            ramAvailAfterMb = ramAvailAfterMb,
            totalRamMb = totalRamMb
        )
    }

    /**
     * Переключение режима полета (Airplane Mode) через Root
     */
    suspend fun setAirplaneMode(enabled: Boolean): Boolean = withContext(Dispatchers.IO) {
        val state = if (enabled) "1" else "0"
        val boolState = if (enabled) "true" else "false"
        val cmd = "settings put global airplane_mode_on $state && am broadcast -a android.intent.action.AIRPLANE_MODE --ez state $boolState"
        try {
            val result = Shell.cmd(cmd).exec()
            result.isSuccess
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    /**
     * Проверка текущего статуса режима полета
     */
    suspend fun isAirplaneModeOn(): Boolean = withContext(Dispatchers.IO) {
        try {
            val out = Shell.cmd("settings get global airplane_mode_on").exec().out
            out.firstOrNull()?.trim() == "1"
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Оптимизация звонков и сети: отключение поиска 5G, включение VoLTE, отключение фонового модема при Wi-Fi
     */
    suspend fun optimizeCallsAndNetwork(): Boolean = withContext(Dispatchers.IO) {
        val script = """
            settings put global 5g_switch_status_new_0 0
            settings put global 5g_switch_status_new_1 0
            settings put global 5g_control_status 0
            settings put global preferred_network_mode 20,20
            settings put global preferred_network_mode4 20
            settings put global volte_vt_enabled 1
            settings put global mobile_data_always_on 0
        """.trimIndent()
        try {
            Shell.cmd(script).exec().isSuccess
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Быстрая оптимизация системы: анимации 0.5x и очистка кэша приложений
     */
    suspend fun boostSystem(): Boolean = withContext(Dispatchers.IO) {
        val script = """
            settings put global window_animation_scale 0.5
            settings put global transition_animation_scale 0.5
            settings put global animator_duration_scale 0.5
            pm trim-caches 4G
        """.trimIndent()
        try {
            Shell.cmd(script).exec().isSuccess
        } catch (e: Exception) {
            false
        }
    }
}




