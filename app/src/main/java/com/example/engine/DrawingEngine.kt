package com.example.engine

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Point
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.model.Adjustment
import com.example.model.AdjustmentType
import com.example.model.AnimationTrackFolder
import com.example.model.BlendMode
import com.example.model.BrushPreset
import com.example.model.CustomTextAlign
import com.example.model.Document
import com.example.model.FillMode
import com.example.model.FillSettings
import com.example.model.Layer
import com.example.model.ShapeType
import com.example.model.StrokePoint
import com.example.model.TextLayerItem
import java.util.ArrayDeque
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

class DrawingEngine {

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val compositePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val brushEngine = BrushEngine()
    val strokeRenderer = StrokeRenderer()

    fun createLayerBitmap(width: Int, height: Int): Bitmap {
        val safeW = max(1, min(width, 8192))
        val safeH = max(1, min(height, 8192))
        return com.example.brushengine.veyra.cache.VeyraBitmapPool.defaultInstance
            .acquire(safeW, safeH, Bitmap.Config.ARGB_8888)
    }

    fun ensureLayerBitmap(layer: Layer, width: Int, height: Int): Bitmap {
        var bmp = layer.bitmap
        if (bmp == null || bmp.isRecycled || bmp.width != width || bmp.height != height) {
            bmp = createLayerBitmap(width, height)
            layer.bitmap = bmp
        }
        return bmp
    }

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

    // ============================================================
    // ⚡ CACHÉ DE COMPOSICIÓN MULTICAPA O(1) (BELOW / ABOVE SANDWICH)
    // ============================================================

    private data class LayerRenderSignature(
        val id: Long,
        val visible: Boolean,
        val opacity: Float,
        val blendMode: BlendMode,
        val x: Float,
        val y: Float,
        val scale: Float,
        val rotation: Float,
        val clipToBelow: Boolean,
        val isClippingMask: Boolean,
        val maskEnabled: Boolean,
        val folderVisible: Boolean,
        val folderOpacity: Float,
        val contentVersion: Int,
        val bitmapIdentity: Int,
        val bitmapGenId: Int,
        val maskIdentity: Int,
        val maskGenId: Int
    )

    private data class SandwichCacheKey(
        val docId: Long,
        val width: Int,
        val height: Int,
        val bgColor: Int,
        val startIdx: Int,
        val endIdxExclusive: Int,
        val signatures: List<LayerRenderSignature>
    )

    private var cachedBelowBitmap: Bitmap? = null
    private var cachedBelowKey: SandwichCacheKey? = null
    private var cachedAboveBitmap: Bitmap? = null
    private var cachedAboveKey: SandwichCacheKey? = null

    private val srcCopyPaint = Paint().apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC)
    }
    private val srcOverPaint = Paint()

    fun releaseCaches() {
        releaseTransientCaches()
        strokeRenderer.releaseBuffer()
    }

    fun releaseTransientCaches() {
        val pool = com.example.brushengine.veyra.cache.VeyraBitmapPool.defaultInstance
        cachedBelowBitmap?.let { pool.release(it) }
        cachedBelowBitmap = null
        cachedBelowKey = null
        cachedAboveBitmap?.let { pool.release(it) }
        cachedAboveBitmap = null
        cachedAboveKey = null
        intermediateRenderBuffer?.let { pool.release(it) }
        intermediateRenderBuffer = null
        LayerBlendEngine.defaultInstance.releaseBuffers()
        if (!strokeRenderer.isActive) {
            strokeRenderer.releaseBuffer()
        }
    }

    private fun acquireCacheBitmap(existing: Bitmap?, w: Int, h: Int): Bitmap {
        val pool = com.example.brushengine.veyra.cache.VeyraBitmapPool.defaultInstance
        if (existing != null && !existing.isRecycled && existing.width == w && existing.height == h && existing.isMutable) {
            return existing
        }
        existing?.let { pool.release(it) }
        return pool.acquire(w, h, Bitmap.Config.ARGB_8888)
    }

    private fun buildLayerSignatures(
        layers: List<Layer>,
        startIdx: Int,
        endIdxExclusive: Int,
        foldersMap: Map<Long, com.example.model.LayerFolder>,
        animFolderByLayerId: Map<Long, AnimationTrackFolder>,
        layerContentVersions: Map<Long, Int>
    ): List<LayerRenderSignature> {
        val out = ArrayList<LayerRenderSignature>(max(0, endIdxExclusive - startIdx))
        for (idx in startIdx until endIdxExclusive) {
            val l = layers[idx]
            val f = l.parentFolderId?.let { foldersMap[it] }
            val af = animFolderByLayerId[l.id]
            val bmp = l.bitmap
            val maskBmp = l.maskBitmap
            out.add(
                LayerRenderSignature(
                    id = l.id,
                    visible = l.visible,
                    opacity = l.opacity,
                    blendMode = l.blendMode,
                    x = l.x,
                    y = l.y,
                    scale = l.scale,
                    rotation = l.rotation,
                    clipToBelow = l.clipToBelow,
                    isClippingMask = l.isClippingMask,
                    maskEnabled = l.maskEnabled,
                    folderVisible = (f == null || f.visible) && (af == null || af.visible),
                    folderOpacity = (f?.opacity ?: 1f) * (af?.opacity ?: 1f),
                    contentVersion = layerContentVersions[l.id] ?: 0,
                    bitmapIdentity = if (bmp != null) System.identityHashCode(bmp) else 0,
                    bitmapGenId = if (bmp != null && !bmp.isRecycled) bmp.generationId else -1,
                    maskIdentity = if (maskBmp != null) System.identityHashCode(maskBmp) else 0,
                    maskGenId = if (maskBmp != null && !maskBmp.isRecycled) maskBmp.generationId else -1
                )
            )
        }
        return out
    }

    private fun renderRangeSequential(
        layers: List<Layer>,
        startIdx: Int,
        endIdxExclusive: Int,
        destBitmap: Bitmap,
        document: Document,
        foldersMap: Map<Long, com.example.model.LayerFolder>,
        animFolderByLayerId: Map<Long, AnimationTrackFolder>,
        isAnimation: Boolean,
        activeCelLayerIds: Set<Long>,
        activeStroke: List<StrokePoint>?,
        activeBrush: BrushPreset?,
        pressureCurve: Float,
        previewAdjustment: Adjustment?,
        includeStrokePreview: Boolean,
        region: android.graphics.Rect? = null
    ) {
        var i = startIdx
        while (i < endIdxExclusive) {
            val baseLayer = layers[i]
            if (isAnimation && !activeCelLayerIds.contains(baseLayer.id)) {
                i++
                continue
            }
            val baseFolder = baseLayer.parentFolderId?.let { foldersMap[it] }
            val animFolder = animFolderByLayerId[baseLayer.id]

            val isAnimVisible = animFolder == null || animFolder.visible
            val isBaseVisible = baseLayer.visible && (baseFolder == null || baseFolder.visible) && isAnimVisible

            var j = i + 1
            val clippedLayers = ArrayList<Layer>(2)
            while (j < endIdxExclusive && (layers[j].clipToBelow || layers[j].isClippingMask)) {
                if (!isAnimation || activeCelLayerIds.contains(layers[j].id)) {
                    clippedLayers.add(layers[j])
                }
                j++
            }

            if (isBaseVisible) {
                val effectiveFolderOpacity = (baseFolder?.opacity ?: 1f) * (animFolder?.opacity ?: 1f)
                renderLayerToComposite(
                    destBitmap = destBitmap,
                    layer = baseLayer,
                    folderOpacity = effectiveFolderOpacity,
                    document = document,
                    activeStroke = activeStroke,
                    activeBrush = activeBrush,
                    pressureCurve = pressureCurve,
                    previewAdjustment = previewAdjustment,
                    clipBaseBitmap = null,
                    includeStrokePreview = includeStrokePreview,
                    region = region
                )

                val baseLayerBmp = baseLayer.bitmap
                if (baseLayerBmp != null && !baseLayerBmp.isRecycled) {
                    for (clipped in clippedLayers) {
                        val clipFolder = clipped.parentFolderId?.let { foldersMap[it] }
                        val clipAnimFolder = animFolderByLayerId[clipped.id]
                        val isClipAnimVisible = clipAnimFolder == null || clipAnimFolder.visible
                        if (clipped.visible && (clipFolder == null || clipFolder.visible) && isClipAnimVisible) {
                            val clipFolderOpacity = (clipFolder?.opacity ?: 1f) * (clipAnimFolder?.opacity ?: 1f)
                            renderLayerToComposite(
                                destBitmap = destBitmap,
                                layer = clipped,
                                folderOpacity = clipFolderOpacity,
                                document = document,
                                activeStroke = activeStroke,
                                activeBrush = activeBrush,
                                pressureCurve = pressureCurve,
                                previewAdjustment = previewAdjustment,
                                clipBaseBitmap = baseLayerBmp,
                                includeStrokePreview = includeStrokePreview,
                                region = region
                            )
                        }
                    }
                }
            }

            i = j
        }
    }

    fun renderComposite(
        document: Document,
        destBitmap: Bitmap,
        activeStroke: List<StrokePoint>? = null,
        activeBrush: BrushPreset? = null,
        pressureCurve: Float = 1.0f,
        textItems: List<TextLayerItem> = emptyList(),
        previewAdjustment: Adjustment? = null,
        mangaFrames: List<com.example.manga.MangaFramePanel> = emptyList(),
        speechBalloons: List<com.example.manga.SpeechBalloonItem> = emptyList(),
        includeStrokePreview: Boolean = false,
        layerContentVersions: Map<Long, Int> = emptyMap(),
        dirtyRect: android.graphics.Rect? = null,
        previousComposite: Bitmap? = null
    ) {
        val destW = destBitmap.width
        val destH = destBitmap.height
        val canvas = Canvas(destBitmap)
        val bgArgb = document.settings.backgroundColor.toArgb()

        val layers = document.layers
        val foldersMap = document.folders.associateBy { it.id }

        // Animation track folders map (layerId -> AnimationTrackFolder)
        val animFolderByLayerId = HashMap<Long, AnimationTrackFolder>()
        for (af in document.animationFolders) {
            for (cel in af.cels) {
                animFolderByLayerId[cel.layerId] = af
            }
        }

        val isAnimation = document.projectType == com.example.model.ProjectType.ANIMATION
        val activeCelLayerIds: Set<Long> = if (isAnimation) {
            val set = HashSet<Long>()
            val allFolderCelLayerIds = HashSet<Long>()
            for (folder in document.animationFolders) {
                if (!folder.visible) continue
                for (cel in folder.cels) {
                    allFolderCelLayerIds.add(cel.layerId)
                    if (document.currentFrameIndex >= cel.frameIndex && document.currentFrameIndex < (cel.frameIndex + cel.durationFrames)) {
                        set.add(cel.layerId)
                    }
                }
            }
            for (layer in document.layers) {
                if (!allFolderCelLayerIds.contains(layer.id)) {
                    set.add(layer.id)
                }
            }
            set
        } else {
            emptySet()
        }

        val hasActivePreview = (previewAdjustment != null && previewAdjustment.enabled) ||
            (includeStrokePreview && strokeRenderer.isActive)
        val canUseSandwichCache = !isAnimation && layers.size > 1 && !hasActivePreview

        if (!canUseSandwichCache) {
            canvas.drawColor(bgArgb, PorterDuff.Mode.SRC)
            renderRangeSequential(
                layers = layers,
                startIdx = 0,
                endIdxExclusive = layers.size,
                destBitmap = destBitmap,
                document = document,
                foldersMap = foldersMap,
                animFolderByLayerId = animFolderByLayerId,
                isAnimation = isAnimation,
                activeCelLayerIds = activeCelLayerIds,
                activeStroke = activeStroke,
                activeBrush = activeBrush,
                pressureCurve = pressureCurve,
                previewAdjustment = previewAdjustment,
                includeStrokePreview = includeStrokePreview
            )
        } else {
            // Identificar el grupo de recorte [activeGroupStart .. activeGroupEnd) que contiene la capa activa
            val activeIdx = layers.indexOfFirst { it.id == document.activeLayerId }.let {
                if (it >= 0) it else layers.lastIndex
            }
            var activeGroupStart = activeIdx
            while (activeGroupStart > 0 && (layers[activeGroupStart].clipToBelow || layers[activeGroupStart].isClippingMask)) {
                activeGroupStart--
            }
            var activeGroupEnd = activeGroupStart + 1
            while (activeGroupEnd < layers.size && (layers[activeGroupEnd].clipToBelow || layers[activeGroupEnd].isClippingMask)) {
                activeGroupEnd++
            }

            // 1. BELOW CACHE: fondo + capas [0 .. activeGroupStart)
            val belowKey = SandwichCacheKey(
                docId = document.id,
                width = destW,
                height = destH,
                bgColor = bgArgb,
                startIdx = 0,
                endIdxExclusive = activeGroupStart,
                signatures = buildLayerSignatures(layers, 0, activeGroupStart, foldersMap, animFolderByLayerId, layerContentVersions)
            )
            var belowBmp = cachedBelowBitmap
            val belowCacheHit = belowKey == cachedBelowKey &&
                belowBmp != null && !belowBmp.isRecycled &&
                belowBmp.width == destW && belowBmp.height == destH
            if (!belowCacheHit) {
                belowBmp = acquireCacheBitmap(belowBmp, destW, destH)
                cachedBelowBitmap = belowBmp
                Canvas(belowBmp).drawColor(bgArgb, PorterDuff.Mode.SRC)
                if (activeGroupStart > 0) {
                    renderRangeSequential(
                        layers = layers,
                        startIdx = 0,
                        endIdxExclusive = activeGroupStart,
                        destBitmap = belowBmp,
                        document = document,
                        foldersMap = foldersMap,
                        animFolderByLayerId = animFolderByLayerId,
                        isAnimation = false,
                        activeCelLayerIds = emptySet(),
                        activeStroke = null,
                        activeBrush = null,
                        pressureCurve = pressureCurve,
                        previewAdjustment = null,
                        includeStrokePreview = false
                    )
                }
                cachedBelowKey = belowKey
            }

            // 2. ABOVE CACHE: solo válido si TODAS las capas visibles por encima son BlendMode.NORMAL sin recorte
            var canCacheAbove = activeGroupEnd < layers.size
            if (canCacheAbove) {
                for (k in activeGroupEnd until layers.size) {
                    val l = layers[k]
                    val f = l.parentFolderId?.let { foldersMap[it] }
                    val af = animFolderByLayerId[l.id]
                    val vis = l.visible && (f == null || f.visible) && (af == null || af.visible)
                    if (vis && (l.blendMode != BlendMode.NORMAL || l.clipToBelow || l.isClippingMask)) {
                        canCacheAbove = false
                        break
                    }
                }
            }

            var aboveBmp: Bitmap? = null
            var aboveCacheHit = false
            if (canCacheAbove) {
                val aboveKey = SandwichCacheKey(
                    docId = document.id,
                    width = destW,
                    height = destH,
                    bgColor = 0,
                    startIdx = activeGroupEnd,
                    endIdxExclusive = layers.size,
                    signatures = buildLayerSignatures(layers, activeGroupEnd, layers.size, foldersMap, animFolderByLayerId, layerContentVersions)
                )
                aboveBmp = cachedAboveBitmap
                aboveCacheHit = aboveKey == cachedAboveKey &&
                    aboveBmp != null && !aboveBmp.isRecycled &&
                    aboveBmp.width == destW && aboveBmp.height == destH
                if (!aboveCacheHit) {
                    aboveBmp = acquireCacheBitmap(aboveBmp, destW, destH)
                    cachedAboveBitmap = aboveBmp
                    aboveBmp.eraseColor(android.graphics.Color.TRANSPARENT)
                    renderRangeSequential(
                        layers = layers,
                        startIdx = activeGroupEnd,
                        endIdxExclusive = layers.size,
                        destBitmap = aboveBmp,
                        document = document,
                        foldersMap = foldersMap,
                        animFolderByLayerId = animFolderByLayerId,
                        isAnimation = false,
                        activeCelLayerIds = emptySet(),
                        activeStroke = null,
                        activeBrush = null,
                        pressureCurve = pressureCurve,
                        previewAdjustment = null,
                        includeStrokePreview = false
                    )
                    cachedAboveKey = aboveKey
                }
            }

            // 3. FAST REGION COMPOSITE (si hay rectángulo sucio + frame previo válido sin overlays encima)
            val validPrev = previousComposite != null &&
                !previousComposite.isRecycled &&
                previousComposite.width == destW &&
                previousComposite.height == destH &&
                belowCacheHit &&
                (!canCacheAbove || aboveCacheHit) &&
                dirtyRect != null &&
                textItems.isEmpty() &&
                mangaFrames.isEmpty() &&
                speechBalloons.isEmpty()

            if (validPrev && dirtyRect != null && previousComposite != null) {
                val clippedRegion = android.graphics.Rect(
                    dirtyRect.left.coerceIn(0, destW),
                    dirtyRect.top.coerceIn(0, destH),
                    dirtyRect.right.coerceIn(0, destW),
                    dirtyRect.bottom.coerceIn(0, destH)
                )
                if (clippedRegion.width() > 0 && clippedRegion.height() > 0) {
                    if (destBitmap !== previousComposite) {
                        canvas.drawBitmap(previousComposite, 0f, 0f, srcCopyPaint)
                    }
                    // Restaurar backdrop dentro de dirtyRect antes de refusionar el grupo activo
                    canvas.drawBitmap(belowBmp!!, clippedRegion, clippedRegion, srcCopyPaint)

                    renderRangeSequential(
                        layers = layers,
                        startIdx = activeGroupStart,
                        endIdxExclusive = activeGroupEnd,
                        destBitmap = destBitmap,
                        document = document,
                        foldersMap = foldersMap,
                        animFolderByLayerId = animFolderByLayerId,
                        isAnimation = false,
                        activeCelLayerIds = emptySet(),
                        activeStroke = activeStroke,
                        activeBrush = activeBrush,
                        pressureCurve = pressureCurve,
                        previewAdjustment = previewAdjustment,
                        includeStrokePreview = includeStrokePreview,
                        region = clippedRegion
                    )

                    if (canCacheAbove && aboveBmp != null) {
                        canvas.drawBitmap(aboveBmp, clippedRegion, clippedRegion, srcOverPaint)
                    } else if (activeGroupEnd < layers.size) {
                        renderRangeSequential(
                            layers = layers,
                            startIdx = activeGroupEnd,
                            endIdxExclusive = layers.size,
                            destBitmap = destBitmap,
                            document = document,
                            foldersMap = foldersMap,
                            animFolderByLayerId = animFolderByLayerId,
                            isAnimation = false,
                            activeCelLayerIds = emptySet(),
                            activeStroke = null,
                            activeBrush = null,
                            pressureCurve = pressureCurve,
                            previewAdjustment = null,
                            includeStrokePreview = false,
                            region = clippedRegion
                        )
                    }
                } else {
                    canvas.drawBitmap(previousComposite, 0f, 0f, srcCopyPaint)
                }
            } else {
                // Full-frame composite usando belowCache + grupo activo + aboveCache
                canvas.drawBitmap(belowBmp!!, 0f, 0f, srcCopyPaint)

                renderRangeSequential(
                    layers = layers,
                    startIdx = activeGroupStart,
                    endIdxExclusive = activeGroupEnd,
                    destBitmap = destBitmap,
                    document = document,
                    foldersMap = foldersMap,
                    animFolderByLayerId = animFolderByLayerId,
                    isAnimation = false,
                    activeCelLayerIds = emptySet(),
                    activeStroke = activeStroke,
                    activeBrush = activeBrush,
                    pressureCurve = pressureCurve,
                    previewAdjustment = previewAdjustment,
                    includeStrokePreview = includeStrokePreview
                )

                if (canCacheAbove && aboveBmp != null) {
                    canvas.drawBitmap(aboveBmp, 0f, 0f, srcOverPaint)
                } else if (activeGroupEnd < layers.size) {
                    renderRangeSequential(
                        layers = layers,
                        startIdx = activeGroupEnd,
                        endIdxExclusive = layers.size,
                        destBitmap = destBitmap,
                        document = document,
                        foldersMap = foldersMap,
                        animFolderByLayerId = animFolderByLayerId,
                        isAnimation = false,
                        activeCelLayerIds = emptySet(),
                        activeStroke = null,
                        activeBrush = null,
                        pressureCurve = pressureCurve,
                        previewAdjustment = null,
                        includeStrokePreview = false
                    )
                }
            }
        }

        // Draw overlay text layers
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

        // Draw Comic / Manga Frame Borders
        if (mangaFrames.isNotEmpty()) {
            val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
            }
            for (frame in mangaFrames) {
                framePaint.color = frame.borderColor.toArgb()
                framePaint.strokeWidth = frame.borderWidth
                if (frame.polygonPoints.size >= 3) {
                    val framePath = android.graphics.Path()
                    framePath.moveTo(frame.polygonPoints[0].x, frame.polygonPoints[0].y)
                    for (k in 1 until frame.polygonPoints.size) {
                        framePath.lineTo(frame.polygonPoints[k].x, frame.polygonPoints[k].y)
                    }
                    framePath.close()
                    canvas.drawPath(framePath, framePaint)
                }
            }
        }

        // Draw Speech Balloons
        for (balloon in speechBalloons) {
            com.example.manga.MangaFrameEngine.drawSpeechBalloon(canvas, balloon)
        }
    }

    private fun renderLayerToComposite(
        destBitmap: Bitmap,
        layer: Layer,
        folderOpacity: Float,
        document: Document,
        activeStroke: List<StrokePoint>?,
        activeBrush: BrushPreset?,
        pressureCurve: Float,
        previewAdjustment: Adjustment?,
        clipBaseBitmap: Bitmap?,
        includeStrokePreview: Boolean = false,
        region: android.graphics.Rect? = null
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
            clipBaseBitmap = clipBaseBitmap,
            region = region
        )

        // Vista previa opcional solo cuando se solicita explícitamente (evita doble dibujo sobre CanvasViewport)
        if (includeStrokePreview && layer.id == document.activeLayerId && strokeRenderer.isActive) {
            strokeRenderer.drawPreview(Canvas(destBitmap))
        }
    }

    // ============================================================
    // 🖌️ PRO STROKE COMMIT (STROKERENDERER)
    // ============================================================

    fun commitStrokeToLayer(
        layer: Layer,
        docWidth: Int,
        docHeight: Int,
        points: List<StrokePoint>,
        brush: BrushPreset,
        pressureCurve: Float,
        selectionPoints: List<com.example.model.PointF>? = null
    ) {
        if (points.isEmpty()) return
        val editingMask = layer.isMaskActive && layer.maskBitmap != null
        val targetBmp = if (editingMask) {
            layer.maskBitmap!!
        } else {
            ensureLayerBitmap(layer, docWidth, docHeight)
        }
        val selectionPath = selectionPoints?.takeIf { it.size >= 3 }?.let { createPathFromPoints(it) }
        strokeRenderer.begin(
            layer = targetBmp,
            preset = brush,
            pressureCurve = pressureCurve,
            smoothing = brush.smoothing,
            alphaLocked = if (editingMask) false else layer.alphaLocked,
            selectionPath = selectionPath
        )
        for (p in points) {
            strokeRenderer.addPoint(p.x, p.y, p.pressure, p.tiltX)
        }
        strokeRenderer.end()
    }

    // ============================================================
    // 🎨 PRO SMUDGE / BLUR ENGINE (DIFUMINADOR REALISTA)
    // ============================================================

    fun applySmudgeStrokeToLayer(
        layer: Layer,
        docWidth: Int,
        docHeight: Int,
        points: List<StrokePoint>,
        brush: BrushPreset,
        pressureCurve: Float = 1.0f,
        selectionPoints: List<com.example.model.PointF>? = null,
        initialCarriedColor: Int? = null
    ): Int? {
        if (points.isEmpty()) return initialCarriedColor
        val bmp = ensureLayerBitmap(layer, docWidth, docHeight)
        val canvas = Canvas(bmp)

        val hasClip = selectionPoints != null && selectionPoints.size >= 3
        if (hasClip) {
            canvas.save()
            canvas.clipPath(createPathFromPoints(selectionPoints!!))
        }

        val smoothedPoints = if (brush.smoothing > 0.05f && points.size >= 3) {
            brushEngine.smoothStrokePoints(points, brush.smoothing)
        } else points

        val flowFactor = (brush.flow * brush.opacity).coerceIn(0.1f, 1.0f)
        val hardness = brush.hardness.coerceIn(0.05f, 0.95f)

        var pickedColor: Int? = initialCarriedColor
        var prevX = smoothedPoints.first().x
        var prevY = smoothedPoints.first().y
        val smearPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
            style = Paint.Style.FILL
            if (layer.alphaLocked) {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
            }
        }
        var sampleBuffer = IntArray(256)

        for (i in 0 until smoothedPoints.size) {
            val pt = smoothedPoints[i]
            val pressure = if (brush.pressureSensitivity > 0f) pt.pressure.pow(pressureCurve) else 1f
            val radius = ((brush.size * pressure) / 2f).coerceIn(2f, 200f)

            val px = pt.x.toInt().coerceIn(0, docWidth - 1)
            val py = pt.y.toInt().coerceIn(0, docHeight - 1)

            // 1. Sample neighborhood color in a single batch getPixels read
            val sampleRadius = (radius * 0.4f).toInt().coerceIn(1, 32)
            val left = (px - sampleRadius).coerceIn(0, docWidth - 1)
            val top = (py - sampleRadius).coerceIn(0, docHeight - 1)
            val right = (px + sampleRadius).coerceIn(left, docWidth - 1)
            val bottom = (py + sampleRadius).coerceIn(top, docHeight - 1)
            val boxW = right - left + 1
            val boxH = bottom - top + 1
            if (boxW * boxH > sampleBuffer.size) {
                sampleBuffer = IntArray(boxW * boxH)
            }
            bmp.getPixels(sampleBuffer, 0, boxW, left, top, boxW, boxH)

            val step = max(1, sampleRadius / 2)
            var sumA = 0
            var sumR = 0
            var sumG = 0
            var sumB = 0
            var validSamples = 0
            var sy = 0
            while (sy < boxH) {
                val rowOff = sy * boxW
                var sx = 0
                while (sx < boxW) {
                    val pixel = sampleBuffer[rowOff + sx]
                    val a = android.graphics.Color.alpha(pixel)
                    if (a > 10) {
                        sumA += a
                        sumR += android.graphics.Color.red(pixel)
                        sumG += android.graphics.Color.green(pixel)
                        sumB += android.graphics.Color.blue(pixel)
                        validSamples++
                    }
                    sx += step
                }
                sy += step
            }

            val localColor = if (validSamples > 0) {
                android.graphics.Color.argb(
                    sumA / validSamples,
                    sumR / validSamples,
                    sumG / validSamples,
                    sumB / validSamples
                )
            } else null

            // 2. Blend picked color with previous carried color along the stroke
            pickedColor = when {
                pickedColor == null -> localColor
                localColor == null -> pickedColor
                else -> {
                    val blendAlpha = (flowFactor * 0.4f).coerceIn(0.05f, 0.9f)
                    val cr = (android.graphics.Color.red(pickedColor) * (1f - blendAlpha) + android.graphics.Color.red(localColor) * blendAlpha).toInt()
                    val cg = (android.graphics.Color.green(pickedColor) * (1f - blendAlpha) + android.graphics.Color.green(localColor) * blendAlpha).toInt()
                    val cb = (android.graphics.Color.blue(pickedColor) * (1f - blendAlpha) + android.graphics.Color.blue(localColor) * blendAlpha).toInt()
                    val ca = (android.graphics.Color.alpha(pickedColor) * (1f - blendAlpha) + android.graphics.Color.alpha(localColor) * blendAlpha).toInt()
                    android.graphics.Color.argb(ca, cr, cg, cb)
                }
            }

            // 3. Paint the smudged blend to the destination canvas
            if (pickedColor != null) {
                smearPaint.color = pickedColor
                smearPaint.alpha = ((android.graphics.Color.alpha(pickedColor) / 255f) * flowFactor * 255).toInt().coerceIn(10, 255)
                smearPaint.maskFilter = if (hardness < 0.75f) {
                    val blur = ((0.75f - hardness) * radius * 0.7f).coerceAtLeast(1f)
                    BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
                } else null

                val dist = hypot((pt.x - prevX).toDouble(), (pt.y - prevY).toDouble()).toFloat()
                val stepCount = (dist / (radius * 0.25f)).toInt().coerceIn(1, 15)
                for (s in 1..stepCount) {
                    val ix = prevX + (pt.x - prevX) * (s.toFloat() / stepCount)
                    val iy = prevY + (pt.y - prevY) * (s.toFloat() / stepCount)
                    canvas.drawCircle(ix, iy, radius, smearPaint)
                }
            }

            prevX = pt.x
            prevY = pt.y
        }

        if (hasClip) canvas.restore()
        return pickedColor
    }

    fun drawShapeOnLayer(
        layer: Layer,
        docWidth: Int,
        docHeight: Int,
        shapeType: ShapeType,
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        brush: BrushPreset,
        isFilled: Boolean = false,
        style: com.example.model.ShapeStyle = com.example.model.ShapeStyle.BRUSH,
        square: Boolean = false
    ) {
        val bmp = ensureLayerBitmap(layer, docWidth, docHeight)
        ShapeRendererV2.draw(
            layer = bmp,
            renderer = strokeRenderer,
            type = shapeType,
            startX = startX,
            startY = startY,
            endX = endX,
            endY = endY,
            brush = brush,
            filled = isFilled,
            style = style,
            square = square
        )
    }

    fun executeFloodFill(
        layer: Layer,
        docWidth: Int,
        docHeight: Int,
        startX: Int,
        startY: Int,
        fillColor: Color,
        tolerance: Float = 32f,
        areaScaling: Int = 1,
        sampleBitmap: Bitmap? = null
    ) {
        val targetLayerBmp = ensureLayerBitmap(layer, docWidth, docHeight)
        val w = targetLayerBmp.width
        val h = targetLayerBmp.height
        if (startX !in 0 until w || startY !in 0 until h) return

        val sourceBmp = sampleBitmap ?: targetLayerBmp
        val targetColor = sourceBmp.getPixel(startX, startY)
        val replacementColor = fillColor.toArgb()

        val srcPixels = IntArray(w * h)
        sourceBmp.getPixels(srcPixels, 0, w, 0, 0, w, h)

        val dstPixels = if (sourceBmp == targetLayerBmp) srcPixels else {
            val arr = IntArray(w * h)
            targetLayerBmp.getPixels(arr, 0, w, 0, 0, w, h)
            arr
        }

        val tr = android.graphics.Color.red(targetColor)
        val tg = android.graphics.Color.green(targetColor)
        val tb = android.graphics.Color.blue(targetColor)
        val ta = android.graphics.Color.alpha(targetColor)

        val tolSq = (tolerance * tolerance).toInt()

        fun matches(pixel: Int): Boolean {
            val r = android.graphics.Color.red(pixel) - tr
            val g = android.graphics.Color.green(pixel) - tg
            val b = android.graphics.Color.blue(pixel) - tb
            val a = android.graphics.Color.alpha(pixel) - ta
            return (r * r + g * g + b * b + a * a) <= tolSq * 4
        }

        val visited = BooleanArray(w * h)
        val filledMask = if (areaScaling > 0) BooleanArray(w * h) else null

        // Primitive int array stack for scanline fill (x, y) packed into 64-bit long or 2 ints
        var stackCap = 4096
        var stackX = IntArray(stackCap)
        var stackY = IntArray(stackCap)
        var stackSize = 0

        fun push(x: Int, y: Int) {
            if (stackSize >= stackCap) {
                stackCap *= 2
                stackX = stackX.copyOf(stackCap)
                stackY = stackY.copyOf(stackCap)
            }
            stackX[stackSize] = x
            stackY[stackSize] = y
            stackSize++
        }

        push(startX, startY)
        visited[startY * w + startX] = true

        while (stackSize > 0) {
            stackSize--
            val cx = stackX[stackSize]
            val cy = stackY[stackSize]

            // Scan left
            var left = cx
            while (left > 0) {
                val nextIdx = cy * w + (left - 1)
                if (visited[nextIdx] || !matches(srcPixels[nextIdx])) break
                left--
                visited[nextIdx] = true
            }

            // Scan right
            var right = cx
            while (right < w - 1) {
                val nextIdx = cy * w + (right + 1)
                if (visited[nextIdx] || !matches(srcPixels[nextIdx])) break
                right++
                visited[nextIdx] = true
            }

            // Fill line
            val rowOffset = cy * w
            for (x in left..right) {
                val idx = rowOffset + x
                dstPixels[idx] = replacementColor
                if (filledMask != null) filledMask[idx] = true
            }

            // Check scanlines above and below
            for (dy in intArrayOf(-1, 1)) {
                val ny = cy + dy
                if (ny in 0 until h) {
                    val nRow = ny * w
                    var inSpan = false
                    for (x in left..right) {
                        val nIdx = nRow + x
                        if (!visited[nIdx] && matches(srcPixels[nIdx])) {
                            if (!inSpan) {
                                visited[nIdx] = true
                                push(x, ny)
                                inSpan = true
                            }
                        } else {
                            inSpan = false
                        }
                    }
                }
            }
        }

        // Area scaling (Dilation rápida por anillos de frontera)
        if (filledMask != null && areaScaling > 0) {
            val expandDist = areaScaling.coerceIn(1, 8)
            val total = w * h
            var frontier = IntArray(4096)
            var frontierCount = 0

            for (y in 0 until h) {
                val rowOff = y * w
                for (x in 0 until w) {
                    val idx = rowOff + x
                    if (!filledMask[idx]) continue
                    val isEdge = (x > 0 && !filledMask[idx - 1]) ||
                        (x < w - 1 && !filledMask[idx + 1]) ||
                        (y > 0 && !filledMask[idx - w]) ||
                        (y < h - 1 && !filledMask[idx + w])
                    if (isEdge) {
                        if (frontierCount >= frontier.size) frontier = frontier.copyOf(frontier.size * 2)
                        frontier[frontierCount++] = idx
                    }
                }
            }

            var nextFrontier = IntArray(frontier.size.coerceAtLeast(1024))
            for (step in 1..expandDist) {
                var nextCount = 0
                for (k in 0 until frontierCount) {
                    val idx = frontier[k]
                    val x = idx % w
                    val y = idx / w
                    if (x > 0) {
                        val n = idx - 1
                        if (!filledMask[n] && n in 0 until total) {
                            filledMask[n] = true
                            dstPixels[n] = replacementColor
                            if (nextCount >= nextFrontier.size) nextFrontier = nextFrontier.copyOf(nextFrontier.size * 2)
                            nextFrontier[nextCount++] = n
                        }
                    }
                    if (x < w - 1) {
                        val n = idx + 1
                        if (!filledMask[n]) {
                            filledMask[n] = true
                            dstPixels[n] = replacementColor
                            if (nextCount >= nextFrontier.size) nextFrontier = nextFrontier.copyOf(nextFrontier.size * 2)
                            nextFrontier[nextCount++] = n
                        }
                    }
                    if (y > 0) {
                        val n = idx - w
                        if (!filledMask[n]) {
                            filledMask[n] = true
                            dstPixels[n] = replacementColor
                            if (nextCount >= nextFrontier.size) nextFrontier = nextFrontier.copyOf(nextFrontier.size * 2)
                            nextFrontier[nextCount++] = n
                        }
                    }
                    if (y < h - 1) {
                        val n = idx + w
                        if (!filledMask[n]) {
                            filledMask[n] = true
                            dstPixels[n] = replacementColor
                            if (nextCount >= nextFrontier.size) nextFrontier = nextFrontier.copyOf(nextFrontier.size * 2)
                            nextFrontier[nextCount++] = n
                        }
                    }
                }
                if (nextCount == 0) break
                frontier = nextFrontier.also { nextFrontier = frontier }
                frontierCount = nextCount
            }
        }

        targetLayerBmp.setPixels(dstPixels, 0, w, 0, 0, w, h)
    }

    fun executeGradientFill(
        layer: Layer,
        docWidth: Int,
        docHeight: Int,
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        fillSettings: FillSettings
    ) {
        val bmp = ensureLayerBitmap(layer, docWidth, docHeight)
        val canvas = Canvas(bmp)

        val shader = when (fillSettings.mode) {
            FillMode.RADIAL_GRADIENT -> {
                val radius = sqrt(((x2 - x1).pow(2) + (y2 - y1).pow(2)).toDouble()).toFloat().coerceAtLeast(10f)
                RadialGradient(
                    x1, y1, radius,
                    fillSettings.color1.toArgb(),
                    fillSettings.color2.toArgb(),
                    Shader.TileMode.CLAMP
                )
            }
            else -> {
                LinearGradient(
                    x1, y1, x2, y2,
                    fillSettings.color1.toArgb(),
                    fillSettings.color2.toArgb(),
                    Shader.TileMode.CLAMP
                )
            }
        }

        fillPaint.reset()
        fillPaint.isAntiAlias = true
        fillPaint.shader = shader
        fillPaint.alpha = (fillSettings.alpha * 255).toInt()
        canvas.drawRect(0f, 0f, docWidth.toFloat(), docHeight.toFloat(), fillPaint)
    }

    fun sampleColorAt(compositeBitmap: Bitmap, x: Int, y: Int): Color {
        if (x !in 0 until compositeBitmap.width || y !in 0 until compositeBitmap.height) {
            return Color.Black
        }
        val pixel = compositeBitmap.getPixel(x, y)
        return Color(pixel)
    }

    fun applyAdjustmentToLayer(layer: Layer, adjustment: Adjustment) {
        val bmp = layer.bitmap ?: return
        val copy = createLayerBitmap(bmp.width, bmp.height)
        val canvas = Canvas(copy)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        applyAdjustmentToPaint(paint, adjustment)
        canvas.drawBitmap(bmp, 0f, 0f, paint)
        layer.bitmap = copy
    }

    fun applyAdjustmentToBitmap(bitmap: Bitmap, adjustment: Adjustment) {
        val pool = com.example.brushengine.veyra.cache.VeyraBitmapPool.defaultInstance
        val tempBmp = pool.acquire(bitmap.width, bitmap.height, bitmap.config ?: Bitmap.Config.ARGB_8888)
        Canvas(tempBmp).drawBitmap(bitmap, 0f, 0f, srcCopyPaint)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        applyAdjustmentToPaint(paint, adjustment)
        canvas.drawColor(android.graphics.Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
        canvas.drawBitmap(tempBmp, 0f, 0f, paint)
        pool.release(tempBmp)
    }

    private fun applyAdjustmentToPaint(paint: Paint, adjustment: Adjustment) {
        val cm = ColorMatrix()
        when (adjustment.type) {
            AdjustmentType.BRIGHTNESS -> {
                val b = adjustment.value
                val matrix = floatArrayOf(
                    1f, 0f, 0f, 0f, b,
                    0f, 1f, 0f, 0f, b,
                    0f, 0f, 1f, 0f, b,
                    0f, 0f, 0f, 1f, 0f
                )
                cm.set(matrix)
            }
            AdjustmentType.CONTRAST -> {
                val c = adjustment.value
                val translate = (1f - c) * 128f
                val matrix = floatArrayOf(
                    c, 0f, 0f, 0f, translate,
                    0f, c, 0f, 0f, translate,
                    0f, 0f, c, 0f, translate,
                    0f, 0f, 0f, 1f, 0f
                )
                cm.set(matrix)
            }
            AdjustmentType.SATURATION -> {
                cm.setSaturation(adjustment.value)
            }
            AdjustmentType.HUE -> {
                val angle = adjustment.value
                val rad = Math.toRadians(angle.toDouble())
                val cosVal = cos(rad).toFloat()
                val sinVal = sin(rad).toFloat()
                val lumR = 0.213f
                val lumG = 0.715f
                val lumB = 0.072f
                val matrix = floatArrayOf(
                    lumR + cosVal * (1 - lumR) + sinVal * (-lumR), lumG + cosVal * (-lumG) + sinVal * (-lumG), lumB + cosVal * (-lumB) + sinVal * (1 - lumB), 0f, 0f,
                    lumR + cosVal * (-lumR) + sinVal * (0.143f), lumG + cosVal * (1 - lumG) + sinVal * (0.140f), lumB + cosVal * (-lumB) + sinVal * (-0.283f), 0f, 0f,
                    lumR + cosVal * (-lumR) + sinVal * (-(1 - lumR)), lumG + cosVal * (-lumG) + sinVal * (lumG), lumB + cosVal * (1 - lumB) + sinVal * (lumB), 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
                cm.set(matrix)
            }
            AdjustmentType.INVERT -> {
                if (adjustment.value > 0.5f) {
                    val matrix = floatArrayOf(
                        -1f, 0f, 0f, 0f, 255f,
                        0f, -1f, 0f, 0f, 255f,
                        0f, 0f, -1f, 0f, 255f,
                        0f, 0f, 0f, 1f, 0f
                    )
                    cm.set(matrix)
                }
            }
            AdjustmentType.GRAYSCALE -> {
                if (adjustment.value > 0.5f) {
                    cm.setSaturation(0f)
                }
            }
            AdjustmentType.SEPIA -> {
                if (adjustment.value > 0.5f) {
                    val matrix = floatArrayOf(
                        0.393f, 0.769f, 0.189f, 0f, 0f,
                        0.349f, 0.686f, 0.168f, 0f, 0f,
                        0.272f, 0.534f, 0.131f, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f
                    )
                    cm.set(matrix)
                }
            }
            AdjustmentType.BLUR -> {
                if (adjustment.value > 0.5f) {
                    paint.maskFilter = BlurMaskFilter(adjustment.value, BlurMaskFilter.Blur.NORMAL)
                }
            }
            else -> {}
        }
        paint.colorFilter = ColorMatrixColorFilter(cm)
    }

    private fun getXfermodeForBlendMode(mode: BlendMode): PorterDuffXfermode? {
        return when (mode) {
            BlendMode.NORMAL -> null
            BlendMode.MULTIPLY -> PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
            BlendMode.SCREEN -> PorterDuffXfermode(PorterDuff.Mode.SCREEN)
            BlendMode.OVERLAY -> PorterDuffXfermode(PorterDuff.Mode.OVERLAY)
            BlendMode.DARKEN -> PorterDuffXfermode(PorterDuff.Mode.DARKEN)
            BlendMode.LIGHTEN -> PorterDuffXfermode(PorterDuff.Mode.LIGHTEN)
            BlendMode.ADD -> PorterDuffXfermode(PorterDuff.Mode.ADD)
            BlendMode.COLOR_DODGE -> PorterDuffXfermode(PorterDuff.Mode.LIGHTEN)
            BlendMode.COLOR_BURN -> PorterDuffXfermode(PorterDuff.Mode.DARKEN)
            BlendMode.LINEAR_BURN -> PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
            BlendMode.SOFT_LIGHT -> PorterDuffXfermode(PorterDuff.Mode.OVERLAY)
            BlendMode.HARD_LIGHT -> PorterDuffXfermode(PorterDuff.Mode.OVERLAY)
            BlendMode.DIFFERENCE -> null
            BlendMode.EXCLUSION -> null
            BlendMode.SUBTRACT -> null
            BlendMode.HUE -> null
            BlendMode.SATURATION -> null
            BlendMode.COLOR -> null
            BlendMode.LUMINOSITY -> null
            BlendMode.ERASE -> PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
        }
    }

    // ============================================================
    // 🪄 MAGIC WAND SELECTION ALGORITHM
    // ============================================================

    fun findMagicWandSelection(
        layer: Layer,
        docWidth: Int,
        docHeight: Int,
        startX: Int,
        startY: Int,
        tolerance: Float = 32f,
        sampleAllLayersBitmap: Bitmap? = null
    ): List<com.example.model.PointF> {
        val bmp = sampleAllLayersBitmap ?: ensureLayerBitmap(layer, docWidth, docHeight)
        val w = bmp.width
        val h = bmp.height
        if (startX !in 0 until w || startY !in 0 until h) return emptyList()

        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)
        val targetColor = pixels[startY * w + startX]
        val targetA = android.graphics.Color.alpha(targetColor)
        val targetR = android.graphics.Color.red(targetColor)
        val targetG = android.graphics.Color.green(targetColor)
        val targetB = android.graphics.Color.blue(targetColor)

        val visited = BooleanArray(w * h)
        val inSelection = BooleanArray(w * h)
        var queue = IntArray(8192)
        var head = 0
        var tail = 0
        val startIdx = startY * w + startX
        queue[tail++] = startIdx
        visited[startIdx] = true
        inSelection[startIdx] = true

        val tolSq = (tolerance * 1.5f).pow(2)
        var count = 0
        val maxPoints = 80000
        val checkLineArtTarget = targetR > 60 || targetG > 60 || targetB > 60 || targetA < 50

        fun tryVisit(idx: Int) {
            if (visited[idx]) return
            visited[idx] = true
            val pixel = pixels[idx]
            val a = android.graphics.Color.alpha(pixel)
            val r = android.graphics.Color.red(pixel)
            val g = android.graphics.Color.green(pixel)
            val b = android.graphics.Color.blue(pixel)

            val isLineBorder = (a > 180 && r < 40 && g < 40 && b < 40) && checkLineArtTarget
            val dr = (r - targetR).toFloat()
            val dg = (g - targetG).toFloat()
            val db = (b - targetB).toFloat()
            val da = (a - targetA).toFloat()
            val diff = dr * dr + dg * dg + db * db + da * da

            if (!isLineBorder && diff <= tolSq) {
                inSelection[idx] = true
                if (tail >= queue.size) queue = queue.copyOf(queue.size * 2)
                queue[tail++] = idx
            }
        }

        while (head < tail && count < maxPoints) {
            val idx = queue[head++]
            count++
            val x = idx % w
            val y = idx / w
            if (x < w - 1) tryVisit(idx + 1)
            if (x > 0) tryVisit(idx - 1)
            if (y < h - 1) tryVisit(idx + w)
            if (y > 0) tryVisit(idx - w)
        }

        // Extract sequential boundary contour points using Moore-Neighbor perimeter tracing
        var startEdgeX = -1
        var startEdgeY = -1
        findStart@ for (y in 0 until h) {
            for (x in 0 until w) {
                if (inSelection[y * w + x]) {
                    startEdgeX = x
                    startEdgeY = y
                    break@findStart
                }
            }
        }

        val boundaryPoints = mutableListOf<com.example.model.PointF>()
        if (startEdgeX != -1 && startEdgeY != -1) {
            // 8-neighbor directional offsets (Clockwise: N, NE, E, SE, S, SW, W, NW)
            val dx = intArrayOf(0, 1, 1, 1, 0, -1, -1, -1)
            val dy = intArrayOf(-1, -1, 0, 1, 1, 1, 0, -1)

            var currX = startEdgeX
            var currY = startEdgeY
            var dir = 0 // entering from North
            val maxBoundarySteps = 12000
            var steps = 0

            boundaryPoints.add(com.example.model.PointF(currX.toFloat(), currY.toFloat()))

            do {
                var foundNext = false
                // Check 8 neighbors in clockwise order starting from (dir + 5) % 8
                val startCheckDir = (dir + 5) % 8
                for (i in 0 until 8) {
                    val checkDir = (startCheckDir + i) % 8
                    val nx = currX + dx[checkDir]
                    val ny = currY + dy[checkDir]
                    if (nx in 0 until w && ny in 0 until h && inSelection[ny * w + nx]) {
                        currX = nx
                        currY = ny
                        dir = checkDir
                        foundNext = true
                        boundaryPoints.add(com.example.model.PointF(currX.toFloat(), currY.toFloat()))
                        break
                    }
                }
                steps++
                if (!foundNext) break
            } while (!(currX == startEdgeX && currY == startEdgeY) && steps < maxBoundarySteps)
        }

        // Subsample boundary points if too dense for smooth performance
        val finalPoints = if (boundaryPoints.size > 200) {
            val step = max(1, boundaryPoints.size / 150)
            boundaryPoints.filterIndexed { index, _ -> index % step == 0 }
        } else {
            boundaryPoints
        }

        return if (finalPoints.size >= 3) finalPoints else {
            // Fallback to bounding box corners if point count is small
            var minX = Float.MAX_VALUE
            var minY = Float.MAX_VALUE
            var maxX = Float.MIN_VALUE
            var maxY = Float.MIN_VALUE
            for (y in 0 until h) {
                for (x in 0 until w) {
                    if (inSelection[y * w + x]) {
                        if (x < minX) minX = x.toFloat()
                        if (y < minY) minY = y.toFloat()
                        if (x > maxX) maxX = x.toFloat()
                        if (y > maxY) maxY = y.toFloat()
                    }
                }
            }
            if (minX <= maxX && minY <= maxY) {
                listOf(
                    com.example.model.PointF(minX, minY),
                    com.example.model.PointF(maxX, minY),
                    com.example.model.PointF(maxX, maxY),
                    com.example.model.PointF(minX, maxY)
                )
            } else emptyList()
        }
    }

    // ============================================================
    // 📐 PERSPECTIVE & FREE TRANSFORM 4-CORNER WARP
    // ============================================================

    fun applyPerspectiveWarp(
        layer: Layer,
        docWidth: Int,
        docHeight: Int,
        srcQuad: com.example.model.PerspectiveQuad,
        dstQuad: com.example.model.PerspectiveQuad
    ) {
        val srcBmp = ensureLayerBitmap(layer, docWidth, docHeight)
        val dstBmp = createLayerBitmap(docWidth, docHeight)

        val srcPoints = floatArrayOf(
            srcQuad.tl.x, srcQuad.tl.y,
            srcQuad.tr.x, srcQuad.tr.y,
            srcQuad.br.x, srcQuad.br.y,
            srcQuad.bl.x, srcQuad.bl.y
        )

        val dstPoints = floatArrayOf(
            dstQuad.tl.x, dstQuad.tl.y,
            dstQuad.tr.x, dstQuad.tr.y,
            dstQuad.br.x, dstQuad.br.y,
            dstQuad.bl.x, dstQuad.bl.y
        )

        val matrix = android.graphics.Matrix()
        val success = matrix.setPolyToPoly(srcPoints, 0, dstPoints, 0, 4)

        if (success) {
            val canvas = Canvas(dstBmp)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
            canvas.drawBitmap(srcBmp, matrix, paint)
            layer.bitmap = dstBmp
            if (srcBmp !== dstBmp) {
                com.example.brushengine.veyra.cache.VeyraBitmapPool.defaultInstance.release(srcBmp)
            }
        } else if (dstBmp !== srcBmp) {
            com.example.brushengine.veyra.cache.VeyraBitmapPool.defaultInstance.release(dstBmp)
        }
    }

    // ============================================================
    // ✂️ SELECTION OPERATIONS (FILL, CLEAR, CUT)
    // ============================================================

    fun createPathFromPoints(points: List<com.example.model.PointF>): Path {
        val path = Path()
        if (points.isEmpty()) return path
        path.moveTo(points.first().x, points.first().y)
        for (i in 1 until points.size) {
            path.lineTo(points[i].x, points[i].y)
        }
        path.close()
        return path
    }

    fun fillSelectionOnLayer(
        layer: Layer,
        docWidth: Int,
        docHeight: Int,
        points: List<com.example.model.PointF>,
        color: Color
    ) {
        if (points.size < 3) return
        val bmp = ensureLayerBitmap(layer, docWidth, docHeight)
        val canvas = Canvas(bmp)
        val path = createPathFromPoints(points)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color.toArgb()
            style = Paint.Style.FILL
            if (layer.alphaLocked) xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
        }
        canvas.drawPath(path, paint)
    }

    fun clearSelectionOnLayer(
        layer: Layer,
        docWidth: Int,
        docHeight: Int,
        points: List<com.example.model.PointF>
    ) {
        if (points.size < 3) return
        val bmp = ensureLayerBitmap(layer, docWidth, docHeight)
        val canvas = Canvas(bmp)
        val path = createPathFromPoints(points)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
            style = Paint.Style.FILL
        }
        canvas.drawPath(path, paint)
    }

    fun copySelectionBitmap(
        layer: Layer,
        docWidth: Int,
        docHeight: Int,
        points: List<com.example.model.PointF>
    ): Bitmap? {
        if (points.size < 3) return null
        val srcBmp = layer.bitmap ?: return null
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = Float.MIN_VALUE
        var maxY = Float.MIN_VALUE
        for (p in points) {
            if (p.x < minX) minX = p.x
            if (p.y < minY) minY = p.y
            if (p.x > maxX) maxX = p.x
            if (p.y > maxY) maxY = p.y
        }
        val w = (maxX - minX).toInt().coerceIn(1, docWidth)
        val h = (maxY - minY).toInt().coerceIn(1, docHeight)
        val cropped = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(cropped)

        val path = Path()
        path.moveTo(points[0].x - minX, points[0].y - minY)
        for (i in 1 until points.size) {
            path.lineTo(points[i].x - minX, points[i].y - minY)
        }
        path.close()

        canvas.clipPath(path)
        canvas.drawBitmap(srcBmp, -minX, -minY, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        return cropped
    }

    fun cutSelectionBitmap(
        layer: Layer,
        docWidth: Int,
        docHeight: Int,
        points: List<com.example.model.PointF>
    ): Bitmap? {
        val copied = copySelectionBitmap(layer, docWidth, docHeight, points) ?: return null
        clearSelectionOnLayer(layer, docWidth, docHeight, points)
        return copied
    }

    fun flipSelectionOnLayer(
        layer: Layer,
        docWidth: Int,
        docHeight: Int,
        points: List<com.example.model.PointF>,
        horizontal: Boolean
    ) {
        if (points.size < 3) return
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = Float.MIN_VALUE
        var maxY = Float.MIN_VALUE
        for (p in points) {
            if (p.x < minX) minX = p.x
            if (p.y < minY) minY = p.y
            if (p.x > maxX) maxX = p.x
            if (p.y > maxY) maxY = p.y
        }
        val cropped = copySelectionBitmap(layer, docWidth, docHeight, points) ?: return
        clearSelectionOnLayer(layer, docWidth, docHeight, points)

        val matrix = android.graphics.Matrix()
        if (horizontal) {
            matrix.preScale(-1f, 1f, cropped.width / 2f, cropped.height / 2f)
        } else {
            matrix.preScale(1f, -1f, cropped.width / 2f, cropped.height / 2f)
        }
        matrix.postTranslate(minX, minY)

        val layerBmp = ensureLayerBitmap(layer, docWidth, docHeight)
        val canvas = Canvas(layerBmp)
        canvas.drawBitmap(cropped, matrix, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        cropped.recycle()
    }

    fun pasteBitmapToLayer(
        layer: Layer,
        docWidth: Int,
        docHeight: Int,
        bitmap: Bitmap,
        x: Float,
        y: Float
    ) {
        val layerBmp = ensureLayerBitmap(layer, docWidth, docHeight)
        val canvas = Canvas(layerBmp)
        canvas.drawBitmap(bitmap, x, y, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    }

    // ============================================================
    // 🌸 MANGA SCREENTONES ENGINE (CLIP STUDIO STYLE)
    // ============================================================

    fun generateMangaToneBitmap(
        width: Int,
        height: Int,
        config: com.example.model.MangaToneConfig
    ): Bitmap {
        val bmp = Bitmap.createBitmap(max(1, width), max(1, height), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = config.color.toArgb()
            style = Paint.Style.FILL
        }

        val lpi = config.frequencyLpi.coerceIn(10f, 120f)
        val gridSpacing = (width.toFloat() / lpi * 1.5f).coerceIn(6f, 80f)
        val angleRad = Math.toRadians(config.angle.toDouble())
        val cosA = cos(angleRad).toFloat()
        val sinA = sin(angleRad).toFloat()

        when (config.type) {
            com.example.model.MangaToneType.DOT_HALFTONE -> {
                val density = config.density.coerceIn(0.02f, 0.98f)
                val targetRadius = (gridSpacing / 2f) * sqrt(density)
                renderHalftoneGrid(canvas, width, height, gridSpacing, cosA, sinA, config.dotShape, targetRadius, paint, isGradient = false)
            }

            com.example.model.MangaToneType.GRADIENT_TONE -> {
                renderHalftoneGrid(canvas, width, height, gridSpacing, cosA, sinA, config.dotShape, maxRadius = gridSpacing * 0.65f, paint = paint, isGradient = true)
            }

            com.example.model.MangaToneType.LINE_HATCH -> {
                val strokeW = (gridSpacing * config.density).coerceAtLeast(1f)
                paint.strokeWidth = strokeW
                paint.style = Paint.Style.STROKE
                val diag = hypot(width.toDouble(), height.toDouble()).toFloat()
                val steps = (diag / gridSpacing).toInt() + 10
                canvas.save()
                canvas.translate(width / 2f, height / 2f)
                canvas.rotate(config.angle)
                for (step in -steps..steps) {
                    val y = step * gridSpacing
                    canvas.drawLine(-diag, y, diag, y, paint)
                }
                canvas.restore()
            }

            com.example.model.MangaToneType.CROSS_HATCH -> {
                val strokeW = (gridSpacing * config.density * 0.7f).coerceAtLeast(1f)
                paint.strokeWidth = strokeW
                paint.style = Paint.Style.STROKE
                val diag = hypot(width.toDouble(), height.toDouble()).toFloat()
                val steps = (diag / gridSpacing).toInt() + 10
                canvas.save()
                canvas.translate(width / 2f, height / 2f)
                canvas.rotate(config.angle)
                for (step in -steps..steps) {
                    val y = step * gridSpacing
                    canvas.drawLine(-diag, y, diag, y, paint)
                    canvas.drawLine(y, -diag, y, diag, paint)
                }
                canvas.restore()
            }

            com.example.model.MangaToneType.SAND_NOISE -> {
                val numDots = (width * height * 0.003f * config.density * 3f).toInt().coerceIn(100, 150000)
                val dotSize = (gridSpacing * 0.18f).coerceIn(1f, 6f)
                val rand = java.util.Random(42L)
                for (i in 0 until numDots) {
                    val x = rand.nextFloat() * width
                    val y = rand.nextFloat() * height
                    val r = dotSize * (0.5f + rand.nextFloat() * 0.7f)
                    canvas.drawCircle(x, y, r, paint)
                }
            }

            com.example.model.MangaToneType.SPEED_LINES_RADIAL -> {
                val cx = width / 2f
                val cy = height / 2f
                val maxRadius = hypot(cx.toDouble(), cy.toDouble()).toFloat()
                val innerRadius = maxRadius * (1f - config.speedLinesLength.coerceIn(0.2f, 0.95f))
                val numLines = (120 * config.speedLinesDensity.coerceIn(0.2f, 2f)).toInt()
                val rand = java.util.Random(1337L)

                for (i in 0 until numLines) {
                    val baseAngle = (i.toFloat() / numLines) * 360f + (rand.nextFloat() * 2f - 1f)
                    val rad = Math.toRadians(baseAngle.toDouble())
                    val curInner = innerRadius * (0.85f + rand.nextFloat() * 0.35f)
                    val x1 = (cx + cos(rad) * curInner).toFloat()
                    val y1 = (cy + sin(rad) * curInner).toFloat()
                    val x2 = (cx + cos(rad) * (maxRadius + 50f)).toFloat()
                    val y2 = (cy + sin(rad) * (maxRadius + 50f)).toFloat()

                    val wedgePath = Path()
                    val perpRad = rad + Math.PI / 2.0
                    val widthOffset = (4f + rand.nextFloat() * 12f)
                    val x2a = (x2 + cos(perpRad) * widthOffset).toFloat()
                    val y2a = (y2 + sin(perpRad) * widthOffset).toFloat()
                    val x2b = (x2 - cos(perpRad) * widthOffset).toFloat()
                    val y2b = (y2 - sin(perpRad) * widthOffset).toFloat()

                    wedgePath.moveTo(x1, y1)
                    wedgePath.lineTo(x2a, y2a)
                    wedgePath.lineTo(x2b, y2b)
                    wedgePath.close()
                    canvas.drawPath(wedgePath, paint)
                }
            }

            com.example.model.MangaToneType.SPEED_LINES_LINEAR -> {
                val count = (80 * config.speedLinesDensity.coerceIn(0.2f, 2f)).toInt()
                val rand = java.util.Random(999L)
                canvas.save()
                canvas.translate(width / 2f, height / 2f)
                canvas.rotate(config.angle)
                val lineLength = width * config.speedLinesLength.coerceIn(0.3f, 1.2f)

                for (i in 0 until count) {
                    val y = (rand.nextFloat() - 0.5f) * height * 1.5f
                    val xStart = (rand.nextFloat() - 0.5f) * width * 1.2f
                    val len = lineLength * (0.5f + rand.nextFloat() * 0.8f)
                    val strokeW = (2f + rand.nextFloat() * 6f)

                    val streakPath = Path()
                    streakPath.moveTo(xStart, y)
                    streakPath.lineTo(xStart + len * 0.85f, y - strokeW / 2f)
                    streakPath.lineTo(xStart + len, y)
                    streakPath.lineTo(xStart + len * 0.85f, y + strokeW / 2f)
                    streakPath.close()
                    canvas.drawPath(streakPath, paint)
                }
                canvas.restore()
            }
        }

        return bmp
    }

    private fun renderHalftoneGrid(
        canvas: Canvas,
        width: Int,
        height: Int,
        gridSpacing: Float,
        cosA: Float,
        sinA: Float,
        shape: com.example.model.MangaToneDotShape,
        maxRadius: Float,
        paint: Paint,
        isGradient: Boolean
    ) {
        val diag = hypot(width.toDouble(), height.toDouble()).toFloat()
        val numU = (diag / gridSpacing).toInt() + 4
        val numV = (diag / gridSpacing).toInt() + 4

        val cx = width / 2f
        val cy = height / 2f

        for (gu in -numU..numU) {
            for (gv in -numV..numV) {
                val u = gu * gridSpacing
                val v = gv * gridSpacing

                val x = cx + (u * cosA - v * sinA)
                val y = cy + (u * sinA + v * cosA)

                if (x < -gridSpacing || x > width + gridSpacing || y < -gridSpacing || y > height + gridSpacing) {
                    continue
                }

                val currentRadius = if (isGradient) {
                    val gradFactor = (1f - (y / height.toFloat()).coerceIn(0f, 1f))
                    maxRadius * gradFactor
                } else {
                    maxRadius
                }

                if (currentRadius <= 0.5f) continue

                drawHalftoneDot(canvas, x, y, currentRadius, shape, paint)
            }
        }
    }

    private fun drawHalftoneDot(
        canvas: Canvas,
        x: Float,
        y: Float,
        radius: Float,
        shape: com.example.model.MangaToneDotShape,
        paint: Paint
    ) {
        when (shape) {
            com.example.model.MangaToneDotShape.CIRCLE -> {
                canvas.drawCircle(x, y, radius, paint)
            }
            com.example.model.MangaToneDotShape.SQUARE -> {
                canvas.drawRect(x - radius, y - radius, x + radius, y + radius, paint)
            }
            com.example.model.MangaToneDotShape.DIAMOND -> {
                val path = Path()
                path.moveTo(x, y - radius * 1.3f)
                path.lineTo(x + radius * 1.3f, y)
                path.lineTo(x, y + radius * 1.3f)
                path.lineTo(x - radius * 1.3f, y)
                path.close()
                canvas.drawPath(path, paint)
            }
            com.example.model.MangaToneDotShape.LINE -> {
                canvas.drawRect(x - radius * 1.8f, y - radius * 0.4f, x + radius * 1.8f, y + radius * 0.4f, paint)
            }
            com.example.model.MangaToneDotShape.CROSS -> {
                val thick = radius * 0.4f
                canvas.drawRect(x - thick, y - radius * 1.2f, x + thick, y + radius * 1.2f, paint)
                canvas.drawRect(x - radius * 1.2f, y - thick, x + radius * 1.2f, y + thick, paint)
            }
            com.example.model.MangaToneDotShape.STAR -> {
                val path = Path()
                val rOuter = radius * 1.4f
                val rInner = radius * 0.35f
                for (k in 0 until 8) {
                    val a = k * Math.PI / 4.0
                    val r = if (k % 2 == 0) rOuter else rInner
                    val px = (x + cos(a) * r).toFloat()
                    val py = (y + sin(a) * r).toFloat()
                    if (k == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                canvas.drawPath(path, paint)
            }
        }
    }

    fun applyMangaToneToLayer(
        layer: Layer,
        docWidth: Int,
        docHeight: Int,
        config: com.example.model.MangaToneConfig,
        selectionPoints: List<com.example.model.PointF>? = null
    ) {
        val destBmp = ensureLayerBitmap(layer, docWidth, docHeight)
        val toneBmp = generateMangaToneBitmap(docWidth, docHeight, config)

        val canvas = Canvas(destBmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        if (layer.alphaLocked) {
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
        }

        if (selectionPoints != null && selectionPoints.size >= 3) {
            val clipPath = createPathFromPoints(selectionPoints)
            canvas.save()
            canvas.clipPath(clipPath)
            canvas.drawBitmap(toneBmp, 0f, 0f, paint)
            canvas.restore()
        } else {
            canvas.drawBitmap(toneBmp, 0f, 0f, paint)
        }
        toneBmp.recycle()
    }

    fun convertLayerToMangaHalftone(
        layer: Layer,
        docWidth: Int,
        docHeight: Int,
        frequencyLpi: Float = 45f,
        angle: Float = 45f,
        dotShape: com.example.model.MangaToneDotShape = com.example.model.MangaToneDotShape.CIRCLE,
        color: Color = Color.Black
    ) {
        val srcBmp = ensureLayerBitmap(layer, docWidth, docHeight)
        val dstBmp = createLayerBitmap(docWidth, docHeight)
        val canvas = Canvas(dstBmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color.toArgb()
            style = Paint.Style.FILL
        }

        val lpi = frequencyLpi.coerceIn(10f, 120f)
        val gridSpacing = (docWidth.toFloat() / lpi * 1.5f).coerceIn(6f, 60f)
        val angleRad = Math.toRadians(angle.toDouble())
        val cosA = cos(angleRad).toFloat()
        val sinA = sin(angleRad).toFloat()

        val diag = hypot(docWidth.toDouble(), docHeight.toDouble()).toFloat()
        val numU = (diag / gridSpacing).toInt() + 4
        val numV = (diag / gridSpacing).toInt() + 4

        val cx = docWidth / 2f
        val cy = docHeight / 2f

        for (gu in -numU..numU) {
            for (gv in -numV..numV) {
                val u = gu * gridSpacing
                val v = gv * gridSpacing

                val px = (cx + (u * cosA - v * sinA)).toInt()
                val py = (cy + (u * sinA + v * cosA)).toInt()

                if (px in 0 until docWidth && py in 0 until docHeight) {
                    val pixel = srcBmp.getPixel(px, py)
                    val alpha = android.graphics.Color.alpha(pixel)
                    if (alpha > 10) {
                        val r = android.graphics.Color.red(pixel)
                        val g = android.graphics.Color.green(pixel)
                        val b = android.graphics.Color.blue(pixel)
                        val lum = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
                        val darkness = ((1f - lum) * (alpha / 255f)).coerceIn(0f, 1f)

                        if (darkness > 0.05f) {
                            val dotRadius = (gridSpacing / 2f) * sqrt(darkness)
                            drawHalftoneDot(canvas, px.toFloat(), py.toFloat(), dotRadius, dotShape, paint)
                        }
                    }
                }
            }
        }

        layer.bitmap = dstBmp
        if (srcBmp !== dstBmp) {
            com.example.brushengine.veyra.cache.VeyraBitmapPool.defaultInstance.release(srcBmp)
        }
    }
}
