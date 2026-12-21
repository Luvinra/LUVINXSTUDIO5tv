package com.example.brushengine.importers

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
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
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.InflaterInputStream
import java.util.zip.ZipInputStream
import kotlin.math.max

/**
 * Motor de importación y análisis de alta fidelidad para pinceles de Clip Studio Paint (.SUT).
 * Analiza y preserva:
 * - Tablas SQLite de Celsys (Node, Variant, MaterialFile, Material, Canvas, Catalog, Data, Block)
 * - Parámetros nativos de CSP: BrushSizeChange / BrushOpacityChange (curvas binarias),
 *   BrushCompositeMode / BrushBlendMode, BrushWatercolorEdge, BrushSpray, BrushUseTexture,
 *   BrushSizeEffector / BrushOpacityEffector, TextureDensity y TextureScale
 * - Separación inteligente entre puntas de pincel y texturas de papel incrustadas en MaterialFile
 */
class SutBrushImporter : BrushImporter {

    private val idCounter = AtomicLong(1L)

    override fun canImport(extension: String): Boolean {
        return extension.equals("sut", ignoreCase = true)
    }

    override fun importBrush(inputStream: InputStream, originalFileName: String): BrushImportResult {
        return try {
            val bytes = inputStream.readBytes()
            if (bytes.size < 16) {
                return BrushImportResult(
                    status = ImportCompatibilityLevel.UNSUPPORTED,
                    brushes = emptyList(),
                    notes = "El archivo .sut está vacío o incompleto."
                )
            }

            val headerStr = String(bytes, 0, minOf(32, bytes.size), Charsets.US_ASCII)
            val cleanName = originalFileName.substringBeforeLast('.').ifBlank { "Clip Studio Brush" }
            val importedPresets = ArrayList<BrushPresetDefinition>()

            if (headerStr.startsWith("SQLite format 3")) {
                parseSutSqlite(bytes, cleanName, importedPresets)
            }

            if (importedPresets.isEmpty() && bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()) {
                parseSutZip(bytes, cleanName, importedPresets)
            }

            if (importedPresets.isEmpty()) {
                val scanned = extractImagesFromRawBinary(bytes)
                if (scanned.isNotEmpty()) {
                    val tipBmp = scanned.first()
                    val grainRes = if (scanned.size > 1) {
                        BrushParamAnalyzer.classifyAndNormalizeGrainTexture(scanned[1], makeSeamless = true)
                    } else null
                    importedPresets.add(
                        createCspPreset(
                            id = "sut_raw_${System.currentTimeMillis()}_${idCounter.getAndIncrement()}",
                            name = cleanName,
                            category = cleanName,
                            tipBmp = tipBmp,
                            grainResult = grainRes,
                            variantParams = null,
                            isFirst = true
                        )
                    )
                }
            }

            if (importedPresets.isNotEmpty()) {
                BrushImportResult(
                    status = ImportCompatibilityLevel.FULL,
                    brushes = importedPresets,
                    notes = "Se importaron ${importedPresets.size} pinceles .sut con análisis de punta, textura y curvas."
                )
            } else {
                BrushImportResult(
                    status = ImportCompatibilityLevel.UNSUPPORTED,
                    brushes = emptyList(),
                    notes = "No se pudieron decodificar las texturas o datos del pincel SUT."
                )
            }
        } catch (e: Exception) {
            BrushImportResult(
                status = ImportCompatibilityLevel.UNSUPPORTED,
                brushes = emptyList(),
                notes = "Error al procesar archivo SUT: ${e.localizedMessage ?: "Formato no compatible"}"
            )
        }
    }

    private fun parseSutSqlite(
        bytes: ByteArray,
        cleanName: String,
        outputList: ArrayList<BrushPresetDefinition>
    ) {
        var tempFile: File? = null
        var db: SQLiteDatabase? = null

        try {
            tempFile = File.createTempFile("sut_import_", ".sqlite")
            FileOutputStream(tempFile).use { fos ->
                fos.write(bytes)
                fos.flush()
            }

            db = SQLiteDatabase.openDatabase(tempFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY)

            val tableNames = ArrayList<String>()
            db.rawQuery("SELECT name FROM sqlite_master WHERE type='table'", null).use { cursor ->
                while (cursor.moveToNext()) {
                    tableNames.add(cursor.getString(0))
                }
            }

            var detectedToolName = cleanName
            var initVariantId: Int? = null
            if (tableNames.any { it.equals("Node", ignoreCase = true) }) {
                try {
                    db.rawQuery("SELECT * FROM Node LIMIT 10", null).use { cursor ->
                        val colNames = cursor.columnNames
                        val nameCol = colNames.firstOrNull {
                            it.contains("name", ignoreCase = true) || it.contains("title", ignoreCase = true)
                        }
                        val varCol = colNames.firstOrNull {
                            it.equals("NodeInitVariantID", ignoreCase = true) ||
                                it.equals("NodeVariantID", ignoreCase = true)
                        }
                        while (cursor.moveToNext()) {
                            if (nameCol != null && detectedToolName == cleanName) {
                                val n = cursor.getString(cursor.getColumnIndex(nameCol))
                                if (!n.isNullOrBlank() && n.length in 2..64) {
                                    detectedToolName = n.trim()
                                }
                            }
                            if (varCol != null && initVariantId == null) {
                                val vIdx = cursor.getColumnIndex(varCol)
                                if (cursor.getType(vIdx) == Cursor.FIELD_TYPE_INTEGER) {
                                    initVariantId = cursor.getInt(vIdx)
                                }
                            }
                        }
                    }
                } catch (_: Exception) {}
            }

            val variantParams = readVariantParams(db, tableNames, initVariantId)

            val candidateTables = tableNames.filter { table ->
                table.equals("MaterialFile", true) ||
                    table.equals("Material", true) ||
                    table.equals("Canvas", true) ||
                    table.equals("Catalog", true) ||
                    table.equals("Data", true) ||
                    table.equals("Block", true) ||
                    table.equals("Node", true)
            }.ifEmpty { tableNames }

            val extractedEntries = ArrayList<ExtractedBitmapEntry>()
            for (table in candidateTables) {
                try {
                    db.rawQuery("SELECT * FROM $table", null).use { c ->
                        val colNames = c.columnNames
                        val catalogIdx = colNames.indexOfFirst { it.equals("CatalogPath", ignoreCase = true) }
                        val origPathIdx = colNames.indexOfFirst { it.equals("OriginalPath", ignoreCase = true) }

                        while (c.moveToNext()) {
                            val catPath = if (catalogIdx >= 0 && c.getType(catalogIdx) == Cursor.FIELD_TYPE_STRING) {
                                c.getString(catalogIdx).orEmpty()
                            } else ""
                            val origPath = if (origPathIdx >= 0 && c.getType(origPathIdx) == Cursor.FIELD_TYPE_STRING) {
                                c.getString(origPathIdx).orEmpty()
                            } else ""

                            for (col in colNames.indices) {
                                if (c.getType(col) == Cursor.FIELD_TYPE_BLOB) {
                                    val blob = c.getBlob(col)
                                    if (blob != null && blob.size >= 8) {
                                        val rawImages = extractRawDecodedImagesFromBlob(blob)
                                        for (rawBmp in rawImages) {
                                            extractedEntries.add(
                                                ExtractedBitmapEntry(
                                                    rawBitmap = rawBmp,
                                                    catalogPath = catPath,
                                                    originalPath = origPath
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } catch (_: Exception) {}
            }

            val tipBitmaps = ArrayList<Bitmap>()
            var extractedGrain: AnalyzedGrainResult? = null

            val explicitlyTaggedTips = ArrayList<ExtractedBitmapEntry>()
            val explicitlyTaggedTextures = ArrayList<ExtractedBitmapEntry>()
            val untaggedEntries = ArrayList<ExtractedBitmapEntry>()

            for (entry in extractedEntries) {
                val meta = "${entry.catalogPath} ${entry.originalPath}".lowercase()
                when {
                    meta.contains("texture") || meta.contains("paper") ||
                        meta.contains("grain") || meta.contains("pattern") || meta.contains("papel") -> {
                        explicitlyTaggedTextures.add(entry)
                    }
                    meta.contains("brush") || meta.contains("tip") || meta.contains("punta") -> {
                        explicitlyTaggedTips.add(entry)
                    }
                    else -> untaggedEntries.add(entry)
                }
            }

            for (entry in explicitlyTaggedTips) {
                processClipStudioTipMask(entry.rawBitmap)?.let { tipBitmaps.add(it) }
            }

            if (explicitlyTaggedTextures.isNotEmpty()) {
                val texBmp = explicitlyTaggedTextures.first().rawBitmap
                extractedGrain = BrushParamAnalyzer.classifyAndNormalizeGrainTexture(texBmp, makeSeamless = true)
                texBmp.recycle()
                explicitlyTaggedTextures.drop(1).forEach { it.rawBitmap.recycle() }
            }

            for (entry in untaggedEntries) {
                val processed = processClipStudioTipMask(entry.rawBitmap)
                if (processed != null) {
                    val profile = BrushParamAnalyzer.analyzeTipBitmap(processed)
                    val shouldTreatAsTexture = extractedGrain == null &&
                        (tipBitmaps.isNotEmpty() || variantParams?.useTexture == true) &&
                        profile.isSeamlessTextureCandidate
                    if (shouldTreatAsTexture) {
                        extractedGrain = BrushParamAnalyzer.classifyAndNormalizeGrainTexture(entry.rawBitmap, makeSeamless = true)
                        if (processed !== entry.rawBitmap && !processed.isRecycled) processed.recycle()
                        if (!entry.rawBitmap.isRecycled) entry.rawBitmap.recycle()
                    } else {
                        tipBitmaps.add(processed)
                    }
                }
            }

            if (tipBitmaps.isNotEmpty()) {
                tipBitmaps.forEachIndexed { idx, bmp ->
                    val presetName = if (tipBitmaps.size == 1) {
                        detectedToolName
                    } else {
                        "$detectedToolName (Punta #${idx + 1})"
                    }
                    outputList.add(
                        createCspPreset(
                            id = "sut_sqlite_${System.currentTimeMillis()}_${idCounter.getAndIncrement()}",
                            name = presetName,
                            category = cleanName,
                            tipBmp = bmp,
                            grainResult = extractedGrain,
                            variantParams = if (idx == 0) variantParams else null,
                            isFirst = idx == 0
                        )
                    )
                }
            } else if (variantParams != null) {
                outputList.add(
                    createCspPreset(
                        id = "sut_sqlite_${System.currentTimeMillis()}_${idCounter.getAndIncrement()}",
                        name = detectedToolName,
                        category = cleanName,
                        tipBmp = null,
                        grainResult = extractedGrain,
                        variantParams = variantParams,
                        isFirst = true
                    )
                )
            }
        } catch (_: Exception) {
        } finally {
            try { db?.close() } catch (_: Exception) {}
            try { tempFile?.delete() } catch (_: Exception) {}
        }
    }

    private fun readVariantParams(
        db: SQLiteDatabase,
        tableNames: List<String>,
        initVariantId: Int?
    ): VariantParams? {
        if (!tableNames.any { it.equals("Variant", ignoreCase = true) }) return null
        return try {
            val query = if (initVariantId != null) {
                "SELECT * FROM Variant WHERE VariantID = $initVariantId LIMIT 1"
            } else {
                "SELECT * FROM Variant LIMIT 1"
            }
            var cursor = db.rawQuery(query, null)
            if (!cursor.moveToFirst()) {
                cursor.close()
                cursor = db.rawQuery("SELECT * FROM Variant LIMIT 1", null)
                if (!cursor.moveToFirst()) {
                    cursor.close()
                    return null
                }
            }

            cursor.use { c ->
                val cols = c.columnNames.withIndex().associate { (idx, name) -> name.lowercase() to idx }
                fun getFloat(name: String): Float? = cols[name.lowercase()]?.let { idx ->
                    when (c.getType(idx)) {
                        Cursor.FIELD_TYPE_FLOAT -> c.getFloat(idx)
                        Cursor.FIELD_TYPE_INTEGER -> c.getInt(idx).toFloat()
                        else -> null
                    }
                }
                fun getInt(name: String): Int? = cols[name.lowercase()]?.let { idx ->
                    if (c.getType(idx) == Cursor.FIELD_TYPE_INTEGER) c.getInt(idx) else null
                }
                fun getText(name: String): String? = cols[name.lowercase()]?.let { idx ->
                    if (c.getType(idx) == Cursor.FIELD_TYPE_STRING) c.getString(idx) else null
                }
                fun getBlob(name: String): ByteArray? = cols[name.lowercase()]?.let { idx ->
                    if (c.getType(idx) == Cursor.FIELD_TYPE_BLOB) c.getBlob(idx) else null
                }

                val size = getFloat("BrushSize")
                val rawHardness = getFloat("BrushHardness")
                val hardness = when {
                    rawHardness == null -> null
                    rawHardness > 5f -> (rawHardness / 100f).coerceIn(0f, 1f)
                    rawHardness > 1.05f -> ((rawHardness - 1f) / 4f).coerceIn(0f, 1f)
                    else -> rawHardness.coerceIn(0f, 1f)
                }
                val interval = getFloat("BrushInterval")
                val opacity = getFloat("BrushOpacity")
                val density = getFloat("BrushDensity")
                val correction = getFloat("BrushCorrection")
                val angle = getFloat("BrushAngle")
                val roundness = getFloat("BrushRoundness") ?: getFloat("BrushThickness")
                val scatter = getFloat("BrushScatter")
                val edgeStr = getText("BrushEdgeMode")
                val tipStr = getText("BrushTipShape")
                val antiAlias = getInt("BrushAntiAlias")

                val sizeCurveRes = BrushParamAnalyzer.analyzeCspCurveBlob(getBlob("BrushSizeChange"))
                val opacityCurveRes = BrushParamAnalyzer.analyzeCspCurveBlob(getBlob("BrushOpacityChange"))
                val explicitCurveExp = getFloat("BrushCurveExponent")

                val blendMode = getInt("BrushBlendMode")?.let { BrushParamAnalyzer.mapCspBlendMode(it) }
                    ?: getInt("BrushCompositeMode")?.let { BrushParamAnalyzer.mapCspBlendMode(it) }
                    ?: getText("BrushBlendModeName")?.let { name ->
                        runCatching { BlendMode.valueOf(name) }.getOrNull()
                    }
                    ?: BlendMode.NORMAL

                val sprayEnabled = getInt("BrushSpray")?.let { it != 0 } ?: false
                val useTexture = (getInt("UsePaperTexture")?.let { it != 0 } ?: false) ||
                    (getInt("BrushUseTexture")?.let { it != 0 } ?: false)
                val texDensity = (getFloat("TextureDepth") ?: getFloat("TextureDensity"))?.let {
                    if (it > 1.05f) (it / 100f).coerceIn(0.05f, 1f) else it.coerceIn(0.05f, 1f)
                }
                val rawScale = getFloat("TextureScale")
                val texScale = rawScale?.let {
                    if (it > 5f) (it / 100f).coerceIn(0.25f, 4f) else it.coerceIn(0.25f, 4f)
                }

                val wetEdges = (getInt("WetEdges")?.let { it != 0 } ?: false) ||
                    (getInt("BrushWatercolorEdge")?.let { it != 0 } ?: false)
                val wetIntensity = (getFloat("WetEdgesIntensity") ?: getFloat("BrushWatercolorEdgeStrength"))?.let {
                    if (it > 1.05f) (it / 100f).coerceIn(0f, 1f) else it.coerceIn(0f, 1f)
                }

                val hasAnySignal = size != null || hardness != null || interval != null ||
                    opacity != null || edgeStr != null || sizeCurveRes != null ||
                    blendMode != BlendMode.NORMAL || wetEdges || useTexture

                if (!hasAnySignal) return null

                val sizePressure = getInt("BrushSizePressure")?.let { it != 0 }
                    ?: getInt("BrushSizeEffector")?.let { it != 0 }
                val opacityPressure = getInt("BrushOpacityPressure")?.let { it != 0 }
                    ?: getInt("BrushOpacityEffector")?.let { it != 0 }
                val flowPressure = getInt("BrushFlowPressure")?.let { it != 0 }
                    ?: getInt("BrushDensityEffector")?.let { it != 0 }

                val parsedEdgeMode = edgeStr?.let { runCatching { BrushEdgeMode.valueOf(it) }.getOrNull() }
                    ?: if (antiAlias == 0) BrushEdgeMode.DURA else null

                val parsedTipShape = tipStr?.let { parseTipShape(it) }
                    ?: if (sprayEnabled) TipShapeType.SPLATTER else null

                val angleRandom = getFloat("BrushAngleRandom")?.let { (it / 100f).coerceIn(0f, 1f) }
                val followFromCsp = getInt("BrushAngleEffector")?.let { (it and 0x20) != 0 }

                VariantParams(
                    size = size,
                    hardness = hardness,
                    spacing = interval?.let { (it / 100f).coerceIn(0.01f, 2f) },
                    opacity = opacity?.let { (it / 100f).coerceIn(0.01f, 1f) },
                    flow = density?.let { (it / 100f).coerceIn(0.01f, 1f) },
                    smoothing = correction?.let { (it / 100f).coerceIn(0f, 1f) },
                    angle = angle,
                    roundness = roundness?.let { (it / 100f).coerceIn(0.05f, 1f) },
                    scatter = scatter?.let { (it / 100f).coerceIn(0f, 3f) }
                        ?: getFloat("BrushSprayParticleDensity")?.let { (it / 100f).coerceIn(0f, 2f) },
                    scatterCount = getInt("BrushScatterCount"),
                    jitterSize = getFloat("BrushJitterSize")?.let { (it / 100f).coerceIn(0f, 1f) },
                    jitterAngle = getFloat("BrushJitterAngle")?.let { (it / 100f).coerceIn(0f, 1f) } ?: angleRandom,
                    tipShape = parsedTipShape,
                    edgeMode = parsedEdgeMode,
                    sizePressure = sizePressure,
                    opacityPressure = opacityPressure,
                    flowPressure = flowPressure,
                    pressureSensitivity = getFloat("BrushPressureSensitivity"),
                    pressureOpacity = getFloat("BrushPressureOpacity"),
                    tiltSensitivity = getFloat("BrushTiltSensitivity"),
                    minSizeRatio = getFloat("BrushMinSizeRatio") ?: sizeCurveRes?.minOutputRatio,
                    followStroke = getInt("BrushFollowStroke")?.let { it != 0 } ?: followFromCsp,
                    blendMode = blendMode,
                    useTexture = useTexture,
                    grainType = getText("GrainType")?.let { runCatching { GrainType.valueOf(it) }.getOrNull() },
                    grainDepth = texDensity,
                    grainScale = texScale,
                    grainMoving = getInt("GrainMoving")?.let { it != 0 },
                    wetEdges = wetEdges,
                    wetEdgesIntensity = wetIntensity,
                    pressureCurveExponent = explicitCurveExp ?: sizeCurveRes?.exponent ?: opacityCurveRes?.exponent
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseTipShape(name: String): TipShapeType? = when (name.uppercase()) {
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

    private fun extractRawDecodedImagesFromBlob(blob: ByteArray): List<Bitmap> {
        val result = ArrayList<Bitmap>()
        val directBmp = tryDecodeImage(blob)
        if (directBmp != null && directBmp.width in 4..4096 && directBmp.height in 4..4096) {
            result.add(directBmp)
            return result
        }

        if (blob.size > 8 && blob[0] == 0x78.toByte() &&
            (blob[1] == 0x01.toByte() || blob[1] == 0x9C.toByte() || blob[1] == 0xDA.toByte() || blob[1] == 0x5E.toByte())
        ) {
            try {
                val decompressed = decompressZlib(blob)
                if (decompressed.isNotEmpty()) {
                    val decBmp = tryDecodeImage(decompressed)
                    if (decBmp != null && decBmp.width in 4..4096 && decBmp.height in 4..4096) {
                        result.add(decBmp)
                        return result
                    } else {
                        result.addAll(extractRawBitmapsFromBinary(decompressed))
                        if (result.isNotEmpty()) return result
                    }
                }
            } catch (_: Exception) {}
        }

        result.addAll(extractRawBitmapsFromBinary(blob))
        return result
    }

    private fun parseSutZip(
        bytes: ByteArray,
        cleanName: String,
        outputList: ArrayList<BrushPresetDefinition>
    ) {
        try {
            val zipIn = ZipInputStream(ByteArrayInputStream(bytes))
            var entry = zipIn.nextEntry
            val tipList = ArrayList<Pair<String, Bitmap>>()
            var grainResult: AnalyzedGrainResult? = null

            while (entry != null) {
                if (!entry.isDirectory && (
                        entry.name.endsWith(".png", true) ||
                            entry.name.endsWith(".jpg", true) ||
                            entry.name.endsWith(".jpeg", true) ||
                            entry.name.endsWith(".bmp", true) ||
                            entry.name.endsWith(".webp", true)
                        )
                ) {
                    val rawBmp = BitmapFactory.decodeStream(zipIn)
                    if (rawBmp != null) {
                        val lower = entry.name.lowercase()
                        if (grainResult == null && (lower.contains("texture") || lower.contains("paper") || lower.contains("grain"))) {
                            grainResult = BrushParamAnalyzer.classifyAndNormalizeGrainTexture(rawBmp, makeSeamless = true)
                            rawBmp.recycle()
                        } else {
                            val processed = processClipStudioTipMask(rawBmp)
                            if (processed != null) {
                                tipList.add(entry.name.substringBeforeLast('.') to processed)
                            }
                        }
                    }
                }
                entry = zipIn.nextEntry
            }

            tipList.forEachIndexed { count, (entryLabel, tipBmp) ->
                outputList.add(
                    createCspPreset(
                        id = "sut_zip_${System.currentTimeMillis()}_${idCounter.getAndIncrement()}",
                        name = if (tipList.size == 1) cleanName else "$cleanName ($entryLabel)",
                        category = cleanName,
                        tipBmp = tipBmp,
                        grainResult = grainResult,
                        variantParams = null,
                        isFirst = count == 0
                    )
                )
            }
        } catch (_: Exception) {}
    }

    private fun extractRawBitmapsFromBinary(bytes: ByteArray): List<Bitmap> {
        val bitmaps = ArrayList<Bitmap>()
        val pngMagic = byteArrayOf(0x89.toByte(), 0x50.toByte(), 0x4E.toByte(), 0x47.toByte())
        val jpegMagic = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())

        var i = 0
        val len = bytes.size - 8

        while (i < len) {
            if (bytes[i] == pngMagic[0] && bytes[i + 1] == pngMagic[1] &&
                bytes[i + 2] == pngMagic[2] && bytes[i + 3] == pngMagic[3]
            ) {
                try {
                    val bmp = BitmapFactory.decodeByteArray(bytes, i, bytes.size - i)
                    if (bmp != null && bmp.width in 4..4096 && bmp.height in 4..4096) {
                        bitmaps.add(bmp)
                        i += max(128, bmp.width * 2)
                        continue
                    }
                } catch (_: Exception) {}
            }

            if (bytes[i] == jpegMagic[0] && bytes[i + 1] == jpegMagic[1] && bytes[i + 2] == jpegMagic[2]) {
                try {
                    val bmp = BitmapFactory.decodeByteArray(bytes, i, bytes.size - i)
                    if (bmp != null && bmp.width in 4..4096 && bmp.height in 4..4096) {
                        bitmaps.add(bmp)
                        i += max(128, bmp.width * 2)
                        continue
                    }
                } catch (_: Exception) {}
            }

            if (bytes[i] == 0x78.toByte() &&
                (bytes[i + 1] == 0x01.toByte() || bytes[i + 1] == 0x9C.toByte() || bytes[i + 1] == 0xDA.toByte())
            ) {
                try {
                    val slice = ByteArray(minOf(1024 * 1024, bytes.size - i))
                    System.arraycopy(bytes, i, slice, 0, slice.size)
                    val decompressed = decompressZlib(slice)
                    if (decompressed.size > 64) {
                        val decBmp = tryDecodeImage(decompressed)
                        if (decBmp != null && decBmp.width in 4..4096 && decBmp.height in 4..4096) {
                            bitmaps.add(decBmp)
                            i += 128
                            continue
                        }
                    }
                } catch (_: Exception) {}
            }

            i++
        }

        return bitmaps
    }

    private fun extractImagesFromRawBinary(bytes: ByteArray): List<Bitmap> {
        return extractRawBitmapsFromBinary(bytes).mapNotNull { processClipStudioTipMask(it) }
    }

    private fun processClipStudioTipMask(src: Bitmap): Bitmap? {
        val w = src.width
        val h = src.height
        if (w <= 0 || h <= 0) return null

        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)

        var hasNativeAlpha = false
        for (p in pixels) {
            val a = (p ushr 24) and 0xFF
            if (a < 240) {
                hasNativeAlpha = true
                break
            }
        }

        if (hasNativeAlpha) {
            return src
        }

        var borderLumSum = 0L
        var borderCount = 0

        for (x in 0 until w) {
            borderLumSum += calculateLuminosity(pixels[x]) + calculateLuminosity(pixels[(h - 1) * w + x])
            borderCount += 2
        }
        for (y in 0 until h) {
            borderLumSum += calculateLuminosity(pixels[y * w]) + calculateLuminosity(pixels[y * w + (w - 1)])
            borderCount += 2
        }

        val avgBorderLum = if (borderCount > 0) borderLumSum / borderCount else 255L
        val isWhiteBackground = avgBorderLum > 128

        val outPixels = IntArray(w * h)
        for (i in pixels.indices) {
            val lum = calculateLuminosity(pixels[i])
            val alpha = if (isWhiteBackground) {
                (255 - lum).coerceIn(0, 255)
            } else {
                lum.coerceIn(0, 255)
            }
            outPixels[i] = (alpha shl 24) or 0x00FFFFFF
        }

        val resultBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        resultBmp.setPixels(outPixels, 0, w, 0, 0, w, h)
        return resultBmp
    }

    private fun calculateLuminosity(argb: Int): Int {
        val r = (argb ushr 16) and 0xFF
        val g = (argb ushr 8) and 0xFF
        val b = argb and 0xFF
        return ((r * 299 + g * 587 + b * 114) / 1000).coerceIn(0, 255)
    }

    private fun decompressZlib(data: ByteArray): ByteArray {
        val inflaterStream = InflaterInputStream(ByteArrayInputStream(data))
        val output = ByteArrayOutputStream(max(1024, data.size * 2))
        val buffer = ByteArray(4096)
        var bytesRead: Int
        while (inflaterStream.read(buffer).also { bytesRead = it } != -1) {
            output.write(buffer, 0, bytesRead)
        }
        return output.toByteArray()
    }

    private fun tryDecodeImage(data: ByteArray): Bitmap? {
        return try {
            BitmapFactory.decodeByteArray(data, 0, data.size)
        } catch (_: Exception) {
            null
        }
    }

    private fun createCspPreset(
        id: String,
        name: String,
        category: String,
        tipBmp: Bitmap?,
        grainResult: AnalyzedGrainResult?,
        variantParams: VariantParams?,
        isFirst: Boolean
    ): BrushPresetDefinition {
        val analyzed = tipBmp?.let { BrushParamAnalyzer.analyzeTipBitmap(it) }
        val hardness = (variantParams?.hardness ?: analyzed?.estimatedHardness ?: 0.90f).coerceIn(0f, 1f)
        val edgeMode = variantParams?.edgeMode ?: analyzed?.estimatedEdgeMode ?: BrushEdgeMode.fromHardness(hardness)
        val roundness = (variantParams?.roundness ?: analyzed?.estimatedRoundness ?: 1.0f).coerceIn(0.05f, 1f)
        val angle = variantParams?.angle ?: analyzed?.estimatedAngle ?: 0f

        val enhancedTip = tipBmp?.let {
            val pixelCrisp = analyzed?.isSquareLike == true && hardness > 0.9f
            BrushParamAnalyzer.enhanceImportedTipBitmap(it, preservePixelCrisp = pixelCrisp)
        }

        val defaultDia = enhancedTip?.let { max(it.width, it.height).toFloat().coerceIn(8f, 300f) } ?: 24f
        val diameter = variantParams?.size ?: if (isFirst) defaultDia else defaultDia * 0.75f
        val tipType = variantParams?.tipShape ?: when {
            enhancedTip != null -> TipShapeType.SAMPLED_BITMAP
            edgeMode == BrushEdgeMode.DIFU -> TipShapeType.ROUND_SOFT
            else -> TipShapeType.ROUND_HARD
        }

        val minR = variantParams?.minSizeRatio ?: 0.05f
        val useSizePress = variantParams?.sizePressure ?: true
        val useOpacPress = variantParams?.opacityPressure ?: false
        val useFlowPress = variantParams?.flowPressure ?: false
        val curveExp = (variantParams?.pressureCurveExponent ?: 1.0f).coerceIn(0.25f, 3.0f)
        val finalBlendMode = variantParams?.blendMode ?: BlendMode.NORMAL
        val wetEdges = variantParams?.wetEdges ?: false

        val finalGrainType = when {
            variantParams?.grainType != null && variantParams.grainType != GrainType.NONE -> variantParams.grainType
            grainResult != null -> grainResult.inferredGrainType
            variantParams?.useTexture == true -> GrainType.PAPER
            analyzed != null && analyzed.internalTextureScore > 0.30f -> analyzed.suggestedGrainType
            else -> GrainType.NONE
        }

        val summary = BrushParamAnalyzer.buildImportSummary(
            tipWidth = enhancedTip?.width,
            tipHeight = enhancedTip?.height,
            edgeMode = edgeMode,
            blendMode = finalBlendMode,
            curveExponent = curveExp,
            grainType = finalGrainType,
            hasCustomGrain = grainResult != null,
            wetEdges = wetEdges
        )

        return BrushPresetDefinition(
            id = id,
            name = name,
            category = category,
            diameter = diameter,
            spacingRatio = variantParams?.spacing ?: 0.025f,
            opacity = variantParams?.opacity ?: 1.0f,
            flow = variantParams?.flow ?: 1.0f,
            angle = angle,
            scatter = variantParams?.scatter ?: 0.0f,
            blendMode = BrushParamAnalyzer.toBrushBlendMode(finalBlendMode),
            tip = BrushTipDefinition(
                type = tipType,
                hardness = hardness,
                roundness = roundness,
                angleOffset = angle,
                sampledMask = enhancedTip
            ),
            dynamics = BrushDynamicsConfig(
                sizeDynamics = DynamicConnector(
                    source = if (useSizePress) DynamicInputSource.PRESSURE else DynamicInputSource.NONE,
                    enabled = useSizePress,
                    minOutputRatio = minR
                ),
                opacityDynamics = DynamicConnector(
                    source = if (useOpacPress) DynamicInputSource.PRESSURE else DynamicInputSource.NONE,
                    enabled = useOpacPress
                ),
                flowDynamics = DynamicConnector(
                    source = if (useFlowPress) DynamicInputSource.PRESSURE else DynamicInputSource.NONE,
                    enabled = useFlowPress
                )
            ),
            stabilizationWeight = variantParams?.smoothing ?: 0.75f,
            edgeMode = edgeMode,
            minSizeRatio = minR,
            pressureSensitivity = variantParams?.pressureSensitivity ?: 1.85f,
            tiltSensitivity = variantParams?.tiltSensitivity ?: 0.6f,
            followStroke = variantParams?.followStroke ?: (angle != 0f || roundness < 0.95f),
            jitterSize = variantParams?.jitterSize ?: 0f,
            jitterAngle = variantParams?.jitterAngle ?: 0f,
            scatterCount = variantParams?.scatterCount ?: 1,
            grainType = finalGrainType,
            grainDepth = variantParams?.grainDepth ?: 0.5f,
            grainScale = variantParams?.grainScale ?: 1.0f,
            grainMoving = variantParams?.grainMoving ?: false,
            wetEdges = wetEdges,
            wetEdgesIntensity = variantParams?.wetEdgesIntensity ?: 0.5f,
            pressureCurveExponent = curveExp,
            customGrainBitmap = grainResult?.bitmap,
            importAnalysisSummary = summary
        )
    }

    private data class ExtractedBitmapEntry(
        val rawBitmap: Bitmap,
        val catalogPath: String,
        val originalPath: String
    )

    private data class VariantParams(
        val size: Float? = null,
        val hardness: Float? = null,
        val spacing: Float? = null,
        val opacity: Float? = null,
        val flow: Float? = null,
        val smoothing: Float? = null,
        val angle: Float? = null,
        val roundness: Float? = null,
        val scatter: Float? = null,
        val scatterCount: Int? = null,
        val jitterSize: Float? = null,
        val jitterAngle: Float? = null,
        val tipShape: TipShapeType? = null,
        val edgeMode: BrushEdgeMode? = null,
        val sizePressure: Boolean? = null,
        val opacityPressure: Boolean? = null,
        val flowPressure: Boolean? = null,
        val pressureSensitivity: Float? = null,
        val pressureOpacity: Float? = null,
        val tiltSensitivity: Float? = null,
        val minSizeRatio: Float? = null,
        val followStroke: Boolean? = null,
        val blendMode: BlendMode = BlendMode.NORMAL,
        val useTexture: Boolean = false,
        val grainType: GrainType? = null,
        val grainDepth: Float? = null,
        val grainScale: Float? = null,
        val grainMoving: Boolean? = null,
        val wetEdges: Boolean? = null,
        val wetEdgesIntensity: Float? = null,
        val pressureCurveExponent: Float? = null
    )
}
