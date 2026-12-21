package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.net.Uri
import androidx.compose.ui.graphics.Color
import com.example.model.BrushCategory
import com.example.model.BrushFormat
import com.example.model.BrushPreset
import com.example.model.BrushTipShape
import com.example.model.GrainType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.pow

class BrushEngine {

    fun getPresetsByCategory(category: BrushCategory): List<BrushPreset> {
        return getDefaultPresets().filter { it.category == category }
    }

    fun calculateDynamicSize(
        preset: BrushPreset,
        rawPressure: Float,
        tilt: Float = 0f,
        pressureCurve: Float = 1.0f
    ): Float = BrushDynamics.size(preset, rawPressure, tilt, pressureCurve)

    fun calculateDynamicOpacity(
        preset: BrushPreset,
        rawPressure: Float
    ): Float = BrushDynamics.flow(preset, rawPressure, 1.0f) * preset.opacity

    fun smoothStrokePoints(
        points: List<com.example.model.StrokePoint>,
        smoothing: Float
    ): List<com.example.model.StrokePoint> {
        if (points.size < 3 || smoothing <= 0.01f) return points
        val count = points.size
        val result = ArrayList<com.example.model.StrokePoint>(count)
        result.add(points[0])

        // Balanced low-latency smoothing weight
        val weight = (smoothing * 0.75f).coerceIn(0.05f, 0.85f)
        val invWeight = 1f - weight

        var smoothX = points[0].x
        var smoothY = points[0].y
        var smoothPressure = points[0].pressure

        for (i in 1 until count - 1) {
            val curr = points[i]
            val next = points[i + 1]
            // Forward-predictive anchor to eliminate tail lag
            val targetX = (curr.x * 0.6f + next.x * 0.4f)
            val targetY = (curr.y * 0.6f + next.y * 0.4f)
            val targetP = (curr.pressure * 0.6f + next.pressure * 0.4f)

            smoothX = smoothX * weight + targetX * invWeight
            smoothY = smoothY * weight + targetY * invWeight
            smoothPressure = smoothPressure * weight + targetP * invWeight

            result.add(
                curr.copy(
                    x = smoothX,
                    y = smoothY,
                    pressure = smoothPressure
                )
            )
        }

        // Keep exact last point for responsive brush tip tracking
        result.add(points.last())
        return result
    }

    private val softTipMaskCache = android.util.LruCache<String, Bitmap>(16 * 1024 * 1024)

    fun getOrCreateSoftTipMask(diameter: Int, hardness: Float): Bitmap {
        val safeD = ((diameter.coerceIn(8, 512) + 3) / 4) * 4
        val hQuantized = ((hardness * 20).toInt()) / 20f
        val key = "${safeD}_$hQuantized"
        val cached = softTipMaskCache.get(key)
        if (cached != null && !cached.isRecycled) {
            return cached
        }

        val bmp = Bitmap.createBitmap(safeD, safeD, Bitmap.Config.ALPHA_8)
        val canvas = Canvas(bmp)
        val center = safeD / 2f
        val radius = center * 0.95f
        val hardStop = (hQuantized * 0.88f).coerceIn(0.01f, 0.98f)
        val gradient = android.graphics.RadialGradient(
            center, center, radius,
            intArrayOf(android.graphics.Color.BLACK, android.graphics.Color.BLACK, android.graphics.Color.TRANSPARENT),
            floatArrayOf(0f, hardStop, 1f),
            android.graphics.Shader.TileMode.CLAMP
        )
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = gradient
        }
        canvas.drawCircle(center, center, radius, paint)
        softTipMaskCache.put(key, bmp)
        return bmp
    }

    companion object {
        fun getDefaultPresets(): List<BrushPreset> {
            return listOf(
                // BASIC
                BrushPreset(
                    id = 1L,
                    name = "Pincel Redondo Duro",
                    category = BrushCategory.BASIC,
                    tipShape = BrushTipShape.ROUND,
                    size = 18f,
                    hardness = 0.95f,
                    opacity = 1f,
                    flow = 1f,
                    spacing = 0.05f,
                    pressureSensitivity = 1.0f,
                    tiltSensitivity = 0.3f,
                    smoothing = 0.4f
                ),
                BrushPreset(
                    id = 2L,
                    name = "Aerógrafo Suave",
                    category = BrushCategory.BASIC,
                    tipShape = BrushTipShape.AIRBRUSH,
                    size = 45f,
                    hardness = 0.0f,
                    opacity = 0.65f,
                    flow = 0.75f,
                    spacing = 0.06f,
                    pressureSensitivity = 0.8f,
                    tiltSensitivity = 0.4f,
                    smoothing = 0.5f
                ),
                BrushPreset(
                    id = 3L,
                    name = "Borrador de Precisión",
                    category = BrushCategory.BASIC,
                    tipShape = BrushTipShape.ROUND,
                    size = 24f,
                    hardness = 0.9f,
                    opacity = 1f,
                    flow = 1f,
                    spacing = 0.05f,
                    isEraser = true,
                    smoothing = 0.3f
                ),

                // PENCIL
                BrushPreset(
                    id = 10L,
                    name = "Lápiz Grafito HB",
                    category = BrushCategory.PENCIL,
                    tipShape = BrushTipShape.FLAT_BRISTLE,
                    size = 10f,
                    hardness = 0.75f,
                    opacity = 0.85f,
                    flow = 0.35f,
                    spacing = 0.04f,
                    pressureSensitivity = 1.2f,
                    pressureOpacity = 0.8f,
                    grain = GrainType.PAPER,
                    grainDepth = 0.6f,
                    grainScale = 1.0f,
                    tiltSensitivity = 0.8f,
                    smoothing = 0.2f
                ),
                BrushPreset(
                    id = 11L,
                    name = "Lápiz Blando 6B",
                    category = BrushCategory.PENCIL,
                    tipShape = BrushTipShape.FLAT_BRISTLE,
                    size = 16f,
                    hardness = 0.5f,
                    opacity = 0.85f,
                    flow = 0.9f,
                    spacing = 0.05f,
                    pressureSensitivity = 1.4f,
                    tiltSensitivity = 0.9f,
                    smoothing = 0.25f,
                    jitterSize = 0.15f
                ),
                BrushPreset(
                    id = 12L,
                    name = "Pixel Art 1px",
                    category = BrushCategory.PENCIL,
                    tipShape = BrushTipShape.SQUARE,
                    size = 2f,
                    hardness = 1.0f,
                    opacity = 1.0f,
                    flow = 1.0f,
                    spacing = 0.01f,
                    pressureSensitivity = 0.0f,
                    tiltSensitivity = 0.0f,
                    smoothing = 0.0f
                ),

                // INK & MANGA
                BrushPreset(
                    id = 20L,
                    name = "Plumilla G-Pen Manga",
                    category = BrushCategory.INK,
                    tipShape = BrushTipShape.ROUND,
                    size = 12f,
                    hardness = 0.98f,
                    opacity = 1.0f,
                    flow = 1.0f,
                    spacing = 0.02f,
                    pressureSensitivity = 1.9f,
                    tiltSensitivity = 0.6f,
                    smoothing = 0.65f,
                    minSizeRatio = 0.05f
                ),
                BrushPreset(
                    id = 21L,
                    name = "Rotulador Studio Marker",
                    category = BrushCategory.INK,
                    tipShape = BrushTipShape.CALLIGRAPHY,
                    size = 28f,
                    hardness = 0.85f,
                    opacity = 0.75f,
                    flow = 0.8f,
                    spacing = 0.04f,
                    pressureSensitivity = 0.7f,
                    tiltSensitivity = 0.4f,
                    smoothing = 0.35f,
                    angle = 45f,
                    followStroke = false
                ),
                BrushPreset(
                    id = 22L,
                    name = "Pincel Caligráfico Japonés",
                    category = BrushCategory.INK,
                    tipShape = BrushTipShape.CALLIGRAPHY,
                    size = 22f,
                    hardness = 0.9f,
                    opacity = 0.95f,
                    flow = 0.9f,
                    spacing = 0.03f,
                    pressureSensitivity = 1.6f,
                    tiltSensitivity = 0.8f,
                    smoothing = 0.7f,
                    followStroke = true
                ),

                // PAINT & OIL
                BrushPreset(
                    id = 30L,
                    name = "Pincel Óleo Impasto",
                    category = BrushCategory.PAINT,
                    tipShape = BrushTipShape.FLAT_BRISTLE,
                    size = 32f,
                    hardness = 0.7f,
                    opacity = 0.9f,
                    flow = 0.95f,
                    spacing = 0.05f,
                    pressureSensitivity = 1.1f,
                    tiltSensitivity = 0.5f,
                    smoothing = 0.45f,
                    followStroke = true
                ),
                BrushPreset(
                    id = 31L,
                    name = "Brocha Plana de Cerda",
                    category = BrushCategory.PAINT,
                    tipShape = BrushTipShape.FLAT_BRISTLE,
                    size = 40f,
                    hardness = 0.65f,
                    opacity = 0.8f,
                    flow = 0.85f,
                    spacing = 0.06f,
                    pressureSensitivity = 1.0f,
                    tiltSensitivity = 0.7f,
                    smoothing = 0.3f
                ),

                // WATERCOLOR
                BrushPreset(
                    id = 40L,
                    name = "Acuarela Húmeda",
                    category = BrushCategory.WATERCOLOR,
                    tipShape = BrushTipShape.AIRBRUSH,
                    size = 36f,
                    hardness = 0.25f,
                    opacity = 0.55f,
                    flow = 0.45f,
                    spacing = 0.06f,
                    pressureSensitivity = 1.3f,
                    tiltSensitivity = 0.6f,
                    smoothing = 0.5f,
                    wetEdges = true,
                    wetEdgesIntensity = 0.75f
                ),
                BrushPreset(
                    id = 41L,
                    name = "Aguada de Tinta Suave",
                    category = BrushCategory.WATERCOLOR,
                    tipShape = BrushTipShape.AIRBRUSH,
                    size = 50f,
                    hardness = 0.2f,
                    opacity = 0.35f,
                    flow = 0.4f,
                    spacing = 0.08f,
                    pressureSensitivity = 0.9f,
                    tiltSensitivity = 0.5f,
                    smoothing = 0.6f,
                    wetEdges = true,
                    wetEdgesIntensity = 0.5f
                ),

                // CHARCOAL
                BrushPreset(
                    id = 45L,
                    name = "Carboncillo Suave",
                    category = BrushCategory.CHARCOAL,
                    tipShape = BrushTipShape.FLAT_BRISTLE,
                    size = 32f,
                    hardness = 0.65f,
                    opacity = 0.9f,
                    flow = 0.65f,
                    spacing = 0.05f,
                    pressureSensitivity = 1.3f,
                    tiltSensitivity = 0.8f,
                    smoothing = 0.25f,
                    grain = GrainType.CHARCOAL,
                    grainDepth = 0.7f,
                    grainScale = 1.0f,
                    grainMoving = true
                ),

                // TEXTURES & CHALK
                BrushPreset(
                    id = 50L,
                    name = "Tiza Pastel Seco",
                    category = BrushCategory.TEXTURE,
                    tipShape = BrushTipShape.FLAT_BRISTLE,
                    size = 26f,
                    hardness = 0.6f,
                    opacity = 0.8f,
                    flow = 0.8f,
                    spacing = 0.1f,
                    pressureSensitivity = 1.2f,
                    tiltSensitivity = 0.85f,
                    smoothing = 0.2f,
                    scatter = 0.2f,
                    grain = GrainType.CANVAS,
                    grainDepth = 0.5f
                ),
                BrushPreset(
                    id = 51L,
                    name = "Salpicadura de Pintura FX",
                    category = BrushCategory.TEXTURE,
                    tipShape = BrushTipShape.SPLATTER,
                    size = 48f,
                    hardness = 0.85f,
                    opacity = 0.9f,
                    flow = 0.9f,
                    spacing = 0.25f,
                    pressureSensitivity = 1.0f,
                    tiltSensitivity = 0.5f,
                    smoothing = 0.1f,
                    scatter = 0.6f,
                    jitterSize = 0.5f
                ),

                // FX & SPECIAL
                BrushPreset(
                    id = 60L,
                    name = "Resplandor Neón Cyber",
                    category = BrushCategory.FX,
                    tipShape = BrushTipShape.AIRBRUSH,
                    size = 28f,
                    hardness = 0.4f,
                    opacity = 0.9f,
                    flow = 1.0f,
                    spacing = 0.04f,
                    pressureSensitivity = 1.0f,
                    tiltSensitivity = 0.3f,
                    smoothing = 0.55f
                ),
                BrushPreset(
                    id = 61L,
                    name = "Puntillismo & Partículas",
                    category = BrushCategory.FX,
                    tipShape = BrushTipShape.SPLATTER,
                    size = 35f,
                    hardness = 0.9f,
                    opacity = 0.85f,
                    flow = 0.8f,
                    spacing = 0.35f,
                    pressureSensitivity = 0.8f,
                    tiltSensitivity = 0.4f,
                    smoothing = 0.1f,
                    scatter = 0.8f
                ),
                BrushPreset(
                    id = 62L,
                    name = "Pluma G Manga (Clip Studio)",
                    category = BrushCategory.INK,
                    tipShape = BrushTipShape.ROUND,
                    size = 14f,
                    hardness = 0.98f,
                    opacity = 1.0f,
                    flow = 1.0f,
                    spacing = 0.02f,
                    pressureSensitivity = 1.8f,
                    tiltSensitivity = 0.6f,
                    smoothing = 0.65f,
                    minSizeRatio = 0.08f
                ),
                BrushPreset(
                    id = 63L,
                    name = "Pluma Maru Fina (Manga Backgrounds)",
                    category = BrushCategory.INK,
                    tipShape = BrushTipShape.ROUND,
                    size = 5f,
                    hardness = 1.0f,
                    opacity = 1.0f,
                    flow = 1.0f,
                    spacing = 0.02f,
                    pressureSensitivity = 1.4f,
                    tiltSensitivity = 0.3f,
                    smoothing = 0.5f,
                    minSizeRatio = 0.15f
                ),
                BrushPreset(
                    id = 64L,
                    name = "Pincel Trama de Arena Manga",
                    category = BrushCategory.TEXTURE,
                    tipShape = BrushTipShape.SPLATTER,
                    size = 45f,
                    hardness = 0.9f,
                    opacity = 0.75f,
                    flow = 0.7f,
                    spacing = 0.3f,
                    pressureSensitivity = 1.1f,
                    tiltSensitivity = 0.5f,
                    scatter = 0.9f
                ),

                // 🌟 Pinceles Nativos de Alta Fidelidad Clip Studio Paint (.SUT 100%)
                BrushPreset(
                    id = 70L,
                    name = "Pluma G Real (CSP SUT 100%)",
                    category = BrushCategory.INK,
                    tipShape = BrushTipShape.ROUND,
                    size = 12f,
                    hardness = 0.98f,
                    opacity = 1.0f,
                    flow = 1.0f,
                    spacing = 0.02f,
                    pressureSensitivity = 1.95f,
                    tiltSensitivity = 0.65f,
                    smoothing = 0.85f,
                    minSizeRatio = 0.03f,
                    followStroke = false,
                    importedFrom = BrushFormat.SUT
                ),
                BrushPreset(
                    id = 71L,
                    name = "Pluma Nabo Kabura (CSP SUT 100%)",
                    category = BrushCategory.INK,
                    tipShape = BrushTipShape.ROUND,
                    size = 14f,
                    hardness = 0.95f,
                    opacity = 1.0f,
                    flow = 1.0f,
                    spacing = 0.025f,
                    pressureSensitivity = 1.6f,
                    tiltSensitivity = 0.5f,
                    smoothing = 0.75f,
                    minSizeRatio = 0.12f,
                    importedFrom = BrushFormat.SUT
                ),
                BrushPreset(
                    id = 72L,
                    name = "Acuarela Densa (CSP SUT 100%)",
                    category = BrushCategory.WATERCOLOR,
                    tipShape = BrushTipShape.AIRBRUSH,
                    size = 38f,
                    hardness = 0.45f,
                    opacity = 0.72f,
                    flow = 0.65f,
                    spacing = 0.04f,
                    pressureSensitivity = 1.25f,
                    tiltSensitivity = 0.6f,
                    smoothing = 0.6f,
                    importedFrom = BrushFormat.SUT
                ),
                BrushPreset(
                    id = 73L,
                    name = "Gouache Opaco (CSP SUT 100%)",
                    category = BrushCategory.PAINT,
                    tipShape = BrushTipShape.FLAT_BRISTLE,
                    size = 35f,
                    hardness = 0.8f,
                    opacity = 0.92f,
                    flow = 0.88f,
                    spacing = 0.05f,
                    pressureSensitivity = 1.2f,
                    tiltSensitivity = 0.5f,
                    smoothing = 0.5f,
                    importedFrom = BrushFormat.SUT
                ),

                // 🌟 Pinceles Nativos de Alta Fidelidad Adobe Photoshop (.ABR 100%)
                BrushPreset(
                    id = 80L,
                    name = "Redondo Duro Presión (Ps ABR 100%)",
                    category = BrushCategory.BASIC,
                    tipShape = BrushTipShape.ROUND,
                    size = 22f,
                    hardness = 0.98f,
                    opacity = 0.98f,
                    flow = 1.0f,
                    spacing = 0.04f,
                    pressureSensitivity = 1.4f,
                    tiltSensitivity = 0.4f,
                    smoothing = 0.45f,
                    minSizeRatio = 0.1f,
                    importedFrom = BrushFormat.ABR
                ),
                BrushPreset(
                    id = 81L,
                    name = "Kyle Tinta Definitiva (Ps ABR 100%)",
                    category = BrushCategory.INK,
                    tipShape = BrushTipShape.ROUND,
                    size = 10f,
                    hardness = 0.92f,
                    opacity = 1.0f,
                    flow = 1.0f,
                    spacing = 0.03f,
                    pressureSensitivity = 1.7f,
                    tiltSensitivity = 0.55f,
                    smoothing = 0.7f,
                    minSizeRatio = 0.06f,
                    importedFrom = BrushFormat.ABR
                ),
                BrushPreset(
                    id = 82L,
                    name = "Aerógrafo Suave Pro (Ps ABR 100%)",
                    category = BrushCategory.BASIC,
                    tipShape = BrushTipShape.AIRBRUSH,
                    size = 65f,
                    hardness = 0.04f,
                    opacity = 0.45f,
                    flow = 0.6f,
                    spacing = 0.06f,
                    pressureSensitivity = 1.0f,
                    tiltSensitivity = 0.4f,
                    smoothing = 0.5f,
                    importedFrom = BrushFormat.ABR
                ),
                BrushPreset(
                    id = 83L,
                    name = "Óleo Cerdas Secas (Ps ABR 100%)",
                    category = BrushCategory.PAINT,
                    tipShape = BrushTipShape.FLAT_BRISTLE,
                    size = 42f,
                    hardness = 0.72f,
                    opacity = 0.88f,
                    flow = 0.85f,
                    spacing = 0.08f,
                    pressureSensitivity = 1.15f,
                    tiltSensitivity = 0.75f,
                    smoothing = 0.35f,
                    followStroke = true,
                    importedFrom = BrushFormat.ABR
                )
            )
        }
    }
}

class BrushImporter(private val context: Context) {
    private val abrImporter = com.example.brushengine.importers.AbrBrushImporter()
    private val sutImporter = com.example.brushengine.importers.SutBrushImporter()

    fun detectFormat(uri: Uri): BrushFormat {
        val path = uri.path?.lowercase() ?: ""
        val displayName = getDisplayName(uri).lowercase()
        val byName = when {
            displayName.endsWith(".abr") || path.contains("abr") -> BrushFormat.ABR
            displayName.endsWith(".sut") || path.contains("sut") -> BrushFormat.SUT
            displayName.endsWith(".png") || path.contains("png") -> BrushFormat.PNG
            displayName.endsWith(".jpg") || displayName.endsWith(".jpeg") || path.contains("jpg") || path.contains("jpeg") -> BrushFormat.JPG
            displayName.endsWith(".vbr") || displayName.endsWith(".json") -> BrushFormat.JSON
            else -> BrushFormat.UNKNOWN
        }
        if (byName != BrushFormat.UNKNOWN) return byName

        // Fallback: Inspect stream magic bytes for content URIs
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val header = ByteArray(32)
                val read = stream.read(header)
                if (read >= 4) {
                    val headStr = String(header, 0, minOf(16, read), Charsets.US_ASCII)
                    when {
                        headStr.startsWith("SQLite format 3") -> BrushFormat.SUT
                        header[0] == '8'.code.toByte() && header[1] == 'B'.code.toByte() && (header[2] == 'I'.code.toByte() || header[2] == 'M'.code.toByte()) -> BrushFormat.ABR
                        (header[0].toInt() == 0 && (header[1].toInt() == 1 || header[1].toInt() == 2)) -> BrushFormat.ABR
                        header[0] == 0x89.toByte() && header[1] == 0x50.toByte() -> BrushFormat.PNG
                        header[0] == 0xFF.toByte() && header[1] == 0xD8.toByte() -> BrushFormat.JPG
                        header[0] == 0x50.toByte() && header[1] == 0x4B.toByte() -> BrushFormat.SUT
                        header[0] == '{'.code.toByte() -> BrushFormat.JSON
                        else -> BrushFormat.UNKNOWN
                    }
                } else BrushFormat.UNKNOWN
            } ?: BrushFormat.UNKNOWN
        } catch (_: Exception) {
            BrushFormat.UNKNOWN
        }
    }

    fun getDisplayName(uri: Uri): String {
        var name = ""
        try {
            if (uri.scheme == "content") {
                val cursor = context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                cursor?.use {
                    if (it.moveToFirst()) {
                        val nameIndex = it.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                        if (nameIndex >= 0) {
                            name = it.getString(nameIndex) ?: ""
                        }
                    }
                }
            }
        } catch (_: Exception) {}

        if (name.isBlank()) {
            name = uri.lastPathSegment?.substringAfterLast('/') ?: "Pinceles"
        }
        if (name.contains(":")) {
            name = name.substringAfter(":")
        }
        return name
    }

    fun getFolderName(uri: Uri): String {
        val raw = getDisplayName(uri)
        return raw.substringBeforeLast('.').ifBlank { "Importados" }
    }

    suspend fun importBrushesFromUri(uri: Uri): Result<List<BrushPreset>> = withContext(Dispatchers.IO) {
        return@withContext try {
            val format = detectFormat(uri)
            val folderName = getFolderName(uri)
            val baseTime = System.currentTimeMillis()
            val presets = ArrayList<BrushPreset>()

            if (format == BrushFormat.ABR) {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val result = abrImporter.importBrush(stream, folderName)
                    result.brushes.forEachIndexed { index, def ->
                        val tipBmp = def.tip.sampledMask
                        val mappedShape = mapTipShapeType(def.tip.type, tipBmp)
                        val preset = BrushPreset(
                            id = baseTime + index,
                            name = def.name.ifBlank { "$folderName #${index + 1}" },
                            category = BrushCategory.IMPORTED,
                            customCategory = folderName,
                            tipShape = mappedShape,
                            size = def.diameter.coerceIn(2f, 500f),
                            hardness = def.tip.hardness.coerceIn(0.0f, 1.0f),
                            roundness = def.tip.roundness.coerceIn(0.05f, 1.0f),
                            opacity = def.opacity.coerceIn(0.05f, 1.0f),
                            flow = def.flow.coerceIn(0.05f, 1.0f),
                            spacing = def.spacingRatio.coerceIn(0.01f, 1.0f),
                            angle = def.angle,
                            scatter = def.scatter,
                            pressureSensitivity = if (def.dynamics.sizeDynamics.enabled) def.pressureSensitivity else 0.0f,
                            pressureOpacity = if (def.dynamics.opacityDynamics.enabled) 0.6f else 0.0f,
                            tiltSensitivity = def.tiltSensitivity,
                            smoothing = def.stabilizationWeight.coerceIn(0f, 0.95f),
                            minSizeRatio = def.minSizeRatio.coerceIn(0.01f, 1f),
                            dynamicsSizeEnabled = def.dynamics.sizeDynamics.enabled,
                            dynamicsOpacityEnabled = def.dynamics.opacityDynamics.enabled,
                            dynamicsFlowEnabled = def.dynamics.flowDynamics.enabled,
                            followStroke = def.followStroke || def.dynamics.angleDynamics.source == com.example.brushengine.dynamics.DynamicInputSource.DIRECTION,
                            jitterSize = def.jitterSize,
                            jitterAngle = def.jitterAngle,
                            scatterCount = def.scatterCount.coerceIn(1, 6),
                            brushBlendMode = mapBrushBlendMode(def.blendMode),
                            grain = if (def.customGrainBitmap != null && def.grainType == GrainType.NONE) GrainType.PAPER else def.grainType,
                            grainDepth = def.grainDepth,
                            grainScale = def.grainScale,
                            grainMoving = def.grainMoving,
                            wetEdges = def.wetEdges,
                            wetEdgesIntensity = def.wetEdgesIntensity,
                            customTipBitmap = if (mappedShape == BrushTipShape.CUSTOM_IMAGE) tipBmp else null,
                            customTipUri = null,
                            importedFrom = BrushFormat.ABR,
                            sourcePath = uri.toString(),
                            edgeMode = def.edgeMode,
                            pressureCurveExponent = def.pressureCurveExponent.coerceIn(0.25f, 3.0f),
                            customGrainBitmap = def.customGrainBitmap,
                            importAnalysisSummary = def.importAnalysisSummary
                        )
                        presets.add(preset)
                    }
                }
            } else if (format == BrushFormat.SUT) {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val result = sutImporter.importBrush(stream, folderName)
                    result.brushes.forEachIndexed { index, def ->
                        val tipBmp = def.tip.sampledMask
                        val mappedShape = mapTipShapeType(def.tip.type, tipBmp)
                        val preset = BrushPreset(
                            id = baseTime + index,
                            name = def.name.ifBlank { "$folderName #${index + 1}" },
                            category = BrushCategory.IMPORTED,
                            customCategory = folderName,
                            tipShape = mappedShape,
                            size = def.diameter.coerceIn(2f, 500f),
                            hardness = def.tip.hardness.coerceIn(0.0f, 1.0f),
                            roundness = def.tip.roundness.coerceIn(0.05f, 1.0f),
                            opacity = def.opacity.coerceIn(0.05f, 1.0f),
                            flow = def.flow.coerceIn(0.05f, 1.0f),
                            spacing = def.spacingRatio.coerceIn(0.01f, 0.5f),
                            angle = def.angle,
                            scatter = def.scatter,
                            pressureSensitivity = if (def.dynamics.sizeDynamics.enabled) def.pressureSensitivity else 0.0f,
                            pressureOpacity = if (def.dynamics.opacityDynamics.enabled) 0.5f else 0.0f,
                            tiltSensitivity = def.tiltSensitivity,
                            smoothing = def.stabilizationWeight.coerceIn(0f, 0.95f),
                            minSizeRatio = def.minSizeRatio.coerceIn(0.01f, 1f),
                            dynamicsSizeEnabled = def.dynamics.sizeDynamics.enabled,
                            dynamicsOpacityEnabled = def.dynamics.opacityDynamics.enabled,
                            dynamicsFlowEnabled = def.dynamics.flowDynamics.enabled,
                            followStroke = def.followStroke || def.angle != 0f || def.tip.roundness < 0.95f,
                            jitterSize = def.jitterSize,
                            jitterAngle = def.jitterAngle,
                            scatterCount = def.scatterCount.coerceIn(1, 6),
                            brushBlendMode = mapBrushBlendMode(def.blendMode),
                            grain = if (def.customGrainBitmap != null && def.grainType == GrainType.NONE) GrainType.PAPER else def.grainType,
                            grainDepth = def.grainDepth,
                            grainScale = def.grainScale,
                            grainMoving = def.grainMoving,
                            wetEdges = def.wetEdges,
                            wetEdgesIntensity = def.wetEdgesIntensity,
                            customTipBitmap = if (mappedShape == BrushTipShape.CUSTOM_IMAGE) tipBmp else null,
                            importedFrom = BrushFormat.SUT,
                            sourcePath = uri.toString(),
                            edgeMode = def.edgeMode,
                            pressureCurveExponent = def.pressureCurveExponent.coerceIn(0.25f, 3.0f),
                            customGrainBitmap = def.customGrainBitmap,
                            importAnalysisSummary = def.importAnalysisSummary
                        )
                        presets.add(preset)
                    }
                }
            }

            if (presets.isEmpty()) {
                // Try decoding as standalone image tip
                var tipBitmap: Bitmap? = null
                try {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val original = BitmapFactory.decodeStream(stream)
                        if (original != null) {
                            val maxDim = 512
                            val scale = minOf(maxDim.toFloat() / original.width, maxDim.toFloat() / original.height, 1f)
                            val scaledW = (original.width * scale).toInt().coerceAtLeast(1)
                            val scaledH = (original.height * scale).toInt().coerceAtLeast(1)
                            tipBitmap = Bitmap.createScaledBitmap(original, scaledW, scaledH, true)
                        }
                    }
                } catch (_: Exception) {}

                val preset = BrushPreset(
                    id = baseTime,
                    name = folderName,
                    category = BrushCategory.IMPORTED,
                    customCategory = folderName,
                    tipShape = if (tipBitmap != null) BrushTipShape.CUSTOM_IMAGE else BrushTipShape.ROUND,
                    size = 32f,
                    hardness = 0.85f,
                    opacity = 1f,
                    flow = 0.9f,
                    spacing = 0.08f,
                    pressureSensitivity = 1.2f,
                    tiltSensitivity = 0.5f,
                    smoothing = 0.45f,
                    customTipBitmap = tipBitmap,
                    importedFrom = if (format == BrushFormat.UNKNOWN) BrushFormat.PNG else format,
                    sourcePath = uri.toString()
                )
                presets.add(preset)
            }

            Result.success(presets)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importBrush(uri: Uri): Result<BrushPreset> = withContext(Dispatchers.IO) {
        val result = importBrushesFromUri(uri)
        if (result.isSuccess) {
            val list = result.getOrNull()
            if (!list.isNullOrEmpty()) {
                return@withContext Result.success(list.first())
            }
        }
        Result.failure(result.exceptionOrNull() ?: Exception("No se pudo importar el pincel"))
    }

    private fun mapTipShapeType(
        type: com.example.brushengine.tips.TipShapeType,
        tipBmp: Bitmap?
    ): BrushTipShape = when (type) {
        com.example.brushengine.tips.TipShapeType.ROUND_HARD -> BrushTipShape.ROUND
        com.example.brushengine.tips.TipShapeType.ROUND_SOFT -> BrushTipShape.AIRBRUSH
        com.example.brushengine.tips.TipShapeType.ELLIPSE -> BrushTipShape.ELLIPSE
        com.example.brushengine.tips.TipShapeType.SQUARE -> BrushTipShape.SQUARE
        com.example.brushengine.tips.TipShapeType.CALLIGRAPHY_CHISEL -> BrushTipShape.CALLIGRAPHY
        com.example.brushengine.tips.TipShapeType.BRISTLE_FLAT -> BrushTipShape.FLAT_BRISTLE
        com.example.brushengine.tips.TipShapeType.SPLATTER -> BrushTipShape.SPLATTER
        com.example.brushengine.tips.TipShapeType.SAMPLED_BITMAP ->
            if (tipBmp != null) BrushTipShape.CUSTOM_IMAGE else BrushTipShape.ROUND
    }

    private fun mapBrushBlendMode(mode: com.example.brushengine.blending.BrushBlendMode): com.example.model.BlendMode = when (mode) {
        com.example.brushengine.blending.BrushBlendMode.NORMAL -> com.example.model.BlendMode.NORMAL
        com.example.brushengine.blending.BrushBlendMode.MULTIPLY -> com.example.model.BlendMode.MULTIPLY
        com.example.brushengine.blending.BrushBlendMode.SCREEN -> com.example.model.BlendMode.SCREEN
        com.example.brushengine.blending.BrushBlendMode.OVERLAY -> com.example.model.BlendMode.OVERLAY
        com.example.brushengine.blending.BrushBlendMode.DARKEN -> com.example.model.BlendMode.DARKEN
        com.example.brushengine.blending.BrushBlendMode.LIGHTEN -> com.example.model.BlendMode.LIGHTEN
        com.example.brushengine.blending.BrushBlendMode.COLOR_DODGE -> com.example.model.BlendMode.COLOR_DODGE
        com.example.brushengine.blending.BrushBlendMode.COLOR_BURN -> com.example.model.BlendMode.COLOR_BURN
        com.example.brushengine.blending.BrushBlendMode.SOFT_LIGHT -> com.example.model.BlendMode.SOFT_LIGHT
        com.example.brushengine.blending.BrushBlendMode.HARD_LIGHT -> com.example.model.BlendMode.HARD_LIGHT
        com.example.brushengine.blending.BrushBlendMode.LINEAR_BURN -> com.example.model.BlendMode.LINEAR_BURN
        com.example.brushengine.blending.BrushBlendMode.LINEAR_DODGE_ADD -> com.example.model.BlendMode.ADD
        com.example.brushengine.blending.BrushBlendMode.ADD_GLOW -> com.example.model.BlendMode.ADD
        com.example.brushengine.blending.BrushBlendMode.DIFFERENCE -> com.example.model.BlendMode.DIFFERENCE
        com.example.brushengine.blending.BrushBlendMode.EXCLUSION -> com.example.model.BlendMode.EXCLUSION
        com.example.brushengine.blending.BrushBlendMode.SUBTRACT -> com.example.model.BlendMode.SUBTRACT
        com.example.brushengine.blending.BrushBlendMode.HUE -> com.example.model.BlendMode.HUE
        com.example.brushengine.blending.BrushBlendMode.SATURATION -> com.example.model.BlendMode.SATURATION
        com.example.brushengine.blending.BrushBlendMode.COLOR -> com.example.model.BlendMode.COLOR
        com.example.brushengine.blending.BrushBlendMode.LUMINOSITY -> com.example.model.BlendMode.LUMINOSITY
        com.example.brushengine.blending.BrushBlendMode.ERASE -> com.example.model.BlendMode.ERASE
        com.example.brushengine.blending.BrushBlendMode.ALPHA_LOCK -> com.example.model.BlendMode.NORMAL
    }
}
