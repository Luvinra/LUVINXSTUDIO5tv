package com.example.brushengine.dynamics

enum class DynamicInputSource {
    NONE,
    PRESSURE,
    VELOCITY,
    TILT,
    DIRECTION,
    RANDOM,
    DISTANCE
}

/**
 * Conexión individual entre una fuente de entrada y un parámetro de salida del pincel.
 */
data class DynamicConnector(
    val source: DynamicInputSource = DynamicInputSource.NONE,
    val enabled: Boolean = false,
    val curve: CurveTransferFunction = CurveTransferFunction.LINEAR,
    val minOutputRatio: Float = 0.0f, // Valor mínimo cuando entrada = 0 (0..1)
    val maxOutputRatio: Float = 1.0f, // Valor máximo cuando entrada = 1 (0..2)
    val invert: Boolean = false
) {
    fun evaluate(inputValue: Float): Float {
        if (!enabled || source == DynamicInputSource.NONE) return 1.0f

        val normalized = inputValue.coerceIn(0f, 1f)
        val mappedInput = if (invert) 1f - normalized else normalized
        val curveVal = curve.evaluate(mappedInput)

        return minOutputRatio + (maxOutputRatio - minOutputRatio) * curveVal
    }
}

/**
 * Configuración completa de dinámicas del pincel.
 */
data class BrushDynamicsConfig(
    val sizeDynamics: DynamicConnector = DynamicConnector(DynamicInputSource.PRESSURE, enabled = true, minOutputRatio = 0.1f),
    val opacityDynamics: DynamicConnector = DynamicConnector(DynamicInputSource.PRESSURE, enabled = true, minOutputRatio = 0.2f),
    val flowDynamics: DynamicConnector = DynamicConnector(DynamicInputSource.PRESSURE, enabled = false, minOutputRatio = 0.2f),
    val angleDynamics: DynamicConnector = DynamicConnector(DynamicInputSource.DIRECTION, enabled = false),
    val spacingDynamics: DynamicConnector = DynamicConnector(DynamicInputSource.NONE, enabled = false),
    val scatterDynamics: DynamicConnector = DynamicConnector(DynamicInputSource.NONE, enabled = false),
    val textureDynamics: DynamicConnector = DynamicConnector(DynamicInputSource.PRESSURE, enabled = false)
)
