package com.novabubble

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("nova_bubble", MODE_PRIVATE) }
    private lateinit var status: TextView
    private lateinit var captureStatus: TextView
    private var analysisReceiverRegistered = false
    private val analysisReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != ScreenCaptureService.ACTION_ANALYSIS_UPDATE) return
            val message = intent.getStringExtra(ScreenCaptureService.EXTRA_ANALYSIS_MESSAGE).orEmpty()
            val motion = intent.getIntExtra(ScreenCaptureService.EXTRA_MOTION_PERCENT, 0)
            val center = intent.getIntExtra(ScreenCaptureService.EXTRA_CENTER_MOTION_PERCENT, 0)
            val bar = intent.getBooleanExtra(ScreenCaptureService.EXTRA_POSSIBLE_BAR, false)
            val barWidth = intent.getIntExtra(ScreenCaptureService.EXTRA_BAR_WIDTH_PERCENT, 0)
            val progressColor = intent.getIntExtra(ScreenCaptureService.EXTRA_PROGRESS_COLOR_PERCENT, 0)
            if (::captureStatus.isInitialized) {
                captureStatus.text = "$message\\nMovimento geral: $motion% | centro: $center%\\nPossível barra: ${if (bar) "sim" else "não"} | largura candidata: $barWidth% | pixels verdes: $progressColor%"
            }
        }
    }
    private lateinit var macroList: TextView
    private lateinit var xInput: EditText
    private lateinit var yInput: EditText
    private lateinit var delayInput: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val scroll = ScrollView(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(28), dp(20), dp(28))
            setBackgroundColor(Color.rgb(14, 19, 35))
            fitsSystemWindows = true
        }
        scroll.addView(root)
        setContentView(scroll)

        root.addView(label("NOVA BUBBLE", 27f, Color.WHITE, true))
        root.addView(label("Controle flutuante e macros", 15f, Color.LTGRAY))
        status = label("", 14f, Color.rgb(150, 210, 255))
        root.addView(status, params(16))

        root.addView(button("1. Permitir sobreposição") {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + packageName)))
            } else toast("Permissão de sobreposição já ativa.")
        }, params(12))

        root.addView(button("2. Ativar Acessibilidade") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }, params(8))

        root.addView(button("Iniciar bolha") {
            if (!Settings.canDrawOverlays(this)) {
                toast("Conceda primeiro a permissão de sobreposição.")
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + packageName)))
            } else {
                val i = Intent(this, BubbleService::class.java).setAction(BubbleService.ACTION_START)
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
                toast("Solicitação para iniciar a bolha enviada.")
            }
        }, params(16))

        root.addView(button("Parar bolha") {
            startService(Intent(this, BubbleService::class.java).setAction(BubbleService.ACTION_STOP))
        }, params(8))

        root.addView(label("CAPTURA VISUAL", 18f, Color.WHITE, true), params(24))
        root.addView(label("Permita a captura para preparar o reconhecimento visual. A imagem fica somente na memória do aparelho e não é enviada.", 13f, Color.LTGRAY), params(4))
        root.addView(button("Iniciar captura da tela") {
            val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            @Suppress("DEPRECATION")
            startActivityForResult(manager.createScreenCaptureIntent(), REQUEST_SCREEN_CAPTURE)
        }, params(10))
        root.addView(button("Parar captura da tela") {
            startService(Intent(this, ScreenCaptureService::class.java).setAction(ScreenCaptureService.ACTION_STOP))
        }, params(8))
        captureStatus = label("Análise visual: aguardando captura.", 13f, Color.rgb(150, 210, 255))
        root.addView(captureStatus, params(8))

        root.addView(label("PERFIL FISCH", 18f, Color.WHITE, true), params(26))
        root.addView(label("Preferências inspiradas nas opções públicas do Asphalt Launcher. Nesta versão, elas ficam salvas; o reconhecimento do minigame será implementado em uma etapa separada.", 13f, Color.LTGRAY))
        addSwitch(root, "Auto shake", "auto_shake", true)
        addSwitch(root, "Auto reel", "auto_reel", true)
        addSwitch(root, "Auto cast", "auto_cast", true)
        addSwitch(root, "Modo câmera", "camera_mode", false)
        addSwitch(root, "Equipar vara automaticamente", "auto_equip_rod", false)
        addSwitch(root, "Ignorar minigames", "ignore_minigames", false)
        addSwitch(root, "Detectar vara automaticamente", "auto_detect_rod", true)
        addSwitch(root, "Tempo de arremesso manual", "manual_cast_timing", false)

        root.addView(label("EDITOR DE MACROS", 18f, Color.WHITE, true), params(26))
        root.addView(label("Cadastre coordenadas X/Y da tela e o intervalo entre toques.", 13f, Color.LTGRAY))
        xInput = field("Coordenada X", "500")
        yInput = field("Coordenada Y", "900")
        delayInput = field("Intervalo após o toque (ms)", "500")
        root.addView(xInput, params(10))
        root.addView(yInput, params(8))
        root.addView(delayInput, params(8))

        root.addView(button("Adicionar toque à macro") {
            val x = xInput.text.toString().toIntOrNull()
            val y = yInput.text.toString().toIntOrNull()
            val delay = delayInput.text.toString().toLongOrNull()
            if (x == null || y == null || delay == null || x < 0 || y < 0 || delay < 0) {
                toast("Informe X, Y e intervalo válidos.")
            } else {
                val old = prefs.getString("steps", "").orEmpty()
                val entry = x.toString() + "," + y.toString() + "," + delay.toString()
                prefs.edit().putString("steps", listOf(old, entry).filter { it.isNotBlank() }.joinToString(";")).apply()
                refreshMacroList()
                toast("Toque adicionado.")
            }
        }, params(12))

        macroList = label("", 13f, Color.LTGRAY)
        root.addView(macroList, params(10))
        refreshMacroList()

        root.addView(button("Reproduzir macro") {
            if (!isAccessibilityEnabled()) {
                toast("Ative Nova Bubble nas configurações de Acessibilidade.")
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            } else {
                val steps = parseSteps()
                val service = TapAccessibilityService.instance
                if (steps.isEmpty()) toast("Adicione pelo menos um toque.")
                else if (service == null) toast("O serviço ainda não conectou. Desative e ative novamente.")
                else { service.playMacro(steps); toast("Reprodução iniciada.") }
            }
        }, params(14))

        root.addView(button("Apagar macro") {
            prefs.edit().remove("steps").apply()
            refreshMacroList()
            toast("Macro apagada.")
        }, params(8))

        root.addView(label("A reprodução exige ativação manual do serviço de Acessibilidade. Alguns jogos podem proibir automação.", 12f, Color.GRAY), params(22))
    }

    @Deprecated("Deprecated in Android, retained for compatibility with the screen-capture consent flow")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_SCREEN_CAPTURE) return
        if (resultCode != RESULT_OK || data == null) {
            toast("Captura não autorizada.")
            return
        }
        val serviceIntent = Intent(this, ScreenCaptureService::class.java).apply {
            action = ScreenCaptureService.ACTION_START
            putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, resultCode)
            putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, data)
        }
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(serviceIntent) else startService(serviceIntent)
        toast("Permissão recebida. Iniciando captura local.")
    }

    private fun parseSteps(): List<TapStep> = prefs.getString("steps", "").orEmpty().split(";").mapNotNull { item ->
        val p = item.split(",")
        if (p.size != 3) null else {
            val x = p[0].toFloatOrNull()
            val y = p[1].toFloatOrNull()
            val d = p[2].toLongOrNull()
            if (x == null || y == null || d == null) null else TapStep(x, y, d)
        }
    }

    private fun addSwitch(root: LinearLayout, title: String, key: String, defaultValue: Boolean) {
        val control = Switch(this).apply {
            text = title
            textSize = 15f
            setTextColor(Color.WHITE)
            isChecked = prefs.getBoolean(key, defaultValue)
            setPadding(dp(4), dp(8), dp(4), dp(8))
            setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean(key, checked).apply() }
        }
        root.addView(control, params(2))
    }

    private fun isAccessibilityEnabled(): Boolean {
        val expected = ComponentName(this, TapAccessibilityService::class.java).flattenToString()
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
        return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
    }

    private fun refreshStatus() {
        val overlay = if (Settings.canDrawOverlays(this)) "Autorizada" else "Pendente"
        val access = if (isAccessibilityEnabled()) "Ativa" else "Pendente"
        status.text = "Sobreposição: " + overlay + "\nAcessibilidade: " + access
    }

    private fun refreshMacroList() {
        if (!::macroList.isInitialized) return
        val steps = prefs.getString("steps", "").orEmpty().split(";").filter { it.isNotBlank() }
        macroList.text = if (steps.isEmpty()) "Nenhum toque cadastrado." else
            "Toques cadastrados (" + steps.size + "):\n" +
                steps.mapIndexed { index, value -> (index + 1).toString() + ". " + value }.joinToString("\n")
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized) refreshStatus()
        if (!analysisReceiverRegistered) {
            val filter = IntentFilter(ScreenCaptureService.ACTION_ANALYSIS_UPDATE)
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(analysisReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            else {
                @Suppress("DEPRECATION")
                registerReceiver(analysisReceiver, filter)
            }
            analysisReceiverRegistered = true
        }
    }

    override fun onPause() {
        if (analysisReceiverRegistered) {
            unregisterReceiver(analysisReceiver)
            analysisReceiverRegistered = false
        }
        super.onPause()
    }

    private fun field(hintValue: String, value: String) = EditText(this).apply {
        hint = hintValue
        setHintTextColor(Color.GRAY)
        setTextColor(Color.WHITE)
        setSingleLine(true)
        setText(value)
        setPadding(dp(12), dp(10), dp(12), dp(10))
        setBackgroundColor(Color.rgb(34, 42, 63))
    }

    private fun label(value: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
    }

    private fun button(value: String, action: () -> Unit) = Button(this).apply {
        text = value
        isAllCaps = false
        setOnClickListener { action() }
    }

    private fun params(top: Int) = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = dp(top) }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun toast(value: String) = Toast.makeText(this, value, Toast.LENGTH_SHORT).show()

    companion object { private const val REQUEST_SCREEN_CAPTURE = 4201 }
}
