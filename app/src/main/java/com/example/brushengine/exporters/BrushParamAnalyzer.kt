package com.example.brushengine.exporters

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.example.brushengine.blending.BrushBlendMode
import com.example.brushengine.tips.TipShapeType
import com.example.engine.SoftStampCache
import com.example.model.BlendMode
import com.example.model.BrushEdgeMode
import com.example.model.BrushPreset
import com.example.model.BrushTipShape
import com.example.model.GrainType
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class AnalyzedTipProfile(
    val estimatedHardness: Float,
    val estimatedEdgeMode: BrushEdgeMode,
    val estimatedRoundness: Float,
    val estimatedAngle: Float,
    val isSquareLike: Boolean,
    val suggestedTipShape: TipShapeType = TipShapeType.SAMPLED_BITMAP,
    val internalTextureScore: Float = 0f,
    val suggestedGrainType: GrainType = GrainType.NONE,
    val isSeamlessTextureCandidate: Boolean = false
)

data class AnalyzedGrainResult(
    val bitmap: Bitmap,
    val inferredGrainType: GrainType,
    val contrastScore: Float
)

data class AnalyzedCurveResult(
    val exponent: Float,
    val minOutputRatio: Float,
    val profileLabel: String
)

/**
 * Analizador y generador canónico de puntas, texturas, curvas de presión y modos de fusión.
 * Extrae dureza, estado de borde (Dura/Regular/Suave/Difu), redondez, ángulo, porosidad de grano,
 * curvas de presión reales y patrones de textura desde archivos .ABR (Photoshop) y .SUT (Clip Studio).
 */
object BrushParamAnalyzer {

    fun analyzeTipBitmap(bitmap: Bitmap): AnalyzedTipProfile {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0 || bitmap.isRecycled) {
            return AnalyzedTipProfile(0.85f, BrushEdgeMode.REGULAR, 1f, 0f, false)
        }

        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        var totalAlpha = 0.0
        var weightedX = 0.0
        var weightedY = 0.0
        var activePixels = 0
        var solidCorePixels = 0
        var midHaloPixels = 0
        var softEdgePixels = 0
        var borderActivePixels = 0
        var borderTotalPixels = 0
        var minX = w
        var maxX = -1
        var minY = h
        var maxY = -1

        for (y in 0 until h) {
            val rowOff = y * w
            val onEdgeY = (y <= 1 || y >= h - 2)
            for (x in 0 until w) {
                val a = (pixels[rowOff + x] ushr 24) and 0xFF
                if (onEdgeY || x <= 1 || x >= w - 2) {
                    borderTotalPixels++
                    if (a > 24) borderActivePixels++
                }
                if (a > 6) {
                    activePixels++
                    val af = a / 255.0
                    totalAlpha += af
                    weightedX += x * af
                    weightedY += y * af
                    when {
                        a >= 225 -> solidCorePixels++
                        a >= 80 -> midHaloPixels++
                        else -> softEdgePixels++
                    }
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }

        if (activePixels == 0 || totalAlpha <= 0.0) {
            return AnalyzedTipProfile(0.85f, BrushEdgeMode.REGULAR, 1f, 0f, false)
        }

        val cx = weightedX / totalAlpha
        val cy = weightedY / totalAlpha
        var mxx = 0.0
        var myy = 0.0
        var mxy = 0.0

        // Medir porosidad interna dentro del polígono de caja delimitadora central
        val innerMinX = (minX + (maxX - minX) * 0.25f).toInt().coerceIn(minX, maxX)
        val innerMaxX = (minX + (maxX - minX) * 0.75f).toInt().coerceIn(innerMinX, maxX)
        val innerMinY = (minY + (maxY - minY) * 0.25f).toInt().coerceIn(minY, maxY)
        val innerMaxY = (minY + (maxY - minY) * 0.75f).toInt().coerceIn(innerMinY, maxY)
        var innerHoles = 0
        var innerTotal = 0
        var gradSum = 0.0
        var gradCount = 0

        for (y in minY..maxY) {
            val rowOff = y * w
            val dy = y - cy
            for (x in minX..maxX) {
                val a = (pixels[rowOff + x] ushr 24) and 0xFF
                if (y in innerMinY..innerMaxY && x in innerMinX..innerMaxX) {
                    innerTotal++
                    if (a < 110) innerHoles++
                }
                if (x + 1 <= maxX && y + 1 <= maxY) {
                    val ax = (pixels[rowOff + x + 1] ushr 24) and 0xFF
                    val ay = (pixels[rowOff + w + x] ushr 24) and 0xFF
                    val g = abs(a - ax) + abs(a - ay)
                    if (g > 12) {
                        gradSum += g
                        gradCount++
                    }
                }
                if (a > 6) {
                    val af = a / 255.0
                    val dx = x - cx
                    mxx += dx * dx * af
                    myy += dy * dy * af
                    mxy += dx * dy * af
                }
            }
        }

        val norm = totalAlpha.coerceAtLeast(1.0)
        val cxx = mxx / norm
        val cyy = myy / norm
        val cxy = mxy / norm

        val trace = cxx + cyy
        val diff = cxx - cyy
        val disc = sqrt(diff * diff + 4.0 * cxy * cxy)
        val lambda1 = ((trace + disc) * 0.5).coerceAtLeast(1e-4)
        val lambda2 = ((trace - disc) * 0.5).coerceAtLeast(1e-4)
        val roundness = sqrt(lambda2 / lambda1).toFloat().coerceIn(0.1f, 1.0f)

        val angleDeg = if (roundness < 0.92f) {
            (0.5 * atan2(2.0 * cxy, diff) * 180.0 / PI).toFloat()
        } else {
            0f
        }

        val solidRatio = solidCorePixels.toFloat() / activePixels.toFloat()
        val softRatio = (softEdgePixels + midHaloPixels * 0.5f) / activePixels.toFloat()
        val bboxArea = ((maxX - minX + 1) * (maxY - minY + 1)).coerceAtLeast(1)
        val fillRatio = activePixels.toFloat() / bboxArea.toFloat()
        val borderCoverage = if (borderTotalPixels > 0) borderActivePixels.toFloat() / borderTotalPixels.toFloat() else 0f
        val internalPorosity = if (innerTotal > 0) innerHoles.toFloat() / innerTotal.toFloat() else 0f
        val edgeGradient = if (gradCount > 0) (gradSum / gradCount / 255.0).toFloat().coerceIn(0f, 1f) else 0.5f

        val isSquareLike = fillRatio > 0.90f && roundness > 0.85f && solidRatio > 0.80f
        val isSeamlessTextureCandidate = borderCoverage > 0.65f && fillRatio > 0.72f

        val rawHardness = ((solidRatio * 0.72f + edgeGradient * 0.35f) - (softRatio * 0.42f))
            .coerceIn(0.02f, 1.0f)

        val edgeMode = when {
            internalPorosity > 0.35f && solidRatio < 0.45f -> BrushEdgeMode.SUAVE
            solidRatio >= 0.76f && edgeGradient >= 0.32f -> BrushEdgeMode.DURA
            solidRatio >= 0.44f -> BrushEdgeMode.REGULAR
            softRatio >= 0.62f || solidRatio < 0.16f -> BrushEdgeMode.DIFU
            else -> BrushEdgeMode.SUAVE
        }

        val suggestedGrain = when {
            internalPorosity > 0.45f && edgeGradient > 0.25f -> GrainType.CHARCOAL
            internalPorosity > 0.22f -> GrainType.PAPER
            else -> GrainType.NONE
        }

        val suggestedShape = when {
            isSquareLike -> TipShapeType.SQUARE
            roundness < 0.72f && internalPorosity < 0.15f && solidRatio > 0.65f -> TipShapeType.ELLIPSE
            internalPorosity > 0.42f && solidRatio < 0.35f -> TipShapeType.SAMPLED_BITMAP
            else -> TipShapeType.SAMPLED_BITMAP
        }

        return AnalyzedTipProfile(
            estimatedHardness = rawHardness,
            estimatedEdgeMode = edgeMode,
            estimatedRoundness = roundness,
            estimatedAngle = angleDeg,
            isSquareLike = isSquareLike,
            suggestedTipShape = suggestedShape,
            internalTextureScore = internalPorosity,
            suggestedGrainType = suggestedGrain,
            isSeamlessTextureCandidate = isSeamlessTextureCandidate
        )
    }

    /**
     * Mejora la calidad visual de una punta importada:
     * - Elimina ruido residual casi invisible (a <= 2) manteniendo gradaciones suaves
     * - Escala puntas pequeñas (< 96 px) con filtro bicúbico suave salvo en puntas tipo Pixel/Dura
     * - Añade borde transparente de 1px para evitar artefactos al rotar el sello
     */
    fun enhanceImportedTipBitmap(src: Bitmap, preservePixelCrisp: Boolean = false): Bitmap {
        val w = src.width
        val h = src.height
        if (w <= 0 || h <= 0 || src.isRecycled) return src

        val srcPixels = IntArray(w * h)
        src.getPixels(srcPixels, 0, w, 0, 0, w, h)

        val cleanPixels = IntArray(w * h)
        for (y in 0 until h) {
            val rowOff = y * w
            val onEdge = (y == 0 || y == h - 1)
            for (x in 0 until w) {
                if (onEdge || x == 0 || x == w - 1) {
                    cleanPixels[rowOff + x] = 0
                } else {
                    val a = (srcPixels[rowOff + x] ushr 24) and 0xFF
                    val cleanA = if (a <= 2) 0 else a
                    cleanPixels[rowOff + x] = (cleanA shl 24) or 0x00FFFFFF
                }
            }
        }

        val cleaned = Bitmap.createBitmap(cleanPixels, w, h, Bitmap.Config.ARGB_8888)
        val maxDim = max(w, h)
        if (!preservePixelCrisp && maxDim in 8..95) {
            val scale = 128f / maxDim
            val tw = (w * scale).roundToInt().coerceIn(w, 256)
            val th = (h * scale).roundToInt().coerceIn(h, 256)
            val upscaled = Bitmap.createScaledBitmap(cleaned, tw, th, true)
            if (upscaled !== cleaned) cleaned.recycle()
            return upscaled
        }
        return cleaned
    }

    /**
     * Convierte una textura / patrón extraído en un mosaico alfa sin costuras de 256x256
     * y clasifica su tipo de grano (PAPER, CHARCOAL, CANVAS) según contraste y frecuencia.
     */
    fun classifyAndNormalizeGrainTexture(src: Bitmap, makeSeamless: Boolean = true): AnalyzedGrainResult {
        val targetSize = 256
        val working = if (src.width == targetSize && src.height == targetSize) {
            src
        } else {
            Bitmap.createScaledBitmap(src, targetSize, targetSize, true)
        }

        val pixels = IntArray(targetSize * targetSize)
        working.getPixels(pixels, 0, targetSize, 0, 0, targetSize, targetSize)
        if (working !== src && !working.isRecycled) {
            working.recycle()
        }

        val lumValues = FloatArray(targetSize * targetSize)
        var minVal = 255f
        var maxVal = 0f
        var sumVal = 0.0
        var hasSignificantAlpha = false

        for (i in pixels.indices) {
            val p = pixels[i]
            val a = (p ushr 24) and 0xFF
            if (a in 5..245) hasSignificantAlpha = true
        }

        for (i in pixels.indices) {
            val p = pixels[i]
            val a = (p ushr 24) and 0xFF
            val r = (p ushr 16) and 0xFF
            val g = (p ushr 8) and 0xFF
            val b = p and 0xFF
            val lum = (r * 0.299f + g * 0.587f + b * 0.114f)
            val v = if (hasSignificantAlpha && a < 250) {
                (a / 255f) * 255f
            } else {
                lum
            }
            lumValues[i] = v
            if (v < minVal) minVal = v
            if (v > maxVal) maxVal = v
            sumVal += v
        }

        val range = (maxVal - minVal).coerceAtLeast(1f)
        val mean = (sumVal / lumValues.size).toFloat()
        var varianceSum = 0.0
        var highFreqTransitions = 0

        for (y in 0 until targetSize) {
            val rowOff = y * targetSize
            for (x in 0 until targetSize) {
                val idx = rowOff + x
                val diff = lumValues[idx] - mean
                varianceSum += diff * diff
                if (x + 1 < targetSize && abs(lumValues[idx] - lumValues[idx + 1]) > range * 0.22f) {
                    highFreqTransitions++
                }
            }
        }

        val stdDev = sqrt(varianceSum / lumValues.size).toFloat()
        val contrastScore = (stdDev / 128f).coerceIn(0f, 1f)
        val edgeFreq = highFreqTransitions.toFloat() / lumValues.size.toFloat()

        val grainType = when {
            contrastScore > 0.35f && edgeFreq > 0.18f -> GrainType.CHARCOAL
            edgeFreq in 0.06f..0.18f -> GrainType.CANVAS
            else -> GrainType.PAPER
        }

        val normalized = FloatArray(targetSize * targetSize) { i ->
            ((lumValues[i] - minVal) / range).coerceIn(0f, 1f)
        }

        // Suavizado toroidal en bordes si la textura original presenta un corte visible al repetir en mosaico
        val outPixels = IntArray(targetSize * targetSize)
        val half = targetSize / 2
        val blendMargin = if (makeSeamless) 24 else 0
        for (y in 0 until targetSize) {
            for (x in 0 until targetSize) {
                var v = normalized[y * targetSize + x]
                if (blendMargin > 0) {
                    val mx = min(x, targetSize - 1 - x)
                    val my = min(y, targetSize - 1 - y)
                    val wx = if (mx < blendMargin) mx.toFloat() / blendMargin else 1f
                    val wy = if (my < blendMargin) my.toFloat() / blendMargin else 1f
                    val wBlend = min(wx, wy)
                    if (wBlend < 1f) {
                        val sx = (x + half) % targetSize
                        val sy = (y + half) % targetSize
                        val alt = normalized[sy * targetSize + sx]
                        v = alt * (1f - wBlend) + v * wBlend
                    }
                }
                val alpha = (v * 255f).roundToInt().coerceIn(0, 255)
                outPixels[y * targetSize + x] = (alpha shl 24) or 0x00FFFFFF
            }
        }

        val outBmp = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        outBmp.setPixels(outPixels, 0, targetSize, 0, 0, targetSize, targetSize)
        return AnalyzedGrainResult(outBmp, grainType, contrastScore)
    }

    /**
     * Ajusta puntos de control (x, y) en 0..1 a un exponente de curva de presión
     * y relación mínima de salida, diferenciando curvas suaves, lineales o firmes.
     */
    fun analyzeCurvePoints(points: List<Pair<Float, Float>>): AnalyzedCurveResult {
        if (points.isEmpty()) return AnalyzedCurveResult(1.0f, 0.1f, "Lineal")
        val sorted = points
            .map { it.first.coerceIn(0f, 1f) to it.second.coerceIn(0f, 1f) }
            .sortedBy { it.first }

        val minY = sorted.first().second.coerceIn(0.01f, 0.95f)
        val samples = sorted.filter { it.first in 0.08f..0.92f && it.second > minY + 0.02f && it.second < 0.99f }

        val gamma = if (samples.isNotEmpty()) {
            var sumGamma = 0.0
            var count = 0
            for ((x, y) in samples) {
                val normY = ((y - minY) / (1f - minY).coerceAtLeast(0.05f)).coerceIn(0.02f, 0.98f)
                val g = ln(normY.toDouble()) / ln(x.toDouble())
                if (g.isFinite() && g in 0.25..3.2) {
                    sumGamma += g
                    count++
                }
            }
            if (count > 0) (sumGamma / count).toFloat().coerceIn(0.35f, 2.5f) else 1.0f
        } else {
            1.0f
        }

        val label = when {
            gamma < 0.80f -> "Suave (Sensible)"
            gamma > 1.25f -> "Firme (Progresiva)"
            else -> "Lineal"
        }
        return AnalyzedCurveResult(gamma, minY, label)
    }

    /**
     * Extrae puntos de curva desde BLOBs binarios de Clip Studio Paint (`BrushSizeChange` / `BrushOpacityChange`).
     * Soporta pares IEEE 754 float (little-endian o big-endian) en rango 0..1 o 0..100.
     */
    fun analyzeCspCurveBlob(blob: ByteArray?): AnalyzedCurveResult? {
        if (blob == null || blob.size < 16) return null
        val candidates = ArrayList<Pair<Float, Float>>()

        fun tryParse(order: ByteOrder, startOffset: Int): List<Pair<Float, Float>> {
            val pts = ArrayList<Pair<Float, Float>>()
            val buf = ByteBuffer.wrap(blob).order(order)
            var pos = startOffset
            var prevX = -0.01f
            while (pos + 8 <= blob.size) {
                val xRaw = buf.getFloat(pos)
                val yRaw = buf.getFloat(pos + 4)
                val x = if (xRaw in 0f..1f) xRaw else if (xRaw in 0f..100f) xRaw / 100f else Float.NaN
                val y = if (yRaw in 0f..1f) yRaw else if (yRaw in 0f..100f) yRaw / 100f else Float.NaN
                if (!x.isNaN() && !y.isNaN() && x >= prevX && x <= 1f && y in 0f..1f) {
                    pts.add(x to y)
                    prevX = x
                    pos += 8
                } else {
                    break
                }
            }
            return pts
        }

        for (offset in intArrayOf(4, 8, 12, 16, 0)) {
            if (offset + 16 > blob.size) continue
            val le = tryParse(ByteOrder.LITTLE_ENDIAN, offset)
            if (le.size > candidates.size && le.size >= 2) {
                candidates.clear()
                candidates.addAll(le)
            }
            val be = tryParse(ByteOrder.BIG_ENDIAN, offset)
            if (be.size > candidates.size && be.size >= 2) {
                candidates.clear()
                candidates.addAll(be)
            }
        }

        return if (candidates.size >= 2 && candidates.last().first > candidates.first().first + 0.1f) {
            analyzeCurvePoints(candidates)
        } else {
            null
        }
    }

    fun mapPhotoshopBlendMode(fourCC: String): BlendMode = when (fourCC.trim()) {
        "Nrml", "Normal" -> BlendMode.NORMAL
        "Mltp", "Multiply" -> BlendMode.MULTIPLY
        "Scrn", "Screen" -> BlendMode.SCREEN
        "Ovrl", "Overlay" -> BlendMode.OVERLAY
        "Drkn", "Darken" -> BlendMode.DARKEN
        "Lghn", "Lighten" -> BlendMode.LIGHTEN
        "CDdg", "ColorDodge" -> BlendMode.COLOR_DODGE
        "CBrn", "ColorBurn" -> BlendMode.COLOR_BURN
        "LnrB", "LnrD", "linearBurn" -> BlendMode.LINEAR_BURN
        "SftL", "softLight" -> BlendMode.SOFT_LIGHT
        "HrdL", "hardLight" -> BlendMode.HARD_LIGHT
        "Dfrn", "Difference" -> BlendMode.DIFFERENCE
        "Excl", "Exclusion" -> BlendMode.EXCLUSION
        "Add ", "LnrDdg", "linearDodge" -> BlendMode.ADD
        "Sbtr", "blendSubtract" -> BlendMode.SUBTRACT
        "H   ", "Hue " -> BlendMode.HUE
        "Strt", "Saturation" -> BlendMode.SATURATION
        "Clr ", "Color" -> BlendMode.COLOR
        "Lmns", "Luminosity" -> BlendMode.LUMINOSITY
        "Cler", "Clear" -> BlendMode.ERASE
        else -> BlendMode.NORMAL
    }

    fun blendModeToPhotoshopFourCC(mode: BlendMode): String = when (mode) {
        BlendMode.NORMAL -> "Nrml"
        BlendMode.MULTIPLY -> "Mltp"
        BlendMode.SCREEN -> "Scrn"
        BlendMode.OVERLAY -> "Ovrl"
        BlendMode.DARKEN -> "Drkn"
        BlendMode.LIGHTEN -> "Lghn"
        BlendMode.COLOR_DODGE -> "CDdg"
        BlendMode.COLOR_BURN -> "CBrn"
        BlendMode.LINEAR_BURN -> "LnrB"
        BlendMode.SOFT_LIGHT -> "SftL"
        BlendMode.HARD_LIGHT -> "HrdL"
        BlendMode.DIFFERENCE -> "Dfrn"
        BlendMode.EXCLUSION -> "Excl"
        BlendMode.ADD -> "Add "
        BlendMode.SUBTRACT -> "Sbtr"
        BlendMode.HUE -> "H   "
        BlendMode.SATURATION -> "Strt"
        BlendMode.COLOR -> "Clr "
        BlendMode.LUMINOSITY -> "Lmns"
        BlendMode.ERASE -> "Cler"
    }

    fun mapCspBlendMode(modeId: Int): BlendMode = when (modeId) {
        0 -> BlendMode.NORMAL
        1 -> BlendMode.DARKEN
        2 -> BlendMode.MULTIPLY
        3 -> BlendMode.COLOR_BURN
        4 -> BlendMode.LINEAR_BURN
        5 -> BlendMode.SUBTRACT
        6 -> BlendMode.LIGHTEN
        7 -> BlendMode.SCREEN
        8 -> BlendMode.COLOR_DODGE
        9, 10, 11 -> BlendMode.ADD
        12 -> BlendMode.OVERLAY
        13 -> BlendMode.SOFT_LIGHT
        14 -> BlendMode.HARD_LIGHT
        15 -> BlendMode.DIFFERENCE
        16 -> BlendMode.EXCLUSION
        17 -> BlendMode.HUE
        18 -> BlendMode.SATURATION
        19 -> BlendMode.COLOR
        20 -> BlendMode.LUMINOSITY
        else -> BlendMode.NORMAL
    }

    fun blendModeToCspInt(mode: BlendMode): Int = when (mode) {
        BlendMode.NORMAL -> 0
        BlendMode.DARKEN -> 1
        BlendMode.MULTIPLY -> 2
        BlendMode.COLOR_BURN -> 3
        BlendMode.LINEAR_BURN -> 4
        BlendMode.SUBTRACT -> 5
        BlendMode.LIGHTEN -> 6
        BlendMode.SCREEN -> 7
        BlendMode.COLOR_DODGE -> 8
        BlendMode.ADD -> 9
        BlendMode.OVERLAY -> 12
        BlendMode.SOFT_LIGHT -> 13
        BlendMode.HARD_LIGHT -> 14
        BlendMode.DIFFERENCE -> 15
        BlendMode.EXCLUSION -> 16
        BlendMode.HUE -> 17
        BlendMode.SATURATION -> 18
        BlendMode.COLOR -> 19
        BlendMode.LUMINOSITY -> 20
        BlendMode.ERASE -> 0
    }

    fun toBrushBlendMode(mode: BlendMode): BrushBlendMode = when (mode) {
        BlendMode.NORMAL -> BrushBlendMode.NORMAL
        BlendMode.MULTIPLY -> BrushBlendMode.MULTIPLY
        BlendMode.SCREEN -> BrushBlendMode.SCREEN
        BlendMode.OVERLAY -> BrushBlendMode.OVERLAY
        BlendMode.DARKEN -> BrushBlendMode.DARKEN
        BlendMode.LIGHTEN -> BrushBlendMode.LIGHTEN
        BlendMode.COLOR_DODGE -> BrushBlendMode.COLOR_DODGE
        BlendMode.COLOR_BURN -> BrushBlendMode.COLOR_BURN
        BlendMode.LINEAR_BURN -> BrushBlendMode.LINEAR_BURN
        BlendMode.SOFT_LIGHT -> BrushBlendMode.SOFT_LIGHT
        BlendMode.HARD_LIGHT -> BrushBlendMode.HARD_LIGHT
        BlendMode.DIFFERENCE -> BrushBlendMode.DIFFERENCE
        BlendMode.EXCLUSION -> BrushBlendMode.EXCLUSION
        BlendMode.ADD -> BrushBlendMode.ADD_GLOW
        BlendMode.SUBTRACT -> BrushBlendMode.SUBTRACT
        BlendMode.HUE -> BrushBlendMode.HUE
        BlendMode.SATURATION -> BrushBlendMode.SATURATION
        BlendMode.COLOR -> BrushBlendMode.COLOR
        BlendMode.LUMINOSITY -> BrushBlendMode.LUMINOSITY
        BlendMode.ERASE -> BrushBlendMode.ERASE
    }

    fun buildImportSummary(
        tipWidth: Int?,
        tipHeight: Int?,
        edgeMode: BrushEdgeMode,
        blendMode: BlendMode,
        curveExponent: Float,
        grainType: GrainType,
        hasCustomGrain: Boolean,
        wetEdges: Boolean
    ): String {
        val tipDesc = if (tipWidth != null && tipHeight != null) "${tipWidth}×${tipHeight}px" else "Procedural"
        val curveDesc = when {
            curveExponent < 0.80f -> "Suave"
            curveExponent > 1.25f -> "Firme"
            else -> "Lineal"
        }
        val texDesc = when {
            hasCustomGrain -> "Textura real"
            grainType != GrainType.NONE -> "Grano ${grainType.name}"
            else -> "Sin grano"
        }
        val wetTag = if (wetEdges) " · Borde húmedo" else ""
        return "Punta $tipDesc · ${edgeMode.label} · ${blendMode.label} · Curva $curveDesc · $texDesc$wetTag"
    }

    /**
     * Genera una punta ARGB_8888 blanca con canal alfa graduado y borde de 1px transparente
     * garantizado para compatibilidad con ABR ('samp') y SUT ('MaterialFile').
     */
    fun buildCanonicalTipMask(preset: BrushPreset, targetSize: Int = 256): Bitmap {
        val dim = targetSize.coerceIn(32, 512)
        val existing = preset.customTipBitmap
        if (preset.tipShape == BrushTipShape.CUSTOM_IMAGE && existing != null && !existing.isRecycled) {
            val out = Bitmap.createBitmap(dim, dim, Bitmap.Config.ARGB_8888)
            val c = Canvas(out)
            val pad = 2f
            val dst = RectF(pad, pad, dim - pad, dim - pad)
            c.drawBitmap(existing, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            return out
        }

        val out = Bitmap.createBitmap(dim, dim, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val cx = dim * 0.5f
        val cy = dim * 0.5f
        val r = (dim * 0.5f) - 4f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG).apply {
            color = android.graphics.Color.WHITE
        }
        val isSoft = preset.edgeMode != BrushEdgeMode.DURA || preset.hardness < 0.90f || preset.tipShape == BrushTipShape.AIRBRUSH

        canvas.save()
        canvas.translate(cx, cy)
        if (preset.angle != 0f) canvas.rotate(preset.angle)
        if (preset.roundness < 0.99f && preset.tipShape != BrushTipShape.ELLIPSE) {
            canvas.scale(1f, preset.roundness.coerceIn(0.1f, 1f))
        }

        when (preset.tipShape) {
            BrushTipShape.ROUND, BrushTipShape.AIRBRUSH, BrushTipShape.CUSTOM_IMAGE -> {
                if (isSoft) {
                    val mask = SoftStampCache.getRadialMask(preset.edgeMode, preset.hardness)
                    canvas.drawBitmap(mask, null, RectF(-r, -r, r, r), paint)
                } else {
                    canvas.drawCircle(0f, 0f, r, paint)
                }
            }
            BrushTipShape.ELLIPSE -> {
                canvas.scale(1f, (preset.roundness * 0.65f).coerceIn(0.15f, 1f))
                if (isSoft) {
                    val mask = SoftStampCache.getRadialMask(preset.edgeMode, preset.hardness)
                    canvas.drawBitmap(mask, null, RectF(-r, -r, r, r), paint)
                } else {
                    canvas.drawCircle(0f, 0f, r, paint)
                }
            }
            BrushTipShape.SQUARE -> {
                paint.isAntiAlias = preset.edgeMode != BrushEdgeMode.DURA
                canvas.drawRect(-r * 0.85f, -r * 0.85f, r * 0.85f, r * 0.85f, paint)
            }
            BrushTipShape.CALLIGRAPHY -> {
                val halfH = (r * 0.24f).coerceAtLeast(2f)
                canvas.drawRoundRect(RectF(-r, -halfH, r, halfH), halfH * 0.4f, halfH * 0.4f, paint)
            }
            BrushTipShape.FLAT_BRISTLE -> {
                val strands = 10
                for (i in 0 until strands) {
                    val frac = (i.toFloat() / (strands - 1)) * 2f - 1f
                    val sy = frac * r * 0.82f
                    val sr = (r * (0.12f + 0.08f * abs(sin(i * 1.7f)))).coerceAtLeast(2f)
                    paint.alpha = (180 + 75 * abs(cos(i * 2.1f))).roundToInt().coerceIn(80, 255)
                    canvas.drawCircle(0f, sy, sr, paint)
                }
            }
            BrushTipShape.SPLATTER -> {
                for (i in 0 until 12) {
                    val ang = i * 2.39996f
                    val dist = r * (0.2f + 0.65f * ((i % 4) / 3f))
                    val dr = r * (0.1f + 0.14f * ((i * 7) % 5) / 4f)
                    canvas.drawCircle(cos(ang) * dist, sin(ang) * dist, dr, paint)
                }
            }
        }
        canvas.restore()

        val argbPixels = IntArray(dim * dim)
        out.getPixels(argbPixels, 0, dim, 0, 0, dim, dim)
        for (i in argbPixels.indices) {
            val a = (argbPixels[i] ushr 24) and 0xFF
            argbPixels[i] = (a shl 24) or 0x00FFFFFF
        }
        out.setPixels(argbPixels, 0, dim, 0, 0, dim, dim)
        return out
    }

    /**
     * Extrae matriz de alfa de 8 bits lista para codificación RLE PackBits de Photoshop .ABR.
     * Garantiza borde de 1px transparente (0) para polaridad limpia sin inversión errónea.
     */
    fun extractGrayscaleAlphaBytes(tipBitmap: Bitmap): ByteArray {
        val w = tipBitmap.width
        val h = tipBitmap.height
        val pixels = IntArray(w * h)
        tipBitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val out = ByteArray(w * h)
        for (y in 0 until h) {
            val rowOff = y * w
            val onBorder = y == 0 || y == h - 1
            for (x in 0 until w) {
                if (onBorder || x == 0 || x == w - 1) {
                    out[rowOff + x] = 0
                } else {
                    out[rowOff + x] = ((pixels[rowOff + x] ushr 24) and 0xFF).toByte()
                }
            }
        }
        return out
    }
}
