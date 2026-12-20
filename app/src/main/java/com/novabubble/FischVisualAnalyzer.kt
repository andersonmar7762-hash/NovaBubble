package com.novabubble

import android.graphics.Bitmap
import kotlin.math.abs

/**
 * Analisa amostras pequenas dos frames em memória.
 * É uma triagem genérica de movimento, não um detector treinado de Fisch.
 */
class FischVisualAnalyzer {
    data class Result(
        val message: String,
        val motionPercent: Int,
        val centerMotionPercent: Int
    )

    private val sampleWidth = 64
    private val sampleHeight = 64
    private var previous: FloatArray? = null

    @Synchronized
    fun analyze(bitmap: Bitmap): Result {
        val current = FloatArray(sampleWidth * sampleHeight)
        for (y in 0 until sampleHeight) {
            val sourceY = (y * bitmap.height / sampleHeight).coerceIn(0, bitmap.height - 1)
            for (x in 0 until sampleWidth) {
                val sourceX = (x * bitmap.width / sampleWidth).coerceIn(0, bitmap.width - 1)
                val color = bitmap.getPixel(sourceX, sourceY)
                val r = (color shr 16) and 0xff
                val g = (color shr 8) and 0xff
                val b = color and 0xff
                current[y * sampleWidth + x] = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
            }
        }

        val old = previous
        previous = current
        if (old == null) return Result("Analisando a tela…", 0, 0)

        var changed = 0
        var centerChanged = 0
        var centerTotal = 0
        for (i in current.indices) {
            val difference = abs(current[i] - old[i])
            if (difference > 0.075f) {
                changed++
                val y = i / sampleWidth
                if (y in 20..43) centerChanged++
            }
            if (i / sampleWidth in 20..43) centerTotal++
        }

        val motion = (changed * 100 / current.size).coerceIn(0, 100)
        val centerMotion = (centerChanged * 100 / centerTotal.coerceAtLeast(1)).coerceIn(0, 100)
        val message = when {
            centerMotion >= 7 && motion >= 4 ->
                "Movimento na região central — verificar possível área de minigame"
            motion >= 5 -> "Movimento detectado na tela"
            else -> "Tela estável — aguardando mudanças"
        }
        return Result(message, motion, centerMotion)
    }

    @Synchronized
    fun reset() { previous = null }
}
