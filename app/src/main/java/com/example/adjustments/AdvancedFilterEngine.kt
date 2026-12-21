package com.example.adjustments

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.ui.graphics.toArgb
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * High-performance Pixel Processing Engine for:
 * - Tone Curves (Spline interpolation & LUT)
 * - Color Balance (Shadows, Midtones, Highlights)
 * - Gradient Maps
 * - Posterization
 * - Radial Blur (Zoom & Spin)
 * - Motion Blur (Directional Convolution)
 * - Chromatic Aberration (Prism RGB Dispersal)
 */
object AdvancedFilterEngine {

    /**
     * Applies a Tone Curve LUT (Look-Up Table) to a Bitmap.
     */
    fun applyToneCurve(
        source: Bitmap,
        curveData: ToneCurveData,
        dest: Bitmap = source
    ): Bitmap {
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        val masterLut = generateLutFromPoints(curveData.masterPoints)
        val redLut = generateLutFromPoints(curveData.redPoints)
        val greenLut = generateLutFromPoints(curveData.greenPoints)
        val blueLut = generateLutFromPoints(curveData.bluePoints)

        for (i in 0 until (w * h)) {
            val p = pixels[i]
            val a = (p ushr 24) and 0xFF
            if (a == 0) continue

            var r = (p ushr 16) and 0xFF
            var g = (p ushr 8) and 0xFF
            var b = p and 0xFF

            // Apply Master curve
            r = masterLut[r]
            g = masterLut[g]
            b = masterLut[b]

            // Apply Individual RGB curves
            r = redLut[r]
            g = greenLut[g]
            b = blueLut[b]

            pixels[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
        }

        dest.setPixels(pixels, 0, w, 0, 0, w, h)
        return dest
    }

    /**
     * Applies Color Balance to Shadows, Midtones, and Highlights.
     */
    fun applyColorBalance(
        source: Bitmap,
        colorBalance: ColorBalanceData,
        dest: Bitmap = source
    ): Bitmap {
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        for (i in 0 until (w * h)) {
            val p = pixels[i]
            val a = (p ushr 24) and 0xFF
            if (a == 0) continue

            val r = (p ushr 16) and 0xFF
            val g = (p ushr 8) and 0xFF
            val b = p and 0xFF

            val luminance = (0.299f * r + 0.587f * g + 0.114f * b) / 255f

            // Weight calculation for Shadows, Midtones, Highlights
            val shadowWeight = (1f - luminance * 2f).coerceIn(0f, 1f)
            val highlightWeight = (luminance * 2f - 1f).coerceIn(0f, 1f)
            val midtoneWeight = (1f - shadowWeight - highlightWeight).coerceIn(0f, 1f)

            val deltaR = (colorBalance.shadows.cyanRed * shadowWeight +
                    colorBalance.midtones.cyanRed * midtoneWeight +
                    colorBalance.highlights.cyanRed * highlightWeight) * 1.28f

            val deltaG = (colorBalance.shadows.magentaGreen * shadowWeight +
                    colorBalance.midtones.magentaGreen * midtoneWeight +
                    colorBalance.highlights.magentaGreen * highlightWeight) * 1.28f

            val deltaB = (colorBalance.shadows.yellowBlue * shadowWeight +
                    colorBalance.midtones.yellowBlue * midtoneWeight +
                    colorBalance.highlights.yellowBlue * highlightWeight) * 1.28f

            var newR = (r + deltaR).toInt().coerceIn(0, 255)
            var newG = (g + deltaG).toInt().coerceIn(0, 255)
            var newB = (b + deltaB).toInt().coerceIn(0, 255)

            // Preserve luminance if requested
            if (colorBalance.preserveLuminosity) {
                val newL = (0.299f * newR + 0.587f * newG + 0.114f * newB) / 255f
                if (newL > 0.001f) {
                    val scale = luminance / newL
                    newR = (newR * scale).toInt().coerceIn(0, 255)
                    newG = (newG * scale).toInt().coerceIn(0, 255)
                    newB = (newB * scale).toInt().coerceIn(0, 255)
                }
            }

            pixels[i] = (a shl 24) or (newR shl 16) or (newG shl 8) or newB
        }

        dest.setPixels(pixels, 0, w, 0, 0, w, h)
        return dest
    }

    /**
     * Maps the pixel luminance to a gradient color ramp.
     */
    fun applyGradientMap(
        source: Bitmap,
        gradientData: GradientMapData,
        dest: Bitmap = source
    ): Bitmap {
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        // Build 256-entry gradient LUT
        val lut = IntArray(256)
        val sortedStops = gradientData.stops.sortedBy { it.position }
        if (sortedStops.isEmpty()) return dest

        for (i in 0..255) {
            val t = if (gradientData.reverse) 1f - (i / 255f) else (i / 255f)
            val color = evaluateGradient(sortedStops, t)
            lut[i] = color
        }

        for (i in 0 until (w * h)) {
            val p = pixels[i]
            val a = (p ushr 24) and 0xFF
            if (a == 0) continue

            val r = (p ushr 16) and 0xFF
            val g = (p ushr 8) and 0xFF
            val b = p and 0xFF
            val lum = (0.299f * r + 0.587f * g + 0.114f * b).toInt().coerceIn(0, 255)

            val mapped = lut[lum]
            val mapR = (mapped ushr 16) and 0xFF
            val mapG = (mapped ushr 8) and 0xFF
            val mapB = mapped and 0xFF

            pixels[i] = (a shl 24) or (mapR shl 16) or (mapG shl 8) or mapB
        }

        dest.setPixels(pixels, 0, w, 0, 0, w, h)
        return dest
    }

    /**
     * Posterizes the colors of the image into distinct discrete tonal steps.
     */
    fun applyPosterize(
        source: Bitmap,
        levels: Int,
        dest: Bitmap = source
    ): Bitmap {
        val validLevels = levels.coerceIn(2, 32)
        val step = 255f / (validLevels - 1)

        val lut = IntArray(256)
        for (i in 0..255) {
            val bucket = Math.round(i / step)
            lut[i] = Math.round(bucket * step).coerceIn(0, 255)
        }

        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        for (i in 0 until (w * h)) {
            val p = pixels[i]
            val a = (p ushr 24) and 0xFF
            if (a == 0) continue

            val r = lut[(p ushr 16) and 0xFF]
            val g = lut[(p ushr 8) and 0xFF]
            val b = lut[p and 0xFF]

            pixels[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
        }

        dest.setPixels(pixels, 0, w, 0, 0, w, h)
        return dest
    }

    /**
     * Specialized Radial Blur Filter (Zoom and Spin modes).
     */
    fun applyRadialBlur(
        source: Bitmap,
        config: RadialBlurConfig,
        dest: Bitmap = source
    ): Bitmap {
        val w = source.width
        val h = source.height
        val srcPixels = IntArray(w * h)
        source.getPixels(srcPixels, 0, w, 0, 0, w, h)
        val outPixels = IntArray(w * h)

        val cx = config.centerX * w
        val cy = config.centerY * h
        val samples = config.quality.coerceIn(8, 32)
        val strength = config.amount / 100f

        for (y in 0 until h) {
            val dy = y - cy
            for (x in 0 until w) {
                val dx = x - cx

                var sumR = 0f
                var sumG = 0f
                var sumB = 0f
                var sumA = 0f

                for (s in 0 until samples) {
                    val factor = (s.toFloat() / (samples - 1) - 0.5f) * strength

                    val sampleX: Float
                    val sampleY: Float

                    if (config.mode == RadialBlurMode.ZOOM) {
                        sampleX = x + dx * factor
                        sampleY = y + dy * factor
                    } else { // SPIN
                        val angle = factor * 0.4f
                        val cosA = cos(angle.toDouble()).toFloat()
                        val sinA = sin(angle.toDouble()).toFloat()
                        sampleX = cx + (dx * cosA - dy * sinA)
                        sampleY = cy + (dx * sinA + dy * cosA)
                    }

                    val ix = sampleX.toInt().coerceIn(0, w - 1)
                    val iy = sampleY.toInt().coerceIn(0, h - 1)
                    val p = srcPixels[iy * w + ix]

                    sumA += (p ushr 24) and 0xFF
                    sumR += (p ushr 16) and 0xFF
                    sumG += (p ushr 8) and 0xFF
                    sumB += p and 0xFF
                }

                val avgA = (sumA / samples).toInt()
                val avgR = (sumR / samples).toInt()
                val avgG = (sumG / samples).toInt()
                val avgB = (sumB / samples).toInt()

                outPixels[y * w + x] = (avgA shl 24) or (avgR shl 16) or (avgG shl 8) or avgB
            }
        }

        dest.setPixels(outPixels, 0, w, 0, 0, w, h)
        return dest
    }

    /**
     * Specialized Motion Blur Filter (Linear Directional Blur).
     */
    fun applyMotionBlur(
        source: Bitmap,
        config: MotionBlurConfig,
        dest: Bitmap = source
    ): Bitmap {
        val w = source.width
        val h = source.height
        val srcPixels = IntArray(w * h)
        source.getPixels(srcPixels, 0, w, 0, 0, w, h)
        val outPixels = IntArray(w * h)

        val rad = Math.toRadians(config.angleDegrees.toDouble())
        val dirX = cos(rad).toFloat()
        val dirY = sin(rad).toFloat()
        val dist = config.distance.coerceIn(1f, 100f)
        val samples = config.quality.coerceIn(8, 36)

        for (y in 0 until h) {
            for (x in 0 until w) {
                var sumR = 0f
                var sumG = 0f
                var sumB = 0f
                var sumA = 0f

                for (s in 0 until samples) {
                    val step = (s.toFloat() / (samples - 1) - 0.5f) * dist
                    val sx = (x + dirX * step).toInt().coerceIn(0, w - 1)
                    val sy = (y + dirY * step).toInt().coerceIn(0, h - 1)
                    val p = srcPixels[sy * w + sx]

                    sumA += (p ushr 24) and 0xFF
                    sumR += (p ushr 16) and 0xFF
                    sumG += (p ushr 8) and 0xFF
                    sumB += p and 0xFF
                }

                val avgA = (sumA / samples).toInt()
                val avgR = (sumR / samples).toInt()
                val avgG = (sumG / samples).toInt()
                val avgB = (sumB / samples).toInt()

                outPixels[y * w + x] = (avgA shl 24) or (avgR shl 16) or (avgG shl 8) or avgB
            }
        }

        dest.setPixels(outPixels, 0, w, 0, 0, w, h)
        return dest
    }

    /**
     * Specialized Chromatic Aberration (Prism RGB shift / Glitch / Lens dispersion).
     */
    fun applyChromaticAberration(
        source: Bitmap,
        config: ChromaticAberrationConfig,
        dest: Bitmap = source
    ): Bitmap {
        val w = source.width
        val h = source.height
        val srcPixels = IntArray(w * h)
        source.getPixels(srcPixels, 0, w, 0, 0, w, h)
        val outPixels = IntArray(w * h)

        val rad = Math.toRadians(config.angleDegrees.toDouble())
        val shiftX = (cos(rad) * config.amount).toFloat()
        val shiftY = (sin(rad) * config.amount).toFloat()

        val cx = w / 2f
        val cy = h / 2f
        val maxDist = sqrt((cx * cx + cy * cy).toDouble()).toFloat()

        for (y in 0 until h) {
            val dy = y - cy
            for (x in 0 until w) {
                val dx = x - cx
                val falloff = if (config.radialFalloff) {
                    (sqrt((dx * dx + dy * dy).toDouble()).toFloat() / maxDist).coerceIn(0.2f, 1.2f)
                } else 1f

                val curP = srcPixels[y * w + x]
                val curA = (curP ushr 24) and 0xFF
                val curG = (curP ushr 8) and 0xFF

                // Shift Red in positive direction
                val rx = (x + shiftX * falloff).toInt().coerceIn(0, w - 1)
                val ry = (y + shiftY * falloff).toInt().coerceIn(0, h - 1)
                val redP = srcPixels[ry * w + rx]
                val r = (redP ushr 16) and 0xFF

                // Shift Blue in opposite direction
                val bx = (x - shiftX * falloff).toInt().coerceIn(0, w - 1)
                val by = (y - shiftY * falloff).toInt().coerceIn(0, h - 1)
                val blueP = srcPixels[by * w + bx]
                val b = blueP and 0xFF

                outPixels[y * w + x] = (curA shl 24) or (r shl 16) or (curG shl 8) or b
            }
        }

        dest.setPixels(outPixels, 0, w, 0, 0, w, h)
        return dest
    }

    // ============================================================
    // 🛠️ HELPER FUNCTIONS
    // ============================================================

    private fun generateLutFromPoints(points: List<CurveControlPoint>): IntArray {
        val lut = IntArray(256)
        val sorted = points.sortedBy { it.x }
        if (sorted.isEmpty()) {
            for (i in 0..255) lut[i] = i
            return lut
        }

        for (i in 0..255) {
            val xNorm = i / 255f
            val yNorm = interpolateCurve(sorted, xNorm)
            lut[i] = (yNorm * 255f).toInt().coerceIn(0, 255)
        }
        return lut
    }

    private fun interpolateCurve(points: List<CurveControlPoint>, x: Float): Float {
        if (x <= points.first().x) return points.first().y.coerceIn(0f, 1f)
        if (x >= points.last().x) return points.last().y.coerceIn(0f, 1f)

        // Find surrounding points
        var p0 = points.first()
        var p1 = points.last()
        for (i in 0 until points.size - 1) {
            if (x >= points[i].x && x <= points[i + 1].x) {
                p0 = points[i]
                p1 = points[i + 1]
                break
            }
        }

        val spanX = (p1.x - p0.x).coerceAtLeast(0.0001f)
        val t = (x - p0.x) / spanX
        // Smooth Hermite interpolation
        val smoothT = t * t * (3f - 2f * t)
        return (p0.y + smoothT * (p1.y - p0.y)).coerceIn(0f, 1f)
    }

    private fun evaluateGradient(stops: List<GradientMapStop>, position: Float): Int {
        val pos = position.coerceIn(0f, 1f)
        if (pos <= stops.first().position) return stops.first().color.toArgb()
        if (pos >= stops.last().position) return stops.last().color.toArgb()

        for (i in 0 until stops.size - 1) {
            val s0 = stops[i]
            val s1 = stops[i + 1]
            if (pos >= s0.position && pos <= s1.position) {
                val span = (s1.position - s0.position).coerceAtLeast(0.0001f)
                val t = (pos - s0.position) / span
                val c0 = s0.color
                val c1 = s1.color

                val r = (c0.red + t * (c1.red - c0.red)).coerceIn(0f, 1f)
                val g = (c0.green + t * (c1.green - c0.green)).coerceIn(0f, 1f)
                val b = (c0.blue + t * (c1.blue - c0.blue)).coerceIn(0f, 1f)
                val a = (c0.alpha + t * (c1.alpha - c0.alpha)).coerceIn(0f, 1f)

                return AndroidColor.argb(
                    (a * 255).toInt(),
                    (r * 255).toInt(),
                    (g * 255).toInt(),
                    (b * 255).toInt()
                )
            }
        }
        return stops.last().color.toArgb()
    }
}
