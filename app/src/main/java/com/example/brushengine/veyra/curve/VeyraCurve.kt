package com.example.brushengine.veyra.curve

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Tipos de interpolación matemática para las curvas de dinámicas y respuesta.
 */
enum class VeyraCurveType {
    LINEAR,
    BEZIER,
    CATMULL_ROM,
    CUSTOM_CONTROL_POINTS
}

/**
 * Punto de control bidimensional en espacio normalizado [0.0 .. 1.0].
 */
data class VeyraCurvePoint(
    val x: Float,
    val y: Float
)

/**
 * Tabla de consulta precalculada (Lookup Table - LUT) de alta velocidad.
 * Permite evaluar respuestas de dinámicas en O(1) con interpolación lineal precisa
 * y exactamente CERO recolección de basura (0 GC allocations) durante el dibujo activo.
 */
class VeyraCurveLut(
    val samples: FloatArray
) {
    private val maxIndex = (samples.size - 1).toFloat()
    private val invMaxIndex = 1f / maxIndex

    /**
     * Evalúa la curva para un valor normalizado de entrada en rango [0.0 .. 1.0].
     */
    fun evaluate(input: Float): Float {
        val clamped = if (input < 0f) 0f else if (input > 1f) 1f else input
        val floatIndex = clamped * maxIndex
        val i = floatIndex.toInt()
        if (i >= samples.size - 1) {
            return samples[samples.size - 1]
        }
        val fraction = floatIndex - i
        val v0 = samples[i]
        val v1 = samples[i + 1]
        return v0 + (v1 - v0) * fraction
    }

    companion object {
        fun identity(sampleCount: Int = 256): VeyraCurveLut {
            val array = FloatArray(sampleCount)
            val step = 1f / (sampleCount - 1)
            for (i in 0 until sampleCount) {
                array[i] = i * step
            }
            return VeyraCurveLut(array)
        }
    }
}

/**
 * Curva de respuesta y transferencia para dinámicas de pincel.
 */
data class VeyraCurve(
    val type: VeyraCurveType = VeyraCurveType.LINEAR,
    val controlPoints: List<VeyraCurvePoint> = listOf(
        VeyraCurvePoint(0f, 0f),
        VeyraCurvePoint(1f, 1f)
    )
) {
    /**
     * Hornea la curva en una tabla de consulta (LUT) para ejecución ultrarrápida durante el trazo.
     */
    fun bakeToLut(sampleCount: Int = 256): VeyraCurveLut {
        val safeCount = max(16, min(1024, sampleCount))
        val array = FloatArray(safeCount)

        when (type) {
            VeyraCurveType.LINEAR -> {
                val p0 = controlPoints.firstOrNull() ?: VeyraCurvePoint(0f, 0f)
                val p1 = controlPoints.lastOrNull() ?: VeyraCurvePoint(1f, 1f)
                val step = 1f / (safeCount - 1)
                for (i in 0 until safeCount) {
                    val t = i * step
                    array[i] = (p0.y + (p1.y - p0.y) * t).coerceIn(0f, 1f)
                }
            }

            VeyraCurveType.BEZIER -> {
                val p1 = if (controlPoints.size > 1) controlPoints[1] else VeyraCurvePoint(0.25f, 0.1f)
                val p2 = if (controlPoints.size > 2) controlPoints[2] else VeyraCurvePoint(0.25f, 1.0f)
                val step = 1f / (safeCount - 1)
                for (i in 0 until safeCount) {
                    val targetX = i * step
                    array[i] = evaluateCubicBezierYForX(targetX, p1.x, p1.y, p2.x, p2.y)
                }
            }

            VeyraCurveType.CATMULL_ROM, VeyraCurveType.CUSTOM_CONTROL_POINTS -> {
                val sorted = controlPoints.sortedBy { it.x }
                if (sorted.size < 2) {
                    return VeyraCurveLut.identity(safeCount)
                }
                val step = 1f / (safeCount - 1)
                for (i in 0 until safeCount) {
                    val x = i * step
                    array[i] = evaluatePiecewiseInterpolation(sorted, x)
                }
            }
        }

        return VeyraCurveLut(array)
    }

    private fun evaluateCubicBezierYForX(targetX: Float, x1: Float, y1: Float, x2: Float, y2: Float): Float {
        if (targetX <= 0f) return 0f
        if (targetX >= 1f) return 1f

        var tLow = 0f
        var tHigh = 1f
        var t = targetX

        // Búsqueda binaria rápida de t (8 iteraciones garantizan precisión < 0.004)
        for (iter in 0 until 8) {
            val invT = 1f - t
            val currentX = 3f * invT * invT * t * x1 + 3f * invT * t * t * x2 + t * t * t
            if (abs(currentX - targetX) < 0.001f) break
            if (currentX < targetX) {
                tLow = t
            } else {
                tHigh = t
            }
            t = (tLow + tHigh) * 0.5f
        }

        val invT = 1f - t
        val y = 3f * invT * invT * t * y1 + 3f * invT * t * t * y2 + t * t * t
        return y.coerceIn(0f, 1f)
    }

    private fun evaluatePiecewiseInterpolation(points: List<VeyraCurvePoint>, x: Float): Float {
        if (x <= points.first().x) return points.first().y
        if (x >= points.last().x) return points.last().y

        for (i in 0 until points.size - 1) {
            val pA = points[i]
            val pB = points[i + 1]
            if (x >= pA.x && x <= pB.x) {
                val span = pB.x - pA.x
                if (span < 0.0001f) return pA.y
                val t = (x - pA.x) / span
                return (pA.y + (pB.y - pA.y) * t).coerceIn(0f, 1f)
            }
        }
        return points.last().y
    }

    companion object {
        fun linear(): VeyraCurve = VeyraCurve(
            type = VeyraCurveType.LINEAR,
            controlPoints = listOf(VeyraCurvePoint(0f, 0f), VeyraCurvePoint(1f, 1f))
        )

        fun cubicBezier(x1: Float, y1: Float, x2: Float, y2: Float): VeyraCurve = VeyraCurve(
            type = VeyraCurveType.BEZIER,
            controlPoints = listOf(
                VeyraCurvePoint(0f, 0f),
                VeyraCurvePoint(x1.coerceIn(0f, 1f), y1.coerceIn(0f, 1f)),
                VeyraCurvePoint(x2.coerceIn(0f, 1f), y2.coerceIn(0f, 1f)),
                VeyraCurvePoint(1f, 1f)
            )
        )

        fun easeIn(): VeyraCurve = cubicBezier(0.42f, 0.0f, 1.0f, 1.0f)
        fun easeOut(): VeyraCurve = cubicBezier(0.0f, 0.0f, 0.58f, 1.0f)
        fun softPressure(): VeyraCurve = cubicBezier(0.1f, 0.5f, 0.3f, 0.9f)
        fun hardPressure(): VeyraCurve = cubicBezier(0.7f, 0.1f, 0.9f, 0.5f)
    }
}
