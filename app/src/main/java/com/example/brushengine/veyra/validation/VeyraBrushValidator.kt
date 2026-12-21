package com.example.brushengine.veyra.validation

import com.example.brushengine.veyra.curve.VeyraCurve
import com.example.brushengine.veyra.curve.VeyraCurvePoint
import com.example.brushengine.veyra.curve.VeyraCurveType
import com.example.brushengine.veyra.dynamics.VeyraDynamicInput
import com.example.brushengine.veyra.dynamics.VeyraDynamicMapping
import com.example.brushengine.veyra.dynamics.VeyraDynamicOutput
import com.example.brushengine.veyra.model.VeyraBrushDefinition
import com.example.brushengine.veyra.model.VeyraBuildupMode
import com.example.brushengine.veyra.model.VeyraBlendMode
import com.example.brushengine.veyra.model.VeyraStabilizationMode
import com.example.brushengine.veyra.resource.VeyraBrushResource
import com.example.brushengine.veyra.resource.VeyraResourceType

data class VeyraValidationResult(
    val isValid: Boolean,
    val warnings: List<String> = emptyList(),
    val errors: List<String> = emptyList(),
    val sanitizedDefinition: VeyraBrushDefinition
)

/**
 * Validador y saneador robusto de pinceles para Veyra Brush Engine.
 * Garantiza que ninguna entrada corrupta, valor NaN/Infinito o parámetro extremo cause bloqueos o fallos en el renderizado.
 */
object VeyraBrushValidator {

    fun validateAndSanitize(raw: VeyraBrushDefinition): VeyraValidationResult {
        val warnings = ArrayList<String>()
        val errors = ArrayList<String>()

        fun sanitizeFloat(value: Float, fallback: Float, min: Float, max: Float, name: String): Float {
            if (value.isNaN() || value.isInfinite()) {
                warnings.add("El parámetro '$name' tenía un valor no numérico ($value). Se reemplazó por $fallback.")
                return fallback
            }
            if (value < min || value > max) {
                val clamped = value.coerceIn(min, max)
                warnings.add("El parámetro '$name' ($value) excedía los límites [$min, $max]. Ajustado a $clamped.")
                return clamped
            }
            return value
        }

        val safeDiameter = sanitizeFloat(raw.diameter, 24f, 0.1f, 3000f, "diameter")
        val safeMinRatio = sanitizeFloat(raw.minDiameterRatio, 0.1f, 0.001f, 1.0f, "minDiameterRatio")
        val safeSpacing = sanitizeFloat(raw.spacingRatio, 0.08f, 0.005f, 5.0f, "spacingRatio")
        val safeHardness = sanitizeFloat(raw.hardness, 0.85f, 0.01f, 1.0f, "hardness")
        val safeRoundness = sanitizeFloat(raw.roundness, 1.0f, 0.05f, 1.0f, "roundness")
        val safeAngle = sanitizeFloat(raw.angle, 0f, -3600f, 3600f, "angle") % 360f
        val safeOpacity = sanitizeFloat(raw.opacity, 1.0f, 0.0f, 1.0f, "opacity")
        val safeFlow = sanitizeFloat(raw.flow, 1.0f, 0.005f, 1.0f, "flow")
        val safeSizeJitter = sanitizeFloat(raw.sizeJitter, 0f, 0f, 2.0f, "sizeJitter")
        val safeAngleJitter = sanitizeFloat(raw.angleJitter, 0f, 0f, 1.0f, "angleJitter")
        val safeScatter = sanitizeFloat(raw.scatter, 0f, 0f, 5.0f, "scatter")
        val safeStabilizationWeight = sanitizeFloat(raw.stabilizationWeight, 0.4f, 0.0f, 1.0f, "stabilizationWeight")
        val safeWetEdgeStrength = sanitizeFloat(raw.wetEdgeStrength, 0f, 0.0f, 1.0f, "wetEdgeStrength")

        // Validar Punta
        val safeTip = if (raw.tipResource.width <= 0 || raw.tipResource.height <= 0) {
            warnings.add("Dimensiones de punta inválidas (${raw.tipResource.width}x${raw.tipResource.height}). Regenerando punta procedural.")
            VeyraBrushResource.createProcedural(VeyraResourceType.PROCEDURAL_CIRCLE, hardness = safeHardness)
        } else {
            raw.tipResource
        }

        // Validar Dinámicas
        val safeDynamics = raw.dynamics.map { map ->
            VeyraDynamicMapping(
                input = map.input,
                output = map.output,
                enabled = map.enabled,
                minOutputRatio = sanitizeFloat(map.minOutputRatio, 0f, 0f, 2f, "dynamic.minRatio"),
                maxOutputRatio = sanitizeFloat(map.maxOutputRatio, 1f, 0f, 5f, "dynamic.maxRatio"),
                curve = sanitizeCurve(map.curve),
                invert = map.invert
            )
        }

        // Validar Curvas
        val safeCurves = HashMap<String, VeyraCurve>()
        raw.curves.forEach { (key, curve) ->
            safeCurves[key] = sanitizeCurve(curve)
        }

        val sanitized = raw.copy(
            brushId = if (raw.brushId.isBlank()) "vbr_${System.currentTimeMillis()}" else raw.brushId,
            name = if (raw.name.isBlank()) "Pincel Veyra" else raw.name,
            diameter = safeDiameter,
            minDiameterRatio = safeMinRatio,
            spacingRatio = safeSpacing,
            hardness = safeHardness,
            roundness = safeRoundness,
            angle = safeAngle,
            opacity = safeOpacity,
            flow = safeFlow,
            sizeJitter = safeSizeJitter,
            angleJitter = safeAngleJitter,
            scatter = safeScatter,
            stabilizationWeight = safeStabilizationWeight,
            wetEdgeStrength = safeWetEdgeStrength,
            tipResource = safeTip,
            dynamics = safeDynamics,
            curves = safeCurves
        )

        return VeyraValidationResult(
            isValid = errors.isEmpty(),
            warnings = warnings,
            errors = errors,
            sanitizedDefinition = sanitized
        )
    }

    private fun sanitizeCurve(curve: VeyraCurve): VeyraCurve {
        val safePoints = curve.controlPoints.map { p ->
            val safeX = if (p.x.isNaN() || p.x.isInfinite()) 0f else p.x.coerceIn(0f, 1f)
            val safeY = if (p.y.isNaN() || p.y.isInfinite()) 0f else p.y.coerceIn(0f, 1f)
            VeyraCurvePoint(safeX, safeY)
        }
        return if (safePoints.size < 2) {
            VeyraCurve.linear()
        } else {
            curve.copy(controlPoints = safePoints)
        }
    }
}
