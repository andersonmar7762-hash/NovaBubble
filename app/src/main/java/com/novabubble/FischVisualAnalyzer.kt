package com.novabubble

import android.graphics.Bitmap
import kotlin.math.abs
import kotlin.math.max

/**
 * Triagem visual local inspirada nas referências do minigame Fisch.
 * Procura movimento e uma possível faixa horizontal clara na metade inferior.
 * Não é ainda um classificador definitivo do minigame nem identifica o peixe.
 */
class FischVisualAnalyzer {
    data class Result(
        val message: String,
        val motionPercent: Int,
        val centerMotionPercent: Int,
        val possibleBar: Boolean,
        val barWidthPercent: Int,
        val progressColorPercent: Int
    )

    private val sampleWidth = 96
    private val sampleHeight = 96
    private var previous: FloatArray? = null

    @Synchronized
    fun analyze(bitmap: Bitmap): Result {
        val current = FloatArray(sampleWidth * sampleHeight)
        val reds = IntArray(current.size)
        val greens = IntArray(current.size)
        val blues = IntArray(current.size)
        for (y in 0 until sampleHeight) {
            val sourceY = (y * bitmap.height / sampleHeight).coerceIn(0, bitmap.height - 1)
            for (x in 0 until sampleWidth) {
                val sourceX = (x * bitmap.width / sampleWidth).coerceIn(0, bitmap.width - 1)
                val color = bitmap.getPixel(sourceX, sourceY)
                val r = (color shr 16) and 0xff
                val g = (color shr 8) and 0xff
                val b = color and 0xff
                val i = y * sampleWidth + x
                reds[i] = r; greens[i] = g; blues[i] = b
                current[i] = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
            }
        }

        val old = previous
        previous = current
        var changed = 0
        var centerChanged = 0
        var centerTotal = 0
        if (old != null) {
            for (i in current.indices) {
                if (abs(current[i] - old[i]) > 0.075f) {
                    changed++
                    if (i / sampleWidth in 20..75) centerChanged++
                }
                if (i / sampleWidth in 20..75) centerTotal++
            }
        }
        val motion = if (old == null) 0 else (changed * 100 / current.size).coerceIn(0, 100)
        val centerMotion = if (old == null) 0 else
            (centerChanged * 100 / centerTotal.coerceAtLeast(1)).coerceIn(0, 100)

        // Procura uma sequência horizontal clara na zona inferior/central,
        // onde as referências mostram a interface da barra de pesca.
        var longestRun = 0
        var bestRow = -1
        for (y in 52 until 88) {
            var run = 0
            var rowLongest = 0
            for (x in 8 until 88) {
                val i = y * sampleWidth + x
                val r = reds[i]; val g = greens[i]; val b = blues[i]
                val brightNeutral = minOf(r, g, b) >= 145 &&
                    (maxOf(r, g, b) - minOf(r, g, b)) <= 75
                run = if (brightNeutral) run + 1 else 0
                rowLongest = max(rowLongest, run)
            }
            if (rowLongest > longestRun) {
                longestRun = rowLongest
                bestRow = y
            }
        }
        val barWidth = (longestRun * 100 / 80).coerceIn(0, 100)
        val possibleBar = longestRun >= 18 && bestRow >= 0

        // Verde/ciano serve apenas como pista de uma possível área de progresso.
        var progressPixels = 0
        var lowerPixels = 0
        for (y in 52 until 88) for (x in 8 until 88) {
            val i = y * sampleWidth + x
            val r = reds[i]; val g = greens[i]; val b = blues[i]
            if (g > r * 1.18 && g > b * 1.08 && g > 85) progressPixels++
            lowerPixels++
        }
        val progressColor = progressPixels * 100 / lowerPixels.coerceAtLeast(1)

        val message = when {
            possibleBar -> "Possível barra do minigame localizada — validar marcador e progresso"
            centerMotion >= 7 && motion >= 4 ->
                "Movimento na região central — verificar possível área de minigame"
            motion >= 5 -> "Movimento detectado na tela"
            else -> "Tela estável — aguardando mudanças"
        }
        return Result(message, motion, centerMotion, possibleBar, barWidth, progressColor)
    }

    @Synchronized
    fun reset() { previous = null }
}
