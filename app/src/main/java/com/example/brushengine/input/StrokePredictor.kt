package com.example.brushengine.input

import kotlin.math.max

/**
 * Predictor cinemático de trazo para stylus.
 * Extrapola las próximas muestras en el horizonte de tiempo (ej. 8-16ms)
 * usando velocidad y aceleración para acercar el trazo visual a la punta física del lápiz.
 */
class StrokePredictor {

    private val recentSamples = ArrayList<RawInputSample>(4)

    fun reset() {
        recentSamples.clear()
    }

    fun addSample(sample: RawInputSample) {
        recentSamples.add(sample)
        if (recentSamples.size > 4) {
            recentSamples.removeAt(0)
        }
    }

    /**
     * Genera hasta N muestras proyectadas a futuro.
     * @param predictionMs tiempo proyectado en milisegundos (ej. 8f a 16f ms)
     * @param steps cantidad de muestras a generar
     */
    fun predict(predictionMs: Float = 12f, steps: Int = 2): List<RawInputSample> {
        if (recentSamples.size < 3 || predictionMs <= 0f) return emptyList()

        val p0 = recentSamples[recentSamples.size - 3]
        val p1 = recentSamples[recentSamples.size - 2]
        val p2 = recentSamples[recentSamples.size - 1]

        val dt1 = max(1_000_000L, p1.timestampNanos - p0.timestampNanos).toFloat() / 1_000_000_000f
        val dt2 = max(1_000_000L, p2.timestampNanos - p1.timestampNanos).toFloat() / 1_000_000_000f

        // Velocidades en pixels/segundo
        val vx1 = (p1.x - p0.x) / dt1
        val vy1 = (p1.y - p0.y) / dt1
        val vx2 = (p2.x - p1.x) / dt2
        val vy2 = (p2.y - p1.y) / dt2

        // Aceleración
        val ax = (vx2 - vx1) / dt2
        val ay = (vy2 - vy1) / dt2

        val totalPredictionSec = (predictionMs / 1000f).coerceIn(0.002f, 0.035f)
        val stepSec = totalPredictionSec / steps

        val predictions = ArrayList<RawInputSample>(steps)
        var lastX = p2.x
        var lastY = p2.y
        var currentVx = vx2
        var currentVy = vy2

        for (i in 1..steps) {
            currentVx += ax * stepSec * 0.5f // Damping en la aceleración predicha
            currentVy += ay * stepSec * 0.5f

            lastX += currentVx * stepSec
            lastY += currentVy * stepSec

            predictions.add(
                RawInputSample(
                    x = lastX,
                    y = lastY,
                    pressure = p2.pressure,
                    tiltX = p2.tiltX,
                    tiltY = p2.tiltY,
                    tiltMagnitude = p2.tiltMagnitude,
                    orientation = p2.orientation,
                    timestampNanos = p2.timestampNanos + (i * stepSec * 1_000_000_000f).toLong(),
                    isStylus = p2.isStylus,
                    isEraser = p2.isEraser
                )
            )
        }

        return predictions
    }
}
