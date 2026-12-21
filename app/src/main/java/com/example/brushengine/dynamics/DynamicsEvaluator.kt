package com.example.brushengine.dynamics

import com.example.brushengine.smoothing.InterpolatedPoint
import kotlin.random.Random

data class EvaluatedDabParams(
    val size: Float,
    val opacity: Float,
    val flow: Float,
    val angleDegrees: Float,
    val scatterOffsetX: Float,
    val scatterOffsetY: Float,
    val textureStrength: Float
)

/**
 * Evaluador de alto rendimiento para calcular los parámetros exactos de cada dab individual.
 */
class DynamicsEvaluator {

    fun evaluateDab(
        baseSize: Float,
        baseOpacity: Float,
        baseFlow: Float,
        baseAngle: Float,
        baseScatter: Float,
        config: BrushDynamicsConfig,
        point: InterpolatedPoint,
        randomSource: Random = Random.Default
    ): EvaluatedDabParams {
        fun resolveInputValue(source: DynamicInputSource): Float {
            return when (source) {
                DynamicInputSource.NONE -> 1.0f
                DynamicInputSource.PRESSURE -> point.pressure.coerceIn(0f, 1.5f) / 1.5f
                DynamicInputSource.VELOCITY -> (point.velocity / 3000f).coerceIn(0f, 1f)
                DynamicInputSource.TILT -> (point.tiltMagnitude / (Math.PI.toFloat() / 2f)).coerceIn(0f, 1f)
                DynamicInputSource.DIRECTION -> (point.angle / (2 * Math.PI.toFloat()) + 0.5f).coerceIn(0f, 1f)
                DynamicInputSource.RANDOM -> randomSource.nextFloat()
                DynamicInputSource.DISTANCE -> ((point.distanceAlongStroke % 500f) / 500f).coerceIn(0f, 1f)
            }
        }

        // 1. Tamaño
        val sizeMultiplier = if (config.sizeDynamics.enabled) {
            config.sizeDynamics.evaluate(resolveInputValue(config.sizeDynamics.source))
        } else 1.0f
        val finalSize = (baseSize * sizeMultiplier).coerceIn(0.5f, 1000f)

        // 2. Opacidad
        val opacityMultiplier = if (config.opacityDynamics.enabled) {
            config.opacityDynamics.evaluate(resolveInputValue(config.opacityDynamics.source))
        } else 1.0f
        val finalOpacity = (baseOpacity * opacityMultiplier).coerceIn(0.01f, 1.0f)

        // 3. Flujo
        val flowMultiplier = if (config.flowDynamics.enabled) {
            config.flowDynamics.evaluate(resolveInputValue(config.flowDynamics.source))
        } else 1.0f
        val finalFlow = (baseFlow * flowMultiplier).coerceIn(0.01f, 1.0f)

        // 4. Ángulo
        var finalAngle = baseAngle
        if (config.angleDynamics.enabled) {
            if (config.angleDynamics.source == DynamicInputSource.DIRECTION) {
                finalAngle += Math.toDegrees(point.angle.toDouble()).toFloat()
            } else if (config.angleDynamics.source == DynamicInputSource.TILT) {
                finalAngle += Math.toDegrees(point.orientation.toDouble()).toFloat()
            } else {
                finalAngle += config.angleDynamics.evaluate(resolveInputValue(config.angleDynamics.source)) * 360f
            }
        }

        // 5. Scatter / Jitter
        var scatterX = 0f
        var scatterY = 0f
        if (baseScatter > 0.001f || config.scatterDynamics.enabled) {
            val scatterStrength = baseScatter * (if (config.scatterDynamics.enabled) config.scatterDynamics.evaluate(resolveInputValue(config.scatterDynamics.source)) else 1.0f)
            val maxOffset = finalSize * scatterStrength * 1.5f
            scatterX = (randomSource.nextFloat() * 2f - 1f) * maxOffset
            scatterY = (randomSource.nextFloat() * 2f - 1f) * maxOffset
        }

        // 6. Textura
        val textureStrength = if (config.textureDynamics.enabled) {
            config.textureDynamics.evaluate(resolveInputValue(config.textureDynamics.source))
        } else 1.0f

        return EvaluatedDabParams(
            size = finalSize,
            opacity = finalOpacity,
            flow = finalFlow,
            angleDegrees = finalAngle % 360f,
            scatterOffsetX = scatterX,
            scatterOffsetY = scatterY,
            textureStrength = textureStrength
        )
    }
}
