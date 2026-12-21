package com.example.brushengine.smoothing

import com.example.brushengine.input.RawInputSample
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max

/**
 * Muestra interpolada lista para el cálculo de dinámicas y estampado de dabs.
 */
data class InterpolatedPoint(
    val x: Float,
    val y: Float,
    val pressure: Float,
    val tiltX: Float,
    val tiltY: Float,
    val tiltMagnitude: Float,
    val orientation: Float,
    val angle: Float,          // Dirección instantánea del trazo en radianes
    val velocity: Float,       // Pixels / segundo
    val distanceAlongStroke: Float,
    val timestampNanos: Long
)

/**
 * Interpolador de trazo de alta precisión con espaciado dependiente del tamaño dinámico del pincel.
 * Genera una secuencia suave y continua de muestras sin saltos poligonales.
 */
class StrokeInterpolator {

    private var leftoverDistance = 0f
    private var totalDistanceTraveled = 0f

    fun reset() {
        leftoverDistance = 0f
        totalDistanceTraveled = 0f
    }

    /**
     * Interpola el segmento entre p0 y p1 generando muestras equidistantes según el espaciado deseado.
     * @param targetSpacing Espaciado en píxeles (ej. brushSize * spacingRatio)
     */
    fun interpolateSegment(
        p0: RawInputSample,
        p1: RawInputSample,
        targetSpacing: Float
    ): List<InterpolatedPoint> {
        val dx = p1.x - p0.x
        val dy = p1.y - p0.y
        val segmentDist = hypot(dx.toDouble(), dy.toDouble()).toFloat()

        if (segmentDist <= 0.001f) {
            return emptyList()
        }

        val strokeAngle = atan2(dy.toDouble(), dx.toDouble()).toFloat()
        val dt = max(1_000L, p1.timestampNanos - p0.timestampNanos).toFloat() / 1_000_000_000f
        val velocity = segmentDist / dt

        val safeSpacing = targetSpacing.coerceAtLeast(0.5f)
        val result = ArrayList<InterpolatedPoint>()

        var d = safeSpacing - leftoverDistance
        while (d <= segmentDist) {
            val t = (d / segmentDist).coerceIn(0f, 1f)

            val ix = p0.x + dx * t
            val iy = p0.y + dy * t
            val ip = p0.pressure + (p1.pressure - p0.pressure) * t
            val itx = p0.tiltX + (p1.tiltX - p0.tiltX) * t
            val ity = p0.tiltY + (p1.tiltY - p0.tiltY) * t
            val itMag = p0.tiltMagnitude + (p1.tiltMagnitude - p0.tiltMagnitude) * t
            val iOri = p0.orientation + (p1.orientation - p0.orientation) * t
            val iTime = p0.timestampNanos + ((p1.timestampNanos - p0.timestampNanos) * t).toLong()

            val currentDist = totalDistanceTraveled + d
            result.add(
                InterpolatedPoint(
                    x = ix,
                    y = iy,
                    pressure = ip,
                    tiltX = itx,
                    tiltY = ity,
                    tiltMagnitude = itMag,
                    orientation = iOri,
                    angle = strokeAngle,
                    velocity = velocity,
                    distanceAlongStroke = currentDist,
                    timestampNanos = iTime
                )
            )

            d += safeSpacing
        }

        leftoverDistance = segmentDist - (d - safeSpacing)
        totalDistanceTraveled += segmentDist
        return result
    }
}
