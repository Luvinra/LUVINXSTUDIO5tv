package com.example.brushengine.exporters

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import com.example.model.BrushPreset
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import kotlin.math.pow

/**
 * Exportador auténtico de pinceles de Clip Studio Paint (.SUT - SQLite 3).
 * Crea una base de datos SQLite 3 con las tablas estándar de Celsys:
 * - Manager: metadatos del catálogo
 * - Node: nombre visible e identificador de variante
 * - Variant: parámetros completos de trazo, punta, estabilización, curva binaria BrushSizeChange,
 *   modo de fusión BrushCompositeMode/BrushBlendMode, presión, grano, bordes húmedos y estado de borde
 * - MaterialFile: PNG de alta resolución de la punta y, si existe, textura real de grano incrustada
 */
object SutBrushExporter {

    fun exportBrush(preset: BrushPreset, outputStream: OutputStream) {
        val tempFile = File.createTempFile("luv_sut_export_", ".sut")
        var db: SQLiteDatabase? = null
        try {
            db = SQLiteDatabase.openOrCreateDatabase(tempFile, null)
            db.rawQuery("PRAGMA journal_mode=DELETE", null).use { it.moveToFirst() }

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS Manager (
                    _PW_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                    ToolType INTEGER,
                    Version INTEGER
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS Node (
                    _PW_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                    NodeUuid BLOB,
                    NodeName TEXT,
                    NodeVariantID INTEGER,
                    NodeInitVariantID INTEGER
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS Variant (
                    _PW_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                    VariantID INTEGER,
                    BrushSize REAL,
                    BrushHardness REAL,
                    BrushInterval REAL,
                    BrushOpacity REAL,
                    BrushDensity REAL,
                    BrushCorrection REAL,
                    BrushAngle REAL,
                    BrushRoundness REAL,
                    BrushScatter REAL,
                    BrushScatterCount INTEGER,
                    BrushJitterSize REAL,
                    BrushJitterAngle REAL,
                    BrushTipShape TEXT,
                    BrushEdgeMode TEXT,
                    BrushSizePressure INTEGER,
                    BrushOpacityPressure INTEGER,
                    BrushFlowPressure INTEGER,
                    BrushPressureSensitivity REAL,
                    BrushPressureOpacity REAL,
                    BrushTiltSensitivity REAL,
                    BrushMinSizeRatio REAL,
                    BrushFollowStroke INTEGER,
                    BrushBlendMode INTEGER,
                    BrushCompositeMode INTEGER,
                    BrushBlendModeName TEXT,
                    BrushCurveExponent REAL,
                    BrushSizeChange BLOB,
                    GrainType TEXT,
                    BrushUseTexture INTEGER,
                    UsePaperTexture INTEGER,
                    TextureDepth REAL,
                    TextureScale REAL,
                    GrainMoving INTEGER,
                    WetEdges INTEGER,
                    WetEdgesIntensity REAL
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS MaterialFile (
                    _PW_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                    InstallFolder INTEGER,
                    OriginalPath TEXT,
                    FileData BLOB,
                    CatalogPath TEXT
                )
                """.trimIndent()
            )

            // 1. Manager
            val mgrValues = ContentValues().apply {
                put("ToolType", 0)
                put("Version", 258)
            }
            db.insert("Manager", null, mgrValues)

            // 2. Node
            val uuid = UUID.randomUUID()
            val uuidBytes = ByteBuffer.allocate(16)
                .putLong(uuid.mostSignificantBits)
                .putLong(uuid.leastSignificantBits)
                .array()
            val nodeValues = ContentValues().apply {
                put("NodeUuid", uuidBytes)
                put("NodeName", preset.name)
                put("NodeVariantID", 1)
                put("NodeInitVariantID", 1)
            }
            db.insert("Node", null, nodeValues)

            // 3. Variant (parámetros completos + curva CSP + fusión + textura)
            val cspBlendId = BrushParamAnalyzer.blendModeToCspInt(preset.brushBlendMode)
            val curveBlob = encodeCspCurveBlob(preset.minSizeRatio, preset.pressureCurveExponent)
            val hasTexture = preset.grain != com.example.model.GrainType.NONE ||
                (preset.customGrainBitmap != null && !preset.customGrainBitmap!!.isRecycled)

            val varValues = ContentValues().apply {
                put("VariantID", 1)
                put("BrushSize", preset.size.toDouble())
                put("BrushHardness", preset.hardness.toDouble())
                put("BrushInterval", (preset.spacing * 100f).toDouble())
                put("BrushOpacity", (preset.opacity * 100f).toDouble())
                put("BrushDensity", (preset.flow * 100f).toDouble())
                put("BrushCorrection", (preset.smoothing * 100f).toDouble())
                put("BrushAngle", preset.angle.toDouble())
                put("BrushRoundness", (preset.roundness * 100f).toDouble())
                put("BrushScatter", (preset.scatter * 100f).toDouble())
                put("BrushScatterCount", preset.scatterCount)
                put("BrushJitterSize", (preset.jitterSize * 100f).toDouble())
                put("BrushJitterAngle", (preset.jitterAngle * 100f).toDouble())
                put("BrushTipShape", preset.tipShape.name)
                put("BrushEdgeMode", preset.edgeMode.name)
                put("BrushSizePressure", if (preset.dynamicsSizeEnabled && preset.pressureSensitivity > 0f) 1 else 0)
                put("BrushOpacityPressure", if (preset.dynamicsOpacityEnabled && preset.pressureOpacity > 0f) 1 else 0)
                put("BrushFlowPressure", if (preset.dynamicsFlowEnabled) 1 else 0)
                put("BrushPressureSensitivity", preset.pressureSensitivity.toDouble())
                put("BrushPressureOpacity", preset.pressureOpacity.toDouble())
                put("BrushTiltSensitivity", preset.tiltSensitivity.toDouble())
                put("BrushMinSizeRatio", preset.minSizeRatio.toDouble())
                put("BrushFollowStroke", if (preset.followStroke) 1 else 0)
                put("BrushBlendMode", cspBlendId)
                put("BrushCompositeMode", cspBlendId)
                put("BrushBlendModeName", preset.brushBlendMode.name)
                put("BrushCurveExponent", preset.pressureCurveExponent.toDouble())
                put("BrushSizeChange", curveBlob)
                put("GrainType", preset.grain.name)
                put("BrushUseTexture", if (hasTexture) 1 else 0)
                put("UsePaperTexture", if (hasTexture) 1 else 0)
                put("TextureDepth", (preset.grainDepth * 100f).toDouble())
                put("TextureScale", preset.grainScale.toDouble())
                put("GrainMoving", if (preset.grainMoving) 1 else 0)
                put("WetEdges", if (preset.wetEdges) 1 else 0)
                put("WetEdgesIntensity", (preset.wetEdgesIntensity * 100f).toDouble())
            }
            db.insert("Variant", null, varValues)

            // 4. MaterialFile (punta PNG lossless)
            val tipDim = preset.size.toInt().coerceIn(96, 256)
            val tipBmp = BrushParamAnalyzer.buildCanonicalTipMask(preset, tipDim)
            val pngBytes = ByteArrayOutputStream().apply {
                tipBmp.compress(Bitmap.CompressFormat.PNG, 100, this)
            }.toByteArray()
            if (tipBmp !== preset.customTipBitmap && !tipBmp.isRecycled) {
                tipBmp.recycle()
            }

            val matValues = ContentValues().apply {
                put("InstallFolder", 0)
                put("OriginalPath", "${preset.name}.png")
                put("FileData", pngBytes)
                put("CatalogPath", ".:Material:Brush:${preset.name}")
            }
            db.insert("MaterialFile", null, matValues)

            // 5. MaterialFile opcional para textura real de grano incrustada
            val grainBmp = preset.customGrainBitmap
            if (grainBmp != null && !grainBmp.isRecycled) {
                val grainPng = ByteArrayOutputStream().apply {
                    grainBmp.compress(Bitmap.CompressFormat.PNG, 100, this)
                }.toByteArray()
                val texValues = ContentValues().apply {
                    put("InstallFolder", 0)
                    put("OriginalPath", "${preset.name}_grain.png")
                    put("FileData", grainPng)
                    put("CatalogPath", ".:Material:Texture:${preset.name}")
                }
                db.insert("MaterialFile", null, texValues)
            }

            db.close()
            db = null

            FileInputStream(tempFile).use { fis ->
                fis.copyTo(outputStream)
            }
            outputStream.flush()
        } finally {
            try { db?.close() } catch (_: Exception) {}
            try { tempFile.delete() } catch (_: Exception) {}
        }
    }

    private fun encodeCspCurveBlob(minSizeRatio: Float, curveExp: Float): ByteArray {
        val xs = floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1.0f)
        val buf = ByteBuffer.allocate(4 + xs.size * 8).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(xs.size)
        val minR = minSizeRatio.coerceIn(0.01f, 0.95f)
        val exp = curveExp.coerceIn(0.25f, 3.0f)
        for (x in xs) {
            val y = (minR + (1f - minR) * x.pow(exp)).coerceIn(0f, 1f)
            buf.putFloat(x)
            buf.putFloat(y)
        }
        return buf.array()
    }
}
