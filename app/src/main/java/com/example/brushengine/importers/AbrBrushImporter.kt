package com.example.brushengine.importers

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.example.brushengine.dynamics.BrushDynamicsConfig
import com.example.brushengine.dynamics.DynamicConnector
import com.example.brushengine.dynamics.DynamicInputSource
import com.example.brushengine.exporters.AnalyzedGrainResult
import com.example.brushengine.exporters.BrushParamAnalyzer
import com.example.brushengine.presets.BrushPresetDefinition
import com.example.brushengine.tips.BrushTipDefinition
import com.example.brushengine.tips.TipShapeType
import com.example.model.BlendMode
import com.example.model.BrushEdgeMode
import com.example.model.GrainType
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt

/**
 * Motor de importación y análisis de alta fidelidad para pinceles de Adobe Photoshop (.ABR).
 * Analiza y preserva:
 * - Bloques '8BIMsamp' (8 y 16 bits, PackBits RLE y raw, con soporte de metadatos v6.1/v6.2/CC/CS)
 * - Bloques '8BIMpatt' (texturas de papel/grano incrustadas en la librería de pinceles)
 * - Bloques '8BIMdesc' (ActionDescriptors v16 con dinámicas anidadas szVr/opVr/prVr/angleDynamics/Txtr,
 *   curvas de presión Hrzn/Vrtc en Pt/Crv/Mpng, modos de fusión BlnM y bordes húmedos Wtdg)
 * - Mejora de punta (eliminación de halo residual, borde seguro anti-recorte, reescalado limpio)
 */
class AbrBrushImporter : BrushImporter {

    private val idCounter = AtomicLong(1L)

    override fun canImport(extension: String): Boolean {
        return extension.equals("abr", ignoreCase = true)
    }

    override fun importBrush(inputStream: InputStream, originalFileName: String): BrushImportResult {
        val importedBrushes = ArrayList<BrushPresetDefinition>()

        try {
            val allBytes = inputStream.readBytes()
            if (allBytes.size < 4) {
                return BrushImportResult(
                    status = ImportCompatibilityLevel.UNSUPPORTED,
                    brushes = emptyList(),
                    notes = "El archivo ABR está vacío o incompleto."
                )
            }

            val buffer = ByteBuffer.wrap(allBytes).order(ByteOrder.BIG_ENDIAN)
            val version = buffer.short.toInt()

            if (version == 1 || version == 2) {
                parseLegacyAbr(buffer, version, originalFileName, importedBrushes)
            } else {
                parseModernAbr(allBytes, originalFileName, importedBrushes)
            }

            return if (importedBrushes.isNotEmpty()) {
                BrushImportResult(
                    status = ImportCompatibilityLevel.FULL,
                    brushes = importedBrushes,
                    notes = "Se importaron ${importedBrushes.size} pinceles con análisis de punta, textura y curvas desde $originalFileName."
                )
            } else {
                BrushImportResult(
                    status = ImportCompatibilityLevel.UNSUPPORTED,
                    brushes = emptyList(),
                    notes = "No se pudieron decodificar pinceles válidos en el archivo ABR."
                )
            }
        } catch (e: Exception) {
            return BrushImportResult(
                status = ImportCompatibilityLevel.UNSUPPORTED,
                brushes = emptyList(),
                notes = "Error procesando el archivo ABR: ${e.localizedMessage ?: "Formato no compatible"}"
            )
        }
    }

    private fun parseLegacyAbr(
        buffer: ByteBuffer,
        version: Int,
        originalFileName: String,
        outputList: ArrayList<BrushPresetDefinition>
    ) {
        val count = buffer.short.toInt()
        for (i in 0 until count) {
            if (buffer.remaining() < 6) break
            val brushType = buffer.short.toInt()
            val recordSize = buffer.int

            val startPos = buffer.position()
            val endPos = (startPos + recordSize).coerceAtMost(buffer.limit())

            try {
                if (brushType == 1) {
                    buffer.position(startPos + 4)
                    val spacing = if (buffer.remaining() >= 2) buffer.short.toInt().coerceIn(1, 1000) / 100f else 0.1f
                    val top = buffer.short.toInt()
                    val left = buffer.short.toInt()
                    val bottom = buffer.short.toInt()
                    val right = buffer.short.toInt()

                    val w = (right - left).coerceIn(1, 4096)
                    val h = (bottom - top).coerceIn(1, 4096)
                    val depth = buffer.short.toInt()
                    val isRle = buffer.get().toInt() != 0

                    val rawBitmap = if (isRle) {
                        decodePackBitsBitmap(buffer, w, h, depth)
                    } else {
                        decodeRawBitmap(buffer, w, h, depth)
                    }

                    if (rawBitmap != null) {
                        val analyzed = BrushParamAnalyzer.analyzeTipBitmap(rawBitmap)
                        val isPixelCrisp = analyzed.isSquareLike && analyzed.estimatedHardness > 0.9f
                        val enhanced = BrushParamAnalyzer.enhanceImportedTipBitmap(rawBitmap, isPixelCrisp)
                        if (enhanced !== rawBitmap && !rawBitmap.isRecycled) rawBitmap.recycle()

                        val grainType = analyzed.suggestedGrainType
                        val summary = BrushParamAnalyzer.buildImportSummary(
                            tipWidth = enhanced.width,
                            tipHeight = enhanced.height,
                            edgeMode = analyzed.estimatedEdgeMode,
                            blendMode = BlendMode.NORMAL,
                            curveExponent = 1.0f,
                            grainType = grainType,
                            hasCustomGrain = false,
                            wetEdges = false
                        )

                        outputList.add(
                            BrushPresetDefinition(
                                id = "abr_${System.currentTimeMillis()}_${idCounter.getAndIncrement()}",
                                name = "$originalFileName #${i + 1}",
                                category = originalFileName,
                                diameter = maxOf(enhanced.width, enhanced.height).toFloat(),
                                spacingRatio = spacing,
                                angle = analyzed.estimatedAngle,
                                tip = BrushTipDefinition(
                                    type = if (analyzed.isSquareLike) TipShapeType.SQUARE else TipShapeType.SAMPLED_BITMAP,
                                    hardness = analyzed.estimatedHardness,
                                    roundness = analyzed.estimatedRoundness,
                                    sampledMask = enhanced
                                ),
                                dynamics = BrushDynamicsConfig(
                                    sizeDynamics = DynamicConnector(source = DynamicInputSource.PRESSURE, enabled = true),
                                    opacityDynamics = DynamicConnector(source = DynamicInputSource.PRESSURE, enabled = true)
                                ),
                                edgeMode = analyzed.estimatedEdgeMode,
                                grainType = grainType,
                                importAnalysisSummary = summary
                            )
                        )
                    }
                } else if (brushType == 2) {
                    buffer.position(startPos + 2)
                    val spacing = buffer.short.toInt().coerceIn(1, 1000) / 100f
                    val diameter = buffer.short.toInt().toFloat().coerceIn(1f, 500f)
                    val roundness = buffer.short.toInt() / 100f
                    val angle = buffer.short.toInt().toFloat()
                    val hardness = if (version == 2 && buffer.remaining() >= 2) buffer.short.toInt() / 100f else 0.8f
                    val edgeMode = BrushEdgeMode.fromHardness(hardness)
                    val summary = BrushParamAnalyzer.buildImportSummary(
                        tipWidth = null,
                        tipHeight = null,
                        edgeMode = edgeMode,
                        blendMode = BlendMode.NORMAL,
                        curveExponent = 1.0f,
                        grainType = GrainType.NONE,
                        hasCustomGrain = false,
                        wetEdges = false
                    )

                    outputList.add(
                        BrushPresetDefinition(
                            id = "abr_${System.currentTimeMillis()}_${idCounter.getAndIncrement()}",
                            name = "$originalFileName #${i + 1} (Redondo)",
                            category = originalFileName,
                            diameter = diameter,
                            spacingRatio = spacing,
                            angle = angle,
                            tip = BrushTipDefinition(
                                type = TipShapeType.ROUND_HARD,
                                hardness = hardness,
                                roundness = roundness
                            ),
                            edgeMode = edgeMode,
                            importAnalysisSummary = summary
                        )
                    )
                }
            } catch (_: Exception) {
            } finally {
                buffer.position(endPos)
            }
        }
    }

    private fun parseModernAbr(
        allBytes: ByteArray,
        originalFileName: String,
        outputList: ArrayList<BrushPresetDefinition>
    ) {
        val sampledBitmaps = ArrayList<SampledTipItem>()
        val embeddedPatterns = ArrayList<EmbeddedPatternItem>()
        val parsedDescriptors = ArrayList<ParsedPresetDescriptor>()

        var index = 0
        val length = allBytes.size

        while (index < length - 8) {
            if (allBytes[index] == '8'.code.toByte() &&
                allBytes[index + 1] == 'B'.code.toByte() &&
                (allBytes[index + 2] == 'I'.code.toByte() || allBytes[index + 2] == 'M'.code.toByte()) &&
                (allBytes[index + 3] == 'M'.code.toByte() || allBytes[index + 3] == 'S'.code.toByte())
            ) {
                val tagOffset = index + 4
                if (tagOffset + 8 > length) break

                val key = String(allBytes, tagOffset, 4, Charsets.US_ASCII)
                val blockSize = ((allBytes[tagOffset + 4].toInt() and 0xFF) shl 24) or
                    ((allBytes[tagOffset + 5].toInt() and 0xFF) shl 16) or
                    ((allBytes[tagOffset + 6].toInt() and 0xFF) shl 8) or
                    (allBytes[tagOffset + 7].toInt() and 0xFF)

                val blockStart = tagOffset + 8
                val blockEnd = (blockStart + blockSize).coerceAtMost(length)

                if (blockSize > 0 && blockStart < length) {
                    when (key) {
                        "samp" -> parseSampBlock(allBytes, blockStart, blockEnd, sampledBitmaps)
                        "patt" -> parsePattBlock(allBytes, blockStart, blockEnd, embeddedPatterns)
                        "desc" -> parseDescBlock(allBytes, blockStart, blockEnd, parsedDescriptors)
                    }
                }

                index = blockEnd
                if (index % 2 != 0) index++
            } else {
                index++
            }
        }

        if (parsedDescriptors.isNotEmpty()) {
            for (i in parsedDescriptors.indices) {
                val desc = parsedDescriptors[i]
                val tipItem = if (sampledBitmaps.isNotEmpty()) {
                    sampledBitmaps.find { it.id == desc.sampledDataId }
                        ?: sampledBitmaps.find { desc.sampledDataId.isNotBlank() && it.id.contains(desc.sampledDataId, ignoreCase = true) }
                        ?: sampledBitmaps.getOrNull(i % sampledBitmaps.size)
                } else null

                val rawBmp = tipItem?.bitmap
                val analyzed = rawBmp?.let { BrushParamAnalyzer.analyzeTipBitmap(it) }
                val finalHardness = (desc.hardness ?: analyzed?.estimatedHardness ?: 0.85f).coerceIn(0f, 1f)
                val finalEdgeMode = desc.edgeMode
                    ?: analyzed?.estimatedEdgeMode
                    ?: BrushEdgeMode.fromHardness(finalHardness)
                val finalRoundness = (desc.roundness ?: analyzed?.estimatedRoundness ?: 1.0f).coerceIn(0.05f, 1.0f)
                val finalAngle = desc.angle ?: analyzed?.estimatedAngle ?: 0f

                val enhancedTip = rawBmp?.let {
                    val pixelCrisp = analyzed?.isSquareLike == true && finalHardness > 0.9f
                    BrushParamAnalyzer.enhanceImportedTipBitmap(it, preservePixelCrisp = pixelCrisp)
                }

                val tipType = desc.tipShape ?: when {
                    enhancedTip != null -> TipShapeType.SAMPLED_BITMAP
                    finalHardness < 0.2f -> TipShapeType.ROUND_SOFT
                    else -> TipShapeType.ROUND_HARD
                }

                val curveRes = if (desc.curvePoints.size >= 2) {
                    BrushParamAnalyzer.analyzeCurvePoints(desc.curvePoints)
                } else null
                val curveExponent = (desc.pressureCurveExponent ?: curveRes?.exponent ?: 1.0f).coerceIn(0.25f, 3.0f)
                val finalMinSizeRatio = (desc.minSizeRatio ?: curveRes?.minOutputRatio ?: 0.1f).coerceIn(0.01f, 0.95f)

                val matchedPattern = resolvePatternForDescriptor(desc, embeddedPatterns)
                val finalGrainType = when {
                    desc.grainType != GrainType.NONE -> desc.grainType
                    matchedPattern != null -> matchedPattern.analyzed.inferredGrainType
                    desc.useTexture -> GrainType.PAPER
                    analyzed != null && analyzed.internalTextureScore > 0.30f -> analyzed.suggestedGrainType
                    else -> GrainType.NONE
                }

                val presetName = desc.name.ifBlank { "$originalFileName #${i + 1}" }
                val diameter = if (desc.diameter > 0f) {
                    desc.diameter
                } else {
                    maxOf(enhancedTip?.width ?: 32, enhancedTip?.height ?: 32).toFloat()
                }

                val summary = BrushParamAnalyzer.buildImportSummary(
                    tipWidth = enhancedTip?.width,
                    tipHeight = enhancedTip?.height,
                    edgeMode = finalEdgeMode,
                    blendMode = desc.blendMode,
                    curveExponent = curveExponent,
                    grainType = finalGrainType,
                    hasCustomGrain = matchedPattern != null,
                    wetEdges = desc.wetEdges
                )

                outputList.add(
                    BrushPresetDefinition(
                        id = "abr_${System.currentTimeMillis()}_${idCounter.getAndIncrement()}",
                        name = presetName,
                        category = originalFileName,
                        diameter = diameter,
                        spacingRatio = desc.spacing.coerceIn(0.01f, 2.0f),
                        opacity = desc.opacity.coerceIn(0.05f, 1.0f),
                        flow = desc.flow.coerceIn(0.05f, 1.0f),
                        angle = finalAngle,
                        scatter = desc.scatter.coerceIn(0f, 3f),
                        blendMode = BrushParamAnalyzer.toBrushBlendMode(desc.blendMode),
                        tip = BrushTipDefinition(
                            type = tipType,
                            hardness = finalHardness,
                            roundness = finalRoundness,
                            angleOffset = finalAngle,
                            sampledMask = enhancedTip
                        ),
                        dynamics = BrushDynamicsConfig(
                            sizeDynamics = DynamicConnector(
                                source = if (desc.useSizePressure) DynamicInputSource.PRESSURE else DynamicInputSource.NONE,
                                enabled = desc.useSizePressure,
                                minOutputRatio = finalMinSizeRatio
                            ),
                            opacityDynamics = DynamicConnector(
                                source = if (desc.useOpacityPressure) DynamicInputSource.PRESSURE else DynamicInputSource.NONE,
                                enabled = desc.useOpacityPressure
                            ),
                            flowDynamics = DynamicConnector(
                                source = if (desc.useFlowPressure) DynamicInputSource.PRESSURE else DynamicInputSource.NONE,
                                enabled = desc.useFlowPressure
                            )
                        ),
                        stabilizationWeight = desc.smoothing.coerceIn(0f, 0.95f),
                        edgeMode = finalEdgeMode,
                        minSizeRatio = finalMinSizeRatio,
                        pressureSensitivity = desc.pressureSensitivity,
                        tiltSensitivity = desc.tiltSensitivity,
                        followStroke = desc.followStroke,
                        jitterSize = desc.jitterSize,
                        jitterAngle = desc.jitterAngle,
                        scatterCount = desc.scatterCount,
                        grainType = finalGrainType,
                        grainDepth = desc.grainDepth,
                        grainScale = desc.grainScale,
                        grainMoving = desc.grainMoving,
                        wetEdges = desc.wetEdges,
                        wetEdgesIntensity = desc.wetEdgesIntensity,
                        pressureCurveExponent = curveExponent,
                        customGrainBitmap = matchedPattern?.analyzed?.bitmap,
                        importAnalysisSummary = summary
                    )
                )
            }
        } else if (sampledBitmaps.isNotEmpty()) {
            val defaultPattern = embeddedPatterns.firstOrNull()
            for (i in sampledBitmaps.indices) {
                val item = sampledBitmaps[i]
                val rawBmp = item.bitmap
                val analyzed = BrushParamAnalyzer.analyzeTipBitmap(rawBmp)
                val pixelCrisp = analyzed.isSquareLike && analyzed.estimatedHardness > 0.9f
                val enhanced = BrushParamAnalyzer.enhanceImportedTipBitmap(rawBmp, preservePixelCrisp = pixelCrisp)
                val diameter = maxOf(enhanced.width, enhanced.height).toFloat()
                val grainType = defaultPattern?.analyzed?.inferredGrainType ?: analyzed.suggestedGrainType

                val summary = BrushParamAnalyzer.buildImportSummary(
                    tipWidth = enhanced.width,
                    tipHeight = enhanced.height,
                    edgeMode = analyzed.estimatedEdgeMode,
                    blendMode = BlendMode.NORMAL,
                    curveExponent = 1.0f,
                    grainType = grainType,
                    hasCustomGrain = defaultPattern != null,
                    wetEdges = false
                )

                outputList.add(
                    BrushPresetDefinition(
                        id = "abr_${System.currentTimeMillis()}_${idCounter.getAndIncrement()}",
                        name = if (item.name.isNotBlank()) item.name else "$originalFileName #${i + 1}",
                        category = originalFileName,
                        diameter = diameter,
                        spacingRatio = 0.08f,
                        angle = analyzed.estimatedAngle,
                        tip = BrushTipDefinition(
                            type = if (analyzed.isSquareLike) TipShapeType.SQUARE else TipShapeType.SAMPLED_BITMAP,
                            hardness = analyzed.estimatedHardness,
                            roundness = analyzed.estimatedRoundness,
                            sampledMask = enhanced
                        ),
                        dynamics = BrushDynamicsConfig(
                            sizeDynamics = DynamicConnector(source = DynamicInputSource.PRESSURE, enabled = true),
                            opacityDynamics = DynamicConnector(source = DynamicInputSource.PRESSURE, enabled = true)
                        ),
                        edgeMode = analyzed.estimatedEdgeMode,
                        grainType = grainType,
                        customGrainBitmap = defaultPattern?.analyzed?.bitmap,
                        importAnalysisSummary = summary
                    )
                )
            }
        }
    }

    private fun resolvePatternForDescriptor(
        desc: ParsedPresetDescriptor,
        patterns: List<EmbeddedPatternItem>
    ): EmbeddedPatternItem? {
        if (patterns.isEmpty()) return null
        if (desc.texturePatternId.isNotBlank()) {
            patterns.find { it.id.equals(desc.texturePatternId, ignoreCase = true) }?.let { return it }
        }
        if (desc.texturePatternName.isNotBlank()) {
            patterns.find { it.name.equals(desc.texturePatternName, ignoreCase = true) }?.let { return it }
        }
        if (desc.useTexture || desc.grainType != GrainType.NONE) {
            return patterns.firstOrNull()
        }
        return null
    }

    private fun parseSampBlock(
        bytes: ByteArray,
        start: Int,
        end: Int,
        outputList: ArrayList<SampledTipItem>
    ) {
        var pos = start
        var itemCounter = 0

        while (pos + 12 < end) {
            val itemLength = ((bytes[pos].toInt() and 0xFF) shl 24) or
                ((bytes[pos + 1].toInt() and 0xFF) shl 16) or
                ((bytes[pos + 2].toInt() and 0xFF) shl 8) or
                (bytes[pos + 3].toInt() and 0xFF)

            val itemEnd = (pos + 4 + itemLength).coerceAtMost(end)
            if (itemLength <= 0 || itemEnd <= pos + 4) {
                pos += 4
                continue
            }

            var itemPos = pos + 4

            try {
                val idLen = bytes[itemPos].toInt() and 0xFF
                val sampleId: String
                if (idLen in 1..128 && itemPos + 1 + idLen < itemEnd) {
                    sampleId = String(bytes, itemPos + 1, idLen, Charsets.UTF_8).trim('\u0000')
                    itemPos += 1 + idLen
                } else {
                    sampleId = "sample_${itemCounter++}"
                }

                // Buscar cabecera válida dentro del rango tras el ID (0B en exportador propio, ~47B en v6.1, ~264B en CS/CC)
                val headerOffset = findSampleHeaderOffset(bytes, itemPos, itemEnd)
                if (headerOffset in itemPos until itemEnd - 10) {
                    val buf = ByteBuffer.wrap(bytes, headerOffset, itemEnd - headerOffset)
                        .slice()
                        .order(ByteOrder.BIG_ENDIAN)

                    val top: Int
                    val left: Int
                    val bottom: Int
                    val right: Int

                    if (looksLikeShortBounds(bytes, headerOffset, itemEnd)) {
                        top = buf.short.toInt()
                        left = buf.short.toInt()
                        bottom = buf.short.toInt()
                        right = buf.short.toInt()
                    } else if (buf.remaining() >= 19) {
                        top = buf.int
                        left = buf.int
                        bottom = buf.int
                        right = buf.int
                    } else {
                        pos = alignNextSampOffset(itemEnd, start, end)
                        continue
                    }

                    val w = (right - left).coerceIn(1, 4096)
                    val h = (bottom - top).coerceIn(1, 4096)

                    if (buf.remaining() >= 3) {
                        val depth = buf.short.toInt()
                        val compression = buf.get().toInt() and 0xFF

                        val bitmap: Bitmap? = if (compression == 1) {
                            decodeRleScanlines(buf, w, h, depth)
                        } else {
                            decodeRawBitmap(buf, w, h, depth)
                        }

                        if (bitmap != null) {
                            outputList.add(SampledTipItem(sampleId, bitmap, sampleId))
                        }
                    }
                }
            } catch (_: Exception) {
            }

            pos = alignNextSampOffset(itemEnd, start, end)
        }
    }

    private fun alignNextSampOffset(itemEnd: Int, blockStart: Int, blockEnd: Int): Int {
        var next = itemEnd
        // Photoshop alinea entradas samp a múltiplo de 4 bytes relativo al inicio del bloque samp o sin relleno
        val mod = (next - blockStart) % 4
        if (mod != 0 && next + (4 - mod) <= blockEnd) {
            var allZero = true
            for (k in 0 until (4 - mod)) {
                if (next + k >= blockEnd) break
            }
            if (allZero && mod == 0) return next
        }
        return itemEnd
    }

    private fun findSampleHeaderOffset(bytes: ByteArray, from: Int, itemEnd: Int): Int {
        // Primero comprobar posición directa sin desplazamiento
        if (looksLikeValidIntSampleHeader(bytes, from, itemEnd) || looksLikeShortBounds(bytes, from, itemEnd)) {
            return from
        }
        val maxSearch = minOf(from + 380, itemEnd - 19)
        for (offset in (from + 1)..maxSearch) {
            if (looksLikeValidIntSampleHeader(bytes, offset, itemEnd)) {
                return offset
            }
        }
        // Fallback: saltar ceros iniciales y probar short bounds
        var pos = from
        while (pos < itemEnd && bytes[pos] == 0.toByte()) pos++
        if (looksLikeValidIntSampleHeader(bytes, pos, itemEnd) || looksLikeShortBounds(bytes, pos, itemEnd)) {
            return pos
        }
        return -1
    }

    private fun looksLikeValidIntSampleHeader(bytes: ByteArray, offset: Int, end: Int): Boolean {
        if (offset < 0 || offset + 19 > end) return false
        val b = ByteBuffer.wrap(bytes, offset, end - offset).order(ByteOrder.BIG_ENDIAN)
        val top = b.int
        val left = b.int
        val bottom = b.int
        val right = b.int
        if (top !in 0..8192 || left !in 0..8192) return false
        val w = right - left
        val h = bottom - top
        if (w !in 1..4096 || h !in 1..4096) return false

        val depth = b.short.toInt()
        if (depth != 8 && depth != 16) return false
        val comp = b.get().toInt() and 0xFF
        if (comp != 0 && comp != 1) return false

        val remaining = end - (offset + 19)
        if (comp == 1) {
            if (remaining < h * 2 + 1) return false
            var firstRowsBytes = 0
            val checkRows = minOf(h, 4)
            for (r in 0 until checkRows) {
                val rl = b.short.toInt() and 0xFFFF
                if (rl <= 0 || rl > w * 4 + 32) return false
                firstRowsBytes += rl
            }
            return firstRowsBytes <= remaining - h * 2
        } else {
            val needed = w.toLong() * h.toLong() * (depth / 8)
            return needed <= remaining
        }
    }

    private fun looksLikeShortBounds(bytes: ByteArray, offset: Int, end: Int): Boolean {
        if (offset < 0 || offset + 11 > end) return false
        val b = ByteBuffer.wrap(bytes, offset, 11).order(ByteOrder.BIG_ENDIAN)
        val v1 = b.short.toInt()
        val v2 = b.short.toInt()
        val v3 = b.short.toInt()
        val v4 = b.short.toInt()
        val depth = b.short.toInt()
        val comp = b.get().toInt() and 0xFF
        return v1 == 0 && v2 == 0 && v3 in 1..4096 && v4 in 1..4096 &&
            (depth == 8 || depth == 16 || depth == 1) && (comp == 0 || comp == 1)
    }

    /**
     * Decodifica bloques '8BIMpatt' de Adobe Photoshop (texturas de grano/papel incrustadas en .ABR).
     */
    private fun parsePattBlock(
        bytes: ByteArray,
        start: Int,
        end: Int,
        outputList: ArrayList<EmbeddedPatternItem>
    ) {
        var pos = start
        var patCounter = 0

        while (pos + 20 < end) {
            val patLen = ((bytes[pos].toInt() and 0xFF) shl 24) or
                ((bytes[pos + 1].toInt() and 0xFF) shl 16) or
                ((bytes[pos + 2].toInt() and 0xFF) shl 8) or
                (bytes[pos + 3].toInt() and 0xFF)

            if (patLen <= 0 || pos + 4 + patLen > end) break
            val itemStart = pos + 4
            val itemEnd = (itemStart + patLen).coerceAtMost(end)

            try {
                // Fallback rápido si el patrón viene como PNG directo
                if (patLen >= 16 &&
                    bytes[itemStart] == 0x89.toByte() &&
                    bytes[itemStart + 1] == 0x50.toByte()
                ) {
                    val bmp = BitmapFactory.decodeByteArray(bytes, itemStart, patLen)
                    if (bmp != null) {
                        val analyzed = BrushParamAnalyzer.classifyAndNormalizeGrainTexture(bmp, makeSeamless = true)
                        bmp.recycle()
                        val idx = patCounter++
                        outputList.add(EmbeddedPatternItem("pat_$idx", "Textura #$idx", analyzed))
                    }
                } else {
                    val stream = DataInputStream(ByteArrayInputStream(bytes, itemStart, patLen))
                    val patVersion = stream.readInt()
                    val imageMode = stream.readInt()
                    val height = stream.readShort().toInt() and 0xFFFF
                    val width = stream.readShort().toInt() and 0xFFFF
                    val patName = readUnicodeString(stream)
                    val idLen = stream.readUnsignedByte()
                    val idBytes = ByteArray(idLen.coerceIn(0, 128))
                    if (idLen > 0) stream.readFully(idBytes)
                    val patId = String(idBytes, Charsets.UTF_8).ifBlank { "pat_${patCounter++}" }

                    if (patVersion == 1 && width in 4..4096 && height in 4..4096) {
                        // Saltar paleta indexada si imageMode == 2
                        if (imageMode == 2) {
                            stream.skipBytes(256 * 3 + 4)
                        }
                        val vmaVersion = stream.readInt()
                        val vmaLength = stream.readInt()
                        if (vmaVersion >= 1 && vmaLength > 0) {
                            stream.readInt() // top
                            stream.readInt() // left
                            stream.readInt() // bottom
                            stream.readInt() // right
                            val maxChannels = stream.readInt().coerceIn(1, 32)

                            val channelPlanes = ArrayList<ByteArray>(3)
                            for (ch in 0 until maxChannels) {
                                if (stream.available() < 4) break
                                val written = stream.readInt()
                                if (written != 0 && stream.available() >= 27) {
                                    val chanLen = stream.readInt()
                                    val chanBytes = ByteArray(chanLen.coerceIn(0, itemEnd - itemStart))
                                    stream.readFully(chanBytes)

                                    if (channelPlanes.size < 3 && chanLen >= 23) {
                                        val cb = ByteBuffer.wrap(chanBytes).order(ByteOrder.BIG_ENDIAN)
                                        cb.int // pixelDepth1
                                        val cTop = cb.int
                                        val cLeft = cb.int
                                        val cBottom = cb.int
                                        val cRight = cb.int
                                        val cw = (cRight - cLeft).coerceIn(1, 4096)
                                        val chH = (cBottom - cTop).coerceIn(1, 4096)
                                        val cDepth = cb.short.toInt()
                                        val cComp = cb.get().toInt() and 0xFF
                                        val plane = if (cComp == 1) {
                                            decodeRleAlphaPlane(cb, cw, chH, cDepth)
                                        } else {
                                            decodeRawAlphaPlane(cb, cw, chH, cDepth)
                                        }
                                        if (plane != null && cw == width && chH == height) {
                                            channelPlanes.add(plane)
                                        }
                                    }
                                }
                            }

                            if (channelPlanes.isNotEmpty()) {
                                val patPixels = IntArray(width * height)
                                val rPlane = channelPlanes[0]
                                val gPlane = channelPlanes.getOrNull(1) ?: rPlane
                                val bPlane = channelPlanes.getOrNull(2) ?: rPlane
                                for (pIdx in patPixels.indices) {
                                    val r = rPlane[pIdx].toInt() and 0xFF
                                    val g = gPlane[pIdx].toInt() and 0xFF
                                    val b = bPlane[pIdx].toInt() and 0xFF
                                    patPixels[pIdx] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                                }
                                val rawPatBmp = Bitmap.createBitmap(patPixels, width, height, Bitmap.Config.ARGB_8888)
                                val analyzedGrain = BrushParamAnalyzer.classifyAndNormalizeGrainTexture(rawPatBmp, makeSeamless = true)
                                rawPatBmp.recycle()
                                outputList.add(EmbeddedPatternItem(patId, patName.ifBlank { patId }, analyzedGrain))
                            }
                        }
                    }
                }
            } catch (_: Exception) {
            }

            // Alinear siguiente entrada de patrón a 4 bytes relativo al bloque patt
            var next = itemEnd
            val rem = (next - start) % 4
            if (rem != 0) next += (4 - rem)
            pos = next.coerceAtMost(end)
        }
    }

    private fun parseDescBlock(
        bytes: ByteArray,
        start: Int,
        end: Int,
        outputList: ArrayList<ParsedPresetDescriptor>
    ) {
        try {
            val stream = DataInputStream(ByteArrayInputStream(bytes, start, end - start))
            stream.readInt() // Descriptor version (16)
            parseActionDescriptor(stream, outputList, mergeInto = null, scopePath = "")
        } catch (_: Exception) {
        }
    }

    /**
     * Lee un ActionDescriptor recursivamente con rastreo de ámbito (szVr, opVr, prVr,
     * angleDynamics, scatterDynamics, Txtr, Pt/Crv/Mpng) para recuperar curvas, textura y modos reales.
     */
    private fun parseActionDescriptor(
        stream: DataInputStream,
        outputList: ArrayList<ParsedPresetDescriptor>,
        mergeInto: ParsedPresetDescriptor?,
        scopePath: String
    ): ParsedPresetDescriptor {
        var currentPreset = mergeInto ?: ParsedPresetDescriptor()
        try {
            val nameLen = stream.readInt()
            if (nameLen in 1..255) {
                for (i in 0 until nameLen) stream.readChar()
            }

            readKeyOrId(stream) // classId

            val count = stream.readInt()
            for (i in 0 until count) {
                val key = readKeyOrId(stream)
                val typeStr = readFourCC(stream)

                when (typeStr) {
                    "TEXT" -> {
                        val textValue = readUnicodeString(stream)
                        when {
                            scopePath == "Txtr" && (key == "Nm  " || key.equals("name", true)) ->
                                currentPreset = currentPreset.copy(texturePatternName = textValue, useTexture = true)
                            scopePath == "Txtr" && key == "Idnt" ->
                                currentPreset = currentPreset.copy(texturePatternId = textValue, useTexture = true)
                            key == "Nm  " || key.equals("name", true) || key == "Title" ->
                                currentPreset = currentPreset.copy(name = textValue)
                            key == "sampledData" || key == "sampledBrush" ->
                                currentPreset = currentPreset.copy(sampledDataId = textValue)
                            key == "edgM" ->
                                currentPreset = currentPreset.copy(
                                    edgeMode = runCatching { BrushEdgeMode.valueOf(textValue) }.getOrNull()
                                )
                            key == "tipS" ->
                                currentPreset = currentPreset.copy(tipShape = parseTipShapeType(textValue))
                            key == "grnT" ->
                                currentPreset = currentPreset.copy(
                                    grainType = runCatching { GrainType.valueOf(textValue) }.getOrNull() ?: GrainType.NONE
                                )
                            key == "Bmd " || key == "Md  " ->
                                currentPreset = currentPreset.copy(blendMode = BrushParamAnalyzer.mapPhotoshopBlendMode(textValue))
                        }
                    }
                    "long" -> {
                        val intVal = stream.readInt()
                        when {
                            key == "Dmtr" || key == "diameter" ->
                                currentPreset = currentPreset.copy(diameter = intVal.toFloat())
                            key == "sctC" || (scopePath == "scatterDynamics" && key == "Cnt ") ->
                                currentPreset = currentPreset.copy(scatterCount = intVal.coerceIn(1, 6))
                            scopePath == "szVr" && key == "bVTy" ->
                                currentPreset = currentPreset.copy(useSizePressure = (intVal == 2 || intVal == 3))
                            scopePath == "opVr" && key == "bVTy" ->
                                currentPreset = currentPreset.copy(useOpacityPressure = (intVal == 2 || intVal == 3))
                            scopePath == "prVr" && key == "bVTy" ->
                                currentPreset = currentPreset.copy(useFlowPressure = (intVal == 2 || intVal == 3))
                            scopePath == "angleDynamics" && key == "bVTy" ->
                                if (intVal == 6) currentPreset = currentPreset.copy(followStroke = true)
                            scopePath in CURVE_SCOPES && key == "Hrzn" ->
                                currentPreset = currentPreset.copy(lastCurveHrzn = normalizeCurveAxis(intVal.toDouble(), ""))
                            scopePath in CURVE_SCOPES && key == "Vrtc" -> {
                                val x = currentPreset.lastCurveHrzn ?: 0f
                                val y = normalizeCurveAxis(intVal.toDouble(), "")
                                currentPreset = currentPreset.copy(
                                    curvePoints = currentPreset.curvePoints + (x to y),
                                    lastCurveHrzn = null
                                )
                            }
                        }
                    }
                    "doub" -> {
                        val d = stream.readDouble()
                        currentPreset = applyScopedNumericProperty(currentPreset, scopePath, key, d, "")
                    }
                    "UntF" -> {
                        val unit = readFourCC(stream)
                        val d = stream.readDouble()
                        currentPreset = applyScopedNumericProperty(currentPreset, scopePath, key, d, unit)
                    }
                    "bool" -> {
                        val boolVal = stream.readBoolean()
                        when (key) {
                            "szJt", "bStp", "useTipDynamics" ->
                                currentPreset = currentPreset.copy(useSizePressure = boolVal)
                            "opJt" -> currentPreset = currentPreset.copy(useOpacityPressure = boolVal)
                            "flJt" -> currentPreset = currentPreset.copy(useFlowPressure = boolVal)
                            "flwS" -> currentPreset = currentPreset.copy(followStroke = boolVal)
                            "grnM", "TxtC" -> currentPreset = currentPreset.copy(grainMoving = boolVal)
                            "wetE", "Wtdg" -> currentPreset = currentPreset.copy(wetEdges = boolVal)
                            "useTexture" -> currentPreset = currentPreset.copy(useTexture = boolVal)
                        }
                    }
                    "enum" -> {
                        val enumType = readKeyOrId(stream)
                        val enumVal = readKeyOrId(stream)
                        if (key == "Bmd " || key == "Md  " || enumType == "BlnM") {
                            currentPreset = currentPreset.copy(
                                blendMode = BrushParamAnalyzer.mapPhotoshopBlendMode(enumVal)
                            )
                        }
                    }
                    "Objc" -> {
                        val nextScope = resolveNextScope(scopePath, key)
                        currentPreset = parseActionDescriptor(stream, outputList, mergeInto = currentPreset, scopePath = nextScope)
                    }
                    "VlLs" -> {
                        val listCount = stream.readInt()
                        val listScope = resolveNextScope(scopePath, key)
                        for (k in 0 until listCount) {
                            val itemTypeStr = readFourCC(stream)
                            if (itemTypeStr == "Objc") {
                                if (mergeInto == null && key == "Brsh") {
                                    parseActionDescriptor(stream, outputList, mergeInto = null, scopePath = "")
                                } else {
                                    currentPreset = parseActionDescriptor(stream, outputList, mergeInto = currentPreset, scopePath = listScope)
                                }
                            } else {
                                skipDescriptorValue(stream, itemTypeStr)
                            }
                        }
                    }
                    else -> skipDescriptorValue(stream, typeStr)
                }
            }

            if (mergeInto == null &&
                (currentPreset.name.isNotBlank() || currentPreset.diameter > 0f || currentPreset.sampledDataId.isNotBlank())
            ) {
                outputList.add(currentPreset)
            }
        } catch (_: Exception) {
        }
        return currentPreset
    }

    private fun resolveNextScope(currentScope: String, key: String): String = when (key) {
        "szVr", "opVr", "prVr", "angleDynamics", "roundnessDynamics", "scatterDynamics", "Txtr" -> key
        "Crv ", "Mpng", "Pt  " -> key
        else -> currentScope
    }

    private fun normalizeCurveAxis(value: Double, unit: String): Float {
        return when {
            unit == "#Prc" -> (value / 100.0).toFloat().coerceIn(0f, 1f)
            value > 1.5 -> (value / 255.0).toFloat().coerceIn(0f, 1f)
            else -> value.toFloat().coerceIn(0f, 1f)
        }
    }

    private fun applyScopedNumericProperty(
        preset: ParsedPresetDescriptor,
        scopePath: String,
        key: String,
        value: Double,
        unit: String
    ): ParsedPresetDescriptor {
        if (scopePath in CURVE_SCOPES) {
            when (key) {
                "Hrzn" -> return preset.copy(lastCurveHrzn = normalizeCurveAxis(value, unit))
                "Vrtc" -> {
                    val x = preset.lastCurveHrzn ?: 0f
                    val y = normalizeCurveAxis(value, unit)
                    return preset.copy(
                        curvePoints = preset.curvePoints + (x to y),
                        lastCurveHrzn = null
                    )
                }
            }
        }
        when (scopePath) {
            "szVr" -> when (key) {
                "jitter" -> return preset.copy(jitterSize = (value / 100.0).toFloat().coerceIn(0f, 1f))
                "Mnm ", "minimumDiameter" -> return preset.copy(minSizeRatio = (value / 100.0).toFloat().coerceIn(0.01f, 1f))
            }
            "angleDynamics" -> when (key) {
                "jitter" -> return preset.copy(jitterAngle = (value / 100.0).toFloat().coerceIn(0f, 1f))
            }
            "Txtr" -> when (key) {
                "textureDepth", "Dpth" -> return preset.copy(grainDepth = (value / 100.0).toFloat().coerceIn(0.05f, 1f))
                "textureScale", "Scl " -> return preset.copy(grainScale = (value / 100.0).toFloat().coerceIn(0.25f, 4f))
            }
        }
        return when (key) {
            "Dmtr", "diameter" -> preset.copy(diameter = value.toFloat())
            "Spcn", "spacing" -> preset.copy(spacing = (value / 100.0).toFloat())
            "Hrdn", "hardness" -> preset.copy(hardness = (value / 100.0).toFloat())
            "Angl", "angle" -> preset.copy(angle = value.toFloat())
            "Rndn", "roundness" -> preset.copy(roundness = (value / 100.0).toFloat())
            "Sctr", "scatter" -> preset.copy(scatter = (value / 100.0).toFloat())
            "Opct", "opacity" -> preset.copy(opacity = (value / 100.0).toFloat())
            "Flw ", "flow" -> preset.copy(flow = (value / 100.0).toFloat())
            "Smoo" -> preset.copy(smoothing = (value / 100.0).toFloat().coerceIn(0f, 1f))
            "smth" -> preset.copy(smoothing = value.toFloat().coerceIn(0f, 1f))
            "minR" -> preset.copy(minSizeRatio = value.toFloat())
            "pSns" -> preset.copy(pressureSensitivity = value.toFloat())
            "pOpa" -> preset.copy(pressureOpacity = value.toFloat())
            "pCrv" -> preset.copy(pressureCurveExponent = value.toFloat().coerceIn(0.25f, 3.0f))
            "tSns" -> preset.copy(tiltSensitivity = value.toFloat())
            "jtSz" -> preset.copy(jitterSize = value.toFloat())
            "jtAn" -> preset.copy(jitterAngle = value.toFloat())
            "grnD" -> preset.copy(grainDepth = value.toFloat())
            "grnS" -> preset.copy(grainScale = value.toFloat())
            "wetI" -> preset.copy(wetEdgesIntensity = value.toFloat())
            else -> preset
        }
    }

    private fun parseTipShapeType(name: String): TipShapeType? = when (name.uppercase()) {
        "ROUND", "ROUND_HARD" -> TipShapeType.ROUND_HARD
        "AIRBRUSH", "ROUND_SOFT" -> TipShapeType.ROUND_SOFT
        "ELLIPSE" -> TipShapeType.ELLIPSE
        "SQUARE" -> TipShapeType.SQUARE
        "CALLIGRAPHY", "CALLIGRAPHY_CHISEL" -> TipShapeType.CALLIGRAPHY_CHISEL
        "FLAT_BRISTLE", "BRISTLE_FLAT" -> TipShapeType.BRISTLE_FLAT
        "SPLATTER" -> TipShapeType.SPLATTER
        "CUSTOM_IMAGE", "SAMPLED_BITMAP" -> TipShapeType.SAMPLED_BITMAP
        else -> null
    }

    private fun readFourCC(stream: DataInputStream): String {
        val b = ByteArray(4)
        stream.readFully(b)
        return String(b, Charsets.US_ASCII)
    }

    private fun readKeyOrId(stream: DataInputStream): String {
        val len = stream.readInt()
        return if (len == 0) {
            readFourCC(stream)
        } else {
            val bytes = ByteArray(len.coerceIn(0, 1024))
            stream.readFully(bytes)
            String(bytes, Charsets.UTF_8)
        }
    }

    private fun readUnicodeString(stream: DataInputStream): String {
        val strLen = stream.readInt().coerceIn(0, 1024)
        val chars = CharArray(strLen)
        for (k in 0 until strLen) chars[k] = stream.readChar()
        return String(chars).trim('\u0000')
    }

    private fun skipDescriptorValue(stream: DataInputStream, typeStr: String) {
        when (typeStr) {
            "TEXT" -> readUnicodeString(stream)
            "long", "comp", "idnt", "indx" -> stream.readInt()
            "doub" -> stream.readDouble()
            "UntF" -> {
                stream.skipBytes(4)
                stream.readDouble()
            }
            "bool" -> stream.readBoolean()
            "enum" -> {
                readKeyOrId(stream)
                readKeyOrId(stream)
            }
            "type", "GlbC", "Clss" -> {
                readUnicodeString(stream)
                readKeyOrId(stream)
            }
            "alis", "Pth ", "tdta" -> {
                val len = stream.readInt().coerceAtLeast(0)
                stream.skipBytes(len)
            }
            "Objc", "GlbO" -> {
                val nLen = stream.readInt()
                if (nLen in 1..255) for (k in 0 until nLen) stream.readChar()
                readKeyOrId(stream)
                val cnt = stream.readInt()
                for (k in 0 until cnt) {
                    readKeyOrId(stream)
                    val innerType = readFourCC(stream)
                    skipDescriptorValue(stream, innerType)
                }
            }
            "VlLs" -> {
                val cnt = stream.readInt()
                for (k in 0 until cnt) {
                    val innerType = readFourCC(stream)
                    skipDescriptorValue(stream, innerType)
                }
            }
            "obj " -> {
                val cnt = stream.readInt()
                for (k in 0 until cnt) {
                    val refType = readFourCC(stream)
                    skipDescriptorValue(stream, refType)
                }
            }
            "prop", "enmr", "rele", "name" -> {
                readUnicodeString(stream)
                readKeyOrId(stream)
                when (typeStr) {
                    "prop" -> readKeyOrId(stream)
                    "enmr" -> {
                        readKeyOrId(stream)
                        readKeyOrId(stream)
                    }
                    "rele" -> stream.readInt()
                    "name" -> readUnicodeString(stream)
                }
            }
            "offset" -> {
                readUnicodeString(stream)
                readKeyOrId(stream)
                stream.readInt()
            }
        }
    }

    private fun decodeRleScanlines(buf: ByteBuffer, w: Int, h: Int, depth: Int): Bitmap? {
        val alphaBytes = decodeRleAlphaPlane(buf, w, h, depth) ?: return null
        return createBitmapFromAlphaBytes(alphaBytes, w, h)
    }

    private fun decodeRleAlphaPlane(buf: ByteBuffer, w: Int, h: Int, depth: Int): ByteArray? {
        return try {
            val bytesPerPixel = if (depth == 16) 2 else 1
            val rowUncompressedLen = w * bytesPerPixel
            val totalRaw = rowUncompressedLen * h
            val rawBytes = ByteArray(totalRaw)

            val rowLengths = IntArray(h)
            for (row in 0 until h) {
                if (buf.remaining() < 2) break
                rowLengths[row] = buf.short.toInt() and 0xFFFF
            }

            var outIdx = 0
            for (row in 0 until h) {
                val rowEnd = outIdx + rowUncompressedLen
                while (outIdx < rowEnd && buf.hasRemaining()) {
                    val n = buf.get().toInt()
                    if (n in 0..127) {
                        val count = n + 1
                        for (k in 0 until count) {
                            if (outIdx < totalRaw && buf.hasRemaining()) {
                                rawBytes[outIdx++] = buf.get()
                            }
                        }
                    } else if (n in -127..-1) {
                        val count = -n + 1
                        val repeatByte = if (buf.hasRemaining()) buf.get() else 0.toByte()
                        for (k in 0 until count) {
                            if (outIdx < totalRaw) {
                                rawBytes[outIdx++] = repeatByte
                            }
                        }
                    }
                }
                outIdx = rowEnd
            }

            if (bytesPerPixel == 2) {
                ByteArray(w * h) { px -> rawBytes[px * 2] }
            } else {
                rawBytes
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun decodePackBitsBitmap(buf: ByteBuffer, w: Int, h: Int, depth: Int): Bitmap? {
        return try {
            val bytesPerPixel = if (depth == 16) 2 else 1
            val total = w * h * bytesPerPixel
            val output = ByteArray(total)
            var outIdx = 0

            while (outIdx < total && buf.hasRemaining()) {
                val n = buf.get().toInt()
                if (n in 0..127) {
                    val count = n + 1
                    for (k in 0 until count) {
                        if (outIdx < total && buf.hasRemaining()) {
                            output[outIdx++] = buf.get()
                        }
                    }
                } else if (n in -127..-1) {
                    val count = -n + 1
                    val rep = if (buf.hasRemaining()) buf.get() else 0.toByte()
                    for (k in 0 until count) {
                        if (outIdx < total) {
                            output[outIdx++] = rep
                        }
                    }
                }
            }

            val alphaBytes = if (bytesPerPixel == 2) {
                ByteArray(w * h) { px -> output[px * 2] }
            } else {
                output
            }
            createBitmapFromAlphaBytes(alphaBytes, w, h)
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeRawBitmap(buf: ByteBuffer, w: Int, h: Int, depth: Int): Bitmap? {
        val alphaBytes = decodeRawAlphaPlane(buf, w, h, depth) ?: return null
        return createBitmapFromAlphaBytes(alphaBytes, w, h)
    }

    private fun decodeRawAlphaPlane(buf: ByteBuffer, w: Int, h: Int, depth: Int): ByteArray? {
        return try {
            val bytesPerPixel = if (depth == 16) 2 else 1
            val total = w * h * bytesPerPixel
            val bytes = ByteArray(total)
            val toRead = total.coerceAtMost(buf.remaining())
            buf.get(bytes, 0, toRead)
            if (bytesPerPixel == 2) {
                ByteArray(w * h) { px -> bytes[px * 2] }
            } else {
                bytes
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun createBitmapFromAlphaBytes(alphaBytes: ByteArray, w: Int, h: Int): Bitmap? {
        if (w <= 0 || h <= 0 || alphaBytes.isEmpty()) return null

        val c1 = alphaBytes[0].toInt() and 0xFF
        val c2 = alphaBytes[(w - 1).coerceAtMost(alphaBytes.size - 1)].toInt() and 0xFF
        val c3 = alphaBytes[((h - 1) * w).coerceAtMost(alphaBytes.size - 1)].toInt() and 0xFF
        val c4 = alphaBytes[(w * h - 1).coerceAtMost(alphaBytes.size - 1)].toInt() and 0xFF
        val cornerAvg = (c1 + c2 + c3 + c4) / 4

        val isInverted = cornerAvg > 128

        var minX = w
        var maxX = 0
        var minY = h
        var maxY = 0

        val rawAlphas = IntArray(w * h)
        for (y in 0 until h) {
            val rowOffset = y * w
            for (x in 0 until w) {
                val idx = rowOffset + x
                val raw = if (idx < alphaBytes.size) alphaBytes[idx].toInt() and 0xFF else 0
                val alpha = if (isInverted) (255 - raw).coerceIn(0, 255) else raw
                rawAlphas[idx] = alpha

                if (alpha > 4) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }

        val cropW: Int
        val cropH: Int
        val startX: Int
        val startY: Int

        if (minX <= maxX && minY <= maxY) {
            cropW = (maxX - minX + 1).coerceAtLeast(1)
            cropH = (maxY - minY + 1).coerceAtLeast(1)
            startX = minX
            startY = minY
        } else {
            cropW = w
            cropH = h
            startX = 0
            startY = 0
        }

        val pixels = IntArray(cropW * cropH)
        for (cy in 0 until cropH) {
            val srcRow = (startY + cy) * w
            val dstRow = cy * cropW
            for (cx in 0 until cropW) {
                val alpha = rawAlphas[srcRow + (startX + cx)]
                pixels[dstRow + cx] = (alpha shl 24) or 0x00FFFFFF
            }
        }

        val originalBmp = Bitmap.createBitmap(pixels, cropW, cropH, Bitmap.Config.ARGB_8888)

        val maxDim = 1024
        return if (cropW > maxDim || cropH > maxDim) {
            val scale = minOf(maxDim.toFloat() / cropW, maxDim.toFloat() / cropH)
            val targetW = (cropW * scale).roundToInt().coerceAtLeast(1)
            val targetH = (cropH * scale).roundToInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(originalBmp, targetW, targetH, true)
            if (scaled != originalBmp) {
                originalBmp.recycle()
            }
            scaled
        } else {
            originalBmp
        }
    }

    private data class SampledTipItem(
        val id: String,
        val bitmap: Bitmap,
        val name: String = ""
    )

    private data class EmbeddedPatternItem(
        val id: String,
        val name: String,
        val analyzed: AnalyzedGrainResult
    )

    private data class ParsedPresetDescriptor(
        val name: String = "",
        val sampledDataId: String = "",
        val diameter: Float = 0f,
        val spacing: Float = 0.08f,
        val hardness: Float? = null,
        val roundness: Float? = null,
        val angle: Float? = null,
        val scatter: Float = 0f,
        val opacity: Float = 1.0f,
        val flow: Float = 1.0f,
        val useSizePressure: Boolean = true,
        val useOpacityPressure: Boolean = true,
        val useFlowPressure: Boolean = false,
        val edgeMode: BrushEdgeMode? = null,
        val tipShape: TipShapeType? = null,
        val smoothing: Float = 0.45f,
        val minSizeRatio: Float? = null,
        val pressureSensitivity: Float = 1.45f,
        val pressureOpacity: Float = 0.5f,
        val tiltSensitivity: Float = 0.5f,
        val followStroke: Boolean = false,
        val jitterSize: Float = 0f,
        val jitterAngle: Float = 0f,
        val scatterCount: Int = 1,
        val blendMode: BlendMode = BlendMode.NORMAL,
        val useTexture: Boolean = false,
        val texturePatternId: String = "",
        val texturePatternName: String = "",
        val grainType: GrainType = GrainType.NONE,
        val grainDepth: Float = 0.5f,
        val grainScale: Float = 1.0f,
        val grainMoving: Boolean = false,
        val wetEdges: Boolean = false,
        val wetEdgesIntensity: Float = 0.5f,
        val pressureCurveExponent: Float? = null,
        val curvePoints: List<Pair<Float, Float>> = emptyList(),
        val lastCurveHrzn: Float? = null
    )

    companion object {
        private val CURVE_SCOPES = setOf("Pt  ", "Crv ", "Mpng")
    }
}
