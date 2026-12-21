package com.example.brushengine.veyra.model

import com.example.brushengine.veyra.curve.VeyraCurve
import com.example.brushengine.veyra.dynamics.VeyraDynamicInput
import com.example.brushengine.veyra.dynamics.VeyraDynamicMapping
import com.example.brushengine.veyra.dynamics.VeyraDynamicOutput
import com.example.brushengine.veyra.resource.VeyraBrushResource
import com.example.brushengine.veyra.resource.VeyraBrushTextureDefinition
import com.example.brushengine.veyra.resource.VeyraResourceType

/**
 * Definición oficial y completa de un pincel en el motor VEYRA BRUSH ENGINE.
 * Es el modelo de datos canónico para el formato nativo `.vbr` (Veyra Brush).
 *
 * Características:
 * - 100% independiente de plataforma (sin dependencias directas de Bitmap en la definición).
 * - Versionado y extensible con soporte para campos futuros y metadatos personalizados.
 * - Desacoplado del renderizador para soportar CPU y GPU transparentemente.
 */
data class VeyraBrushDefinition(
    // 1. Identificación y Metadatos
    val brushId: String,
    val name: String,
    val author: String = "Veyra Artist",
    val description: String = "",
    val category: String = "General",
    val tags: List<String> = emptyList(),
    val formatVersion: Int = 1,
    val engineVersion: String = "1.0.0",
    val createdAt: Long = System.currentTimeMillis(),
    val modifiedAt: Long = System.currentTimeMillis(),

    // 2. Parámetros Base del Trazo
    val diameter: Float = 24.0f,
    val minDiameterRatio: Float = 0.1f,
    val spacingRatio: Float = 0.08f,
    val hardness: Float = 0.85f,
    val roundness: Float = 1.0f,
    val angle: Float = 0.0f,
    val followStroke: Boolean = false,

    // 3. Opacidad, Flujo y Modo de Acumulación
    val opacity: Float = 1.0f,
    val flow: Float = 1.0f,
    val buildupMode: VeyraBuildupMode = VeyraBuildupMode.NORMAL,
    val blendMode: VeyraBlendMode = VeyraBlendMode.NORMAL,

    // 4. Jitter y Dispersión (Scatter)
    val sizeJitter: Float = 0.0f,
    val angleJitter: Float = 0.0f,
    val scatter: Float = 0.0f,
    val positionJitter: Float = 0.0f,
    val colorJitter: VeyraColorJitter = VeyraColorJitter(),

    // 5. Medios Húmedos y Acuarela (Wet Media)
    val wetEdges: Boolean = false,
    val wetEdgeStrength: Float = 0.0f,
    val paintLoad: Float = 1.0f,
    val smudge: Float = 0.0f,
    val dilution: Float = 0.0f,
    val mixing: Float = 0.0f,
    val persistence: Float = 0.5f,

    // 6. Estabilización y Resampling
    val stabilizationMode: VeyraStabilizationMode = VeyraStabilizationMode.NORMAL,
    val stabilizationWeight: Float = 0.4f,
    val adaptiveResampling: Boolean = true,

    // 7. Recursos: Punta y Textura
    val tipResource: VeyraBrushResource = VeyraBrushResource.createProcedural(VeyraResourceType.PROCEDURAL_CIRCLE, hardness = 0.85f),
    val texture: VeyraBrushTextureDefinition? = null,

    // 8. Sistema de Dinámicas
    val dynamics: List<VeyraDynamicMapping> = defaultDynamics(),

    // 9. Curvas de Transferencia
    val curves: Map<String, VeyraCurve> = mapOf(
        "pressure" to VeyraCurve.softPressure(),
        "velocity" to VeyraCurve.linear(),
        "tilt" to VeyraCurve.linear()
    ),

    // 10. Propiedades Extra para Extensibilidad
    val extraProperties: Map<String, String> = emptyMap()
) {
    companion object {
        fun defaultDynamics(): List<VeyraDynamicMapping> = listOf(
            VeyraDynamicMapping(
                input = VeyraDynamicInput.PRESSURE,
                output = VeyraDynamicOutput.SIZE,
                enabled = true,
                minOutputRatio = 0.15f,
                maxOutputRatio = 1.0f,
                curve = VeyraCurve.softPressure()
            ),
            VeyraDynamicMapping(
                input = VeyraDynamicInput.PRESSURE,
                output = VeyraDynamicOutput.OPACITY,
                enabled = true,
                minOutputRatio = 0.2f,
                maxOutputRatio = 1.0f,
                curve = VeyraCurve.linear()
            ),
            VeyraDynamicMapping(
                input = VeyraDynamicInput.PRESSURE,
                output = VeyraDynamicOutput.FLOW,
                enabled = false,
                minOutputRatio = 0.2f,
                maxOutputRatio = 1.0f
            ),
            VeyraDynamicMapping(
                input = VeyraDynamicInput.DIRECTION,
                output = VeyraDynamicOutput.ANGLE,
                enabled = false
            ),
            VeyraDynamicMapping(
                input = VeyraDynamicInput.PRESSURE,
                output = VeyraDynamicOutput.SCATTER,
                enabled = false
            )
        )

        fun createQuick(
            id: String,
            name: String,
            category: String,
            diameter: Float,
            hardness: Float,
            opacity: Float,
            spacing: Float = 0.08f,
            tipType: VeyraResourceType = VeyraResourceType.PROCEDURAL_CIRCLE
        ): VeyraBrushDefinition {
            return VeyraBrushDefinition(
                brushId = id,
                name = name,
                category = category,
                diameter = diameter,
                hardness = hardness,
                opacity = opacity,
                spacingRatio = spacing,
                tipResource = VeyraBrushResource.createProcedural(tipType, hardness = hardness)
            )
        }
    }
}
