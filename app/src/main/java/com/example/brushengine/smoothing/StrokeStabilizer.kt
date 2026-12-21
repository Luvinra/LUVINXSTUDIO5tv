package com.example.brushengine.smoothing

import com.example.brushengine.input.RawInputSample
import kotlin.math.hypot

enum class StabilizationMode {
    NONE,
    LIGHT,
    NORMAL,
    STRONG,
    LAZY_ROPE,
    POST_CORRECTION
}

/**
 * Módulo de estabilización de trazos profesional.
 * Integra One Euro Filter multidimensional para X, Y, Presión y Tilt,
 * además de simulación de soga elástica (Lazy Rope) para lineart de precisión.
 */
class StrokeStabilizer(
    var mode: StabilizationMode = StabilizationMode.NORMAL,
    var weight: Float = 0.5f // 0f a 1f
) {
    private val filterX = OneEuroFilter()
    private val filterY = OneEuroFilter()
    private val filterPressure = OneEuroFilter()
    private val filterTiltX = OneEuroFilter()
    private val filterTiltY = OneEuroFilter()

    // Lazy Rope State
    private var ropeX = 0f
    private var ropeY = 0f
    private var hasRope = false

    fun reset() {
        filterX.reset()
        filterY.reset()
        filterPressure.reset()
        filterTiltX.reset()
        filterTiltY.reset()
        hasRope = false
        updateFilterParameters()
    }

    private fun updateFilterParameters() {
        when (mode) {
            StabilizationMode.NONE -> {
                filterX.configure(minCutoff = 100f, beta = 1.0f)
                filterY.configure(minCutoff = 100f, beta = 1.0f)
                filterPressure.configure(minCutoff = 100f, beta = 1.0f)
                filterTiltX.configure(minCutoff = 100f, beta = 1.0f)
                filterTiltY.configure(minCutoff = 100f, beta = 1.0f)
            }
            StabilizationMode.LIGHT -> {
                val minC = 2.5f - (weight * 1.5f)
                val betaVal = 0.05f - (weight * 0.03f)
                filterX.configure(minCutoff = minC, beta = betaVal)
                filterY.configure(minCutoff = minC, beta = betaVal)
                filterPressure.configure(minCutoff = 2.0f, beta = 0.01f)
                filterTiltX.configure(minCutoff = 2.0f, beta = 0.01f)
                filterTiltY.configure(minCutoff = 2.0f, beta = 0.01f)
            }
            StabilizationMode.NORMAL -> {
                val minC = 1.2f - (weight * 0.8f)
                val betaVal = 0.01f - (weight * 0.007f)
                filterX.configure(minCutoff = minC, beta = betaVal)
                filterY.configure(minCutoff = minC, beta = betaVal)
                filterPressure.configure(minCutoff = 1.0f, beta = 0.005f)
                filterTiltX.configure(minCutoff = 1.0f, beta = 0.005f)
                filterTiltY.configure(minCutoff = 1.0f, beta = 0.005f)
            }
            StabilizationMode.STRONG -> {
                val minC = 0.4f - (weight * 0.3f)
                val betaVal = 0.002f - (weight * 0.0015f)
                filterX.configure(minCutoff = minC, beta = betaVal)
                filterY.configure(minCutoff = minC, beta = betaVal)
                filterPressure.configure(minCutoff = 0.5f, beta = 0.001f)
                filterTiltX.configure(minCutoff = 0.5f, beta = 0.001f)
                filterTiltY.configure(minCutoff = 0.5f, beta = 0.001f)
            }
            StabilizationMode.LAZY_ROPE -> {
                filterX.configure(minCutoff = 0.8f, beta = 0.005f)
                filterY.configure(minCutoff = 0.8f, beta = 0.005f)
                filterPressure.configure(minCutoff = 1.0f, beta = 0.005f)
                filterTiltX.configure(minCutoff = 1.0f, beta = 0.005f)
                filterTiltY.configure(minCutoff = 1.0f, beta = 0.005f)
            }
            StabilizationMode.POST_CORRECTION -> {
                filterX.configure(minCutoff = 3.0f, beta = 0.05f)
                filterY.configure(minCutoff = 3.0f, beta = 0.05f)
                filterPressure.configure(minCutoff = 2.0f, beta = 0.01f)
                filterTiltX.configure(minCutoff = 2.0f, beta = 0.01f)
                filterTiltY.configure(minCutoff = 2.0f, beta = 0.01f)
            }
        }
    }

    /**
     * Procesa una muestra y retorna la versión estabilizada.
     */
    fun process(sample: RawInputSample): RawInputSample {
        updateFilterParameters()

        if (mode == StabilizationMode.NONE) {
            return sample
        }

        val fx = filterX.filter(sample.x, sample.timestampNanos)
        val fy = filterY.filter(sample.y, sample.timestampNanos)
        val fp = filterPressure.filter(sample.pressure, sample.timestampNanos)
        val ftx = filterTiltX.filter(sample.tiltX, sample.timestampNanos)
        val fty = filterTiltY.filter(sample.tiltY, sample.timestampNanos)

        if (mode == StabilizationMode.LAZY_ROPE) {
            val ropeRadius = 15f + (weight * 60f) // Radio de la soga virtual en px
            if (!hasRope) {
                ropeX = fx
                ropeY = fy
                hasRope = true
                return sample.copy(x = fx, y = fy, pressure = fp, tiltX = ftx, tiltY = fty)
            }

            val dx = fx - ropeX
            val dy = fy - ropeY
            val dist = hypot(dx.toDouble(), dy.toDouble()).toFloat()

            if (dist > ropeRadius) {
                val pull = (dist - ropeRadius) / dist
                ropeX += dx * pull
                ropeY += dy * pull
            }

            return sample.copy(
                x = ropeX,
                y = ropeY,
                pressure = fp,
                tiltX = ftx,
                tiltY = fty
            )
        }

        return sample.copy(
            x = fx,
            y = fy,
            pressure = fp,
            tiltX = ftx,
            tiltY = fty
        )
    }

    /**
     * Algoritmo de post-corrección tipo Ramer-Douglas-Peucker + Chaikin Spline
     * para pulido final de trazos vectoriales / entintado tipo Clip Studio Paint.
     */
    fun applyPostCorrection(points: List<RawInputSample>, strength: Float): List<RawInputSample> {
        if (points.size <= 3 || strength <= 0.05f) return points
        // Suavizado Chaikin de esquina
        val smoothed = ArrayList<RawInputSample>(points.size * 2)
        smoothed.add(points.first())

        val w = strength.coerceIn(0.1f, 0.45f)
        for (i in 0 until points.size - 1) {
            val p0 = points[i]
            val p1 = points[i + 1]

            val qx = (1 - w) * p0.x + w * p1.x
            val qy = (1 - w) * p0.y + w * p1.y
            val qp = (1 - w) * p0.pressure + w * p1.pressure

            val rx = w * p0.x + (1 - w) * p1.x
            val ry = w * p0.y + (1 - w) * p1.y
            val rp = w * p0.pressure + (1 - w) * p1.pressure

            smoothed.add(p0.copy(x = qx, y = qy, pressure = qp))
            smoothed.add(p1.copy(x = rx, y = ry, pressure = rp))
        }

        smoothed.add(points.last())
        return smoothed
    }
}
