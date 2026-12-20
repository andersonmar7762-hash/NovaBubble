package com.novabubble

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent

data class TapStep(val x: Float, val y: Float, val delayAfterMs: Long)

class TapAccessibilityService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    @Volatile private var playing = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Esta versão não coleta nem armazena eventos da tela.
    }

    override fun onInterrupt() { stopMacro() }

    fun playMacro(steps: List<TapStep>) {
        if (steps.isEmpty() || playing) return
        playing = true
        playAt(steps, 0)
    }

    private fun playAt(steps: List<TapStep>, index: Int) {
        if (!playing) return
        if (index >= steps.size) { playing = false; return }
        val step = steps[index]
        val path = Path().apply { moveTo(step.x, step.y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 80))
            .build()
        val accepted = dispatchGesture(gesture, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                handler.postDelayed({ playAt(steps, index + 1) }, step.delayAfterMs.coerceAtLeast(0))
            }
            override fun onCancelled(gestureDescription: GestureDescription?) { playing = false }
        }, null)
        if (!accepted) playing = false
    }

    fun stopMacro() { playing = false; handler.removeCallbacksAndMessages(null) }

    override fun onDestroy() {
        stopMacro()
        if (instance === this) instance = null
        super.onDestroy()
    }

    companion object {
        @Volatile var instance: TapAccessibilityService? = null
            private set
    }
}
