package com.example.brushengine.input

/**
 * Estructura cruda inmutable y reciclable de una muestra de entrada táctil/stylus.
 */
data class RawInputSample(
    val x: Float = 0f,
    val y: Float = 0f,
    val pressure: Float = 1f,
    val tiltX: Float = 0f,         // Inclinación en radianes eje X (-π/2..π/2)
    val tiltY: Float = 0f,         // Inclinación en radianes eje Y (-π/2..π/2)
    val tiltMagnitude: Float = 0f, // 0..π/2 (0 = perpendicular, π/2 = plano)
    val orientation: Float = 0f,   // Ángulo de rotación del stylus en el plano (-π..π)
    val timestampNanos: Long = 0L,
    val isStylus: Boolean = false,
    val isEraser: Boolean = false
) {
    companion object {
        val ZERO = RawInputSample()
    }
}
