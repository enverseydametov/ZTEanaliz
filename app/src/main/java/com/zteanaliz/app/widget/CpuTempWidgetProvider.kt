package com.zteanaliz.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.widget.RemoteViews
import com.zteanaliz.app.MainActivity
import com.zteanaliz.app.R

class CpuTempWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        private const val WINDOW_MS = 5 * 60 * 1000L
        private val history = ArrayDeque<Pair<Long, Float>>()

        @Synchronized
        fun updateWithTemp(context: Context, cpuTemp: Float) {
            if (cpuTemp <= 0f) return
            val now = System.currentTimeMillis()
            history.addLast(now to cpuTemp)
            val cutoff = now - WINDOW_MS
            while (history.isNotEmpty() && history.first().first < cutoff) {
                history.removeFirst()
            }

            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, CpuTempWidgetProvider::class.java)
            )
            if (ids.isNotEmpty()) {
                for (id in ids) {
                    updateWidget(context, manager, id)
                }
            }
        }

        @Synchronized
        private fun getSnapshot(): List<Pair<Long, Float>> {
            val cutoff = System.currentTimeMillis() - WINDOW_MS
            while (history.isNotEmpty() && history.first().first < cutoff) {
                history.removeFirst()
            }
            return history.toList()
        }

        private fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val points = getSnapshot()
            val currentTemp = points.lastOrNull()?.second
            val bitmap = renderWidgetBitmap(points, currentTemp)

            val views = RemoteViews(context.packageName, R.layout.widget_cpu_temp)
            views.setImageViewBitmap(R.id.widget_cpu_image, bitmap)

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_cpu_image, pendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun renderWidgetBitmap(
            points: List<Pair<Long, Float>>,
            currentTemp: Float?
        ): Bitmap {
            val size = 220
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            // Фон с закругленными углами
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(230, 18, 22, 30)
            }
            canvas.drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), 32f, 32f, bgPaint)

            val accentColor = when {
                currentTemp == null -> Color.rgb(120, 180, 255)
                currentTemp >= 70f -> Color.rgb(255, 82, 82)
                currentTemp >= 50f -> Color.rgb(255, 171, 64)
                else -> Color.rgb(76, 217, 100)
            }

            // Заголовок "CPU 5м"
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(180, 200, 210, 225)
                textSize = 24f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("CPU 5м", size / 2f, 36f, labelPaint)

            // Текущая температура
            val tempText = if (currentTemp != null) "${currentTemp.toInt()}°C" else "--°C"
            val tempPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor
                textSize = 54f
                isFakeBoldText = true
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(tempText, size / 2f, 94f, tempPaint)

            // Область графика в нижней части
            val left = 16f
            val right = size - 16f
            val top = 116f
            val bottom = size - 18f

            if (points.size >= 2) {
                val minT = (points.minOf { it.second } - 2f).coerceAtLeast(0f)
                val maxT = (points.maxOf { it.second } + 2f).coerceAtLeast(minT + 5f)
                val now = System.currentTimeMillis()
                val startMs = now - WINDOW_MS

                val linePath = Path()
                val fillPath = Path()

                points.forEachIndexed { index, (ts, temp) ->
                    val xRatio = ((ts - startMs).toFloat() / WINDOW_MS).coerceIn(0f, 1f)
                    val yRatio = ((temp - minT) / (maxT - minT)).coerceIn(0f, 1f)
                    val x = left + xRatio * (right - left)
                    val y = bottom - yRatio * (bottom - top)

                    if (index == 0) {
                        linePath.moveTo(x, y)
                        fillPath.moveTo(x, bottom)
                        fillPath.lineTo(x, y)
                    } else {
                        linePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                    if (index == points.lastIndex) {
                        fillPath.lineTo(x, bottom)
                        fillPath.close()
                    }
                }

                val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    shader = LinearGradient(
                        0f, top, 0f, bottom,
                        Color.argb(110, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)),
                        Color.argb(10, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawPath(fillPath, fillPaint)

                val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 4.5f
                    color = accentColor
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                canvas.drawPath(linePath, linePaint)
            } else {
                val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(120, 180, 190, 200)
                    textSize = 20f
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText("Сбор данных", size / 2f, (top + bottom) / 2f + 6f, hintPaint)
            }

            return bitmap
        }
    }
}
