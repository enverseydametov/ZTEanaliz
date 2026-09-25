package com.zteanaliz.app.data.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import com.zteanaliz.app.data.battery.BatterySessionReport
import com.zteanaliz.app.data.model.BatteryMetrics
import com.zteanaliz.app.data.model.CpuMetrics
import com.zteanaliz.app.data.model.ThermalSensor
import com.zteanaliz.app.data.repository.HistoryPoint
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object LogExporter {

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
    private val fileDateFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())

    /**
     * Экспорт истории точек мониторинга в формате CSV
     */
    fun exportToCsv(
        context: Context,
        history: List<HistoryPoint>
    ): File? {
        return try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val nowStr = fileDateFormat.format(Date())
            val file = File(exportDir, "zteanaliz_log_$nowStr.csv")

            file.bufferedWriter().use { writer ->
                // Заголовок CSV
                writer.write("Timestamp,Time,BatteryTemp_C,CpuMaxTemp_C,Current_mA,Power_W,BatteryLevel_%\n")

                history.forEach { point ->
                    val timeStr = dateFormat.format(Date(point.timestamp))
                    writer.write("${point.timestamp},\"$timeStr\",${point.batteryTemp},${point.cpuMaxTemp},${point.currentMa},${point.powerWatts},${point.batteryPct}\n")
                }
            }
            file
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Экспорт полного сводного диагностического отчета в текстовом виде (.txt)
     */
    fun exportToTextReport(
        context: Context,
        battery: BatteryMetrics,
        cpu: CpuMetrics,
        thermals: List<ThermalSensor>,
        history: List<HistoryPoint>,
        sessionReport: BatterySessionReport?
    ): File? {
        return try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val nowStr = fileDateFormat.format(Date())
            val file = File(exportDir, "zteanaliz_report_$nowStr.txt")

            file.bufferedWriter().use { writer ->
                writer.write("====================================================\n")
                writer.write("           ОТЧЕТ ДИАГНОСТИКИ ZTEANALIZ             \n")
                writer.write("====================================================\n")
                writer.write("Дата: ${dateFormat.format(Date())}\n")
                writer.write("Устройство: ${Build.MANUFACTURER.uppercase()} ${Build.MODEL} (${Build.DEVICE})\n")
                writer.write("Платформа: Snapdragon 8 Gen 1 (SM8450)\n")
                writer.write("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\n\n")

                writer.write("--- 1. СОСТОЯНИЕ АККУМУЛЯТОРА ---\n")
                writer.write("Уровень заряда: ${battery.levelPercentage}%\n")
                writer.write("Статус: ${if (battery.isCharging) "Зарядка (${battery.chargeType})" else "Разрядка"}\n")
                writer.write("Сила тока: ${battery.currentNowMa} мА\n")
                writer.write("Напряжение: ${battery.voltageMv.toInt()} мВ\n")
                writer.write("Мощность: ${battery.powerWatts} Вт\n")
                writer.write("Температура АКБ: ${battery.temperatureCelsius}°C\n")
                writer.write("Здоровье батареи: ${battery.health}\n")
                writer.write("Проектная емкость: ${battery.capacityMah.toInt()} мАч\n")
                if (battery.dischargeRatePerHour > 0) {
                    writer.write("Скорость разряда: ${battery.dischargeRatePerHour}% / ч\n")
                }
                writer.write("\n")

                writer.write("--- 2. ПРОЦЕССОР И ЧАСТОТЫ ЯДЕР ---\n")
                writer.write("Общая загрузка CPU: ${cpu.overallUsagePercent.toInt()}%\n")
                cpu.cores.forEach { core ->
                    val freqMhz = core.currentFreqKhz / 1000
                    val maxMhz = core.maxFreqKhz / 1000
                    writer.write("Ядро #${core.coreIndex} [${core.clusterType}]: $freqMhz МГц / $maxMhz МГц\n")
                }
                writer.write("\n")

                val gpuSensor = thermals.firstOrNull { it.type == com.zteanaliz.app.data.model.SensorType.GPU }
                if (gpuSensor != null) {
                    writer.write("--- 2.1. ГРАФИЧЕСКИЙ ПРОЦЕССОР (GPU) ---\n")
                    writer.write("Модель: Qualcomm Adreno 730\n")
                    writer.write("Температура GPU: ${gpuSensor.temperature}°C\n\n")
                }

                writer.write("--- 3. ТЕРМАЛЬНЫЕ ДАТЧИКИ ---\n")
                thermals.forEach { sensor ->
                    writer.write("${sensor.name} (${sensor.type}): ${sensor.temperature}°C\n")
                }
                writer.write("\n")

                if (sessionReport != null && sessionReport.topApps.isNotEmpty()) {
                    writer.write("--- 4. РАСХОД БАТАРЕИ ПО ПРИЛОЖЕНИЯМ ЗА СЕССИЮ ---\n")
                    writer.write("Общий разряд за сессию: -${sessionReport.totalDrainPercent}% (${sessionReport.totalDrainMah.toInt()} мАч)\n")
                    sessionReport.topApps.forEachIndexed { idx, app ->
                        writer.write("${idx + 1}. ${app.appName} (${app.packageName}): ${String.format("%.1f", app.drainPercent)}% (${app.drainMah.toInt()} мАч)\n")
                    }
                    writer.write("\n")
                }

                if (history.isNotEmpty()) {
                    val minCpu = history.minOfOrNull { it.cpuMaxTemp } ?: 0.0
                    val maxCpu = history.maxOfOrNull { it.cpuMaxTemp } ?: 0.0
                    val avgCpu = history.map { it.cpuMaxTemp }.average()

                    val minBatt = history.minOfOrNull { it.batteryTemp } ?: 0.0
                    val maxBatt = history.maxOfOrNull { it.batteryTemp } ?: 0.0
                    val avgBatt = history.map { it.batteryTemp }.average()

                    writer.write("--- 5. СТАТИСТИКА ЗА ПЕРИОД МОНИТОРИНГА (${history.size} точек) ---\n")
                    writer.write("CPU Temp: Мин = ${minCpu.toInt()}°C | Макс = ${maxCpu.toInt()}°C | Средн = ${String.format("%.1f", avgCpu)}°C\n")
                    writer.write("АКБ Temp: Мин = ${minBatt.toInt()}°C | Макс = ${maxBatt.toInt()}°C | Средн = ${String.format("%.1f", avgBatt)}°C\n")
                }

                writer.write("\n====================================================\n")
                writer.write("Сгенерировано приложением ZTEanaliz для RedMagic 7\n")
            }
            file
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Вызов системного диалога "Поделиться" для отправки созданного файла
     */
    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        try {
            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, chooserTitle)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
