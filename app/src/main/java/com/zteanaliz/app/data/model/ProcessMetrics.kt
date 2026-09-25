package com.zteanaliz.app.data.model

import androidx.compose.ui.graphics.ImageBitmap

data class AppProcessInfo(
    val pid: Int,
    val packageName: String,
    val appName: String,
    val cpuPercent: Double,        // Загрузка CPU в %
    val ramRssMb: Double,          // Оперативная память в МБ
    val estimatedDrainMa: Double,  // Расчетный ток потребления приложения в мА
    val isSystemApp: Boolean = false,
    val user: String = "",
    val state: String = "R",
    val appIcon: ImageBitmap? = null
)

enum class ProcessSortBy {
    CPU,
    RAM,
    BATTERY_DRAIN
}
