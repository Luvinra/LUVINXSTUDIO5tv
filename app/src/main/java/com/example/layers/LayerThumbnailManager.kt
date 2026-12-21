package com.example.layers

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.example.model.Layer
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.min

/**
 * Gestor y caché de miniaturas de capas y máscaras en tiempo real.
 * Mantiene cachés y banderas sucias separadas para capa y máscara, expone un contador
 * observable para recomposición selectiva en Compose y evita liberar bitmaps todavía
 * referenciados durante el dibujado de UI.
 */
class LayerThumbnailManager(
    private val thumbnailSize: Int = 96
) {
    private val thumbnailCache = ConcurrentHashMap<Long, Bitmap>()
    private val maskThumbnailCache = ConcurrentHashMap<Long, Bitmap>()
    private val dirtyLayers = ConcurrentHashMap.newKeySet<Long>()
    private val dirtyMasks = ConcurrentHashMap.newKeySet<Long>()

    var thumbnailRevision by mutableIntStateOf(0)
        private set

    private val checkerPaintLight = Paint().apply { color = Color.rgb(230, 230, 230) }
    private val checkerPaintDark = Paint().apply { color = Color.rgb(200, 200, 200) }
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    fun markDirty(layerId: Long) {
        dirtyLayers.add(layerId)
        thumbnailRevision++
    }

    fun markMaskDirty(layerId: Long) {
        dirtyMasks.add(layerId)
        thumbnailRevision++
    }

    fun markAllDirty() {
        thumbnailCache.keys.forEach { dirtyLayers.add(it) }
        maskThumbnailCache.keys.forEach { dirtyMasks.add(it) }
        thumbnailRevision++
    }

    fun invalidate(layerId: Long) {
        thumbnailCache.remove(layerId)
        maskThumbnailCache.remove(layerId)
        dirtyLayers.remove(layerId)
        dirtyMasks.remove(layerId)
        thumbnailRevision++
    }

    fun clear() {
        thumbnailCache.clear()
        maskThumbnailCache.clear()
        dirtyLayers.clear()
        dirtyMasks.clear()
        thumbnailRevision++
    }

    /**
     * Obtiene la miniatura en caché (96x96) o genera una nueva si está sucia o ausente.
     */
    fun getThumbnail(layer: Layer): Bitmap? {
        val srcBmp = layer.bitmap ?: return null
        if (srcBmp.isRecycled) return null

        val cached = thumbnailCache[layer.id]
        if (cached != null && !cached.isRecycled && !dirtyLayers.contains(layer.id)) {
            return cached
        }

        val thumb = generateThumbnailBitmap(srcBmp, thumbnailSize)
        thumbnailCache[layer.id] = thumb
        dirtyLayers.remove(layer.id)
        return thumb
    }

    /**
     * Obtiene la miniatura de la máscara de capa en blanco y negro.
     */
    fun getMaskThumbnail(layer: Layer): Bitmap? {
        val maskBmp = layer.maskBitmap ?: return null
        if (maskBmp.isRecycled) return null

        val cached = maskThumbnailCache[layer.id]
        if (cached != null && !cached.isRecycled && !dirtyMasks.contains(layer.id)) {
            return cached
        }

        val thumb = generateMaskThumbnailBitmap(maskBmp, thumbnailSize)
        maskThumbnailCache[layer.id] = thumb
        dirtyMasks.remove(layer.id)
        return thumb
    }

    private fun generateThumbnailBitmap(src: Bitmap, size: Int): Bitmap {
        val thumb = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(thumb)

        val cellSize = size / 6f
        for (r in 0..5) {
            for (c in 0..5) {
                val p = if ((r + c) % 2 == 0) checkerPaintLight else checkerPaintDark
                canvas.drawRect(c * cellSize, r * cellSize, (c + 1) * cellSize, (r + 1) * cellSize, p)
            }
        }

        val srcW = src.width.toFloat()
        val srcH = src.height.toFloat()
        val scale = min(size.toFloat() / srcW, size.toFloat() / srcH)
        val targetW = srcW * scale
        val targetH = srcH * scale
        val left = (size - targetW) / 2f
        val top = (size - targetH) / 2f

        val destRect = RectF(left, top, left + targetW, top + targetH)
        canvas.drawBitmap(src, null, destRect, bitmapPaint)

        return thumb
    }

    private fun generateMaskThumbnailBitmap(mask: Bitmap, size: Int): Bitmap {
        val thumb = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(thumb)
        canvas.drawColor(Color.BLACK)

        val srcW = mask.width.toFloat()
        val srcH = mask.height.toFloat()
        val scale = min(size.toFloat() / srcW, size.toFloat() / srcH)
        val targetW = srcW * scale
        val targetH = srcH * scale
        val left = (size - targetW) / 2f
        val top = (size - targetH) / 2f

        val destRect = RectF(left, top, left + targetW, top + targetH)
        canvas.drawBitmap(mask, null, destRect, bitmapPaint)

        return thumb
    }
}
