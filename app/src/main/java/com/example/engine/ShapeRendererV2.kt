package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import androidx.compose.ui.graphics.toArgb
import com.example.model.BrushPreset
import com.example.model.ShapeStyle
import com.example.model.ShapeType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Renderizador de formas geométricas vectoriales y estampadas con pincel.
 *
 * VECTOR = contorno limpio con Paint (esquinas nítidas y borrador correcto).
 * BRUSH  = el contorno se estampa con la MISMA punta, dureza, grano y opacidad que un trazo normal
 *          usando StrokeRenderer.
 */
object ShapeRendererV2 {
    private class Poly(val pts: List<PointF>, val closed: Boolean)

    /**
     * Dibuja una forma en la capa. `square` fuerza lados iguales (cuadrado/círculo/estrella) o ángulos de 15° (línea/flecha).
     * En BRUSH usa `renderer` (el mismo StrokeRenderer del DrawingEngine) y no debe haber otro trazo activo.
     */
    fun draw(
        layer: Bitmap,
        renderer: StrokeRenderer,
        type: ShapeType,
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        brush: BrushPreset,
        filled: Boolean = false,
        style: ShapeStyle = ShapeStyle.BRUSH,
        square: Boolean = false
    ) {
        var ex = endX
        var ey = endY
        if (square) {
            val dx = ex - startX
            val dy = ey - startY
            if (type == ShapeType.LINE || type == ShapeType.ARROW) {
                val step = (PI / 12).toFloat() // 15°
                val ang = (atan2(dy, dx) / step).roundToInt() * step
                val len = hypot(dx, dy)
                ex = startX + cos(ang) * len
                ey = startY + sin(ang) * len
            } else {
                val d = max(abs(dx), abs(dy))
                ex = startX + (if (dx < 0) -d else d)
                ey = startY + (if (dy < 0) -d else d)
            }
        }
        val polys = geometry(type, startX, startY, ex, ey, brush.size)

        if (filled && type != ShapeType.LINE) {
            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = brush.color.toArgb()
                alpha = (brush.opacity.coerceIn(0f, 1f) * 255).roundToInt()
                this.style = Paint.Style.FILL
                if (brush.isEraser) xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
            }
            Canvas(layer).drawPath(toPath(polys), fill)
            if (style == ShapeStyle.VECTOR) return
        }

        if (style == ShapeStyle.VECTOR) {
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
                color = brush.color.toArgb()
                alpha = (brush.opacity.coerceIn(0f, 1f) * 255).roundToInt()
                this.style = Paint.Style.STROKE
                strokeWidth = brush.size
                strokeCap = Paint.Cap.ROUND
                strokeJoin = if (type == ShapeType.RECTANGLE || type == ShapeType.STAR) Paint.Join.MITER else Paint.Join.ROUND
                if (brush.isEraser) xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
            }
            Canvas(layer).drawPath(toPath(polys), stroke)
        } else {
            for (poly in polys) {
                strokeWithBrush(renderer, layer, poly, brush)
            }
        }
    }

    // ------------------------------------------------------------- geometría
    private fun geometry(type: ShapeType, sx: Float, sy: Float, ex: Float, ey: Float, brushSize: Float): List<Poly> {
        val l = min(sx, ex)
        val t = min(sy, ey)
        val r = max(sx, ex)
        val b = max(sy, ey)
        val w = r - l
        val h = b - t
        val cx = (sx + ex) / 2f
        val cy = (sy + ey) / 2f
        return when (type) {
            ShapeType.LINE -> listOf(Poly(listOf(PointF(sx, sy), PointF(ex, ey)), false))
            ShapeType.RECTANGLE -> listOf(Poly(listOf(PointF(l, t), PointF(r, t), PointF(r, b), PointF(l, b)), true))
            ShapeType.CIRCLE -> listOf(ellipse(cx, cy, max(w, h) / 2f, max(w, h) / 2f))
            ShapeType.OVAL -> listOf(ellipse(cx, cy, w / 2f, h / 2f))
            ShapeType.STAR -> {
                val big = max(w, h) / 2f
                val small = big * 0.45f
                val pts = List(10) { i ->
                    val ang = -PI / 2 + i * PI / 5
                    val rad = if (i % 2 == 0) big else small
                    PointF(cx + (cos(ang) * rad).toFloat(), cy + (sin(ang) * rad).toFloat())
                }
                listOf(Poly(pts, true))
            }
            ShapeType.ARROW -> {
                val len = hypot(ex - sx, ey - sy)
                val head = (brushSize * 2f).coerceIn(12f, max(12f, len * 0.4f))
                val a = atan2((ey - sy).toDouble(), (ex - sx).toDouble())
                val h1 = PointF(ex - (head * cos(a - PI / 6)).toFloat(), ey - (head * sin(a - PI / 6)).toFloat())
                val h2 = PointF(ex - (head * cos(a + PI / 6)).toFloat(), ey - (head * sin(a + PI / 6)).toFloat())
                listOf(Poly(listOf(PointF(sx, sy), PointF(ex, ey)), false), Poly(listOf(h1, PointF(ex, ey), h2), false))
            }
        }
    }

    private fun ellipse(cx: Float, cy: Float, rx: Float, ry: Float): Poly {
        val n = (PI * (rx + ry) / 2.0).toInt().coerceIn(24, 720)
        return Poly(List(n) { i ->
            val a = 2 * PI * i / n
            PointF(cx + (cos(a) * rx).toFloat(), cy + (sin(a) * ry).toFloat())
        }, true)
    }

    private fun toPath(polys: List<Poly>): Path {
        val p = Path()
        for (poly in polys) {
            poly.pts.forEachIndexed { i, pt ->
                if (i == 0) p.moveTo(pt.x, pt.y) else p.lineTo(pt.x, pt.y)
            }
            if (poly.closed) p.close()
        }
        return p
    }

    // ------------------------------------------------------------- contorno con la punta del pincel
    private fun strokeWithBrush(r: StrokeRenderer, layer: Bitmap, poly: Poly, brush: BrushPreset) {
        val pts = if (poly.closed) poly.pts + poly.pts.first() else poly.pts
        if (pts.size < 2) return
        r.begin(layer, brush, 1f, 0f)
        r.addPoint(pts[0].x, pts[0].y, 1f)
        for (i in 1 until pts.size) {
            val a = pts[i - 1]
            val b = pts[i]
            val n = ceil(hypot(b.x - a.x, b.y - a.y) / 1.5f).toInt().coerceAtLeast(1)
            for (k in 1..n) {
                r.addPoint(a.x + (b.x - a.x) * k / n, a.y + (b.y - a.y) * k / n, 1f)
            }
        }
        r.end()
    }
}
