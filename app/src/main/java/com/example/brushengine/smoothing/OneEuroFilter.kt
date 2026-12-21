package com.example.brushengine.smoothing

import kotlin.math.PI
import kotlin.math.abs

/**
 * Implementación robusta del algoritmo 1€ (One Euro Filter) para señales continuas (Casiez et al.).
 * Filtra el ruido a baja velocidad sin introducir retraso en movimientos rápidos.
 */
class OneEuroFilter(
    private var minCutoff: Float = 1.0f,
    private var beta: Float = 0.007f,
    private var dCutoff: Float = 1.0f
) {
    private var xPrev = 0f
    private var dxPrev = 0f
    private var tPrev = -1L
    private var initialized = false

    fun reset() {
        initialized = false
        tPrev = -1L
    }

    fun configure(minCutoff: Float, beta: Float, dCutoff: Float = 1.0f) {
        this.minCutoff = minCutoff
        this.beta = beta
        this.dCutoff = dCutoff
    }

    fun filter(value: Float, timestampNanos: Long): Float {
        if (!initialized || tPrev < 0) {
            xPrev = value
            dxPrev = 0f
            tPrev = timestampNanos
            initialized = true
            return value
        }

        val dt = (timestampNanos - tPrev).coerceAtLeast(1_000L).toFloat() / 1_000_000_000f
        tPrev = timestampNanos

        // 1. Estimar la velocidad de cambio (derivada)
        val dx = (value - xPrev) / dt
        val edx = lowPassFilter(dx, dxPrev, alpha(dt, dCutoff))
        dxPrev = edx

        // 2. Calcular frecuencia de corte adaptativa basada en la velocidad
        val cutoff = minCutoff + beta * abs(edx)

        // 3. Filtrar el valor principal
        val filtered = lowPassFilter(value, xPrev, alpha(dt, cutoff))
        xPrev = filtered
        return filtered
    }

    private fun alpha(dt: Float, cutoff: Float): Float {
        val tau = 1.0f / (2.0f * PI.toFloat() * cutoff)
        return 1.0f / (1.0f + tau / dt)
    }

    private fun lowPassFilter(hatX: Float, hatXPrev: Float, alpha: Float): Float {
        return alpha * hatX + (1.0f - alpha) * hatXPrev
    }
}
