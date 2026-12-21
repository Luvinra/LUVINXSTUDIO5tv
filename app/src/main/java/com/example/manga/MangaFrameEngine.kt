package com.example.manga

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import androidx.compose.ui.graphics.toArgb
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * High precision vector rendering and geometric operations for:
 * - Manga & Comic Frame borders & slicing (straight and diagonal cuts with gutters)
 * - Vector Speech Balloons with orientable tails and shapes
 * - Vertical and Horizontal Manga Typography
 */
object MangaFrameEngine {

    /**
     * Slices a polygonal frame along a cut line (p1 -> p2) with a gutter margin.
     * Returns a pair of new polygon point lists if cut was successful, or null if no intersection.
     */
    fun slicePolygonFrame(
        polygon: List<PointF>,
        cutStart: PointF,
        cutEnd: PointF,
        gutter: Float
    ): Pair<List<PointF>, List<PointF>>? {
        if (polygon.size < 3) return null

        val dx = cutEnd.x - cutStart.x
        val dy = cutEnd.y - cutStart.y
        val len = sqrt((dx * dx + dy * dy).toDouble()).toFloat()
        if (len < 1f) return null

        // Normal vector perpendicular to the cut line
        val nx = -dy / len
        val ny = dx / len
        val halfGutter = gutter / 2f

        // Cut line 1 (shifted by +halfGutter) and Cut line 2 (shifted by -halfGutter)
        val line1Start = PointF(cutStart.x + nx * halfGutter, cutStart.y + ny * halfGutter)
        val line1End = PointF(cutEnd.x + nx * halfGutter, cutEnd.y + ny * halfGutter)

        val line2Start = PointF(cutStart.x - nx * halfGutter, cutStart.y - ny * halfGutter)
        val line2End = PointF(cutEnd.x - nx * halfGutter, cutEnd.y - ny * halfGutter)

        val poly1 = clipPolygonWithLine(polygon, line1Start, line1End, keepPositiveSide = true)
        val poly2 = clipPolygonWithLine(polygon, line2Start, line2End, keepPositiveSide = false)

        if (poly1.size >= 3 && poly2.size >= 3) {
            return Pair(poly1, poly2)
        }
        return null
    }

    fun sliceFramePanel(
        panel: MangaFramePanel,
        cutStart: PointF,
        cutEnd: PointF,
        gutter: Float
    ): List<MangaFramePanel> {
        val sliced = slicePolygonFrame(panel.polygonPoints, cutStart, cutEnd, gutter) ?: return listOf(panel)
        val (p1, p2) = sliced
        fun computeBounds(pts: List<PointF>): RectF {
            var minX = Float.MAX_VALUE
            var minY = Float.MAX_VALUE
            var maxX = Float.MIN_VALUE
            var maxY = Float.MIN_VALUE
            for (pt in pts) {
                if (pt.x < minX) minX = pt.x
                if (pt.x > maxX) maxX = pt.x
                if (pt.y < minY) minY = pt.y
                if (pt.y > maxY) maxY = pt.y
            }
            return RectF(minX, minY, maxX, maxY)
        }
        val f1 = panel.copy(id = System.currentTimeMillis(), name = "${panel.name} A", bounds = computeBounds(p1), polygonPoints = p1)
        val f2 = panel.copy(id = System.currentTimeMillis() + 1, name = "${panel.name} B", bounds = computeBounds(p2), polygonPoints = p2)
        return listOf(f1, f2)
    }

    /**
     * Sutherland-Hodgman style polygon clipping against an infinite line.
     */
    private fun clipPolygonWithLine(
        polygon: List<PointF>,
        lineP1: PointF,
        lineP2: PointF,
        keepPositiveSide: Boolean
    ): List<PointF> {
        val result = mutableListOf<PointF>()
        if (polygon.isEmpty()) return result

        fun isInside(p: PointF): Boolean {
            val cross = (lineP2.x - lineP1.x) * (p.y - lineP1.y) - (lineP2.y - lineP1.y) * (p.x - lineP1.x)
            return if (keepPositiveSide) cross >= 0 else cross <= 0
        }

        fun getIntersection(a: PointF, b: PointF): PointF {
            val a1 = lineP2.y - lineP1.y
            val b1 = lineP1.x - lineP2.x
            val c1 = a1 * lineP1.x + b1 * lineP1.y

            val a2 = b.y - a.y
            val b2 = a.x - b.x
            val c2 = a2 * a.x + b2 * a.y

            val det = a1 * b2 - a2 * b1
            return if (kotlin.math.abs(det) < 0.0001f) {
                a
            } else {
                val ix = (b2 * c1 - b1 * c2) / det
                val iy = (a1 * c2 - a2 * c1) / det
                PointF(ix, iy)
            }
        }

        var prev = polygon.last()
        var prevInside = isInside(prev)

        for (curr in polygon) {
            val currInside = isInside(curr)
            if (currInside) {
                if (!prevInside) {
                    result.add(getIntersection(prev, curr))
                }
                result.add(curr)
            } else if (prevInside) {
                result.add(getIntersection(prev, curr))
            }
            prev = curr
            prevInside = currInside
        }

        return result
    }

    /**
     * Builds an Android Path for a vector speech balloon with integrated orientable tail.
     */
    fun createSpeechBalloonPath(balloon: SpeechBalloonItem): Path {
        val path = Path()
        val cx = balloon.x
        val cy = balloon.y
        val hw = balloon.width / 2f
        val hh = balloon.height / 2f

        when (balloon.shape) {
            BalloonShape.OVAL -> {
                path.addOval(cx - hw, cy - hh, cx + hw, cy + hh, Path.Direction.CW)
            }
            BalloonShape.ROUNDED_RECT -> {
                val r = balloon.cornerRadius.coerceIn(4f, minOf(hw, hh))
                path.addRoundRect(
                    RectF(cx - hw, cy - hh, cx + hw, cy + hh),
                    r,
                    r,
                    Path.Direction.CW
                )
            }
            BalloonShape.CLOUD_THOUGHT -> {
                // Scalloped arcs surrounding the oval center
                val arcs = 12
                val rx = hw
                val ry = hh
                for (i in 0 until arcs) {
                    val a1 = (i.toFloat() / arcs) * 2 * PI
                    val a2 = ((i + 1).toFloat() / arcs) * 2 * PI
                    val p1x = (cx + rx * cos(a1)).toFloat()
                    val p1y = (cy + ry * sin(a1)).toFloat()
                    val p2x = (cx + rx * cos(a2)).toFloat()
                    val p2y = (cy + ry * sin(a2)).toFloat()

                    val midA = (a1 + a2) / 2
                    val bulge = 1.25f
                    val ctrlX = (cx + rx * bulge * cos(midA)).toFloat()
                    val ctrlY = (cy + ry * bulge * sin(midA)).toFloat()

                    if (i == 0) path.moveTo(p1x, p1y)
                    path.quadTo(ctrlX, ctrlY, p2x, p2y)
                }
                path.close()
            }
            BalloonShape.SCREAM_EXPLOSION -> {
                // Spiky jagged burst
                val spikes = 16
                for (i in 0 until spikes * 2) {
                    val angle = (i.toFloat() / (spikes * 2)) * 2 * PI
                    val r = if (i % 2 == 0) 1.28f else 0.82f
                    val px = (cx + hw * r * cos(angle)).toFloat()
                    val py = (cy + hh * r * sin(angle)).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
            }
            BalloonShape.SHOUT_ACTION -> {
                // Sharp diagonal action burst
                val spikes = 10
                for (i in 0 until spikes * 2) {
                    val angle = (i.toFloat() / (spikes * 2)) * 2 * PI
                    val r = if (i % 2 == 0) 1.4f else 0.75f
                    val px = (cx + hw * r * cos(angle)).toFloat()
                    val py = (cy + hh * r * sin(angle)).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
            }
            BalloonShape.WHISPER_DASHED -> {
                path.addOval(cx - hw, cy - hh, cx + hw, cy + hh, Path.Direction.CW)
            }
        }

        // Add tail if enabled
        if (balloon.hasTail && balloon.shape != BalloonShape.CLOUD_THOUGHT) {
            val tailTip = PointF(balloon.tailTipX, balloon.tailTipY)
            val angleToTip = atan2((tailTip.y - cy).toDouble(), (tailTip.x - cx).toDouble()).toFloat()

            // Find two base attachment points on balloon perimeter
            val perpAngle = angleToTip + (PI / 2).toFloat()
            val halfBase = balloon.tailBaseWidth / 2f
            val base1 = PointF(
                (cx + hw * cos(angleToTip.toDouble()) + halfBase * cos(perpAngle.toDouble())).toFloat(),
                (cy + hh * sin(angleToTip.toDouble()) + halfBase * sin(perpAngle.toDouble())).toFloat()
            )
            val base2 = PointF(
                (cx + hw * cos(angleToTip.toDouble()) - halfBase * cos(perpAngle.toDouble())).toFloat(),
                (cy + hh * sin(angleToTip.toDouble()) - halfBase * sin(perpAngle.toDouble())).toFloat()
            )

            val tailPath = Path()
            tailPath.moveTo(base1.x, base1.y)
            tailPath.lineTo(tailTip.x, tailTip.y)
            tailPath.lineTo(base2.x, base2.y)
            tailPath.close()

            path.op(tailPath, Path.Op.UNION)
        }

        return path
    }

    /**
     * Renders a Speech Balloon with its fill, border stroke, and formatted text onto Canvas.
     */
    fun drawSpeechBalloon(canvas: Canvas, balloon: SpeechBalloonItem) {
        val path = createSpeechBalloonPath(balloon)

        // 1. Fill
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = balloon.fillColor.toArgb()
            style = Paint.Style.FILL
        }
        canvas.drawPath(path, fillPaint)

        // 2. Stroke
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = balloon.strokeColor.toArgb()
            strokeWidth = balloon.strokeWidth
            style = Paint.Style.STROKE
            if (balloon.shape == BalloonShape.WHISPER_DASHED) {
                pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
            }
        }
        canvas.drawPath(path, strokePaint)

        // 3. Text
        drawBalloonText(canvas, balloon)
    }

    /**
     * Renders text inside the balloon with automatic line wrapping or Manga Vertical column layout.
     */
    private fun drawBalloonText(canvas: Canvas, balloon: SpeechBalloonItem) {
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = balloon.textColor.toArgb()
            textSize = balloon.fontSize
            isFakeBoldText = balloon.isBold
            textSkewX = if (balloon.isItalic) -0.25f else 0f
            textAlign = Paint.Align.CENTER
        }

        val cx = balloon.x
        val cy = balloon.y
        val maxTextWidth = (balloon.width * 0.75f).coerceAtLeast(40f)

        if (balloon.orientation == TextOrientation.VERTICAL) {
            // Traditional Japanese / Manga Vertical Text Layout
            // Reads from Right to Left, Top to Bottom
            val chars = balloon.text.toCharArray()
            val charH = balloon.fontSize * 1.15f
            val colW = balloon.fontSize * 1.35f
            val maxCharsPerCol = ((balloon.height * 0.7f) / charH).toInt().coerceAtLeast(1)

            val columns = mutableListOf<String>()
            var sb = StringBuilder()
            for (ch in chars) {
                if (ch == '\n' || sb.length >= maxCharsPerCol) {
                    columns.add(sb.toString())
                    sb = StringBuilder()
                    if (ch != '\n') sb.append(ch)
                } else {
                    sb.append(ch)
                }
            }
            if (sb.isNotEmpty()) columns.add(sb.toString())

            val totalCols = columns.size
            val startX = cx + ((totalCols - 1) * colW) / 2f

            for (colIdx in columns.indices) {
                val colStr = columns[colIdx]
                val curX = startX - (colIdx * colW)
                val totalH = colStr.length * charH
                val startY = cy - totalH / 2f + balloon.fontSize * 0.85f

                for (cIdx in colStr.indices) {
                    val charY = startY + cIdx * charH
                    canvas.drawText(colStr[cIdx].toString(), curX, charY, textPaint)
                }
            }
        } else {
            // Standard Horizontal Layout
            val words = balloon.text.split(" ", "\n")
            val lines = mutableListOf<String>()
            var currentLine = StringBuilder()

            for (word in words) {
                val testLine = if (currentLine.isEmpty()) word else "$currentLine $word"
                if (textPaint.measureText(testLine) <= maxTextWidth) {
                    currentLine = StringBuilder(testLine)
                } else {
                    if (currentLine.isNotEmpty()) lines.add(currentLine.toString())
                    currentLine = StringBuilder(word)
                }
            }
            if (currentLine.isNotEmpty()) lines.add(currentLine.toString())

            val lineHeight = balloon.fontSize * 1.25f
            val totalHeight = lines.size * lineHeight
            val startY = cy - (totalHeight / 2f) + (balloon.fontSize * 0.85f)

            for (i in lines.indices) {
                canvas.drawText(lines[i], cx, startY + i * lineHeight, textPaint)
            }
        }
    }
}
