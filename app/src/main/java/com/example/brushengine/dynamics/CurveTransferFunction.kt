package com.example.brushengine.dynamics

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Tabla de consulta precalculada (Look-Up Table - LUT) para evaluación O(1).
 */
class CurveLut(
    val samples: FloatArray
) {
    val size: Int get() = samples.size
    private val maxIndex: Float = (samples.size - 1).toFloat()

    fun evaluate(input: Float): Float {
        val clamped = if (input < 0f) 0f else if (input > 1f) 1f else input
        val floatIndex = clamped * maxIndex
        val i = floatIndex.toInt().coerceIn(0, samples.size - 2)
        val fraction = floatIndex - i
        val v0 = samples[i]
        val v1 = samples[i + 1]
        return v0 + (v1 - v0) * fraction
    }
}

/**
 * Función de transferencia de curva de respuesta (0.0..1.0 -> 0.0..1.0)
 * basada en Splines cúbicos de Bézier con puntos de control P1(x1, y1) y P2(x2, y2).
 * Idéntica a las curvas de presión de Clip Studio Paint / Photoshop / Krita.
 */
data class CurveTransferFunction(
    val x1: Float = 0.25f,
    val y1: Float = 0.1f,
    val x2: Float = 0.25f,
    val y2: Float = 1.0f
) {
    companion object {
        val LINEAR = CurveTransferFunction(0.25f, 0.25f, 0.75f, 0.75f)
        val EASE_IN = CurveTransferFunction(0.42f, 0.0f, 1.0f, 1.0f)
        val EASE_OUT = CurveTransferFunction(0.0f, 0.0f, 0.58f, 1.0f)
        val EASE_IN_OUT = CurveTransferFunction(0.42f, 0.0f, 0.58f, 1.0f)
        val SOFT_PRESSURE = CurveTransferFunction(0.1f, 0.5f, 0.3f, 0.9f)
        val HARD_PRESSURE = CurveTransferFunction(0.7f, 0.1f, 0.9f, 0.5f)
    }

    /**
     * Hornea la curva Bézier a una LUT para acelerar el trazado en tiempo real.
     */
    fun bakeToLut(resolution: Int = 256): CurveLut {
        val safeCount = max(16, min(1024, resolution))
        val array = FloatArray(safeCount)
        val step = 1f / (safeCount - 1)
        for (i in 0 until safeCount) {
            array[i] = evaluate(i * step)
        }
        return CurveLut(array)
    }

    /**
     * Evalúa el valor de salida Y para una entrada X en rango [0..1] mediante búsqueda binaria rápida del parámetro t.
     */
    fun evaluate(x: Float): Float {
        val clampedX = x.coerceIn(0f, 1f)
        if (clampedX <= 0f) return 0f
        if (clampedX >= 1f) return 1f

        // Búsqueda binaria del parámetro t para el eje X
        var tLow = 0f
        var tHigh = 1f
        var t = clampedX

        for (i in 0 until 8) {
            val currentX = sampleCurveX(t)
            if (abs(currentX - clampedX) < 0.001f) break
            if (currentX < clampedX) {
                tLow = t
            } else {
                tHigh = t
            }
            t = (tLow + tHigh) * 0.5f
        }

        return sampleCurveY(t).coerceIn(0f, 1f)
    }

    private fun sampleCurveX(t: Float): Float {
        val invT = 1f - t
        return 3f * invT * invT * t * x1 + 3f * invT * t * t * x2 + t * t * t
    }

    private fun sampleCurveY(t: Float): Float {
        val invT = 1f - t
        return 3f * invT * invT * t * y1 + 3f * invT * t * t * y2 + t * t * t
    }
}

