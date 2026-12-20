package com.novabubble

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class BubbleService : Service() {
    private lateinit var manager: WindowManager
    private var dock: LinearLayout? = null
    private var expanded = false
    private var initialX = 0
    private var initialY = 0
    private var touchX = 0f
    private var touchY = 0f
    private val prefs by lazy { getSharedPreferences("nova_bubble", MODE_PRIVATE) }

    override fun onCreate() {
        super.onCreate()
        manager = getSystemService(WINDOW_SERVICE) as WindowManager
        createChannel()
        val notification = makeNotification()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else startForeground(NOTIFICATION_ID, notification)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                TapAccessibilityService.instance?.stopMacro()
                removeDock()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START, null -> showDock()
        }
        return START_STICKY
    }

    private fun showDock() {
        if (dock != null) return
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = rounded(Color.rgb(19, 27, 48), 22)
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }
        val header = TextView(this).apply {
            text = "N"
            textSize = 21f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = rounded(Color.rgb(73, 112, 255), 18)
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
        }
        header.setOnTouchListener { _, event ->
            val p = container.layoutParams as WindowManager.LayoutParams
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = p.x; initialY = p.y
                    touchX = event.rawX; touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    p.x = initialX + (event.rawX - touchX).toInt()
                    p.y = initialY + (event.rawY - touchY).toInt()
                    try { manager.updateViewLayout(container, p) } catch (_: Exception) {}
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val moved = kotlin.math.abs(event.rawX - touchX) > dp(8) ||
                        kotlin.math.abs(event.rawY - touchY) > dp(8)
                    if (!moved) togglePanel(container)
                    true
                }
                else -> false
            }
        }
        container.addView(header)
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(0, dp(6), 0, 0)
        }
        panel.addView(actionButton("▶  Iniciar", Color.rgb(37, 150, 105)) { startMacro() })
        panel.addView(actionButton("■  Parar", Color.rgb(176, 65, 76)) {
            TapAccessibilityService.instance?.stopMacro()
            toast("Automação interrompida.")
        })
        panel.addView(actionButton("Vara", Color.rgb(48, 61, 88)) { openApp() })
        panel.addView(actionButton("Config.", Color.rgb(48, 61, 88)) { openApp() })
        panel.addView(actionButton("Fechar", Color.rgb(75, 79, 92)) {
            TapAccessibilityService.instance?.stopMacro()
            stopSelf()
        })
        container.addView(panel)
        container.tag = panel

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(18); y = dp(180)
        }
        try { manager.addView(container, params); dock = container }
        catch (_: Exception) { stopSelf() }
    }

    private fun togglePanel(container: LinearLayout) {
        val panel = container.tag as? View ?: return
        expanded = !expanded
        panel.visibility = if (expanded) View.VISIBLE else View.GONE
    }

    private fun actionButton(title: String, color: Int, action: () -> Unit) = TextView(this).apply {
        text = title
        textSize = 13f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER
        background = rounded(color, 13)
        setPadding(dp(10), dp(10), dp(10), dp(10))
        layoutParams = LinearLayout.LayoutParams(dp(112), dp(42)).apply { topMargin = dp(5) }
        setOnClickListener { action() }
    }

    private fun startMacro() {
        val service = TapAccessibilityService.instance
        if (service == null) {
            toast("Ative Nova Bubble nas configurações de Acessibilidade.")
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        val steps = prefs.getString("steps", "").orEmpty().split(";").mapNotNull { item ->
            val parts = item.split(",")
            if (parts.size != 3) null else {
                val x = parts[0].toFloatOrNull()
                val y = parts[1].toFloatOrNull()
                val delay = parts[2].toLongOrNull()
                if (x == null || y == null || delay == null) null else TapStep(x, y, delay)
            }
        }
        if (steps.isEmpty()) {
            toast("Cadastre uma macro nas configurações primeiro.")
            openApp()
        } else {
            service.playMacro(steps)
            toast("Macro iniciada.")
        }
    }

    private fun openApp() {
        startActivity(Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        })
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun removeDock() {
        dock?.let { try { manager.removeView(it) } catch (_: Exception) {} }
        dock = null
        expanded = false
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL_ID, "Nova Bubble", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun makeNotification(): Notification {
        val pending = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0)
        )
        return if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Nova Bubble ativo")
            .setContentText("Use o painel flutuante para controlar as macros.")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentIntent(pending).setOngoing(true).build()
        else {
            @Suppress("DEPRECATION")
            Notification.Builder(this).setContentTitle("Nova Bubble ativo")
                .setContentText("Use o painel flutuante para controlar as macros.")
                .setSmallIcon(android.R.drawable.ic_menu_view)
                .setContentIntent(pending).setOngoing(true).build()
        }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    override fun onDestroy() {
        TapAccessibilityService.instance?.stopMacro()
        removeDock()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.novabubble.action.START"
        const val ACTION_STOP = "com.novabubble.action.STOP"
        private const val CHANNEL_ID = "nova_bubble_controls"
        private const val NOTIFICATION_ID = 101
    }
}
