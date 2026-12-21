package com.example.brushengine.veyra.compat

import androidx.compose.ui.graphics.Color
import com.example.brushengine.blending.BrushBlendMode
import com.example.brushengine.presets.BrushPresetDefinition
import com.example.brushengine.tips.BrushTipDefinition
import com.example.brushengine.tips.TipShapeType
import com.example.brushengine.wetmedia.WetMediaMode
import com.example.brushengine.veyra.curve.VeyraCurve
import com.example.brushengine.veyra.dynamics.VeyraDynamicInput
import com.example.brushengine.veyra.dynamics.VeyraDynamicMapping
import com.example.brushengine.veyra.dynamics.VeyraDynamicOutput
import com.example.brushengine.veyra.model.VeyraBlendMode
import com.example.brushengine.veyra.model.VeyraBrushDefinition
import com.example.brushengine.veyra.model.VeyraBuildupMode
import com.example.brushengine.veyra.model.VeyraColorJitter
import com.example.brushengine.veyra.model.VeyraStabilizationMode
import com.example.brushengine.veyra.resource.VeyraBrushResource
import com.example.brushengine.veyra.resource.VeyraBrushTextureDefinition
import com.example.brushengine.veyra.resource.VeyraResourceType
import com.example.model.BlendMode
import com.example.model.BrushCategory
import com.example.model.BrushEdgeMode
import com.example.model.BrushFormat
import com.example.model.BrushPreset
import com.example.model.BrushTipShape
import com.example.model.GrainType

/**
 * Adaptador de compatibilidad bidireccional entre los modelos heredados y el nuevo Veyra Brush Engine.
 * Garantiza cero regresiones y coexistencia armónica.
 */
object VeyraCompatibilityAdapter {

    fun toVeyraDefinition(preset: BrushPreset): VeyraBrushDefinition {
        val tipType = when (preset.tipShape) {
            BrushTipShape.ROUND -> VeyraResourceType.PROCEDURAL_CIRCLE
            BrushTipShape.ELLIPSE -> VeyraResourceType.PROCEDURAL_ELLIPSE
            BrushTipShape.CALLIGRAPHY -> VeyraResourceType.PROCEDURAL_CHISEL
            BrushTipShape.SQUARE -> VeyraResourceType.PROCEDURAL_CIRCLE
            BrushTipShape.FLAT_BRISTLE -> VeyraResourceType.PROCEDURAL_BRISTLE
            BrushTipShape.AIRBRUSH -> VeyraResourceType.PROCEDURAL_AIRBRUSH
            BrushTipShape.SPLATTER -> VeyraResourceType.PROCEDURAL_SPLATTER
            BrushTipShape.CUSTOM_IMAGE -> VeyraResourceType.CUSTOM_SHAPE
        }

        val dynamicsList = ArrayList<VeyraDynamicMapping>()
        if (preset.dynamicsSizeEnabled) {
            dynamicsList.add(
                VeyraDynamicMapping(
                    input = VeyraDynamicInput.PRESSURE,
                    output = VeyraDynamicOutput.SIZE,
                    enabled = true,
                    minOutputRatio = (1.0f - (preset.pressureSensitivity * 0.5f)).coerceIn(0.05f, 0.9f),
                    maxOutputRatio = 1.0f + (preset.pressureSensitivity * 0.5f),
                    curve = VeyraCurve.softPressure()
                )
            )
        }
        if (preset.dynamicsOpacityEnabled) {
            dynamicsList.add(
                VeyraDynamicMapping(
                    input = VeyraDynamicInput.PRESSURE,
                    output = VeyraDynamicOutput.OPACITY,
                    enabled = true,
                    minOutputRatio = 0.2f,
                    maxOutputRatio = 1.0f,
                    curve = VeyraCurve.linear()
                )
            )
        }
        if (preset.dynamicsFlowEnabled) {
            dynamicsList.add(
                VeyraDynamicMapping(
                    input = VeyraDynamicInput.PRESSURE,
                    output = VeyraDynamicOutput.FLOW,
                    enabled = true,
                    minOutputRatio = 0.1f,
                    maxOutputRatio = 1.0f
                )
            )
        }
        if (preset.dynamicsScatterEnabled) {
            dynamicsList.add(
                VeyraDynamicMapping(
                    input = VeyraDynamicInput.PRESSURE,
                    output = VeyraDynamicOutput.SCATTER,
                    enabled = true,
                    minOutputRatio = 0.0f,
                    maxOutputRatio = 1.5f
                )
            )
        }

        val textureDef = if (preset.grain != GrainType.NONE) {
            VeyraBrushTextureDefinition(
                scale = preset.grainScale,
                depth = preset.grainDepth,
                canvasPaperTextureEnabled = preset.grain == GrainType.PAPER,
                canvasPaperTextureDepth = preset.grainDepth,
                canvasPaperTextureScale = preset.grainScale
            )
        } else null

        val vBlendMode = when (preset.brushBlendMode) {
            BlendMode.NORMAL -> VeyraBlendMode.NORMAL
            BlendMode.MULTIPLY -> VeyraBlendMode.MULTIPLY
            BlendMode.SCREEN -> VeyraBlendMode.SCREEN
            BlendMode.OVERLAY -> VeyraBlendMode.OVERLAY
            BlendMode.DARKEN -> VeyraBlendMode.DARKEN
            BlendMode.LIGHTEN -> VeyraBlendMode.LIGHTEN
            BlendMode.COLOR_DODGE -> VeyraBlendMode.COLOR_DODGE
            BlendMode.COLOR_BURN -> VeyraBlendMode.COLOR_BURN
            BlendMode.LINEAR_BURN -> VeyraBlendMode.LINEAR_BURN
            BlendMode.SOFT_LIGHT -> VeyraBlendMode.SOFT_LIGHT
            BlendMode.HARD_LIGHT -> VeyraBlendMode.HARD_LIGHT
            BlendMode.DIFFERENCE -> VeyraBlendMode.DIFFERENCE
            BlendMode.EXCLUSION -> VeyraBlendMode.EXCLUSION
            BlendMode.ADD -> VeyraBlendMode.ADD
            BlendMode.SUBTRACT -> VeyraBlendMode.SUBTRACT
            BlendMode.HUE -> VeyraBlendMode.HUE
            BlendMode.SATURATION -> VeyraBlendMode.SATURATION
            BlendMode.COLOR -> VeyraBlendMode.COLOR
            BlendMode.LUMINOSITY -> VeyraBlendMode.LUMINOSITY
            BlendMode.ERASE -> VeyraBlendMode.ERASE
        }

        return VeyraBrushDefinition(
            brushId = "brush_${preset.id}",
            name = preset.name,
            author = "Veyra Artist",
            category = preset.category.name,
            diameter = preset.size,
            minDiameterRatio = 0.1f,
            spacingRatio = preset.spacing,
            hardness = preset.hardness,
            roundness = preset.roundness,
            angle = preset.angle,
            followStroke = preset.followStroke,
            opacity = preset.opacity,
            flow = preset.flow,
            buildupMode = if (preset.tipShape == BrushTipShape.AIRBRUSH) VeyraBuildupMode.BUILDUP else VeyraBuildupMode.NORMAL,
            blendMode = vBlendMode,
            sizeJitter = preset.jitterSize,
            angleJitter = preset.jitterAngle,
            scatter = preset.scatter,
            wetEdges = preset.wetEdges,
            wetEdgeStrength = preset.wetEdgesIntensity,
            paintLoad = preset.paintLoadCapacity,
            smudge = preset.smudge,
            dilution = preset.dilution,
            persistence = preset.persistence,
            stabilizationMode = if (preset.smoothing > 0.6f) VeyraStabilizationMode.ONE_EURO_FILTER else VeyraStabilizationMode.NORMAL,
            stabilizationWeight = preset.smoothing,
            tipResource = VeyraBrushResource.createProcedural(tipType, hardness = preset.hardness, roundness = preset.roundness),
            texture = textureDef,
            dynamics = if (dynamicsList.isNotEmpty()) dynamicsList else VeyraBrushDefinition.defaultDynamics(),
            extraProperties = mapOf("edgeMode" to preset.edgeMode.name)
        )
    }

    fun toBrushPreset(def: VeyraBrushDefinition, overrideColor: Color = Color.Black): BrushPreset {
        val legacyCategory = try {
            BrushCategory.valueOf(def.category.uppercase())
        } catch (_: Exception) {
            BrushCategory.CUSTOM
        }

        val legacyTip = when (def.tipResource.type) {
            VeyraResourceType.PROCEDURAL_CIRCLE -> BrushTipShape.ROUND
            VeyraResourceType.PROCEDURAL_BRISTLE -> BrushTipShape.FLAT_BRISTLE
            VeyraResourceType.PROCEDURAL_CHISEL -> BrushTipShape.CALLIGRAPHY
            VeyraResourceType.PROCEDURAL_AIRBRUSH -> BrushTipShape.AIRBRUSH
            VeyraResourceType.PROCEDURAL_ELLIPSE -> BrushTipShape.ELLIPSE
            VeyraResourceType.PROCEDURAL_SPLATTER -> BrushTipShape.SPLATTER
            VeyraResourceType.BITMAP_MASK -> BrushTipShape.CUSTOM_IMAGE
            else -> BrushTipShape.ROUND
        }

        val legacyBlend = when (def.blendMode) {
            VeyraBlendMode.NORMAL -> BlendMode.NORMAL
            VeyraBlendMode.MULTIPLY -> BlendMode.MULTIPLY
            VeyraBlendMode.SCREEN -> BlendMode.SCREEN
            VeyraBlendMode.OVERLAY -> BlendMode.OVERLAY
            VeyraBlendMode.DARKEN -> BlendMode.DARKEN
            VeyraBlendMode.LIGHTEN -> BlendMode.LIGHTEN
            VeyraBlendMode.COLOR_DODGE -> BlendMode.COLOR_DODGE
            VeyraBlendMode.COLOR_BURN -> BlendMode.COLOR_BURN
            VeyraBlendMode.LINEAR_BURN -> BlendMode.LINEAR_BURN
            VeyraBlendMode.SOFT_LIGHT -> BlendMode.SOFT_LIGHT
            VeyraBlendMode.HARD_LIGHT -> BlendMode.HARD_LIGHT
            VeyraBlendMode.DIFFERENCE -> BlendMode.DIFFERENCE
            VeyraBlendMode.EXCLUSION -> BlendMode.EXCLUSION
            VeyraBlendMode.ADD -> BlendMode.ADD
            VeyraBlendMode.SUBTRACT -> BlendMode.SUBTRACT
            VeyraBlendMode.HUE -> BlendMode.HUE
            VeyraBlendMode.SATURATION -> BlendMode.SATURATION
            VeyraBlendMode.COLOR -> BlendMode.COLOR
            VeyraBlendMode.LUMINOSITY -> BlendMode.LUMINOSITY
            VeyraBlendMode.ERASE -> BlendMode.ERASE
        }

        val hasSizeDyn = def.dynamics.any { it.output == VeyraDynamicOutput.SIZE && it.enabled }
        val hasOpacityDyn = def.dynamics.any { it.output == VeyraDynamicOutput.OPACITY && it.enabled }
        val hasFlowDyn = def.dynamics.any { it.output == VeyraDynamicOutput.FLOW && it.enabled }
        val hasScatterDyn = def.dynamics.any { it.output == VeyraDynamicOutput.SCATTER && it.enabled }

        val numericId = def.brushId.filter { it.isDigit() }.toLongOrNull() ?: System.currentTimeMillis()

        return BrushPreset(
            id = numericId,
            name = def.name,
            category = legacyCategory,
            tipShape = legacyTip,
            size = def.diameter,
            hardness = def.hardness,
            opacity = def.opacity,
            flow = def.flow,
            spacing = def.spacingRatio,
            pressureSensitivity = 1.0f,
            tiltSensitivity = 0.5f,
            smoothing = def.stabilizationWeight,
            angle = def.angle,
            roundness = def.roundness,
            followStroke = def.followStroke,
            scatter = def.scatter,
            jitterSize = def.sizeJitter,
            jitterAngle = def.angleJitter,
            brushBlendMode = legacyBlend,
            grain = if (def.texture?.canvasPaperTextureEnabled == true) GrainType.PAPER else if (def.texture != null) GrainType.CHARCOAL else GrainType.NONE,
            grainDepth = def.texture?.depth ?: 0.5f,
            grainScale = def.texture?.canvasPaperTextureScale ?: 1.0f,
            grainMoving = def.texture != null,
            pressureOpacity = 0.75f,
            dynamicsSizeEnabled = hasSizeDyn,
            dynamicsOpacityEnabled = hasOpacityDyn,
            dynamicsFlowEnabled = hasFlowDyn,
            dynamicsScatterEnabled = hasScatterDyn,
            wetMode = if (def.wetEdges || def.smudge > 0f) WetMediaMode.WATERCOLOR else WetMediaMode.NONE,
            pickup = def.smudge,
            deposit = def.paintLoad,
            smudge = def.smudge,
            dilution = def.dilution,
            persistence = def.persistence,
            wetness = if (def.wetEdges) 0.8f else 0.0f,
            wetEdges = def.wetEdges,
            wetEdgesIntensity = def.wetEdgeStrength,
            paintLoadCapacity = def.paintLoad,
            importedFrom = BrushFormat.VBR,
            modifiedTimestamp = def.modifiedAt,
            edgeMode = def.extraProperties["edgeMode"]?.let { raw ->
                runCatching { BrushEdgeMode.valueOf(raw) }.getOrNull()
            } ?: BrushEdgeMode.fromHardness(def.hardness, legacyTip)
        )
    }

    fun BrushPresetDefinition.toVeyraDefinition(): VeyraBrushDefinition {
        val tipType = when (this.tip.type) {
            TipShapeType.ROUND_SOFT, TipShapeType.ROUND_HARD -> VeyraResourceType.PROCEDURAL_CIRCLE
            TipShapeType.ELLIPSE -> VeyraResourceType.PROCEDURAL_ELLIPSE
            TipShapeType.CALLIGRAPHY_CHISEL -> VeyraResourceType.PROCEDURAL_CHISEL
            TipShapeType.BRISTLE_FLAT -> VeyraResourceType.PROCEDURAL_BRISTLE
            TipShapeType.SPLATTER -> VeyraResourceType.PROCEDURAL_SPLATTER
            TipShapeType.SAMPLED_BITMAP -> VeyraResourceType.BITMAP_MASK
            else -> VeyraResourceType.PROCEDURAL_CIRCLE
        }

        return VeyraBrushDefinition(
            brushId = this.id,
            name = this.name,
            category = this.category,
            diameter = this.diameter,
            spacingRatio = this.spacingRatio,
            opacity = this.opacity,
            flow = this.flow,
            angle = this.angle,
            scatter = this.scatter,
            hardness = this.tip.hardness,
            roundness = this.tip.roundness,
            stabilizationWeight = this.stabilizationWeight,
            tipResource = VeyraBrushResource.createProcedural(tipType, hardness = this.tip.hardness, roundness = this.tip.roundness)
        )
    }
}
