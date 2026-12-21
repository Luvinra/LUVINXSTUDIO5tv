package com.example.brushengine.veyra.io

import com.example.brushengine.veyra.curve.VeyraCurve
import com.example.brushengine.veyra.curve.VeyraCurvePoint
import com.example.brushengine.veyra.curve.VeyraCurveType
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
import com.example.brushengine.veyra.resource.VeyraCompressionType
import com.example.brushengine.veyra.resource.VeyraResourceFormat
import com.example.brushengine.veyra.resource.VeyraResourceType
import com.example.brushengine.veyra.resource.VeyraTextureBlendMode
import com.example.brushengine.veyra.resource.VeyraTextureWrapping
import com.example.brushengine.veyra.validation.VeyraBrushValidator
import org.json.JSONArray
import org.json.JSONObject

/**
 * Serializador y Deserializador oficial del formato de archivo .VBR (Veyra Brush).
 * Formato robusto, estructurado en JSON con soporte de bloques binarios codificados en Base64.
 */
object VeyraBrushSerializer {

    const val VBR_MAGIC_HEADER = "VEYRA_BRUSH"
    const val CURRENT_FORMAT_VERSION = 1
    const val ENGINE_VERSION = "1.0.0"

    fun serialize(brush: VeyraBrushDefinition): String = serializeToVbr(brush)
    fun deserialize(json: String): VeyraBrushDefinition? = deserializeFromVbr(json)

    /**
     * Serializa una definición de pincel al formato .vbr (JSON).
     */
    fun serializeToVbr(brush: VeyraBrushDefinition): String {
        val root = JSONObject()
        root.put("magic", VBR_MAGIC_HEADER)
        root.put("formatVersion", CURRENT_FORMAT_VERSION)
        root.put("engineVersion", ENGINE_VERSION)

        // Metadata
        val meta = JSONObject()
        meta.put("brushId", brush.brushId)
        meta.put("name", brush.name)
        meta.put("author", brush.author)
        meta.put("description", brush.description)
        meta.put("category", brush.category)
        val tagsArr = JSONArray()
        brush.tags.forEach { tagsArr.put(it) }
        meta.put("tags", tagsArr)
        meta.put("createdAt", brush.createdAt)
        meta.put("modifiedAt", brush.modifiedAt)
        root.put("metadata", meta)

        // Stroke Parameters
        val stroke = JSONObject()
        stroke.put("diameter", brush.diameter.toDouble())
        stroke.put("minDiameterRatio", brush.minDiameterRatio.toDouble())
        stroke.put("spacingRatio", brush.spacingRatio.toDouble())
        stroke.put("hardness", brush.hardness.toDouble())
        stroke.put("roundness", brush.roundness.toDouble())
        stroke.put("angle", brush.angle.toDouble())
        stroke.put("followStroke", brush.followStroke)
        stroke.put("opacity", brush.opacity.toDouble())
        stroke.put("flow", brush.flow.toDouble())
        stroke.put("buildupMode", brush.buildupMode.name)
        stroke.put("blendMode", brush.blendMode.name)
        root.put("stroke", stroke)

        // Jitter & Scatter
        val jitter = JSONObject()
        jitter.put("sizeJitter", brush.sizeJitter.toDouble())
        jitter.put("angleJitter", brush.angleJitter.toDouble())
        jitter.put("scatter", brush.scatter.toDouble())
        jitter.put("positionJitter", brush.positionJitter.toDouble())
        val colorJit = JSONObject()
        colorJit.put("hueJitter", brush.colorJitter.hueJitter.toDouble())
        colorJit.put("saturationJitter", brush.colorJitter.saturationJitter.toDouble())
        colorJit.put("brightnessJitter", brush.colorJitter.brightnessJitter.toDouble())
        colorJit.put("colorVariation", brush.colorJitter.colorVariation.toDouble())
        jitter.put("colorJitter", colorJit)
        root.put("jitter", jitter)

        // Wet Media
        val wet = JSONObject()
        wet.put("wetEdges", brush.wetEdges)
        wet.put("wetEdgeStrength", brush.wetEdgeStrength.toDouble())
        wet.put("paintLoad", brush.paintLoad.toDouble())
        wet.put("smudge", brush.smudge.toDouble())
        wet.put("dilution", brush.dilution.toDouble())
        wet.put("mixing", brush.mixing.toDouble())
        wet.put("persistence", brush.persistence.toDouble())
        root.put("wetMedia", wet)

        // Stabilization
        val stab = JSONObject()
        stab.put("mode", brush.stabilizationMode.name)
        stab.put("weight", brush.stabilizationWeight.toDouble())
        stab.put("adaptiveResampling", brush.adaptiveResampling)
        root.put("stabilization", stab)

        // Tip Resource
        root.put("tipResource", serializeResource(brush.tipResource))

        // Texture
        brush.texture?.let { tex ->
            val texObj = JSONObject()
            tex.resource?.let { texObj.put("resource", serializeResource(it)) }
            texObj.put("scale", tex.scale.toDouble())
            texObj.put("rotation", tex.rotation.toDouble())
            texObj.put("depth", tex.depth.toDouble())
            texObj.put("contrast", tex.contrast.toDouble())
            texObj.put("mode", tex.mode.name)
            texObj.put("wrapping", tex.wrapping.name)
            texObj.put("followStroke", tex.followStroke)
            texObj.put("canvasPaperTextureEnabled", tex.canvasPaperTextureEnabled)
            texObj.put("canvasPaperTextureDepth", tex.canvasPaperTextureDepth.toDouble())
            texObj.put("canvasPaperTextureScale", tex.canvasPaperTextureScale.toDouble())
            root.put("texture", texObj)
        }

        // Dynamics Mappings
        val dynArray = JSONArray()
        brush.dynamics.forEach { dyn ->
            val dynObj = JSONObject()
            dynObj.put("input", dyn.input.name)
            dynObj.put("output", dyn.output.name)
            dynObj.put("enabled", dyn.enabled)
            dynObj.put("minOutputRatio", dyn.minOutputRatio.toDouble())
            dynObj.put("maxOutputRatio", dyn.maxOutputRatio.toDouble())
            dynObj.put("invert", dyn.invert)
            dynObj.put("curve", serializeCurve(dyn.curve))
            dynArray.put(dynObj)
        }
        root.put("dynamics", dynArray)

        // Named Curves
        val curvesObj = JSONObject()
        brush.curves.forEach { (k, v) ->
            curvesObj.put(k, serializeCurve(v))
        }
        root.put("curves", curvesObj)

        // Extra Properties
        val extraObj = JSONObject()
        brush.extraProperties.forEach { (k, v) -> extraObj.put(k, v) }
        root.put("extraProperties", extraObj)

        return root.toString(2)
    }

    /**
     * Deserializa un archivo/string .vbr en un [VeyraBrushDefinition] saneado y listo para usar.
     */
    fun deserializeFromVbr(vbrContent: String): VeyraBrushDefinition? {
        return try {
            val root = JSONObject(vbrContent)

            // Validar Magic Header si existe (tolerante con json puro)
            val magic = root.optString("magic", "")
            val formatVersion = root.optInt("formatVersion", 1)

            val meta = root.optJSONObject("metadata") ?: JSONObject()
            val stroke = root.optJSONObject("stroke") ?: JSONObject()
            val jitter = root.optJSONObject("jitter") ?: JSONObject()
            val colorJit = jitter.optJSONObject("colorJitter") ?: JSONObject()
            val wet = root.optJSONObject("wetMedia") ?: JSONObject()
            val stab = root.optJSONObject("stabilization") ?: JSONObject()

            val tagsList = ArrayList<String>()
            val tagsArr = meta.optJSONArray("tags")
            if (tagsArr != null) {
                for (i in 0 until tagsArr.length()) {
                    tagsList.add(tagsArr.getString(i))
                }
            }

            // Dynamics
            val dynList = ArrayList<VeyraDynamicMapping>()
            val dynArr = root.optJSONArray("dynamics")
            if (dynArr != null) {
                for (i in 0 until dynArr.length()) {
                    val dObj = dynArr.getJSONObject(i)
                    dynList.add(
                        VeyraDynamicMapping(
                            input = parseDynamicInput(dObj.optString("input")),
                            output = parseDynamicOutput(dObj.optString("output")),
                            enabled = dObj.optBoolean("enabled", true),
                            minOutputRatio = dObj.optDouble("minOutputRatio", 0.0).toFloat(),
                            maxOutputRatio = dObj.optDouble("maxOutputRatio", 1.0).toFloat(),
                            invert = dObj.optBoolean("invert", false),
                            curve = deserializeCurve(dObj.optJSONObject("curve"))
                        )
                    )
                }
            }

            // Curves
            val curvesMap = HashMap<String, VeyraCurve>()
            val curvesObj = root.optJSONObject("curves")
            if (curvesObj != null) {
                val keys = curvesObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    curvesMap[k] = deserializeCurve(curvesObj.optJSONObject(k))
                }
            }

            // Tip Resource
            val tipRes = deserializeResource(root.optJSONObject("tipResource"))

            // Texture
            val texObj = root.optJSONObject("texture")
            val texDef = if (texObj != null) {
                VeyraBrushTextureDefinition(
                    resource = deserializeResource(texObj.optJSONObject("resource")),
                    scale = texObj.optDouble("scale", 1.0).toFloat(),
                    rotation = texObj.optDouble("rotation", 0.0).toFloat(),
                    depth = texObj.optDouble("depth", 0.5).toFloat(),
                    contrast = texObj.optDouble("contrast", 1.0).toFloat(),
                    mode = parseTextureMode(texObj.optString("mode")),
                    wrapping = parseTextureWrapping(texObj.optString("wrapping")),
                    followStroke = texObj.optBoolean("followStroke", false),
                    canvasPaperTextureEnabled = texObj.optBoolean("canvasPaperTextureEnabled", false),
                    canvasPaperTextureDepth = texObj.optDouble("canvasPaperTextureDepth", 0.4).toFloat(),
                    canvasPaperTextureScale = texObj.optDouble("canvasPaperTextureScale", 1.0).toFloat()
                )
            } else null

            // Extra properties
            val extraProps = HashMap<String, String>()
            val extraObj = root.optJSONObject("extraProperties")
            if (extraObj != null) {
                val eKeys = extraObj.keys()
                while (eKeys.hasNext()) {
                    val ek = eKeys.next()
                    extraProps[ek] = extraObj.optString(ek, "")
                }
            }

            val rawDef = VeyraBrushDefinition(
                brushId = meta.optString("brushId", "vbr_${System.currentTimeMillis()}"),
                name = meta.optString("name", "Pincel Veyra"),
                author = meta.optString("author", "Veyra Artist"),
                description = meta.optString("description", ""),
                category = meta.optString("category", "General"),
                tags = tagsList,
                formatVersion = formatVersion,
                engineVersion = root.optString("engineVersion", ENGINE_VERSION),
                createdAt = meta.optLong("createdAt", System.currentTimeMillis()),
                modifiedAt = meta.optLong("modifiedAt", System.currentTimeMillis()),
                diameter = stroke.optDouble("diameter", 24.0).toFloat(),
                minDiameterRatio = stroke.optDouble("minDiameterRatio", 0.1).toFloat(),
                spacingRatio = stroke.optDouble("spacingRatio", 0.08).toFloat(),
                hardness = stroke.optDouble("hardness", 0.85).toFloat(),
                roundness = stroke.optDouble("roundness", 1.0).toFloat(),
                angle = stroke.optDouble("angle", 0.0).toFloat(),
                followStroke = stroke.optBoolean("followStroke", false),
                opacity = stroke.optDouble("opacity", 1.0).toFloat(),
                flow = stroke.optDouble("flow", 1.0).toFloat(),
                buildupMode = parseBuildupMode(stroke.optString("buildupMode")),
                blendMode = parseBlendMode(stroke.optString("blendMode")),
                sizeJitter = jitter.optDouble("sizeJitter", 0.0).toFloat(),
                angleJitter = jitter.optDouble("angleJitter", 0.0).toFloat(),
                scatter = jitter.optDouble("scatter", 0.0).toFloat(),
                positionJitter = jitter.optDouble("positionJitter", 0.0).toFloat(),
                colorJitter = VeyraColorJitter(
                    hueJitter = colorJit.optDouble("hueJitter", 0.0).toFloat(),
                    saturationJitter = colorJit.optDouble("saturationJitter", 0.0).toFloat(),
                    brightnessJitter = colorJit.optDouble("brightnessJitter", 0.0).toFloat(),
                    colorVariation = colorJit.optDouble("colorVariation", 0.0).toFloat()
                ),
                wetEdges = wet.optBoolean("wetEdges", false),
                wetEdgeStrength = wet.optDouble("wetEdgeStrength", 0.0).toFloat(),
                paintLoad = wet.optDouble("paintLoad", 1.0).toFloat(),
                smudge = wet.optDouble("smudge", 0.0).toFloat(),
                dilution = wet.optDouble("dilution", 0.0).toFloat(),
                mixing = wet.optDouble("mixing", 0.0).toFloat(),
                persistence = wet.optDouble("persistence", 0.5).toFloat(),
                stabilizationMode = parseStabMode(stab.optString("mode")),
                stabilizationWeight = stab.optDouble("weight", 0.4).toFloat(),
                adaptiveResampling = stab.optBoolean("adaptiveResampling", true),
                tipResource = tipRes,
                texture = texDef,
                dynamics = if (dynList.isNotEmpty()) dynList else VeyraBrushDefinition.defaultDynamics(),
                curves = if (curvesMap.isNotEmpty()) curvesMap else mapOf("pressure" to VeyraCurve.softPressure()),
                extraProperties = extraProps
            )

            // Validar y sanitizar
            VeyraBrushValidator.validateAndSanitize(rawDef).sanitizedDefinition
        } catch (_: Exception) {
            null
        }
    }

    private fun serializeResource(res: VeyraBrushResource): JSONObject {
        val obj = JSONObject()
        obj.put("resourceId", res.resourceId)
        obj.put("type", res.type.name)
        obj.put("width", res.width)
        obj.put("height", res.height)
        obj.put("format", res.format.name)
        obj.put("compression", res.compression.name)
        res.encodedData?.let { obj.put("encodedData", it) }
        val pObj = JSONObject()
        res.proceduralParams.forEach { (k, v) -> pObj.put(k, v.toDouble()) }
        obj.put("proceduralParams", pObj)
        return obj
    }

    private fun deserializeResource(obj: JSONObject?): VeyraBrushResource {
        if (obj == null) return VeyraBrushResource.createProcedural(VeyraResourceType.PROCEDURAL_CIRCLE)
        val pMap = HashMap<String, Float>()
        val pObj = obj.optJSONObject("proceduralParams")
        if (pObj != null) {
            val keys = pObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                pMap[k] = pObj.optDouble(k, 0.0).toFloat()
            }
        }
        return VeyraBrushResource(
            resourceId = obj.optString("resourceId", "res_${System.currentTimeMillis()}"),
            type = parseResourceType(obj.optString("type")),
            width = obj.optInt("width", 128),
            height = obj.optInt("height", 128),
            format = parseResourceFormat(obj.optString("format")),
            compression = parseCompression(obj.optString("compression")),
            encodedData = if (obj.has("encodedData")) obj.getString("encodedData") else null,
            proceduralParams = pMap
        )
    }

    private fun serializeCurve(curve: VeyraCurve): JSONObject {
        val obj = JSONObject()
        obj.put("type", curve.type.name)
        val ptsArr = JSONArray()
        curve.controlPoints.forEach { pt ->
            val pObj = JSONObject()
            pObj.put("x", pt.x.toDouble())
            pObj.put("y", pt.y.toDouble())
            ptsArr.put(pObj)
        }
        obj.put("points", ptsArr)
        return obj
    }

    private fun deserializeCurve(obj: JSONObject?): VeyraCurve {
        if (obj == null) return VeyraCurve.linear()
        val type = try { VeyraCurveType.valueOf(obj.optString("type")) } catch (_: Exception) { VeyraCurveType.LINEAR }
        val pts = ArrayList<VeyraCurvePoint>()
        val ptsArr = obj.optJSONArray("points")
        if (ptsArr != null) {
            for (i in 0 until ptsArr.length()) {
                val p = ptsArr.getJSONObject(i)
                pts.add(VeyraCurvePoint(p.optDouble("x", 0.0).toFloat(), p.optDouble("y", 0.0).toFloat()))
            }
        }
        return if (pts.size >= 2) VeyraCurve(type, pts) else VeyraCurve.linear()
    }

    private fun parseDynamicInput(str: String): VeyraDynamicInput = try { VeyraDynamicInput.valueOf(str) } catch (_: Exception) { VeyraDynamicInput.NONE }
    private fun parseDynamicOutput(str: String): VeyraDynamicOutput = try { VeyraDynamicOutput.valueOf(str) } catch (_: Exception) { VeyraDynamicOutput.SIZE }
    private fun parseBuildupMode(str: String): VeyraBuildupMode = try { VeyraBuildupMode.valueOf(str) } catch (_: Exception) { VeyraBuildupMode.NORMAL }
    private fun parseBlendMode(str: String): VeyraBlendMode = try { VeyraBlendMode.valueOf(str) } catch (_: Exception) { VeyraBlendMode.NORMAL }
    private fun parseStabMode(str: String): VeyraStabilizationMode = try { VeyraStabilizationMode.valueOf(str) } catch (_: Exception) { VeyraStabilizationMode.NORMAL }
    private fun parseResourceType(str: String): VeyraResourceType = try { VeyraResourceType.valueOf(str) } catch (_: Exception) { VeyraResourceType.PROCEDURAL_CIRCLE }
    private fun parseResourceFormat(str: String): VeyraResourceFormat = try { VeyraResourceFormat.valueOf(str) } catch (_: Exception) { VeyraResourceFormat.ALPHA_8 }
    private fun parseCompression(str: String): VeyraCompressionType = try { VeyraCompressionType.valueOf(str) } catch (_: Exception) { VeyraCompressionType.NONE }
    private fun parseTextureMode(str: String): VeyraTextureBlendMode = try { VeyraTextureBlendMode.valueOf(str) } catch (_: Exception) { VeyraTextureBlendMode.MULTIPLY }
    private fun parseTextureWrapping(str: String): VeyraTextureWrapping = try { VeyraTextureWrapping.valueOf(str) } catch (_: Exception) { VeyraTextureWrapping.REPEAT }
}
