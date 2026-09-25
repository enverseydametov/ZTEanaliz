package com.zteanaliz.app.data.root

import android.app.ActivityManager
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

data class AppMetadata(
    val realPackageName: String,
    val appName: String,
    val isSystem: Boolean,
    val iconBitmap: ImageBitmap?
)

class ProcessResourceReader(private val context: Context) {

    private val packageManager: PackageManager = context.packageManager
    private val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    private val metadataCache = ConcurrentHashMap<String, AppMetadata>()
    private var allInstalledApps: List<ApplicationInfo> = emptyList()

    init {
        try {
            allInstalledApps = packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
        } catch (_: Exception) {}
    }

    /**
     * Считывание всех запущенных процессов и приложений
     */
    suspend fun readRunningProcesses(
        totalDischargeMa: Double,
        isRoot: Boolean
    ): List<AppProcessInfo> = withContext(Dispatchers.IO) {
        val processMap = mutableMapOf<String, AppProcessInfo>()

        try {
            if (allInstalledApps.isEmpty()) {
                allInstalledApps = packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
            }

            if (isRoot) {
                // 1. Читаем top для мгновенных CPU %
                val topExec = Shell.cmd("top -b -n 1 -m 90").exec()
                if (topExec.isSuccess && topExec.out.isNotEmpty()) {
                    parseTopList(topExec.out, totalDischargeMa, processMap)
                }

                // 2. Читаем полный список процессов ps -A
                val psExec = Shell.cmd("ps -A").exec()
                if (psExec.isSuccess && psExec.out.isNotEmpty()) {
                    parsePsFullList(psExec.out, totalDischargeMa, processMap)
                }
            } else {
                for (app in allInstalledApps) {
                    val pkg = app.packageName
                    if ((app.flags and ApplicationInfo.FLAG_SYSTEM) == 0 || pkg.contains("android") || pkg.contains("google")) {
                        val meta = resolveAppMetadata(pkg)
                        processMap[meta.realPackageName] = AppProcessInfo(
                            pid = 0,
                            packageName = meta.realPackageName,
                            appName = meta.appName,
                            cpuPercent = 0.0,
                            ramRssMb = 35.0,
                            estimatedDrainMa = 0.0,
                            isSystemApp = meta.isSystem,
                            appIcon = meta.iconBitmap
                        )
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        processMap.values.sortedWith(
            compareByDescending<AppProcessInfo> { it.cpuPercent }
                .thenByDescending { it.ramRssMb }
        )
    }

    private fun parsePsFullList(
        lines: List<String>,
        totalDischargeMa: Double,
        outMap: MutableMap<String, AppProcessInfo>
    ) {
        for (i in 1 until lines.size) {
            val line = lines[i].trim()
            if (line.isEmpty()) continue

            val tokens = line.split(Regex("\\s+"))
            if (tokens.size >= 8) {
                val pid = tokens[1].toIntOrNull() ?: continue
                val rssKb = tokens[4].toDoubleOrNull() ?: 0.0
                val ramMb = Math.round((rssKb / 1024.0) * 10.0) / 10.0
                val rawName = tokens.last()
                val pkgName = cleanProcessName(rawName)

                if (isValidProcess(pkgName, pid)) {
                    val meta = resolveAppMetadata(pkgName)
                    val key = meta.realPackageName
                    val existing = outMap[key]

                    val cpu = existing?.cpuPercent ?: 0.0
                    val absDischarge = Math.abs(totalDischargeMa)
                    val estimatedMa = if (absDischarge > 50 && cpu > 0) {
                        Math.round(((cpu / 100.0) * absDischarge) * 10.0) / 10.0
                    } else existing?.estimatedDrainMa ?: 0.0

                    outMap[key] = AppProcessInfo(
                        pid = pid,
                        packageName = key,
                        appName = meta.appName,
                        cpuPercent = cpu,
                        ramRssMb = if (ramMb > 0) ramMb else (existing?.ramRssMb ?: 20.0),
                        estimatedDrainMa = estimatedMa,
                        isSystemApp = meta.isSystem,
                        appIcon = meta.iconBitmap
                    )
                }
            }
        }
    }

    private fun parseTopList(
        lines: List<String>,
        totalDischargeMa: Double,
        outMap: MutableMap<String, AppProcessInfo>
    ) {
        var headerFound = false
        var pidIdx = 0
        var cpuIdx = -1
        var resIdx = -1

        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue

            if (!headerFound) {
                if (trimmed.contains("PID") && (trimmed.contains("ARGS") || trimmed.contains("CMD") || trimmed.contains("NAME") || trimmed.contains("COMMAND"))) {
                    headerFound = true
                    val cols = trimmed.split(Regex("\\s+")).map { it.uppercase() }
                    pidIdx = cols.indexOf("PID").coerceAtLeast(0)
                    cpuIdx = cols.indexOfFirst { it.contains("CPU") }
                    resIdx = cols.indexOfFirst { it.contains("RES") || it.contains("RSS") }
                }
                continue
            }

            val tokens = trimmed.split(Regex("\\s+"))
            if (tokens.size >= 6) {
                val pid = tokens.getOrNull(pidIdx)?.toIntOrNull() ?: continue
                val rawName = tokens.last()
                val pkgName = cleanProcessName(rawName)

                var cpuVal = 0.0
                if (cpuIdx != -1 && cpuIdx < tokens.size) {
                    cpuVal = tokens[cpuIdx].removeSuffix("%").toDoubleOrNull() ?: 0.0
                } else {
                    cpuVal = tokens.firstOrNull { it.contains(".") && it.toDoubleOrNull() != null }?.toDoubleOrNull() ?: 0.0
                }
                cpuVal = Math.round(cpuVal * 10.0) / 10.0

                var ramMb = 0.0
                if (resIdx != -1 && resIdx < tokens.size) {
                    val resStr = tokens[resIdx].uppercase()
                    ramMb = when {
                        resStr.endsWith("G") -> (resStr.removeSuffix("G").toDoubleOrNull() ?: 0.0) * 1024.0
                        resStr.endsWith("M") -> resStr.removeSuffix("M").toDoubleOrNull() ?: 0.0
                        resStr.endsWith("K") -> (resStr.removeSuffix("K").toDoubleOrNull() ?: 0.0) / 1024.0
                        else -> (resStr.toDoubleOrNull() ?: 0.0) / 1024.0
                    }
                }
                ramMb = Math.round(ramMb * 10.0) / 10.0

                if (isValidProcess(pkgName, pid)) {
                    val meta = resolveAppMetadata(pkgName)
                    val key = meta.realPackageName
                    val absDischarge = Math.abs(totalDischargeMa)
                    val estimatedMa = if (absDischarge > 50 && cpuVal > 0) {
                        Math.round(((cpuVal / 100.0) * absDischarge) * 10.0) / 10.0
                    } else 0.0

                    outMap[key] = AppProcessInfo(
                        pid = pid,
                        packageName = key,
                        appName = meta.appName,
                        cpuPercent = cpuVal,
                        ramRssMb = if (ramMb > 0) ramMb else 30.0,
                        estimatedDrainMa = estimatedMa,
                        isSystemApp = meta.isSystem,
                        appIcon = meta.iconBitmap
                    )
                }
            }
        }
    }

    private fun cleanProcessName(raw: String): String {
        var name = raw.trim()
        if (name.startsWith("[") && name.endsWith("]")) return ""
        if (name.contains("/")) name = name.substringAfterLast("/")
        if (name.contains(":")) name = name.substringBefore(":")
        return name
    }

    private fun isValidProcess(pkgName: String, pid: Int): Boolean {
        if (pkgName.isBlank() || pkgName == "0" || pid <= 2) return false
        if (pkgName.startsWith("kworker") || pkgName.startsWith("ksoftirqd") || pkgName.startsWith("migration/")) return false
        return true
    }

    private fun getInstalledAppsList(): List<ApplicationInfo> {
        if (allInstalledApps.isEmpty()) {
            try {
                allInstalledApps = packageManager.getInstalledApplications(0)
            } catch (_: Exception) {}
        }
        return allInstalledApps
    }

    private fun resolveAppMetadata(processName: String): AppMetadata {
        return metadataCache.getOrPut(processName) {
            val installedList = getInstalledAppsList()

            // 1. Попытка прямого поиска пакета в PackageManager
            try {
                val appInfo = packageManager.getApplicationInfo(processName, 0)
                val label = packageManager.getApplicationLabel(appInfo).toString()
                val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val iconDrawable = appInfo.loadIcon(packageManager) ?: packageManager.getApplicationIcon(appInfo)
                val iconBitmap = renderDrawableToBitmap(iconDrawable)

                return@getOrPut AppMetadata(
                    realPackageName = processName,
                    appName = if (label.isNotBlank()) label else processName,
                    isSystem = isSystem,
                    iconBitmap = iconBitmap
                )
            } catch (_: Exception) {}

            // 2. Попытка найти по префиксу или частичному совпадению
            val matchedApp = installedList.firstOrNull {
                it.packageName.startsWith(processName) || processName.startsWith(it.packageName)
            }
            if (matchedApp != null) {
                try {
                    val label = packageManager.getApplicationLabel(matchedApp).toString()
                    val isSystem = (matchedApp.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                    val iconDrawable = matchedApp.loadIcon(packageManager) ?: packageManager.getApplicationIcon(matchedApp)
                    val iconBitmap = renderDrawableToBitmap(iconDrawable)

                    return@getOrPut AppMetadata(
                        realPackageName = matchedApp.packageName,
                        appName = if (label.isNotBlank()) label else matchedApp.packageName,
                        isSystem = isSystem,
                        iconBitmap = iconBitmap
                    )
                } catch (_: Exception) {}
            }

            val friendlyName = when {
                processName == "system_server" -> "Система Android (System Server)"
                processName == "surfaceflinger" -> "SurfaceFlinger (Графика дисплея)"
                processName == "audioserver" -> "Аудиосистема"
                processName == "cameraserver" -> "Служба камеры"
                processName == "adbd" -> "Отладка по USB (ADB)"
                processName == "magisk" || processName == "su" -> "Magisk Root Менеджер"
                processName.contains("zteanaliz") -> "ZTEanaliz Монитор"
                processName.contains("nubia") || processName.contains("zte") -> "Службы RedMagic"
                else -> processName
            }

            val isSys = !processName.contains(".") ||
                    processName.startsWith("vendor.") ||
                    processName.startsWith("media.") ||
                    processName.startsWith("android") ||
                    processName.startsWith("com.android.") ||
                    processName.startsWith("com.google.android.") ||
                    processName.startsWith("cn.nubia.") ||
                    processName.startsWith("com.qualcomm.") ||
                    processName.startsWith("qccsyshal") ||
                    processName.startsWith("sensors.") ||
                    processName.startsWith("org.codeaurora") ||
                    processName.contains("service") ||
                    processName.contains("hal") ||
                    matchedApp == null ||
                    ((matchedApp.flags and ApplicationInfo.FLAG_SYSTEM) != 0)

            AppMetadata(
                realPackageName = processName,
                appName = friendlyName,
                isSystem = isSys,
                iconBitmap = null
            )
        }
    }

    private fun renderDrawableToBitmap(drawable: Drawable): ImageBitmap? {
        return try {
            val size = 128
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bitmap.asImageBitmap()
        } catch (e: Exception) {
            null
        }
    }
}
