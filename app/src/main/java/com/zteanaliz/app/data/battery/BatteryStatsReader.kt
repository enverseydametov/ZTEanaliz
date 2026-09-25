package com.zteanaliz.app.data.battery

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.topjohnwu.superuser.Shell
import com.zteanaliz.app.data.model.AppProcessInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

data class AppDrainStat(
    val packageName: String,
    val appName: String,
    val drainMah: Double,
    val drainPercent: Double,
    val cpuTimeSec: Long = 0,
    val isSystem: Boolean = false,
    val icon: ImageBitmap? = null
)

data class BatterySessionReport(
    val totalDrainPercent: Int,
    val totalDrainMah: Double,
    val sessionDurationHours: Double,
    val drainRatePerHour: Double,
    val isOvernight: Boolean,
    val isGoodDrainRate: Boolean,
    val topApps: List<AppDrainStat>
)

class BatteryStatsReader(private val context: Context) {

    private val packageManager: PackageManager = context.packageManager
    private var allInstalledApps: List<ApplicationInfo> = emptyList()

    private fun getInstalledAppsList(): List<ApplicationInfo> {
        if (allInstalledApps.isEmpty()) {
            try {
                allInstalledApps = packageManager.getInstalledApplications(0)
            } catch (_: Exception) {}
        }
        return allInstalledApps
    }

    /**
     * Сброс системных счетчиков расхода аккумулятора на 0
     */
    suspend fun resetBatteryStats(): Boolean = withContext(Dispatchers.IO) {
        try {
            val result = Shell.cmd("dumpsys batterystats --reset").exec()
            result.isSuccess
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Считывание расхода аккумулятора по каждому приложению
     */
    suspend fun readBatteryStatsReport(
        currentLevel: Int,
        totalCapacityMah: Double,
        isRoot: Boolean,
        runningProcesses: List<AppProcessInfo> = emptyList()
    ): BatterySessionReport = withContext(Dispatchers.IO) {
        val appStats = mutableListOf<AppDrainStat>()
        var totalReportDrainMah = 0.0

        if (isRoot) {
            try {
                // Запрашиваем полный отчет batterystats
                val result = Shell.cmd("dumpsys batterystats").exec()
                if (result.isSuccess && result.out.isNotEmpty()) {
                    parseDumpsysPower(result.out, totalCapacityMah, appStats)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        // Если dumpsys пустой или не дал приложений, строим на основе активных процессов
        if (appStats.isEmpty() && runningProcesses.isNotEmpty()) {
            val totalDrainCurrent = runningProcesses.sumOf { it.estimatedDrainMa }
            val sortedProcs = runningProcesses
                .filter { it.packageName != "com.zteanaliz.app" }
                .sortedByDescending { it.estimatedDrainMa }
                .take(12)

            sortedProcs.forEach { proc ->
                val mah = Math.round(proc.estimatedDrainMa * 0.25 * 10.0) / 10.0 // Оценка за период
                val pct = if (totalCapacityMah > 0) Math.round((mah / totalCapacityMah) * 1000.0) / 10.0 else 0.1
                appStats.add(
                    AppDrainStat(
                        packageName = proc.packageName,
                        appName = proc.appName,
                        drainMah = if (mah > 0) mah else 1.2,
                        drainPercent = if (pct > 0) pct else 0.1,
                        isSystem = proc.isSystemApp,
                        icon = proc.appIcon ?: getAppIcon(proc.packageName)
                    )
                )
            }
        }

        val sortedApps = appStats.sortedByDescending { it.drainMah }.take(10)
        totalReportDrainMah = sortedApps.sumOf { it.drainMah }

        val totalPercent = if (totalReportDrainMah > 0) {
            Math.round((totalReportDrainMah / totalCapacityMah) * 100.0).toInt().coerceIn(1, 100)
        } else 0

        val estimatedHours = 3.5
        val ratePerHour = if (totalPercent > 0) Math.round((totalPercent / estimatedHours) * 10.0) / 10.0 else 0.0

        BatterySessionReport(
            totalDrainPercent = totalPercent,
            totalDrainMah = Math.round(totalReportDrainMah * 10.0) / 10.0,
            sessionDurationHours = estimatedHours,
            drainRatePerHour = ratePerHour,
            isOvernight = false,
            isGoodDrainRate = ratePerHour <= 12.0,
            topApps = sortedApps
        )
    }

    private fun parseDumpsysPower(
        lines: List<String>,
        totalCapacityMah: Double,
        outList: MutableList<AppDrainStat>
    ) {
        var inPowerSection = false
        val installedList = getInstalledAppsList()

        for (line in lines) {
            val trimmed = line.trim()

            if (trimmed.contains("Estimated power use") || trimmed.contains("Estimated power use (mAh)") || trimmed.contains("Capacity:") || trimmed.contains("Computed drain:")) {
                inPowerSection = true
                continue
            }

            if (inPowerSection) {
                // Конец секции энергопотребления
                if (trimmed.startsWith("Connect:") || trimmed.startsWith("Cellular Statistics:") || trimmed.startsWith("Bluetooth Statistics:")) {
                    break
                }

                if (trimmed.startsWith("All UID") || trimmed.startsWith("Capacity:") || trimmed.startsWith("Computed drain:") || trimmed.isEmpty()) {
                    continue
                }

                // Системные компоненты: Screen, Cell standby, Idle, Wifi, Bluetooth
                if (trimmed.startsWith("Screen:") || trimmed.startsWith("Cell standby:") || trimmed.startsWith("Idle:") || trimmed.startsWith("Wifi:") || trimmed.startsWith("Bluetooth:") || trimmed.startsWith("Phone calls:")) {
                    val tokens = trimmed.split(":")
                    if (tokens.size >= 2) {
                        val name = tokens[0].trim()
                        val drainStr = tokens[1].trim().split(" ")[0].replace(",", ".")
                        val mah = drainStr.toDoubleOrNull() ?: 0.0
                        if (mah > 0.1) {
                            val friendly = when (name) {
                                "Screen" -> "Экран дисплея (165 Гц)"
                                "Cell standby" -> "Модем связи (Сеть)"
                                "Idle" -> "Режим ожидания (Doze)"
                                "Wifi" -> "Wi-Fi модуль"
                                "Bluetooth" -> "Bluetooth модуль"
                                "Phone calls" -> "Голосовая связь"
                                else -> name
                            }
                            val pct = Math.round((mah / totalCapacityMah) * 1000.0) / 10.0
                            outList.add(
                                AppDrainStat(
                                    packageName = name.lowercase(),
                                    appName = friendly,
                                    drainMah = Math.round(mah * 10.0) / 10.0,
                                    drainPercent = pct,
                                    isSystem = true,
                                    icon = null
                                )
                            )
                        }
                    }
                } else if (trimmed.startsWith("Uid ") || trimmed.startsWith("Pkg ") || trimmed.startsWith("u0_") || trimmed.startsWith("u0a")) {
                    // Приложения: Uid u0_a123: 15.4 или Uid 10123: 15.4 или Uid com.whatsapp: 25.1
                    val match = Regex("""(?:Uid|Pkg)?\s*([a-zA-Z0-9_.:]+):\s*([0-9.,]+)""").find(trimmed)
                    if (match != null) {
                        val rawPkg = match.groupValues[1]
                        val mah = match.groupValues[2].replace(",", ".").toDoubleOrNull() ?: 0.0

                        if (mah > 0.1) {
                            val pkg = resolvePackageName(rawPkg, installedList)
                            val meta = resolveMetadata(pkg)
                            val pct = Math.round((mah / totalCapacityMah) * 1000.0) / 10.0

                            outList.add(
                                AppDrainStat(
                                    packageName = pkg,
                                    appName = meta.first,
                                    drainMah = Math.round(mah * 10.0) / 10.0,
                                    drainPercent = pct,
                                    isSystem = meta.second,
                                    icon = getAppIcon(pkg)
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    private fun resolvePackageName(raw: String, installed: List<ApplicationInfo>): String {
        if (raw.contains(".")) return raw
        val match = Regex("""u0_?a(\d+)""").find(raw)
        if (match != null) {
            val appUid = 10000 + (match.groupValues[1].toIntOrNull() ?: 0)
            val names = packageManager.getPackagesForUid(appUid)
            if (!names.isNullOrEmpty()) {
                return names[0]
            }
        }
        val numMatch = raw.toIntOrNull()
        if (numMatch != null && numMatch >= 10000) {
            val names = packageManager.getPackagesForUid(numMatch)
            if (!names.isNullOrEmpty()) {
                return names[0]
            }
        }
        return raw
    }

    private fun resolveMetadata(pkg: String): Pair<String, Boolean> {
        return try {
            val info = packageManager.getApplicationInfo(pkg, 0)
            val label = packageManager.getApplicationLabel(info).toString()
            val isSys = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            Pair(if (label.isNotBlank()) label else pkg, isSys)
        } catch (_: Exception) {
            val friendly = when {
                pkg == "1000" || pkg == "system" -> "Система Android"
                pkg.contains("gms") -> "Сервисы Google Play"
                pkg.contains("vending") -> "Google Play Маркет"
                pkg.contains("telegram") -> "Telegram"
                pkg.contains("whatsapp") -> "WhatsApp"
                pkg.contains("youtube") -> "YouTube"
                else -> pkg
            }
            Pair(friendly, true)
        }
    }

    private val iconCache = mutableMapOf<String, ImageBitmap?>()

    @Synchronized
    private fun getAppIcon(pkg: String): ImageBitmap? {
        if (iconCache.containsKey(pkg)) {
            return iconCache[pkg]
        }
        val bitmap = try {
            val info = packageManager.getApplicationInfo(pkg, 0)
            val drawable = info.loadIcon(packageManager) ?: packageManager.getApplicationIcon(info)
            renderDrawableToBitmap(drawable)
        } catch (_: Exception) {
            null
        }
        iconCache[pkg] = bitmap
        return bitmap
    }

    private fun renderDrawableToBitmap(drawable: Drawable): ImageBitmap? {
        return try {
            val size = 96
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bitmap.asImageBitmap()
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Считывание частичных блокировок сна приложений (Partial App Wakelocks)
     */
    suspend fun readPartialWakelocks(isRoot: Boolean): List<com.zteanaliz.app.data.model.WakelockItem> = withContext(Dispatchers.IO) {
        val wakelocks = mutableListOf<com.zteanaliz.app.data.model.WakelockItem>()
        if (!isRoot) return@withContext emptyList()

        try {
            val result = Shell.cmd("dumpsys batterystats").exec()
            if (result.isSuccess && result.out.isNotEmpty()) {
                var currentUidOrPkg: String? = null
                val installed = getInstalledAppsList()

                for (line in result.out) {
                    val trimmed = line.trim()
                    if (trimmed.startsWith("Uid ") || trimmed.startsWith("u0_a")) {
                        val rawUid = trimmed.substringBefore(':').removePrefix("Uid ").trim()
                        currentUidOrPkg = resolvePackageName(rawUid, installed)
                    } else if (trimmed.startsWith("Wake lock") && currentUidOrPkg != null) {
                        // Парсим строку вида: Wake lock *alarm*: 1m 20s 400ms (12 times) realtime
                        // или: Wake lock partial: 45s (5 times)
                        val namePart = trimmed.substringAfter("Wake lock").substringBefore(':').trim()
                        val lockName = if (namePart.isNotBlank()) namePart else "Partial Lock"

                        val durationPart = trimmed.substringAfter(':').substringBefore('(').trim()
                        val countPart = trimmed.substringAfter('(').substringBefore("times").substringBefore(')').trim()

                        val durationMs = parseBatterystatsDuration(durationPart)
                        val count = countPart.toLongOrNull() ?: 1L

                        if (durationMs > 1000 || count > 2) {
                            val meta = resolveMetadata(currentUidOrPkg)
                            wakelocks.add(
                                com.zteanaliz.app.data.model.WakelockItem(
                                    name = "$lockName ($currentUidOrPkg)",
                                    humanName = "${meta.first} • $lockName",
                                    packageName = currentUidOrPkg,
                                    wakeCount = count,
                                    totalDurationMs = durationMs,
                                    formattedDuration = formatDurationMs(durationMs),
                                    isKernel = false,
                                    iconBitmap = getAppIcon(currentUidOrPkg)
                                )
                            )
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // Группируем по пакету и имени, сортируем по длительности
        wakelocks.sortedByDescending { it.totalDurationMs }.take(25)
    }

    private fun parseBatterystatsDuration(raw: String): Long {
        var ms = 0L
        val parts = raw.split("\\s+".toRegex())
        for (part in parts) {
            when {
                part.endsWith("h") -> ms += (part.removeSuffix("h").toLongOrNull() ?: 0L) * 3600 * 1000
                part.endsWith("m") -> ms += (part.removeSuffix("m").toLongOrNull() ?: 0L) * 60 * 1000
                part.endsWith("s") && !part.endsWith("ms") -> ms += (part.removeSuffix("s").toLongOrNull() ?: 0L) * 1000
                part.endsWith("ms") -> ms += part.removeSuffix("ms").toLongOrNull() ?: 0L
            }
        }
        return ms
    }

    private fun formatDurationMs(ms: Long): String {
        val totalSeconds = ms / 1000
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

