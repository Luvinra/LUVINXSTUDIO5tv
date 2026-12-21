package com.example.engine

import android.graphics.Path
import android.graphics.PathMeasure
import com.example.model.PointF
import com.example.model.SelectionMode
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * ✂️ LASSO ENGINE & GEOMETRIC OPTIMIZER
 *
 * Provides ultra-fast, smooth, non-destructive lasso selection algorithms:
 * - Real-time Catmull-Rom spline smoothing & jitter filtering
 * - Boolean path operations (Union / Add, Difference / Subtract, Intersect)
 * - Morphological expansion and contraction
 * - Memory-efficient Path-to-Point sampling
 */
object LassoEngine {

    /**
     * Filters jitter and applies Catmull-Rom spline smoothing to raw lasso points.
     */
    fun smoothLassoPoints(rawPoints: List<PointF>): List<PointF> {
        if (rawPoints.size < 4) return rawPoints

        // 1. Distance decimation: Remove redundant micro-jitter
        val decimated = mutableListOf<PointF>()
        decimated.add(rawPoints.first())
        var last = rawPoints.first()
        val minDistanceSq = 16f // 4px squared

        for (i in 1 until rawPoints.size) {
            val pt = rawPoints[i]
            val dx = pt.x - last.x
            val dy = pt.y - last.y
            if (dx * dx + dy * dy >= minDistanceSq || i == rawPoints.size - 1) {
                decimated.add(pt)
                last = pt
            }
        }

        if (decimated.size < 4) return decimated

        // 2. Build smooth Catmull-Rom spline Path
        val path = Path()
        path.moveTo(decimated.first().x, decimated.first().y)

        val n = decimated.size
        for (i in 0 until n) {
            val p0 = decimated[max(0, i - 1)]
            val p1 = decimated[i]
            val p2 = decimated[min(n - 1, i + 1)]
            val p3 = decimated[min(n - 1, i + 2)]

            // Control points for cubic bezier approximating Catmull-Rom
            val c1x = p1.x + (p2.x - p0.x) / 6f
            val c1y = p1.y + (p2.y - p0.y) / 6f
            val c2x = p2.x - (p3.x - p1.x) / 6f
            val c2y = p2.y - (p3.y - p1.y) / 6f

            path.cubicTo(c1x, c1y, c2x, c2y, p2.x, p2.y)
        }
        path.close()

        return samplePathToPoints(path, maxPoints = 350)
    }

    /**
     * Combines existing selection with newly drawn lasso points based on SelectionMode.
     */
    fun combineSelection(
        existingPoints: List<PointF>,
        newPoints: List<PointF>,
        mode: SelectionMode
    ): List<PointF> {
        if (mode == SelectionMode.REPLACE || existingPoints.isEmpty()) {
            return newPoints
        }
        if (newPoints.isEmpty()) {
            return existingPoints
        }

        val existingPath = createPath(existingPoints)
        val newPath = createPath(newPoints)
        val resultPath = Path()

        when (mode) {
            SelectionMode.ADD -> {
                resultPath.op(existingPath, newPath, Path.Op.UNION)
            }
            SelectionMode.SUBTRACT -> {
                resultPath.op(existingPath, newPath, Path.Op.DIFFERENCE)
            }
            SelectionMode.INTERSECT -> {
                resultPath.op(existingPath, newPath, Path.Op.INTERSECT)
            }
            SelectionMode.REPLACE -> {
                return newPoints
            }
        }

        val sampled = samplePathToPoints(resultPath, maxPoints = 400)
        return if (sampled.size >= 3) sampled else emptyList()
    }

    /**
     * Expands (positive delta) or contracts (negative delta) the selection points.
     */
    fun expandOrContract(
        points: List<PointF>,
        deltaPx: Float,
        docWidth: Int,
        docHeight: Int
    ): List<PointF> {
        if (points.size < 3 || deltaPx == 0f) return points

        // Calculate centroid
        var sumX = 0f
        var sumY = 0f
        for (p in points) {
            sumX += p.x
            sumY += p.y
        }
        val cx = sumX / points.size
        val cy = sumY / points.size

        val result = mutableListOf<PointF>()
        val n = points.size

        for (i in 0 until n) {
            val curr = points[i]
            val prev = points[(i - 1 + n) % n]
            val next = points[(i + 1) % n]

            // Outward normal computation
            val edge1X = curr.x - prev.x
            val edge1Y = curr.y - prev.y
            val edge2X = next.x - curr.x
            val edge2Y = next.y - curr.y

            // Perpendicular vectors
            val norm1X = -edge1Y
            val norm1Y = edge1X
            val len1 = hypot(norm1X, norm1Y).coerceAtLeast(0.001f)

            val norm2X = -edge2Y
            val norm2Y = edge2X
            val len2 = hypot(norm2X, norm2Y).coerceAtLeast(0.001f)

            val avgNormX = (norm1X / len1 + norm2X / len2) / 2f
            val avgNormY = (norm1Y / len1 + norm2Y / len2) / 2f
            val avgLen = hypot(avgNormX, avgNormY).coerceAtLeast(0.001f)

            // Vector from centroid to vertex
            val toCenterX = curr.x - cx
            val toCenterY = curr.y - cy
            val dot = (avgNormX / avgLen) * toCenterX + (avgNormY / avgLen) * toCenterY
            val sign = if (dot >= 0) 1f else -1f

            val offsetMagnitude = deltaPx * sign
            val newX = (curr.x + (avgNormX / avgLen) * offsetMagnitude).coerceIn(0f, docWidth.toFloat())
            val newY = (curr.y + (avgNormY / avgLen) * offsetMagnitude).coerceIn(0f, docHeight.toFloat())

            result.add(PointF(newX, newY))
        }

        return result
    }

    /**
     * Converts a list of PointF to a closed Android Path.
     */
    fun createPath(points: List<PointF>): Path {
        val path = Path()
        if (points.isEmpty()) return path
        path.moveTo(points.first().x, points.first().y)
        for (i in 1 until points.size) {
            path.lineTo(points[i].x, points[i].y)
        }
        path.close()
        return path
    }

    /**
     * Samples points uniformly along a Path using PathMeasure.
     */
    fun samplePathToPoints(path: Path, maxPoints: Int = 300): List<PointF> {
        val points = mutableListOf<PointF>()
        val measure = PathMeasure(path, false)
        val pos = FloatArray(2)
        val tan = FloatArray(2)

        var totalLength = 0f
        do {
            totalLength += measure.length
        } while (measure.nextContour())

        if (totalLength <= 1f) return emptyList()

        measure.setPath(path, false)
        val step = max(4f, totalLength / maxPoints.toFloat())

        do {
            val length = measure.length
            var distance = 0f
            while (distance < length) {
                if (measure.getPosTan(distance, pos, tan)) {
                    points.add(PointF(pos[0], pos[1]))
                }
                distance += step
            }
        } while (measure.nextContour())

        return points
    }
}
