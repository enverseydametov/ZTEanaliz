package com.zteanaliz.app.service

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.zteanaliz.app.data.model.SensorType
import com.zteanaliz.app.data.repository.MonitorRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class OverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var params: WindowManager.LayoutParams? = null

    private lateinit var tvBattInfo: TextView
    private lateinit var tvCpuInfo: TextView
    private lateinit var tvPowerInfo: TextView

    private val serviceScope = CoroutineScope(Dispatchers.Main + Job())
    private var job: Job? = null
    private lateinit var repository: MonitorRepository

    companion object {
        var isOverlayRunning: Boolean = false
            private set

        fun startOverlay(context: Context) {
            val intent = Intent(context, OverlayService::class.java)
            context.startService(intent)
        }

        fun stopOverlay(context: Context) {
            val intent = Intent(context, OverlayService::class.java)
            context.stopService(intent)
        }
    }

    override fun onCreate() {
        super.onCreate()
        repository = MonitorRepository.getInstance(this)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        createOverlayView()
        isOverlayRunning = true
        startObserving()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createOverlayView() {
        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 50
            y = 150
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#D90B0E14"))
            setPadding(24, 16, 24, 16)
            elevation = 16f
        }

        // Заголовок
        val tvHeader = TextView(this).apply {
            text = "REDMAGIC HUD"
            setTextColor(Color.parseColor("#00E5FF"))
            textSize = 10f
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.1f
        }
        container.addView(tvHeader)

        tvBattInfo = TextView(this).apply {
            setTextColor(Color.parseColor("#FFFFFF"))
            textSize = 12f
            text = "АКБ: --% • --°C"
        }
        container.addView(tvBattInfo)

        tvCpuInfo = TextView(this).apply {
            setTextColor(Color.parseColor("#FF5252"))
            textSize = 12f
            text = "CPU: --°C"
        }
        container.addView(tvCpuInfo)

        tvPowerInfo = TextView(this).apply {
            setTextColor(Color.parseColor("#69F0AE"))
            textSize = 12f
            text = "Разряд: -- мА (-- Вт)"
        }
        container.addView(tvPowerInfo)

        // Обработка перетаскивания (Drag and Drop)
        container.setOnTouchListener(object : View.OnTouchListener {
            private var initialX = 0
            private var initialY = 0
            private var initialTouchX = 0f
            private var initialTouchY = 0f

            override fun onTouch(v: View?, event: MotionEvent?): Boolean {
                if (event == null || params == null) return false
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = params!!.x
                        initialY = params!!.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        params!!.x = initialX + (event.rawX - initialTouchX).toInt()
                        params!!.y = initialY + (event.rawY - initialTouchY).toInt()
                        windowManager?.updateViewLayout(overlayView, params)
                        return true
                    }
                }
                return false
            }
        })

        overlayView = container
        windowManager?.addView(overlayView, params)
    }

    private fun startObserving() {
        job = serviceScope.launch {
            repository.batteryMetrics.collectLatest { batt ->
                val thermals = repository.thermalSensors.value
                val cpuMax = thermals.filter { it.type == SensorType.CPU }.maxOfOrNull { it.temperature }
                    ?: batt.temperatureCelsius

                tvBattInfo.text = "АКБ: ${batt.levelPercentage}% • ${batt.temperatureCelsius}°C"
                tvCpuInfo.text = "CPU: ${cpuMax}°C"

                val sign = if (batt.currentNowMa > 0) "+" else ""
                tvPowerInfo.text = "$sign${batt.currentNowMa.toInt()} мА • ${batt.powerWatts} Вт"

                if (batt.temperatureCelsius > 44.0 || cpuMax > 75.0) {
                    tvCpuInfo.setTextColor(Color.parseColor("#FF1744"))
                } else {
                    tvCpuInfo.setTextColor(Color.parseColor("#FF5252"))
                }
            }
        }
    }

    override fun onDestroy() {
        job?.cancel()
        isOverlayRunning = false
        if (overlayView != null) {
            windowManager?.removeView(overlayView)
            overlayView = null
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
