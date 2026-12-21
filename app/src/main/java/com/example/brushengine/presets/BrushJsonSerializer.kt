package com.example.brushengine.presets

import androidx.compose.ui.graphics.Color
import com.example.brushengine.wetmedia.WetMediaMode
import com.example.model.BlendMode
import com.example.model.BrushCategory
import com.example.model.BrushEdgeMode
import com.example.model.BrushFormat
import com.example.model.BrushPreset
import com.example.model.BrushTipShape
import org.json.JSONArray
import org.json.JSONObject

/**
 * 6.4: Serializador y Deserializador JSON nativo para Presets de Pinceles.
 * Permite exportar, importar y compartir paquetes de pinceles en un formato abierto y estable.
 */
object BrushJsonSerializer {

    fun serializePresetToJson(preset: BrushPreset): String {
        val json = JSONObject()
        json.put("id", preset.id)
        json.put("name", preset.name)
        json.put("category", preset.category.name)
        if (preset.customCategory != null) {
            json.put("customCategory", preset.customCategory)
        }
        if (preset.customTipUri != null) {
            json.put("customTipUri", preset.customTipUri)
        }
        json.put("tipShape", preset.tipShape.name)
        json.put("size", preset.size.toDouble())
        json.put("hardness", preset.hardness.toDouble())
        json.put("edgeMode", preset.edgeMode.name)
        json.put("opacity", preset.opacity.toDouble())
        json.put("flow", preset.flow.toDouble())
        json.put("spacing", preset.spacing.toDouble())
        json.put("pressureSensitivity", preset.pressureSensitivity.toDouble())
        json.put("tiltSensitivity", preset.tiltSensitivity.toDouble())
        json.put("smoothing", preset.smoothing.toDouble())
        json.put("angle", preset.angle.toDouble())
        json.put("roundness", preset.roundness.toDouble())
        json.put("followStroke", preset.followStroke)
        json.put("scatter", preset.scatter.toDouble())
        json.put("brushBlendMode", preset.brushBlendMode.name)
        
        // Grain & Wet Edges (BrushEngineV2)
        json.put("pressureOpacity", preset.pressureOpacity.toDouble())
        json.put("grain", preset.grain.name)
        json.put("grainDepth", preset.grainDepth.toDouble())
        json.put("grainScale", preset.grainScale.toDouble())
        json.put("grainMoving", preset.grainMoving)

        // Dynamics
        json.put("dynamicsSizeEnabled", preset.dynamicsSizeEnabled)
        json.put("dynamicsOpacityEnabled", preset.dynamicsOpacityEnabled)
        json.put("dynamicsFlowEnabled", preset.dynamicsFlowEnabled)
        json.put("dynamicsScatterEnabled", preset.dynamicsScatterEnabled)

        // Wet Media (Etapa 5)
        json.put("wetMode", preset.wetMode.name)
        json.put("pickup", preset.pickup.toDouble())
        json.put("deposit", preset.deposit.toDouble())
        json.put("smudge", preset.smudge.toDouble())
        json.put("dilution", preset.dilution.toDouble())
        json.put("persistence", preset.persistence.toDouble())
        json.put("wetness", preset.wetness.toDouble())
        json.put("wetEdges", preset.wetEdges)
        json.put("wetEdgesIntensity", preset.wetEdgesIntensity.toDouble())
        json.put("paintLoadCapacity", preset.paintLoadCapacity.toDouble())

        json.put("pressureCurveExponent", preset.pressureCurveExponent.toDouble())
        if (preset.importAnalysisSummary != null) {
            json.put("importAnalysisSummary", preset.importAnalysisSummary)
        }
        json.put("modifiedTimestamp", preset.modifiedTimestamp)

        return json.toString(2)
    }

    fun deserializePresetFromJson(jsonString: String): BrushPreset? {
        return try {
            val json = JSONObject(jsonString)
            BrushPreset(
                id = json.optLong("id", System.currentTimeMillis()),
                name = json.optString("name", "Pincel Importado"),
                category = parseCategory(json.optString("category", "BASIC")),
                customCategory = if (json.has("customCategory") && !json.isNull("customCategory")) json.getString("customCategory") else null,
                tipShape = parseTipShape(json.optString("tipShape", "ROUND")),
                size = json.optDouble("size", 16.0).toFloat(),
                hardness = json.optDouble("hardness", 0.85).toFloat(),
                opacity = json.optDouble("opacity", 1.0).toFloat(),
                flow = json.optDouble("flow", 1.0).toFloat(),
                spacing = json.optDouble("spacing", 0.08).toFloat(),
                pressureSensitivity = json.optDouble("pressureSensitivity", 1.0).toFloat(),
                tiltSensitivity = json.optDouble("tiltSensitivity", 0.5).toFloat(),
                smoothing = json.optDouble("smoothing", 0.4).toFloat(),
                angle = json.optDouble("angle", 0.0).toFloat(),
                roundness = json.optDouble("roundness", 1.0).toFloat(),
                followStroke = json.optBoolean("followStroke", false),
                scatter = json.optDouble("scatter", 0.0).toFloat(),
                brushBlendMode = parseBlendMode(json.optString("brushBlendMode", "NORMAL")),
                pressureOpacity = json.optDouble("pressureOpacity", 0.75).toFloat(),
                grain = parseGrain(json),
                grainDepth = parseGrainDepth(json),
                grainScale = parseGrainScale(json),
                grainMoving = json.optBoolean("grainMoving", json.optBoolean("brushTextureEnabled", false)),
                dynamicsSizeEnabled = json.optBoolean("dynamicsSizeEnabled", true),
                dynamicsOpacityEnabled = json.optBoolean("dynamicsOpacityEnabled", true),
                dynamicsFlowEnabled = json.optBoolean("dynamicsFlowEnabled", false),
                dynamicsScatterEnabled = json.optBoolean("dynamicsScatterEnabled", false),
                wetMode = parseWetMode(json.optString("wetMode", "NONE")),
                pickup = json.optDouble("pickup", 0.0).toFloat(),
                deposit = json.optDouble("deposit", 1.0).toFloat(),
                smudge = json.optDouble("smudge", 0.0).toFloat(),
                dilution = json.optDouble("dilution", 0.0).toFloat(),
                persistence = json.optDouble("persistence", 0.5).toFloat(),
                wetness = json.optDouble("wetness", 0.0).toFloat(),
                wetEdges = json.optBoolean("wetEdges", false),
                wetEdgesIntensity = json.optDouble("wetEdgesIntensity", 0.0).toFloat(),
                paintLoadCapacity = json.optDouble("paintLoadCapacity", 1.0).toFloat(),
                customTipUri = if (json.has("customTipUri") && !json.isNull("customTipUri")) json.getString("customTipUri") else null,
                importedFrom = BrushFormat.JSON,
                modifiedTimestamp = json.optLong("modifiedTimestamp", System.currentTimeMillis()),
                edgeMode = parseEdgeMode(json),
                pressureCurveExponent = json.optDouble("pressureCurveExponent", 1.0).toFloat().coerceIn(0.25f, 3.0f),
                importAnalysisSummary = if (json.has("importAnalysisSummary") && !json.isNull("importAnalysisSummary")) json.getString("importAnalysisSummary") else null
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun parseCategory(str: String): BrushCategory {
        return try { BrushCategory.valueOf(str) } catch (_: Exception) { BrushCategory.CUSTOM }
    }

    private fun parseTipShape(str: String): BrushTipShape {
        return try { BrushTipShape.valueOf(str) } catch (_: Exception) { BrushTipShape.ROUND }
    }

    private fun parseBlendMode(str: String): BlendMode {
        return try { BlendMode.valueOf(str) } catch (_: Exception) { BlendMode.NORMAL }
    }

    private fun parseWetMode(str: String): WetMediaMode {
        return try { WetMediaMode.valueOf(str) } catch (_: Exception) { WetMediaMode.NONE }
    }

    private fun parseGrain(json: JSONObject): com.example.model.GrainType {
        if (json.has("grain")) {
            return try {
                com.example.model.GrainType.valueOf(json.optString("grain", "NONE"))
            } catch (_: Exception) {
                com.example.model.GrainType.NONE
            }
        }
        if (json.optBoolean("canvasPaperTextureEnabled", false)) return com.example.model.GrainType.PAPER
        if (json.optBoolean("brushTextureEnabled", false)) return com.example.model.GrainType.CHARCOAL
        return com.example.model.GrainType.NONE
    }

    private fun parseGrainDepth(json: JSONObject): Float {
        if (json.has("grainDepth")) return json.optDouble("grainDepth", 0.5).toFloat()
        if (json.has("canvasPaperTextureDepth")) return json.optDouble("canvasPaperTextureDepth", 0.4).toFloat()
        if (json.has("brushTextureDepth")) return json.optDouble("brushTextureDepth", 0.5).toFloat()
        return 0.5f
    }

    private fun parseGrainScale(json: JSONObject): Float {
        if (json.has("grainScale")) return json.optDouble("grainScale", 1.0).toFloat()
        if (json.has("canvasPaperTextureScale")) return json.optDouble("canvasPaperTextureScale", 1.0).toFloat()
        return 1.0f
    }

    private fun parseEdgeMode(json: JSONObject): BrushEdgeMode {
        val raw = json.optString("edgeMode", "")
        if (raw.isNotBlank()) {
            try { return BrushEdgeMode.valueOf(raw) } catch (_: Exception) {}
        }
        val h = json.optDouble("hardness", 0.85).toFloat()
        val tip = parseTipShape(json.optString("tipShape", "ROUND"))
        return BrushEdgeMode.fromHardness(h, tip)
    }
}
