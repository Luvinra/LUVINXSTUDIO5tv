package com.example.brushengine.tips

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.max

/**
 * Generador procedural de máscaras de puntas de pincel con perfiles de dureza configurables.
 */
class ProceduralTipGenerator {

    private val tipCache = HashMap<String, Bitmap>()

    fun getOrCreateProceduralTip(
        tipDef: BrushTipDefinition,
        targetDiameter: Int
    ): Bitmap {
        val safeDiameter = max(8, (targetDiameter).coerceAtMost(512))
        val cacheKey = "${tipDef.type}_${tipDef.hardness}_${tipDef.roundness}_$safeDiameter"

        tipCache[cacheKey]?.let { return it }

        val bmp = Bitmap.createBitmap(safeDiameter, safeDiameter, Bitmap.Config.ALPHA_8)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        val center = safeDiameter / 2f
        val radius = center * 0.95f

        when (tipDef.type) {
            TipShapeType.ROUND_HARD -> {
                paint.color = Color.BLACK
                paint.style = Paint.Style.FILL
                canvas.drawCircle(center, center, radius, paint)
            }
            TipShapeType.ROUND_SOFT -> {
                val hardStop = (tipDef.hardness * 0.85f).coerceIn(0.01f, 0.98f)
                val gradient = RadialGradient(
                    center, center, radius,
                    intArrayOf(Color.BLACK, Color.BLACK, Color.TRANSPARENT),
                    floatArrayOf(0f, hardStop, 1f),
                    Shader.TileMode.CLAMP
                )
                paint.shader = gradient
                canvas.drawCircle(center, center, radius, paint)
            }
            TipShapeType.SQUARE -> {
                paint.color = Color.BLACK
                paint.style = Paint.Style.FILL
                val side = radius * 1.414f
                val left = center - side / 2f
                val top = center - side / 2f
                canvas.drawRect(left, top, left + side, top + side, paint)
            }
            TipShapeType.ELLIPSE -> {
                canvas.save()
                canvas.scale(1.0f, tipDef.roundness.coerceIn(0.1f, 1.0f), center, center)
                val hardStop = (tipDef.hardness * 0.85f).coerceIn(0.01f, 0.98f)
                val gradient = RadialGradient(
                    center, center, radius,
                    intArrayOf(Color.BLACK, Color.BLACK, Color.TRANSPARENT),
                    floatArrayOf(0f, hardStop, 1f),
                    Shader.TileMode.CLAMP
                )
                paint.shader = gradient
                canvas.drawCircle(center, center, radius, paint)
                canvas.restore()
            }
            TipShapeType.CALLIGRAPHY_CHISEL -> {
                paint.color = Color.BLACK
                paint.style = Paint.Style.FILL
                canvas.save()
                canvas.scale(1.0f, 0.22f, center, center)
                canvas.drawCircle(center, center, radius, paint)
                canvas.restore()
            }
            TipShapeType.BRISTLE_FLAT -> {
                paint.color = Color.BLACK
                paint.style = Paint.Style.FILL
                val count = tipDef.bristleCount.coerceIn(4, 32)
                val bristleW = radius * 2f / count
                for (b in 0 until count) {
                    val bx = (center - radius) + b * bristleW + bristleW * 0.5f
                    val jitterH = radius * (0.6f + (Math.random() * 0.4f).toFloat())
                    canvas.drawRect(
                        bx - bristleW * 0.35f,
                        center - jitterH,
                        bx + bristleW * 0.35f,
                        center + jitterH,
                        paint
                    )
                }
            }
            TipShapeType.SPLATTER -> {
                paint.color = Color.BLACK
                paint.style = Paint.Style.FILL
                canvas.drawCircle(center, center, radius * 0.35f, paint)
                for (s in 0..16) {
                    val angle = Math.random() * Math.PI * 2
                    val dist = radius * (0.3f + (Math.random() * 0.65f).toFloat())
                    val dotR = radius * (0.05f + (Math.random() * 0.12f).toFloat())
                    val dotX = center + (Math.cos(angle) * dist).toFloat()
                    val dotY = center + (Math.sin(angle) * dist).toFloat()
                    canvas.drawCircle(dotX, dotY, dotR, paint)
                }
            }
            TipShapeType.SAMPLED_BITMAP -> {
                tipDef.sampledMask?.let { sample ->
                    val src = android.graphics.Rect(0, 0, sample.width, sample.height)
                    val dst = android.graphics.Rect(0, 0, safeDiameter, safeDiameter)
                    canvas.drawBitmap(sample, src, dst, paint)
                } ?: run {
                    paint.color = Color.BLACK
                    canvas.drawCircle(center, center, radius, paint)
                }
            }
        }

        if (tipCache.size > 60) {
            tipCache.clear()
        }
        tipCache[cacheKey] = bmp
        return bmp
    }
}
