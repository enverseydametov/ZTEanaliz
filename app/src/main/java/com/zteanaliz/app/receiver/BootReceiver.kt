package com.zteanaliz.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.zteanaliz.app.service.MonitorForegroundService

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action
        Log.d("BootReceiver", "Получен системный бродкаст автозагрузки: $action")

        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == "android.intent.action.QUICKBOOT_POWERON" ||
            action == "com.htc.intent.action.QUICKBOOT_POWERON" ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == Intent.ACTION_LOCKED_BOOT_COMPLETED
        ) {
            try {
                MonitorForegroundService.startService(context)
                Log.d("BootReceiver", "MonitorForegroundService успешно запущен при старте телефона")
            } catch (e: Exception) {
                Log.e("BootReceiver", "Ошибка запуска сервиса при старте: ${e.message}")
            }
        }
    }
}
