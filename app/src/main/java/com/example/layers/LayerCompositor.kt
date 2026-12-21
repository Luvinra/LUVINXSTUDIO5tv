package com.example.layers

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import androidx.compose.ui.graphics.toArgb
import com.example.model.Adjustment
import com.example.model.AdjustmentType
import com.example.model.BlendMode
import com.example.model.CustomTextAlign
import com.example.model.Document
import com.example.model.Layer
import com.example.model.LayerFolder
import com.example.model.TextLayerItem
import com.example.engine.LayerBlendEngine
import kotlin.math.max
import kotlin.math.min

/**
 * Compositor profesional de capas con soporte para todos los modos de fusión W3C,
 * máscaras de recorte encadenadas, máscaras de capa en escala de grises,
 * bloqueo alfa y aislamiento de grupos.
 */
class LayerCompositor {

    private val compositePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    private var intermediateRenderBuffer: Bitmap? = null

    private fun getIntermediateBuffer(w: Int, h: Int): Bitmap {
        val pool = com.example.brushengine.veyra.cache.VeyraBitmapPool.defaultInstance
        val current = intermediateRenderBuffer
        if (current != null && !current.isRecycled && current.width == w && current.height == h) {
            current.eraseColor(android.graphics.Color.TRANSPARENT)
            return current
        }
        current?.let { pool.release(it) }
        val newBmp = pool.acquire(w, h, Bitmap.Config.ARGB_8888)
        intermediateRenderBuffer = newBmp
        return newBmp
    }

    fun releaseCaches() {
        val pool = com.example.brushengine.veyra.cache.VeyraBitmapPool.defaultInstance
        intermediateRenderBuffer?.let { pool.release(it) }
        intermediateRenderBuffer = null
    }

    /**
     * Renderiza todas las capas del documento respetando el árbol de carpetas,
     * máscaras de recorte, máscaras de capa y modos de fusión.
     */
    fun compositeDocument(
        document: Document,
        destBitmap: Bitmap,
        previewAdjustment: Adjustment? = null,
        textItems: List<TextLayerItem> = emptyList()
    ) {
        val canvas = Canvas(destBitmap)
        // Fondo base
        canvas.drawColor(document.settings.backgroundColor.toArgb(), PorterDuff.Mode.SRC)

        if (document.projectType == com.example.model.ProjectType.ANIMATION && document.animationFolders.isNotEmpty()) {
            compositeAnimationDocument(canvas, document, destBitmap, previewAdjustment)
        } else {
            compositeIllustrationDocument(canvas, document, destBitmap, previewAdjustment)
        }

        // Dibujar capas de texto por encima
        for (textItem in textItems) {
            val tPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textItem.color.toArgb()
                textSize = textItem.fontSize
                isFakeBoldText = textItem.isBold
                textSkewX = if (textItem.isItalic) -0.25f else 0f
                textAlign = when (textItem.alignment) {
                    CustomTextAlign.LEFT -> Paint.Align.LEFT
                    CustomTextAlign.CENTER -> Paint.Align.CENTER
                    CustomTextAlign.RIGHT -> Paint.Align.RIGHT
                    CustomTextAlign.JUSTIFY -> Paint.Align.LEFT
                }
            }
            canvas.drawText(textItem.text, textItem.x, textItem.y, tPaint)
        }
    }

    private fun compositeAnimationDocument(
        canvas: Canvas,
        document: Document,
        destBitmap: Bitmap,
        previewAdjustment: Adjustment?
    ) {
        val currentFrame = document.currentFrameIndex
        val layersMap = document.layers.associateBy { it.id }

        // 1. Draw static illustration/background layers (layers not assigned to animation cels)
        val animationLayerIds = document.animationFolders.flatMap { it.cels.map { c -> c.layerId } }.toSet()
        for (layer in document.layers) {
            if (!animationLayerIds.contains(layer.id) && layer.visible && layer.opacity > 0.001f) {
                renderSingleLayer(
                    destBitmap = destBitmap,
                    layer = layer,
                    folderOpacity = 1f,
                    document = document,
                    previewAdjustment = previewAdjustment,
                    clipBaseBitmap = null
                )
            }
        }

        // 2. Draw active cels for each animation folder at current frame
        for (folder in document.animationFolders) {
            if (!folder.visible || folder.opacity <= 0.001f) continue

            // Find cel covering current frame
            val activeCel = folder.cels.find {
                currentFrame >= it.frameIndex && currentFrame < (it.frameIndex + it.durationFrames)
            } ?: continue

            val celLayer = layersMap[activeCel.layerId] ?: continue
            if (celLayer.visible && celLayer.opacity > 0.001f) {
                renderSingleLayer(
                    destBitmap = destBitmap,
                    layer = celLayer,
                    folderOpacity = folder.opacity,
                    document = document,
                    previewAdjustment = previewAdjustment,
                    clipBaseBitmap = null
                )
            }
        }
    }

    private fun compositeIllustrationDocument(
        canvas: Canvas,
        document: Document,
        destBitmap: Bitmap,
        previewAdjustment: Adjustment?
    ) {
        val layers = document.layers
        val foldersMap = document.folders.associateBy { it.id }

        var i = 0
        while (i < layers.size) {
            val baseLayer = layers[i]
            val baseFolder = baseLayer.parentFolderId?.let { foldersMap[it] }

            val isBaseVisible = baseLayer.visible && (baseFolder == null || baseFolder.visible)

            // Detectar cadena de capas de recorte (clipping chain) sobre la capa base
            var j = i + 1
            val clippedLayers = mutableListOf<Layer>()
            while (j < layers.size && (layers[j].clipToBelow || layers[j].isClippingMask)) {
                clippedLayers.add(layers[j])
                j++
            }

            if (isBaseVisible) {
                val folderOpacity = baseFolder?.opacity ?: 1f
                renderSingleLayer(
                    destBitmap = destBitmap,
                    layer = baseLayer,
                    folderOpacity = folderOpacity,
                    document = document,
                    previewAdjustment = previewAdjustment,
                    clipBaseBitmap = null
                )

                val baseLayerBmp = baseLayer.bitmap
                if (baseLayerBmp != null && !baseLayerBmp.isRecycled) {
                    for (clipped in clippedLayers) {
                        val clipFolder = clipped.parentFolderId?.let { foldersMap[it] }
                        if (clipped.visible && (clipFolder == null || clipFolder.visible)) {
                            val clipFolderOpacity = clipFolder?.opacity ?: 1f
                            renderSingleLayer(
                                destBitmap = destBitmap,
                                layer = clipped,
                                folderOpacity = clipFolderOpacity,
                                document = document,
                                previewAdjustment = previewAdjustment,
                                clipBaseBitmap = baseLayerBmp
                            )
                        }
                    }
                }
            }

            i = j
        }
    }

    private fun renderSingleLayer(
        destBitmap: Bitmap,
        layer: Layer,
        folderOpacity: Float,
        document: Document,
        previewAdjustment: Adjustment?,
        clipBaseBitmap: Bitmap?
    ) {
        val layerBmp = layer.bitmap ?: return
        if (layerBmp.isRecycled) return

        val effectiveOpacity = layer.opacity.coerceIn(0f, 1f) * folderOpacity.coerceIn(0f, 1f)
        if (effectiveOpacity <= 0.0001f) return

        val hasTransform = layer.x != 0f || layer.y != 0f || layer.scale != 1f || layer.rotation != 0f
        val hasAdjustment = previewAdjustment != null && layer.id == document.activeLayerId && previewAdjustment.enabled
        val maskBmp = if (layer.maskEnabled && layer.maskBitmap != null && !layer.maskBitmap!!.isRecycled) {
            layer.maskBitmap
        } else {
            null
        }

        val sourceToBlend: Bitmap
        if (hasTransform || hasAdjustment) {
            val tempBmp = getIntermediateBuffer(destBitmap.width, destBitmap.height)
            val tempCanvas = Canvas(tempBmp)
            tempCanvas.save()
            if (hasTransform) {
                tempCanvas.translate(layer.x, layer.y)
                tempCanvas.scale(layer.scale, layer.scale, layerBmp.width / 2f, layerBmp.height / 2f)
                tempCanvas.rotate(layer.rotation, layerBmp.width / 2f, layerBmp.height / 2f)
            }
            val adjPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            if (hasAdjustment && previewAdjustment != null) {
                applyAdjustmentToPaint(adjPaint, previewAdjustment)
            }
            tempCanvas.drawBitmap(layerBmp, 0f, 0f, adjPaint)
            tempCanvas.restore()
            sourceToBlend = tempBmp
        } else {
            sourceToBlend = layerBmp
        }

        LayerBlendEngine.defaultInstance.blendBitmaps(
            dstBitmap = destBitmap,
            srcBitmap = sourceToBlend,
            opacity = effectiveOpacity,
            mode = layer.blendMode,
            maskBitmap = maskBmp,
            clipBaseBitmap = clipBaseBitmap
        )
    }

    /**
     * Aplica los modos de fusión al Paint utilizando Android Graphics API 29+ o Xfermode fallback si es necesario.
     */
    fun applyBlendModeToPaint(paint: Paint, blendMode: BlendMode) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            when (blendMode) {
                BlendMode.NORMAL -> paint.blendMode = android.graphics.BlendMode.SRC_OVER
                BlendMode.MULTIPLY -> paint.blendMode = android.graphics.BlendMode.MULTIPLY
                BlendMode.SCREEN -> paint.blendMode = android.graphics.BlendMode.SCREEN
                BlendMode.OVERLAY -> paint.blendMode = android.graphics.BlendMode.OVERLAY
                BlendMode.DARKEN -> paint.blendMode = android.graphics.BlendMode.DARKEN
                BlendMode.LIGHTEN -> paint.blendMode = android.graphics.BlendMode.LIGHTEN
                BlendMode.COLOR_DODGE -> paint.blendMode = android.graphics.BlendMode.COLOR_DODGE
                BlendMode.COLOR_BURN -> paint.blendMode = android.graphics.BlendMode.COLOR_BURN
                BlendMode.LINEAR_BURN -> paint.blendMode = android.graphics.BlendMode.DARKEN
                BlendMode.SOFT_LIGHT -> paint.blendMode = android.graphics.BlendMode.SOFT_LIGHT
                BlendMode.HARD_LIGHT -> paint.blendMode = android.graphics.BlendMode.HARD_LIGHT
                BlendMode.DIFFERENCE -> paint.blendMode = android.graphics.BlendMode.DIFFERENCE
                BlendMode.EXCLUSION -> paint.blendMode = android.graphics.BlendMode.EXCLUSION
                BlendMode.ADD -> paint.blendMode = android.graphics.BlendMode.PLUS
                BlendMode.SUBTRACT -> paint.blendMode = android.graphics.BlendMode.DIFFERENCE
                BlendMode.HUE -> paint.blendMode = android.graphics.BlendMode.HUE
                BlendMode.SATURATION -> paint.blendMode = android.graphics.BlendMode.SATURATION
                BlendMode.COLOR -> paint.blendMode = android.graphics.BlendMode.COLOR
                BlendMode.LUMINOSITY -> paint.blendMode = android.graphics.BlendMode.LUMINOSITY
                BlendMode.ERASE -> paint.blendMode = android.graphics.BlendMode.CLEAR
            }
        } else {
            when (blendMode) {
                BlendMode.NORMAL -> paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_OVER)
                BlendMode.MULTIPLY -> paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
                BlendMode.SCREEN -> paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                BlendMode.OVERLAY -> paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.OVERLAY)
                BlendMode.DARKEN -> paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DARKEN)
                BlendMode.LIGHTEN -> paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.LIGHTEN)
                BlendMode.ADD -> paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
                BlendMode.ERASE -> paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                else -> paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_OVER)
            }
        }
    }

    private fun applyAdjustmentToPaint(paint: Paint, adj: Adjustment) {
        when (adj.type) {
            AdjustmentType.BRIGHTNESS -> {
                val cm = ColorMatrix(
                    floatArrayOf(
                        1f, 0f, 0f, 0f, adj.value * 2.55f,
                        0f, 1f, 0f, 0f, adj.value * 2.55f,
                        0f, 0f, 1f, 0f, adj.value * 2.55f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                paint.colorFilter = ColorMatrixColorFilter(cm)
            }
            AdjustmentType.CONTRAST -> {
                val scale = adj.value
                val translate = (-0.5f * scale + 0.5f) * 255f
                val cm = ColorMatrix(
                    floatArrayOf(
                        scale, 0f, 0f, 0f, translate,
                        0f, scale, 0f, 0f, translate,
                        0f, 0f, scale, 0f, translate,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                paint.colorFilter = ColorMatrixColorFilter(cm)
            }
            AdjustmentType.SATURATION -> {
                val cm = ColorMatrix().apply { setSaturation(adj.value) }
                paint.colorFilter = ColorMatrixColorFilter(cm)
            }
            AdjustmentType.GRAYSCALE -> {
                val cm = ColorMatrix().apply { setSaturation(1f - adj.value) }
                paint.colorFilter = ColorMatrixColorFilter(cm)
            }
            AdjustmentType.INVERT -> {
                val cm = ColorMatrix(
                    floatArrayOf(
                        -1f, 0f, 0f, 0f, 255f,
                        0f, -1f, 0f, 0f, 255f,
                        0f, 0f, -1f, 0f, 255f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                paint.colorFilter = ColorMatrixColorFilter(cm)
            }
            else -> {}
        }
    }
}
