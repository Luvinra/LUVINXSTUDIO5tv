package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.model.Layer
import com.example.model.PointF
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class TransformHandleType {
    NONE,
    BODY,
    TOP_LEFT,
    TOP_CENTER,
    TOP_RIGHT,
    RIGHT_CENTER,
    BOTTOM_RIGHT,
    BOTTOM_CENTER,
    BOTTOM_LEFT,
    LEFT_CENTER,
    ROTATION
}

/**
 * 📦 Estado interactivo completo para Transformación Libre y Herramienta Mover.
 */
class TransformSession(
    val isMoveOnly: Boolean,
    val isSelectionTransform: Boolean,
    val sourceBounds: Rect,
    val floatingBitmap: Bitmap,
    val originalLayerBackup: Bitmap,
    val selectionPointsOriginal: List<PointF>? = null,
    val layerId: Long
) {
    var translationX: Float = 0f
    var translationY: Float = 0f
    var scaleX: Float = 1f
    var scaleY: Float = 1f
    var rotationDegrees: Float = 0f
    var isFlippedH: Boolean = false
    var isFlippedV: Boolean = false
    var isProportional: Boolean = true

    val pivot: PointF = PointF(
        sourceBounds.left + sourceBounds.width / 2f,
        sourceBounds.top + sourceBounds.height / 2f
    )

    // Snapshot para cálculo de arrastre continuo
    var dragStartDocPoint: PointF = PointF(0f, 0f)
    var dragStartHandle: TransformHandleType = TransformHandleType.NONE
    var initialTranslationX: Float = 0f
    var initialTranslationY: Float = 0f
    var initialScaleX: Float = 1f
    var initialScaleY: Float = 1f
    var initialRotationDegrees: Float = 0f
    var initialAngleToPivot: Float = 0f
    var initialDistanceToPivot: Float = 1f

    /**
     * Construye la matriz de transformación 2D completa acumulada.
     */
    fun buildMatrix(): Matrix {
        val matrix = Matrix()
        // 1. Traslación del cuerpo
        matrix.postTranslate(translationX, translationY)

        // 2. Transformaciones respecto al pivote
        val px = pivot.x + translationX
        val py = pivot.y + translationY

        // Volteo y Escala
        val sx = if (isFlippedH) -scaleX else scaleX
        val sy = if (isFlippedV) -scaleY else scaleY
        matrix.postScale(sx, sy, px, py)

        // Rotación
        matrix.postRotate(rotationDegrees, px, py)

        return matrix
    }

    /**
     * Obtiene las coordenadas transformadas de los vértices y manejadores.
     * Retorna mapa de HandleType a PointF en espacio documento.
     */
    fun getTransformedHandles(stalkLength: Float = 36f): Map<TransformHandleType, PointF> {
        val matrix = buildMatrix()
        val left = sourceBounds.left
        val top = sourceBounds.top
        val right = sourceBounds.right
        val bottom = sourceBounds.bottom
        val cx = pivot.x
        val cy = pivot.y

        val rawPoints = floatArrayOf(
            left, top,              // 0: TL
            cx, top,                // 1: TC
            right, top,             // 2: TR
            right, cy,              // 3: RC
            right, bottom,          // 4: BR
            cx, bottom,             // 5: BC
            left, bottom,           // 6: BL
            left, cy,               // 7: LC
            cx, top - stalkLength,  // 8: ROTATION
            cx, cy                  // 9: PIVOT
        )

        val dstPoints = FloatArray(rawPoints.size)
        matrix.mapPoints(dstPoints, rawPoints)

        return mapOf(
            TransformHandleType.TOP_LEFT to PointF(dstPoints[0], dstPoints[1]),
            TransformHandleType.TOP_CENTER to PointF(dstPoints[2], dstPoints[3]),
            TransformHandleType.TOP_RIGHT to PointF(dstPoints[4], dstPoints[5]),
            TransformHandleType.RIGHT_CENTER to PointF(dstPoints[6], dstPoints[7]),
            TransformHandleType.BOTTOM_RIGHT to PointF(dstPoints[8], dstPoints[9]),
            TransformHandleType.BOTTOM_CENTER to PointF(dstPoints[10], dstPoints[11]),
            TransformHandleType.BOTTOM_LEFT to PointF(dstPoints[12], dstPoints[13]),
            TransformHandleType.LEFT_CENTER to PointF(dstPoints[14], dstPoints[15]),
            TransformHandleType.ROTATION to PointF(dstPoints[16], dstPoints[17])
        )
    }

    /**
     * Detecta qué manejador o área se está tocando.
     */
    fun hitTest(docPoint: PointF, toleranceDocUnits: Float): TransformHandleType {
        val handles = getTransformedHandles()

        // 1. Verificar primero el tirador de rotación
        val rotPos = handles[TransformHandleType.ROTATION]
        if (rotPos != null && hypot(docPoint.x - rotPos.x, docPoint.y - rotPos.y) <= toleranceDocUnits * 1.5f) {
            return TransformHandleType.ROTATION
        }

        // 2. Verificar las 4 esquinas (prioridad alta)
        val corners = listOf(
            TransformHandleType.TOP_LEFT,
            TransformHandleType.TOP_RIGHT,
            TransformHandleType.BOTTOM_RIGHT,
            TransformHandleType.BOTTOM_LEFT
        )
        for (corner in corners) {
            val pos = handles[corner] ?: continue
            if (hypot(docPoint.x - pos.x, docPoint.y - pos.y) <= toleranceDocUnits) {
                return corner
            }
        }

        // 3. Si no es sólo Mover, verificar los 4 centros de arista
        if (!isMoveOnly) {
            val edges = listOf(
                TransformHandleType.TOP_CENTER,
                TransformHandleType.RIGHT_CENTER,
                TransformHandleType.BOTTOM_CENTER,
                TransformHandleType.LEFT_CENTER
            )
            for (edge in edges) {
                val pos = handles[edge] ?: continue
                if (hypot(docPoint.x - pos.x, docPoint.y - pos.y) <= toleranceDocUnits) {
                    return edge
                }
            }
        }

        // 4. Verificar si el punto está dentro del polígono delimitador transformado
        val tl = handles[TransformHandleType.TOP_LEFT] ?: PointF(0f, 0f)
        val tr = handles[TransformHandleType.TOP_RIGHT] ?: PointF(0f, 0f)
        val br = handles[TransformHandleType.BOTTOM_RIGHT] ?: PointF(0f, 0f)
        val bl = handles[TransformHandleType.BOTTOM_LEFT] ?: PointF(0f, 0f)

        if (isPointInQuad(docPoint, tl, tr, br, bl)) {
            return TransformHandleType.BODY
        }

        return TransformHandleType.NONE
    }

    /**
     * Inicia un gesto de arrastre sobre un manejador.
     */
    fun startDrag(handle: TransformHandleType, startPoint: PointF) {
        dragStartHandle = handle
        dragStartDocPoint = startPoint
        initialTranslationX = translationX
        initialTranslationY = translationY
        initialScaleX = scaleX
        initialScaleY = scaleY
        initialRotationDegrees = rotationDegrees

        val currentPivotX = pivot.x + translationX
        val currentPivotY = pivot.y + translationY
        val dx = startPoint.x - currentPivotX
        val dy = startPoint.y - currentPivotY
        initialAngleToPivot = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
        initialDistanceToPivot = max(hypot(dx, dy), 1f)
    }

    /**
     * Actualiza la sesión conforme el usuario mueve el lápiz o dedo.
     */
    fun onDrag(currentPoint: PointF) {
        if (dragStartHandle == TransformHandleType.NONE) return

        val dx = currentPoint.x - dragStartDocPoint.x
        val dy = currentPoint.y - dragStartDocPoint.y

        when (dragStartHandle) {
            TransformHandleType.BODY -> {
                translationX = initialTranslationX + dx
                translationY = initialTranslationY + dy
            }
            TransformHandleType.ROTATION -> {
                val currentPivotX = pivot.x + translationX
                val currentPivotY = pivot.y + translationY
                val curDx = currentPoint.x - currentPivotX
                val curDy = currentPoint.y - currentPivotY
                val currentAngle = Math.toDegrees(atan2(curDy.toDouble(), curDx.toDouble())).toFloat()
                val deltaAngle = currentAngle - initialAngleToPivot
                var newRot = (initialRotationDegrees + deltaAngle) % 360f
                if (newRot < 0f) newRot += 360f

                // Magnetic snap cada 45° con umbral de 3°
                val snapStep = 45f
                val nearestSnap = Math.round(newRot / snapStep) * snapStep
                if (abs(newRot - nearestSnap) <= 3f) {
                    newRot = (nearestSnap % 360f + 360f) % 360f
                }
                rotationDegrees = newRot
            }
            TransformHandleType.TOP_LEFT, TransformHandleType.TOP_RIGHT,
            TransformHandleType.BOTTOM_RIGHT, TransformHandleType.BOTTOM_LEFT -> {
                val currentPivotX = pivot.x + translationX
                val currentPivotY = pivot.y + translationY
                val curDist = max(hypot(currentPoint.x - currentPivotX, currentPoint.y - currentPivotY), 2f)
                val factor = curDist / initialDistanceToPivot

                if (isProportional) {
                    scaleX = max(initialScaleX * factor, 0.05f)
                    scaleY = max(initialScaleY * factor, 0.05f)
                } else {
                    // Escala libre en ambas direcciones basada en vectores locales
                    scaleX = max(initialScaleX * factor, 0.05f)
                    scaleY = max(initialScaleY * factor, 0.05f)
                }
            }
            TransformHandleType.TOP_CENTER, TransformHandleType.BOTTOM_CENTER -> {
                val currentPivotY = pivot.y + translationY
                val curDistY = max(abs(currentPoint.y - currentPivotY), 2f)
                val initialDistY = max(abs(dragStartDocPoint.y - currentPivotY), 2f)
                val factorY = curDistY / initialDistY
                scaleY = max(initialScaleY * factorY, 0.05f)
            }
            TransformHandleType.RIGHT_CENTER, TransformHandleType.LEFT_CENTER -> {
                val currentPivotX = pivot.x + translationX
                val curDistX = max(abs(currentPoint.x - currentPivotX), 2f)
                val initialDistX = max(abs(dragStartDocPoint.x - currentPivotX), 2f)
                val factorX = curDistX / initialDistX
                scaleX = max(initialScaleX * factorX, 0.05f)
            }
            else -> {}
        }
    }

    /**
     * Calcula los puntos de selección transformados para actualizar el polígono de selección.
     */
    fun getTransformedSelectionPoints(): List<PointF>? {
        val origPoints = selectionPointsOriginal ?: return null
        if (origPoints.isEmpty()) return null

        val matrix = buildMatrix()
        val raw = FloatArray(origPoints.size * 2)
        for (i in origPoints.indices) {
            raw[i * 2] = origPoints[i].x
            raw[i * 2 + 1] = origPoints[i].y
        }
        val dst = FloatArray(raw.size)
        matrix.mapPoints(dst, raw)

        val result = ArrayList<PointF>(origPoints.size)
        for (i in origPoints.indices) {
            result.add(PointF(dst[i * 2], dst[i * 2 + 1]))
        }
        return result
    }

    private fun isPointInQuad(p: PointF, a: PointF, b: PointF, c: PointF, d: PointF): Boolean {
        return sameSide(p, a, b, c) && sameSide(p, b, c, d) && sameSide(p, c, d, a) && sameSide(p, d, a, b)
    }

    private fun sameSide(p1: PointF, p2: PointF, a: PointF, b: PointF): Boolean {
        val cp1 = (b.x - a.x) * (p1.y - a.y) - (b.y - a.y) * (p1.x - a.x)
        val cp2 = (b.x - a.x) * (p2.y - a.y) - (b.y - a.y) * (p2.x - a.x)
        return (cp1 * cp2) >= -0.001f
    }
}

/**
 * 🛠️ Motor central de Transformación Libre y Mover.
 */
object TransformEngine {

    /**
     * Inicia una sesión de Mover o Transformación Libre para la capa activa.
     */
    fun createSession(
        layer: Layer,
        docWidth: Int,
        docHeight: Int,
        selectionPoints: List<PointF>?,
        isMoveOnly: Boolean
    ): TransformSession? {
        val srcBmp = layer.bitmap ?: return null
        if (srcBmp.isRecycled) return null

        // 1. Guardar una copia profunda e inmutable de la capa original para Cancelar sin pérdida
        val backup = Bitmap.createBitmap(srcBmp.width, srcBmp.height, Bitmap.Config.ARGB_8888)
        val backupCanvas = Canvas(backup)
        backupCanvas.drawBitmap(srcBmp, 0f, 0f, null)

        val isSelectionActive = selectionPoints != null && selectionPoints.size >= 3

        if (isSelectionActive) {
            // CASO CON SELECCIÓN: Extraer únicamente el contenido seleccionado a un buffer flotante
            var minX = Float.MAX_VALUE
            var minY = Float.MAX_VALUE
            var maxX = Float.MIN_VALUE
            var maxY = Float.MIN_VALUE
            for (p in selectionPoints) {
                if (p.x < minX) minX = p.x
                if (p.y < minY) minY = p.y
                if (p.x > maxX) maxX = p.x
                if (p.y > maxY) maxY = p.y
            }

            val w = max((maxX - minX).toInt().coerceIn(1, docWidth), 1)
            val h = max((maxY - minY).toInt().coerceIn(1, docHeight), 1)

            val floatingBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val floatingCanvas = Canvas(floatingBmp)

            val path = Path()
            path.moveTo(selectionPoints[0].x - minX, selectionPoints[0].y - minY)
            for (i in 1 until selectionPoints.size) {
                path.lineTo(selectionPoints[i].x - minX, selectionPoints[i].y - minY)
            }
            path.close()

            floatingCanvas.clipPath(path)
            val extractPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            floatingCanvas.drawBitmap(srcBmp, -minX, -minY, extractPaint)

            // Borrar el contenido seleccionado de la capa original de trabajo para el preview
            val clearCanvas = Canvas(srcBmp)
            val clearPath = Path()
            clearPath.moveTo(selectionPoints[0].x, selectionPoints[0].y)
            for (i in 1 until selectionPoints.size) {
                clearPath.lineTo(selectionPoints[i].x, selectionPoints[i].y)
            }
            clearPath.close()

            val clearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
            }
            clearCanvas.drawPath(clearPath, clearPaint)

            return TransformSession(
                isMoveOnly = isMoveOnly,
                isSelectionTransform = true,
                sourceBounds = Rect(minX, minY, maxX, maxY),
                floatingBitmap = floatingBmp,
                originalLayerBackup = backup,
                selectionPointsOriginal = selectionPoints,
                layerId = layer.id
            )
        } else {
            // CASO SIN SELECCIÓN: Toda la capa
            val contentBounds = findNonEmptyContentBounds(srcBmp, docWidth, docHeight)
            val w = contentBounds.width.toInt().coerceIn(1, docWidth)
            val h = contentBounds.height.toInt().coerceIn(1, docHeight)

            val floatingBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val floatingCanvas = Canvas(floatingBmp)
            val extractPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            floatingCanvas.drawBitmap(srcBmp, -contentBounds.left, -contentBounds.top, extractPaint)

            // Limpiar la capa activa para que el preview flotante sea el único visible
            srcBmp.eraseColor(android.graphics.Color.TRANSPARENT)

            return TransformSession(
                isMoveOnly = isMoveOnly,
                isSelectionTransform = false,
                sourceBounds = contentBounds,
                floatingBitmap = floatingBmp,
                originalLayerBackup = backup,
                selectionPointsOriginal = null,
                layerId = layer.id
            )
        }
    }

    /**
     * Aplica y consolida la transformación permanentemente en la capa activa.
     */
    fun commitSession(
        session: TransformSession,
        layer: Layer,
        docWidth: Int,
        docHeight: Int
    ): List<PointF>? {
        val destBmp = layer.bitmap ?: return null
        val canvas = Canvas(destBmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)

        // Matriz de posicionamiento y transformación del contenido flotante
        val matrix = Matrix()
        // Posicionar en coordenadas originales del origen
        matrix.postTranslate(session.sourceBounds.left, session.sourceBounds.top)
        // Aplicar la matriz de transformación calculada por la sesión
        val sessionMatrix = session.buildMatrix()
        // Trasladar respecto al origen original
        sessionMatrix.preTranslate(-session.sourceBounds.left, -session.sourceBounds.top)
        matrix.postConcat(sessionMatrix)

        canvas.drawBitmap(session.floatingBitmap, matrix, paint)

        // Liberar recursos
        if (!session.originalLayerBackup.isRecycled) {
            session.originalLayerBackup.recycle()
        }
        if (!session.floatingBitmap.isRecycled) {
            session.floatingBitmap.recycle()
        }

        return session.getTransformedSelectionPoints()
    }

    /**
     * Cancela la sesión restaurando 100% el bitmap original sin modificación alguna.
     */
    fun cancelSession(session: TransformSession, layer: Layer) {
        val destBmp = layer.bitmap
        if (destBmp != null && !session.originalLayerBackup.isRecycled) {
            destBmp.eraseColor(android.graphics.Color.TRANSPARENT)
            val canvas = Canvas(destBmp)
            canvas.drawBitmap(session.originalLayerBackup, 0f, 0f, null)
            session.originalLayerBackup.recycle()
        }
        if (!session.floatingBitmap.isRecycled) {
            session.floatingBitmap.recycle()
        }
    }

    /**
     * Escanea con máxima precisión y rapidez el bitmap para encontrar los límites exactos del contenido dibujado.
     */
    fun findNonEmptyContentBounds(bmp: Bitmap, docWidth: Int, docHeight: Int): Rect {
        val w = bmp.width
        val h = bmp.height
        if (w <= 0 || h <= 0) {
            val cx = docWidth / 2f
            val cy = docHeight / 2f
            return Rect(cx - 150f, cy - 150f, cx + 150f, cy + 150f)
        }

        val rowBuffer = IntArray(w)
        var top = -1
        for (y in 0 until h) {
            bmp.getPixels(rowBuffer, 0, w, 0, y, w, 1)
            for (x in 0 until w) {
                if (((rowBuffer[x] ushr 24) and 0xFF) > 0) {
                    top = y
                    break
                }
            }
            if (top != -1) break
        }

        if (top == -1) {
            // Capa totalmente transparente -> cuadrado limpio y centrado
            val cx = docWidth / 2f
            val cy = docHeight / 2f
            val halfSize = (min(docWidth, docHeight) * 0.22f).coerceIn(100f, 250f)
            return Rect(cx - halfSize, cy - halfSize, cx + halfSize, cy + halfSize)
        }

        var bottom = top
        for (y in h - 1 downTo top) {
            bmp.getPixels(rowBuffer, 0, w, 0, y, w, 1)
            for (x in 0 until w) {
                if (((rowBuffer[x] ushr 24) and 0xFF) > 0) {
                    bottom = y
                    break
                }
            }
            if (bottom != top) break
        }

        var left = w
        var right = 0
        for (y in top..bottom) {
            bmp.getPixels(rowBuffer, 0, w, 0, y, w, 1)
            for (x in 0 until left) {
                if (((rowBuffer[x] ushr 24) and 0xFF) > 0) {
                    left = x
                    break
                }
            }
            for (x in w - 1 downTo max(right, left)) {
                if (((rowBuffer[x] ushr 24) and 0xFF) > 0) {
                    right = x
                    break
                }
            }
        }

        if (left > right) {
            left = 0
            right = w - 1
        }

        val padding = 6f
        return Rect(
            (left.toFloat() - padding).coerceAtLeast(0f),
            (top.toFloat() - padding).coerceAtLeast(0f),
            (right.toFloat() + 1f + padding).coerceAtMost(docWidth.toFloat()),
            (bottom.toFloat() + 1f + padding).coerceAtMost(docHeight.toFloat())
        )
    }
}
