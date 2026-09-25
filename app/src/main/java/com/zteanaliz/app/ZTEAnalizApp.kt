package com.zteanaliz.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.topjohnwu.superuser.Shell

class ZTEAnalizApp : Application() {

    companion object {
        const val NOTIFICATION_CHANNEL_ID = "zte_analiz_monitor_channel"
        lateinit var instance: ZTEAnalizApp
            private set
    }

    override fun onCreate() {
        super.onCreate()
        instance = this

        // Настройка Shell для Root-доступа
        Shell.enableVerboseLogging = false
        Shell.setDefaultBuilder(
            Shell.Builder.create()
                .setFlags(Shell.FLAG_MOUNT_MASTER)
                .setTimeout(10)
        )

        // Асинхронно открываем root shell при старте приложения
        Shell.getShell { shell ->
            // Shell инициализирован
        }

        createNotificationChannel()

        val settings = com.zteanaliz.app.data.settings.AppSettings.getInstance(this)
        if (settings.screenOffKillerEnabled.value || settings.nightModeEnabled.value) {
            com.zteanaliz.app.service.MonitorForegroundService.startService(this)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                getString(R.string.service_notification_channel),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.service_notification_desc)
                setShowBadge(false)
            }

            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }
}
