package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import com.example.model.BlendMode
import com.example.model.Layer
import java.util.concurrent.ForkJoinPool
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * 🎨 Motor profesional de Composición y Modos de Fusión de Capas (W3C / Photoshop Standard).
 *
 * Implementa matemáticamente todos los modos de fusión respetando:
 * - Color blend real con fondo (Backdrop) y primer plano (Source).
 * - Alpha Compositing completo (preservación de transparencias).
 * - Opacidad de capa y de carpetas.
 * - Máscaras de capa (Layer Masks en escala de grises / alfa).
 * - Máscaras de recorte (Clipping Masks).
 * - Rendimiento óptimo en tiempo real con paralelización por bloques e IntArrays reusables.
 */
class LayerBlendEngine {

    companion object {
        val defaultInstance = LayerBlendEngine()
        private val forkJoinPool = ForkJoinPool.commonPool()
    }

    // Buffers reusables para evitar saturar el Garbage Collector en recomposición continua
    private var dstPixelBuffer: IntArray? = null
    private var srcPixelBuffer: IntArray? = null
    private var maskPixelBuffer: IntArray? = null
    private var clipPixelBuffer: IntArray? = null

    private val normalPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    private val erasePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
    }
    private val nativeBlendPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)

    @Synchronized
    private fun ensureWorkingBuffers(pixelCount: Int, needMask: Boolean, needClip: Boolean) {
        if ((dstPixelBuffer?.size ?: 0) < pixelCount) {
            dstPixelBuffer = IntArray(pixelCount)
            srcPixelBuffer = IntArray(pixelCount)
        }
        if (needMask && (maskPixelBuffer?.size ?: 0) < pixelCount) {
            maskPixelBuffer = IntArray(pixelCount)
        }
        if (needClip && (clipPixelBuffer?.size ?: 0) < pixelCount) {
            clipPixelBuffer = IntArray(pixelCount)
        }
    }

    /**
     * Libera los buffers temporales de píxeles cuando se cierra un documento o hay presión de memoria.
     */
    @Synchronized
    fun releaseBuffers() {
        dstPixelBuffer = null
        srcPixelBuffer = null
        maskPixelBuffer = null
        clipPixelBuffer = null
    }

    private fun toNativeBlendModeOrNull(mode: BlendMode): android.graphics.BlendMode? {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q) return null
        return when (mode) {
            BlendMode.NORMAL -> android.graphics.BlendMode.SRC_OVER
            BlendMode.MULTIPLY -> android.graphics.BlendMode.MULTIPLY
            BlendMode.SCREEN -> android.graphics.BlendMode.SCREEN
            BlendMode.OVERLAY -> android.graphics.BlendMode.OVERLAY
            BlendMode.DARKEN -> android.graphics.BlendMode.DARKEN
            BlendMode.LIGHTEN -> android.graphics.BlendMode.LIGHTEN
            BlendMode.COLOR_DODGE -> android.graphics.BlendMode.COLOR_DODGE
            BlendMode.COLOR_BURN -> android.graphics.BlendMode.COLOR_BURN
            BlendMode.HARD_LIGHT -> android.graphics.BlendMode.HARD_LIGHT
            BlendMode.SOFT_LIGHT -> android.graphics.BlendMode.SOFT_LIGHT
            BlendMode.DIFFERENCE -> android.graphics.BlendMode.DIFFERENCE
            BlendMode.EXCLUSION -> android.graphics.BlendMode.EXCLUSION
            BlendMode.ADD -> android.graphics.BlendMode.PLUS
            BlendMode.HUE -> android.graphics.BlendMode.HUE
            BlendMode.SATURATION -> android.graphics.BlendMode.SATURATION
            BlendMode.COLOR -> android.graphics.BlendMode.COLOR
            BlendMode.LUMINOSITY -> android.graphics.BlendMode.LUMINOSITY
            BlendMode.ERASE -> android.graphics.BlendMode.DST_OUT
            BlendMode.LINEAR_BURN, BlendMode.SUBTRACT -> null
        }
    }

    /**
     * Fusiona directamente un bitmap fuente (capa) sobre un bitmap destino (lienzo compuesto o capa inferior)
     * utilizando el modo de fusión especificado, opacidad y máscaras.
     *
     * @param region Rectángulo opcional para recomponer únicamente el área sucia en lugar de todo el lienzo.
     */
    fun blendBitmaps(
        dstBitmap: Bitmap,
        srcBitmap: Bitmap,
        opacity: Float = 1.0f,
        mode: BlendMode = BlendMode.NORMAL,
        maskBitmap: Bitmap? = null,
        clipBaseBitmap: Bitmap? = null,
        region: android.graphics.Rect? = null
    ) {
        val w = dstBitmap.width
        val h = dstBitmap.height
        if (w <= 0 || h <= 0 || srcBitmap.isRecycled || dstBitmap.isRecycled) return

        val safeOpacity = opacity.coerceIn(0f, 1f)
        if (safeOpacity <= 0.0001f) return // Nada que renderizar

        val rx: Int
        val ry: Int
        val rw: Int
        val rh: Int
        if (region != null) {
            rx = region.left.coerceIn(0, w)
            ry = region.top.coerceIn(0, h)
            val rRight = region.right.coerceIn(rx, w)
            val rBottom = region.bottom.coerceIn(ry, h)
            rw = rRight - rx
            rh = rBottom - ry
            if (rw <= 0 || rh <= 0) return
        } else {
            rx = 0
            ry = 0
            rw = w
            rh = h
        }

        val hasMask = maskBitmap != null && !maskBitmap.isRecycled
        val hasClip = clipBaseBitmap != null && !clipBaseBitmap.isRecycled

        // Caso altamente optimizado: Modo Normal sin máscaras ni recorte
        if (mode == BlendMode.NORMAL && !hasMask && !hasClip) {
            val canvas = Canvas(dstBitmap)
            normalPaint.alpha = (safeOpacity * 255f + 0.5f).toInt().coerceIn(1, 255)
            if (region != null) {
                canvas.save()
                canvas.clipRect(rx, ry, rx + rw, ry + rh)
                canvas.drawBitmap(srcBitmap, 0f, 0f, normalPaint)
                canvas.restore()
            } else {
                canvas.drawBitmap(srcBitmap, 0f, 0f, normalPaint)
            }
            return
        }

        // Caso optimizado: Modo Borrador sin máscaras ni recorte
        if (mode == BlendMode.ERASE && !hasMask && !hasClip) {
            val canvas = Canvas(dstBitmap)
            erasePaint.alpha = (safeOpacity * 255f + 0.5f).toInt().coerceIn(1, 255)
            if (region != null) {
                canvas.save()
                canvas.clipRect(rx, ry, rx + rw, ry + rh)
                canvas.drawBitmap(srcBitmap, 0f, 0f, erasePaint)
                canvas.restore()
            } else {
                canvas.drawBitmap(srcBitmap, 0f, 0f, erasePaint)
            }
            return
        }

        // Fast-path nativo Skia (API 29+) cuando no hay máscara ni recorte
        val nativeMode = if (!hasMask && !hasClip) toNativeBlendModeOrNull(mode) else null
        if (nativeMode != null) {
            val canvas = Canvas(dstBitmap)
            synchronized(nativeBlendPaint) {
                nativeBlendPaint.alpha = (safeOpacity * 255f + 0.5f).toInt().coerceIn(1, 255)
                nativeBlendPaint.blendMode = nativeMode
                if (region != null) {
                    canvas.save()
                    canvas.clipRect(rx, ry, rx + rw, ry + rh)
                    canvas.drawBitmap(srcBitmap, 0f, 0f, nativeBlendPaint)
                    canvas.restore()
                } else {
                    canvas.drawBitmap(srcBitmap, 0f, 0f, nativeBlendPaint)
                }
            }
            return
        }

        val regionPixels = rw * rh
        ensureWorkingBuffers(regionPixels, hasMask, hasClip)
        val dstArr = dstPixelBuffer ?: return
        val srcArr = srcPixelBuffer ?: return
        val maskArr = if (hasMask) maskPixelBuffer else null
        val clipArr = if (hasClip) clipPixelBuffer else null

        dstBitmap.getPixels(dstArr, 0, rw, rx, ry, rw, rh)
        srcBitmap.getPixels(srcArr, 0, rw, rx, ry, rw, rh)
        if (hasMask && maskArr != null) {
            maskBitmap!!.getPixels(maskArr, 0, rw, rx, ry, rw, rh)
        }
        if (hasClip && clipArr != null) {
            clipBaseBitmap!!.getPixels(clipArr, 0, rw, rx, ry, rw, rh)
        }

        fun processRowRange(startY: Int, endY: Int) {
            for (y in startY until endY) {
                val rowOffset = y * rw
                for (x in 0 until rw) {
                    val idx = rowOffset + x
                    val srcPixel = srcArr[idx]
                    val rawAlphaByte = (srcPixel ushr 24) and 0xFF
                    if (rawAlphaByte == 0) continue // Píxel transparente, no altera el fondo

                    var effectiveFactor = safeOpacity

                    // Aplicar máscara de capa si existe
                    if (hasMask && maskArr != null) {
                        val maskPixel = maskArr[idx]
                        val maskAlpha = (maskPixel ushr 24) and 0xFF
                        if (maskAlpha == 0) continue
                        val maskLum = ((((maskPixel ushr 16) and 0xFF) * 0.299f +
                                ((maskPixel ushr 8) and 0xFF) * 0.587f +
                                (maskPixel and 0xFF) * 0.114f) / 255.0f) *
                                (maskAlpha / 255.0f)
                        effectiveFactor *= maskLum
                    }

                    // Aplicar restricción de clipping mask si existe
                    if (hasClip && clipArr != null) {
                        val clipAlpha = (clipArr[idx] ushr 24) and 0xFF
                        if (clipAlpha == 0) continue
                        effectiveFactor *= (clipAlpha / 255.0f)
                    }

                    if (effectiveFactor <= 0.0001f) continue

                    dstArr[idx] = blendSinglePixel(dstArr[idx], srcPixel, effectiveFactor, mode)
                }
            }
        }

        if (regionPixels < 65_536) {
            processRowRange(0, rh)
        } else {
            val numThreads = max(1, min(8, Runtime.getRuntime().availableProcessors()))
            val rowsPerChunk = max(1, rh / numThreads)
            val tasks = (0 until rh step rowsPerChunk).map { startY ->
                val endY = min(rh, startY + rowsPerChunk)
                Runnable { processRowRange(startY, endY) }
            }
            val futures = tasks.map { forkJoinPool.submit(it) }
            for (f in futures) {
                f.get()
            }
        }

        dstBitmap.setPixels(dstArr, 0, rw, rx, ry, rw, rh)
    }

    /**
     * Calcula la fusión exacta píxel a píxel entre el fondo (dst) y el primer plano (src).
     * Sigue la especificación W3C Compositing and Blending Level 1.
     */
    fun blendSinglePixel(dstArgb: Int, srcArgb: Int, layerOpacityOrFactor: Float, mode: BlendMode): Int {
        val da = ((dstArgb ushr 24) and 0xFF) / 255.0f
        val dr = ((dstArgb ushr 16) and 0xFF) / 255.0f
        val dg = ((dstArgb ushr 8) and 0xFF) / 255.0f
        val db = (dstArgb and 0xFF) / 255.0f

        val rawSrcAlpha = ((srcArgb ushr 24) and 0xFF) / 255.0f
        val sa = (rawSrcAlpha * layerOpacityOrFactor).coerceIn(0f, 1f)
        if (sa <= 0.0001f) return dstArgb

        val sr = ((srcArgb ushr 16) and 0xFF) / 255.0f
        val sg = ((srcArgb ushr 8) and 0xFF) / 255.0f
        val sb = (srcArgb and 0xFF) / 255.0f

        // Caso especial: Borrador (ERASE)
        if (mode == BlendMode.ERASE) {
            val outA = (da * (1.0f - sa)).coerceIn(0f, 1f)
            val outAi = (outA * 255.0f + 0.5f).toInt()
            val outRi = (dr * 255.0f + 0.5f).toInt()
            val outGi = (dg * 255.0f + 0.5f).toInt()
            val outBi = (db * 255.0f + 0.5f).toInt()
            return (outAi shl 24) or (outRi shl 16) or (outGi shl 8) or outBi
        }

        // Si el fondo es totalmente transparente, el resultado es directamente la capa fuente
        if (da <= 0.0001f) {
            val outAi = (sa * 255.0f + 0.5f).toInt()
            val outRi = (sr * 255.0f + 0.5f).toInt()
            val outGi = (sg * 255.0f + 0.5f).toInt()
            val outBi = (sb * 255.0f + 0.5f).toInt()
            return (outAi shl 24) or (outRi shl 16) or (outGi shl 8) or outBi
        }

        // 1. Calcular el color de mezcla B(Cb, Cs)
        val blendedR: Float
        val blendedG: Float
        val blendedB: Float

        when (mode) {
            BlendMode.NORMAL -> {
                blendedR = sr
                blendedG = sg
                blendedB = sb
            }
            BlendMode.MULTIPLY -> {
                blendedR = dr * sr
                blendedG = dg * sg
                blendedB = db * sb
            }
            BlendMode.SCREEN -> {
                blendedR = dr + sr - (dr * sr)
                blendedG = dg + sg - (dg * sg)
                blendedB = db + sb - (db * sb)
            }
            BlendMode.OVERLAY -> {
                blendedR = if (dr <= 0.5f) 2f * dr * sr else 1f - 2f * (1f - dr) * (1f - sr)
                blendedG = if (dg <= 0.5f) 2f * dg * sg else 1f - 2f * (1f - dg) * (1f - sg)
                blendedB = if (db <= 0.5f) 2f * db * sb else 1f - 2f * (1f - db) * (1f - sb)
            }
            BlendMode.DARKEN -> {
                blendedR = min(dr, sr)
                blendedG = min(dg, sg)
                blendedB = min(db, sb)
            }
            BlendMode.LIGHTEN -> {
                blendedR = max(dr, sr)
                blendedG = max(dg, sg)
                blendedB = max(db, sb)
            }
            BlendMode.COLOR_DODGE -> {
                blendedR = if (sr >= 1.0f) 1.0f else if (dr <= 0.0f) 0.0f else min(1.0f, dr / (1.0f - sr))
                blendedG = if (sg >= 1.0f) 1.0f else if (dg <= 0.0f) 0.0f else min(1.0f, dg / (1.0f - sg))
                blendedB = if (sb >= 1.0f) 1.0f else if (db <= 0.0f) 0.0f else min(1.0f, db / (1.0f - sb))
            }
            BlendMode.COLOR_BURN -> {
                blendedR = if (sr <= 0.0f) 0.0f else if (dr >= 1.0f) 1.0f else 1.0f - min(1.0f, (1.0f - dr) / sr)
                blendedG = if (sg <= 0.0f) 0.0f else if (dg >= 1.0f) 1.0f else 1.0f - min(1.0f, (1.0f - dg) / sg)
                blendedB = if (sb <= 0.0f) 0.0f else if (db >= 1.0f) 1.0f else 1.0f - min(1.0f, (1.0f - db) / sb)
            }
            BlendMode.LINEAR_BURN -> {
                blendedR = max(0.0f, dr + sr - 1.0f)
                blendedG = max(0.0f, dg + sg - 1.0f)
                blendedB = max(0.0f, db + sb - 1.0f)
            }
            BlendMode.HARD_LIGHT -> {
                blendedR = if (sr <= 0.5f) 2f * dr * sr else 1f - 2f * (1f - dr) * (1f - sr)
                blendedG = if (sg <= 0.5f) 2f * dg * sg else 1f - 2f * (1f - dg) * (1f - sg)
                blendedB = if (sb <= 0.5f) 2f * db * sb else 1f - 2f * (1f - db) * (1f - sb)
            }
            BlendMode.SOFT_LIGHT -> {
                blendedR = softLightChannel(dr, sr)
                blendedG = softLightChannel(dg, sg)
                blendedB = softLightChannel(db, sb)
            }
            BlendMode.DIFFERENCE -> {
                blendedR = abs(dr - sr)
                blendedG = abs(dg - sg)
                blendedB = abs(db - sb)
            }
            BlendMode.EXCLUSION -> {
                blendedR = dr + sr - 2.0f * dr * sr
                blendedG = dg + sg - 2.0f * dg * sg
                blendedB = db + sb - 2.0f * db * sb
            }
            BlendMode.ADD -> {
                blendedR = min(1.0f, dr + sr)
                blendedG = min(1.0f, dg + sg)
                blendedB = min(1.0f, db + sb)
            }
            BlendMode.SUBTRACT -> {
                blendedR = max(0.0f, dr - sr)
                blendedG = max(0.0f, dg - sg)
                blendedB = max(0.0f, db - sb)
            }
            BlendMode.HUE -> {
                val satD = sat(dr, dg, db)
                val lumD = lum(dr, dg, db)
                val s = setSat(sr, sg, sb, satD)
                val res = setLum(s[0], s[1], s[2], lumD)
                blendedR = res[0]
                blendedG = res[1]
                blendedB = res[2]
            }
            BlendMode.SATURATION -> {
                val satS = sat(sr, sg, sb)
                val lumD = lum(dr, dg, db)
                val s = setSat(dr, dg, db, satS)
                val res = setLum(s[0], s[1], s[2], lumD)
                blendedR = res[0]
                blendedG = res[1]
                blendedB = res[2]
            }
            BlendMode.COLOR -> {
                val lumD = lum(dr, dg, db)
                val res = setLum(sr, sg, sb, lumD)
                blendedR = res[0]
                blendedG = res[1]
                blendedB = res[2]
            }
            BlendMode.LUMINOSITY -> {
                val lumS = lum(sr, sg, sb)
                val res = setLum(dr, dg, db, lumS)
                blendedR = res[0]
                blendedG = res[1]
                blendedB = res[2]
            }
            BlendMode.ERASE -> {
                blendedR = dr
                blendedG = dg
                blendedB = db
            }
        }

        // 2. Alpha Compositing (W3C formula)
        val outA = (sa + da * (1.0f - sa)).coerceIn(0f, 1f)
        if (outA <= 0.0001f) return 0

        val invOutA = 1.0f / outA
        val term1 = sa * (1.0f - da)
        val term2 = da * (1.0f - sa)
        val term3 = sa * da

        val outR = ((term1 * sr + term2 * dr + term3 * blendedR) * invOutA).coerceIn(0f, 1f)
        val outG = ((term1 * sg + term2 * dg + term3 * blendedG) * invOutA).coerceIn(0f, 1f)
        val outB = ((term1 * sb + term2 * db + term3 * blendedB) * invOutA).coerceIn(0f, 1f)

        val outAi = (outA * 255.0f + 0.5f).toInt()
        val outRi = (outR * 255.0f + 0.5f).toInt()
        val outGi = (outG * 255.0f + 0.5f).toInt()
        val outBi = (outB * 255.0f + 0.5f).toInt()

        return (outAi shl 24) or (outRi shl 16) or (outGi shl 8) or outBi
    }

    private inline fun softLightChannel(cb: Float, cs: Float): Float {
        return if (cs <= 0.5f) {
            cb - (1.0f - 2.0f * cs) * cb * (1.0f - cb)
        } else {
            val d = if (cb <= 0.25f) {
                ((16.0f * cb - 12.0f) * cb + 4.0f) * cb
            } else {
                sqrt(cb)
            }
            cb + (2.0f * cs - 1.0f) * (d - cb)
        }
    }

    // ============================================================
    // 🌈 HSL & LUMINANCE ROUTINES (W3C COMPOSITING LEVEL 1)
    // ============================================================

    private inline fun lum(r: Float, g: Float, b: Float): Float {
        return 0.30f * r + 0.59f * g + 0.11f * b
    }

    private inline fun sat(r: Float, g: Float, b: Float): Float {
        return max(max(r, g), b) - min(min(r, g), b)
    }

    private fun clipColor(r: Float, g: Float, b: Float): FloatArray {
        val l = lum(r, g, b)
        val n = min(min(r, g), b)
        val x = max(max(r, g), b)
        var cr = r
        var cg = g
        var cb = b
        if (n < 0f) {
            val inv = 1.0f / (l - n)
            cr = l + (cr - l) * l * inv
            cg = l + (cg - l) * l * inv
            cb = l + (cb - l) * l * inv
        }
        if (x > 1f) {
            val inv = 1.0f / (x - l)
            cr = l + (cr - l) * (1.0f - l) * inv
            cg = l + (cg - l) * (1.0f - l) * inv
            cb = l + (cb - l) * (1.0f - l) * inv
        }
        return floatArrayOf(cr.coerceIn(0f, 1f), cg.coerceIn(0f, 1f), cb.coerceIn(0f, 1f))
    }

    private fun setLum(r: Float, g: Float, b: Float, l: Float): FloatArray {
        val d = l - lum(r, g, b)
        return clipColor(r + d, g + d, b + d)
    }

    private fun setSat(r: Float, g: Float, b: Float, s: Float): FloatArray {
        var cMin = min(min(r, g), b)
        var cMax = max(max(r, g), b)
        if (cMax <= cMin) return floatArrayOf(0f, 0f, 0f)

        var cMid = when {
            r != cMin && r != cMax -> r
            g != cMin && g != cMax -> g
            else -> b
        }

        val midScaled = (cMid - cMin) * s / (cMax - cMin)

        val outR = when (r) {
            cMin -> 0f
            cMax -> s
            else -> midScaled
        }
        val outG = when (g) {
            cMin -> 0f
            cMax -> s
            else -> midScaled
        }
        val outB = when (b) {
            cMin -> 0f
            cMax -> s
            else -> midScaled
        }
        return floatArrayOf(outR, outG, outB)
    }
}
