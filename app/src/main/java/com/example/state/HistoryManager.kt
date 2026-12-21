package com.example.state

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import com.example.brushengine.veyra.cache.VeyraBitmapPool
import com.example.model.Document
import com.example.model.Layer
import java.util.IdentityHashMap

/**
 * Gestor incremental de historial Undo/Redo optimizado para proyectos grandes con muchas capas.
 *
 * Optimizaciones clave:
 * 1. Copy-on-Write por capa: solo se captura la capa modificada; el resto de capas comparten referencia (0 bytes extra).
 * 2. Parches regionales (RegionPatch): los trazos de pincel solo guardan el rectángulo modificado (before/after),
 *    reduciendo el consumo de memoria hasta >100x frente a copias completas por trazo.
 * 3. Capas vacías en 0 bytes (`Blank`): capas nuevas o limpias no consumen memoria en el historial.
 * 4. Presupuesto de RAM dinámico y liberación segura con conteo de referencias al `VeyraBitmapPool`.
 */
class HistoryManager(
    private val pool: VeyraBitmapPool = VeyraBitmapPool.defaultInstance
) {

    sealed class LayerNode {
        data object Blank : LayerNode()
        class FullSnapshot(val bitmap: Bitmap, val width: Int = bitmap.width, val height: Int = bitmap.height) : LayerNode()
        class RegionPatch(
            val rect: Rect,
            val beforePatch: Bitmap?,
            val afterPatch: Bitmap,
            val width: Int,
            val height: Int,
            val runDepth: Int
        ) : LayerNode()
    }

    data class HistoryEntry(
        val docMeta: Document,
        val layerNodes: Map<Long, LayerNode>,
        val maskNodes: Map<Long, LayerNode>
    )

    private val entries = mutableListOf<HistoryEntry>()
    private val bitmapRefCounts = IdentityHashMap<Bitmap, Int>()
    private var totalMemoryBytes: Long = 0L

    // Track exact LayerNode currently mirrored on each live working layer/mask bitmap
    private val appliedLayerNodes = mutableMapOf<Long, LayerNode>()
    private val appliedMaskNodes = mutableMapOf<Long, LayerNode>()

    private val srcPaint = Paint().apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC)
    }
    private val clearPaint = Paint().apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    }

    var currentIndex: Int = -1
        private set

    val size: Int get() = entries.size
    val canUndo: Boolean get() = currentIndex > 0
    val canRedo: Boolean get() = currentIndex < entries.size - 1
    val memoryUsageBytes: Long get() = totalMemoryBytes

    /**
     * Marca una capa como mutada en memoria viva (invalidando la caché de nodo aplicado).
     */
    fun markLayerLiveMutated(layerId: Long, isMask: Boolean = false) {
        if (isMask) {
            appliedMaskNodes.remove(layerId)
        } else {
            appliedLayerNodes.remove(layerId)
        }
    }

    /**
     * Guarda un nuevo estado incremental en el historial.
     *
     * @param doc Documento actual.
     * @param changedLayerIds Conjunto de IDs de capas cuyos píxeles cambiaron. Si es null, solo se re-captura
     *        la capa activa y cualquier capa nueva respecto al estado previo.
     * @param changedMaskIds Conjunto de IDs de capas cuya máscara cambió.
     * @param dirtyRect Rectángulo modificado cuando solo cambió una capa (permite RegionPatch ultracompacto).
     * @param maxSteps Número máximo de pasos permitidos por el perfil del dispositivo.
     * @param maxMemoryBytes Presupuesto máximo de RAM para bitmaps de historial.
     */
    fun saveState(
        doc: Document,
        changedLayerIds: Set<Long>? = null,
        changedMaskIds: Set<Long>? = null,
        dirtyRect: Rect? = null,
        maxSteps: Int = 24,
        maxMemoryBytes: Long = computeDefaultMemoryBudgetBytes()
    ) {
        // 1. Descartar rama forward de Redo si existe
        while (entries.size > currentIndex + 1) {
            val discarded = entries.removeAt(entries.size - 1)
            releaseEntryBitmaps(discarded)
        }

        val prevEntry = entries.lastOrNull()
        val prevIndex = entries.lastIndex
        val docW = doc.settings.width.coerceAtLeast(1)
        val docH = doc.settings.height.coerceAtLeast(1)
        val canvasArea = docW.toLong() * docH.toLong()

        val newLayerNodes = LinkedHashMap<Long, LayerNode>(doc.layers.size)
        val newMaskNodes = LinkedHashMap<Long, LayerNode>()

        for (layer in doc.layers) {
            val prevNode = prevEntry?.layerNodes?.get(layer.id)
            val bmp = layer.bitmap

            val layerChanged = when {
                prevEntry == null || prevNode == null -> true
                changedLayerIds != null -> changedLayerIds.contains(layer.id)
                else -> layer.id == doc.activeLayerId
            }

            val node: LayerNode = if (!layerChanged && prevNode != null) {
                retainNode(prevNode)
                prevNode
            } else if (bmp == null || bmp.isRecycled) {
                LayerNode.Blank
            } else if (prevEntry == null && isBitmapSampledBlank(bmp)) {
                LayerNode.Blank
            } else {
                val canUseRegionPatch = dirtyRect != null &&
                    !dirtyRect.isEmpty &&
                    prevNode != null &&
                    (changedLayerIds == null || changedLayerIds.size == 1) &&
                    nodeDimensionsMatch(prevNode, bmp.width, bmp.height) &&
                    canExtractRegionPatch(prevNode, prevIndex, layer.id, isMask = false) &&
                    (dirtyRect.width().toLong() * dirtyRect.height().toLong()) <= (canvasArea * 2L / 5L)

                if (canUseRegionPatch && dirtyRect != null && prevNode != null) {
                    val clippedRect = Rect(dirtyRect)
                    if (clippedRect.intersect(0, 0, bmp.width, bmp.height) && !clippedRect.isEmpty) {
                        val beforePatch = extractRectFromHistory(prevIndex, layer.id, clippedRect, bmp.width, bmp.height, isMask = false)
                        val afterPatch = cropBitmap(bmp, clippedRect)
                        val prevDepth = when (prevNode) {
                            is LayerNode.RegionPatch -> prevNode.runDepth
                            else -> 0
                        }
                        val patch = LayerNode.RegionPatch(
                            rect = clippedRect,
                            beforePatch = beforePatch,
                            afterPatch = afterPatch,
                            width = bmp.width,
                            height = bmp.height,
                            runDepth = prevDepth + 1
                        )
                        retainNode(patch)
                        patch
                    } else {
                        prevNode.also { retainNode(it) }
                    }
                } else if (isBitmapSampledBlank(bmp)) {
                    LayerNode.Blank
                } else {
                    val full = copyToPooledBitmap(bmp)
                    val fullNode = LayerNode.FullSnapshot(full)
                    retainNode(fullNode)
                    fullNode
                }
            }

            newLayerNodes[layer.id] = node
            appliedLayerNodes[layer.id] = node

            // Mask handling
            val maskBmp = layer.maskBitmap
            val prevMaskNode = prevEntry?.maskNodes?.get(layer.id)
            val maskChanged = when {
                maskBmp == null || maskBmp.isRecycled -> false
                prevEntry == null || prevMaskNode == null -> true
                changedMaskIds != null -> changedMaskIds.contains(layer.id)
                else -> layer.id == doc.activeLayerId && layer.isMaskActive
            }

            if (maskBmp != null && !maskBmp.isRecycled) {
                val maskNode: LayerNode = if (!maskChanged && prevMaskNode != null) {
                    retainNode(prevMaskNode)
                    prevMaskNode
                } else {
                    val canPatchMask = dirtyRect != null &&
                        !dirtyRect.isEmpty &&
                        prevMaskNode != null &&
                        (changedMaskIds == null || changedMaskIds.size == 1) &&
                        nodeDimensionsMatch(prevMaskNode, maskBmp.width, maskBmp.height) &&
                        canExtractRegionPatch(prevMaskNode, prevIndex, layer.id, isMask = true) &&
                        (dirtyRect.width().toLong() * dirtyRect.height().toLong()) <= (canvasArea * 2L / 5L)

                    if (canPatchMask && dirtyRect != null && prevMaskNode != null) {
                        val clippedRect = Rect(dirtyRect)
                        if (clippedRect.intersect(0, 0, maskBmp.width, maskBmp.height) && !clippedRect.isEmpty) {
                            val beforePatch = extractRectFromHistory(prevIndex, layer.id, clippedRect, maskBmp.width, maskBmp.height, isMask = true)
                            val afterPatch = cropBitmap(maskBmp, clippedRect)
                            val prevDepth = (prevMaskNode as? LayerNode.RegionPatch)?.runDepth ?: 0
                            LayerNode.RegionPatch(
                                rect = clippedRect,
                                beforePatch = beforePatch,
                                afterPatch = afterPatch,
                                width = maskBmp.width,
                                height = maskBmp.height,
                                runDepth = prevDepth + 1
                            ).also { retainNode(it) }
                        } else {
                            prevMaskNode.also { retainNode(it) }
                        }
                    } else {
                        LayerNode.FullSnapshot(copyToPooledBitmap(maskBmp)).also { retainNode(it) }
                    }
                }
                newMaskNodes[layer.id] = maskNode
                appliedMaskNodes[layer.id] = maskNode
            } else {
                appliedMaskNodes.remove(layer.id)
            }
        }

        // Strip working Bitmap references from history metadata so deleted layers never leak or alias
        val strippedDoc = doc.copy(
            layers = doc.layers.map { it.copy(bitmap = null, maskBitmap = null) },
            modifiedAt = System.currentTimeMillis()
        )
        entries.add(HistoryEntry(strippedDoc, newLayerNodes, newMaskNodes))
        currentIndex = entries.size - 1

        // Bound by step count AND actual RAM budget
        val safeMaxSteps = maxSteps.coerceAtLeast(2)
        while ((entries.size > safeMaxSteps || (entries.size > 2 && totalMemoryBytes > maxMemoryBytes)) && entries.size > 1) {
            evictOldestEntry()
        }
    }

    fun undo(): Boolean {
        if (!canUndo) return false
        currentIndex--
        return true
    }

    fun redo(): Boolean {
        if (!canRedo) return false
        currentIndex++
        return true
    }

    /**
     * Restaura el estado del índice especificado reutilizando los bitmaps existentes de capas sin cambios.
     * Devuelve el `Document` restaurado junto con el conjunto de IDs de capas que realmente cambiaron.
     */
    fun restoreAt(
        targetIndex: Int,
        previousIndex: Int,
        currentDoc: Document?,
        onAllocateBitmap: (w: Int, h: Int) -> Bitmap
    ): Pair<Document, Set<Long>>? {
        if (targetIndex !in entries.indices) return null
        val targetEntry = entries[targetIndex]
        val targetMeta = targetEntry.docMeta
        val existingById = currentDoc?.layers?.associateBy { it.id } ?: emptyMap()
        val targetIds = targetMeta.layers.map { it.id }.toSet()
        val changedLayerIds = mutableSetOf<Long>()

        // Return working bitmaps of layers no longer present in target document
        for ((oldId, oldLayer) in existingById) {
            if (!targetIds.contains(oldId)) {
                oldLayer.bitmap?.let { pool.release(it) }
                oldLayer.maskBitmap?.let { pool.release(it) }
                appliedLayerNodes.remove(oldId)
                appliedMaskNodes.remove(oldId)
            }
        }

        val w = targetMeta.settings.width.coerceAtLeast(1)
        val h = targetMeta.settings.height.coerceAtLeast(1)

        val restoredLayers = targetMeta.layers.map { metaLayer ->
            val targetNode = targetEntry.layerNodes[metaLayer.id] ?: LayerNode.Blank
            val existingLayer = existingById[metaLayer.id]
            val existingBmp = existingLayer?.bitmap

            val isAlreadyApplied = appliedLayerNodes[metaLayer.id] === targetNode &&
                existingBmp != null && !existingBmp.isRecycled &&
                existingBmp.width == w && existingBmp.height == h

            val resolvedBmp: Bitmap = if (isAlreadyApplied) {
                existingBmp!!
            } else {
                changedLayerIds.add(metaLayer.id)
                val dest = if (existingBmp != null && !existingBmp.isRecycled &&
                    existingBmp.width == w && existingBmp.height == h && existingBmp.isMutable
                ) {
                    existingBmp
                } else {
                    if (existingBmp != null && existingBmp !== targetBitmapIfAny(targetNode)) {
                        pool.release(existingBmp)
                    }
                    onAllocateBitmap(w, h)
                }

                applyNodeToBitmap(
                    targetIndex = targetIndex,
                    previousIndex = previousIndex,
                    layerId = metaLayer.id,
                    targetNode = targetNode,
                    dest = dest,
                    isMask = false
                )
                appliedLayerNodes[metaLayer.id] = targetNode
                dest
            }

            // Mask restoration
            val targetMaskNode = targetEntry.maskNodes[metaLayer.id]
            val existingMask = existingLayer?.maskBitmap
            val resolvedMask: Bitmap? = if (targetMaskNode == null) {
                if (existingMask != null) {
                    pool.release(existingMask)
                    changedLayerIds.add(metaLayer.id)
                }
                appliedMaskNodes.remove(metaLayer.id)
                null
            } else {
                val maskAlreadyApplied = appliedMaskNodes[metaLayer.id] === targetMaskNode &&
                    existingMask != null && !existingMask.isRecycled &&
                    existingMask.width == w && existingMask.height == h
                if (maskAlreadyApplied) {
                    existingMask
                } else {
                    changedLayerIds.add(metaLayer.id)
                    val destMask = if (existingMask != null && !existingMask.isRecycled &&
                        existingMask.width == w && existingMask.height == h && existingMask.isMutable
                    ) {
                        existingMask
                    } else {
                        existingMask?.let { pool.release(it) }
                        onAllocateBitmap(w, h)
                    }
                    applyNodeToBitmap(
                        targetIndex = targetIndex,
                        previousIndex = previousIndex,
                        layerId = metaLayer.id,
                        targetNode = targetMaskNode,
                        dest = destMask,
                        isMask = true
                    )
                    appliedMaskNodes[metaLayer.id] = targetMaskNode
                    destMask
                }
            }

            metaLayer.copy(bitmap = resolvedBmp, maskBitmap = resolvedMask)
        }

        currentIndex = targetIndex
        return Pair(targetMeta.copy(layers = restoredLayers), changedLayerIds)
    }

    /**
     * Verifica si una capa está completamente vacía o no en el historial actual.
     */
    fun getNodeForCurrentStep(layerId: Long): LayerNode? =
        entries.getOrNull(currentIndex)?.layerNodes?.get(layerId)

    fun clear() {
        for (entry in entries) {
            releaseEntryBitmaps(entry)
        }
        entries.clear()
        bitmapRefCounts.clear()
        appliedLayerNodes.clear()
        appliedMaskNodes.clear()
        totalMemoryBytes = 0L
        currentIndex = -1
    }

    // ---------------------------------------------------------------- internals

    private fun targetBitmapIfAny(node: LayerNode): Bitmap? =
        (node as? LayerNode.FullSnapshot)?.bitmap

    private fun canExtractRegionPatch(
        prevNode: LayerNode,
        prevIndex: Int,
        layerId: Long,
        isMask: Boolean
    ): Boolean {
        if (prevNode is LayerNode.Blank || prevNode is LayerNode.FullSnapshot) return true
        if (prevNode !is LayerNode.RegionPatch) return false
        if (prevNode.runDepth >= MAX_PATCH_RUN) return false
        // Ensure an anchor exists at or before prevIndex
        for (idx in prevIndex downTo 0) {
            val map = if (isMask) entries[idx].maskNodes else entries[idx].layerNodes
            val n = map[layerId] ?: return false
            if (n is LayerNode.FullSnapshot || n is LayerNode.Blank) return true
        }
        return false
    }

    private fun nodeDimensionsMatch(node: LayerNode, w: Int, h: Int): Boolean = when (node) {
        is LayerNode.Blank -> true
        is LayerNode.FullSnapshot -> node.width == w && node.height == h
        is LayerNode.RegionPatch -> node.width == w && node.height == h
    }

    private fun applyNodeToBitmap(
        targetIndex: Int,
        previousIndex: Int,
        layerId: Long,
        targetNode: LayerNode,
        dest: Bitmap,
        isMask: Boolean
    ) {
        val canvas = Canvas(dest)

        // Fast-path 1 step Undo: previous step had a RegionPatch whose live pixels match dest
        if (previousIndex == targetIndex + 1 && previousIndex in entries.indices) {
            val prevMap = if (isMask) entries[previousIndex].maskNodes else entries[previousIndex].layerNodes
            val prevNode = prevMap[layerId]
            val applied = if (isMask) appliedMaskNodes[layerId] else appliedLayerNodes[layerId]
            if (prevNode is LayerNode.RegionPatch && applied === prevNode) {
                val r = prevNode.rect
                val before = prevNode.beforePatch
                if (before == null) {
                    canvas.drawRect(r, clearPaint)
                } else if (!before.isRecycled) {
                    canvas.drawBitmap(before, null, r, srcPaint)
                }
                return
            }
        }

        // Fast-path 1 step Redo: target step is a RegionPatch on top of applied previous step
        if (targetIndex == previousIndex + 1 && previousIndex in entries.indices && targetNode is LayerNode.RegionPatch) {
            val prevMap = if (isMask) entries[previousIndex].maskNodes else entries[previousIndex].layerNodes
            val prevNode = prevMap[layerId]
            val applied = if (isMask) appliedMaskNodes[layerId] else appliedLayerNodes[layerId]
            if (prevNode != null && applied === prevNode && !targetNode.afterPatch.isRecycled) {
                canvas.drawBitmap(targetNode.afterPatch, null, targetNode.rect, srcPaint)
                return
            }
        }

        // General path: find nearest FullSnapshot/Blank anchor at or before targetIndex and replay patches
        var anchorIdx = targetIndex
        var anchorNode: LayerNode = targetNode
        while (anchorIdx >= 0) {
            val map = if (isMask) entries[anchorIdx].maskNodes else entries[anchorIdx].layerNodes
            val n = map[layerId]
            if (n is LayerNode.FullSnapshot || n is LayerNode.Blank) {
                anchorNode = n
                break
            }
            anchorIdx--
        }

        when (anchorNode) {
            is LayerNode.Blank -> dest.eraseColor(Color.TRANSPARENT)
            is LayerNode.FullSnapshot -> {
                if (!anchorNode.bitmap.isRecycled) {
                    canvas.drawBitmap(anchorNode.bitmap, 0f, 0f, srcPaint)
                }
            }
            is LayerNode.RegionPatch -> {
                dest.eraseColor(Color.TRANSPARENT)
            }
        }

        for (i in (anchorIdx + 1)..targetIndex) {
            val map = if (isMask) entries[i].maskNodes else entries[i].layerNodes
            val n = map[layerId]
            if (n is LayerNode.RegionPatch && !n.afterPatch.isRecycled) {
                canvas.drawBitmap(n.afterPatch, null, n.rect, srcPaint)
            }
        }
    }

    private fun extractRectFromHistory(
        stepIndex: Int,
        layerId: Long,
        rect: Rect,
        w: Int,
        h: Int,
        isMask: Boolean
    ): Bitmap? {
        var anchorIdx = stepIndex
        var anchorNode: LayerNode = LayerNode.Blank
        val patches = ArrayList<LayerNode.RegionPatch>()

        while (anchorIdx >= 0) {
            val map = if (isMask) entries[anchorIdx].maskNodes else entries[anchorIdx].layerNodes
            val n = map[layerId] ?: break
            when (n) {
                is LayerNode.FullSnapshot, LayerNode.Blank -> {
                    anchorNode = n
                    break
                }
                is LayerNode.RegionPatch -> {
                    if (Rect.intersects(n.rect, rect)) {
                        patches.add(n)
                    }
                }
            }
            anchorIdx--
        }

        if (anchorNode is LayerNode.Blank && patches.isEmpty()) {
            return null // Completely transparent inside rect
        }

        val rw = rect.width().coerceAtLeast(1)
        val rh = rect.height().coerceAtLeast(1)
        val out = Bitmap.createBitmap(rw, rh, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val dstZero = Rect(0, 0, rw, rh)

        if (anchorNode is LayerNode.FullSnapshot && !anchorNode.bitmap.isRecycled) {
            canvas.drawBitmap(anchorNode.bitmap, rect, dstZero, srcPaint)
        }

        // Replay intersecting patches in chronological order clipped/offset to rect
        for (k in patches.size - 1 downTo 0) {
            val p = patches[k]
            if (!p.afterPatch.isRecycled) {
                val dstPatch = Rect(
                    p.rect.left - rect.left,
                    p.rect.top - rect.top,
                    p.rect.right - rect.left,
                    p.rect.bottom - rect.top
                )
                canvas.drawBitmap(p.afterPatch, null, dstPatch, srcPaint)
            }
        }
        return out
    }

    private fun evictOldestEntry() {
        if (entries.size <= 1) return
        val oldest = entries.removeAt(0)
        val newBase = entries[0]

        // Promote any RegionPatch in newBase (entries[0]) to FullSnapshot before releasing oldest's anchor!
        val updatedLayers = LinkedHashMap(newBase.layerNodes)
        for ((layerId, node) in newBase.layerNodes) {
            if (node is LayerNode.RegionPatch) {
                val baseNode = oldest.layerNodes[layerId]
                val w = node.width.coerceAtLeast(1)
                val h = node.height.coerceAtLeast(1)
                val promoted = pool.acquire(w, h, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(promoted)
                if (baseNode is LayerNode.FullSnapshot && !baseNode.bitmap.isRecycled) {
                    canvas.drawBitmap(baseNode.bitmap, 0f, 0f, srcPaint)
                }
                if (!node.afterPatch.isRecycled) {
                    canvas.drawBitmap(node.afterPatch, null, node.rect, srcPaint)
                }
                val newFull = LayerNode.FullSnapshot(promoted)
                retainNode(newFull)
                updatedLayers[layerId] = newFull
                if (appliedLayerNodes[layerId] === node) {
                    appliedLayerNodes[layerId] = newFull
                }
                releaseNode(node)
            }
        }

        val updatedMasks = LinkedHashMap(newBase.maskNodes)
        for ((layerId, node) in newBase.maskNodes) {
            if (node is LayerNode.RegionPatch) {
                val baseNode = oldest.maskNodes[layerId]
                val w = node.width.coerceAtLeast(1)
                val h = node.height.coerceAtLeast(1)
                val promoted = pool.acquire(w, h, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(promoted)
                if (baseNode is LayerNode.FullSnapshot && !baseNode.bitmap.isRecycled) {
                    canvas.drawBitmap(baseNode.bitmap, 0f, 0f, srcPaint)
                }
                if (!node.afterPatch.isRecycled) {
                    canvas.drawBitmap(node.afterPatch, null, node.rect, srcPaint)
                }
                val newFull = LayerNode.FullSnapshot(promoted)
                retainNode(newFull)
                updatedMasks[layerId] = newFull
                if (appliedMaskNodes[layerId] === node) {
                    appliedMaskNodes[layerId] = newFull
                }
                releaseNode(node)
            }
        }

        entries[0] = newBase.copy(layerNodes = updatedLayers, maskNodes = updatedMasks)
        releaseEntryBitmaps(oldest)
        currentIndex = (currentIndex - 1).coerceAtLeast(0)
    }

    private fun releaseEntryBitmaps(entry: HistoryEntry) {
        for (node in entry.layerNodes.values) {
            releaseNode(node)
        }
        for (node in entry.maskNodes.values) {
            releaseNode(node)
        }
    }

    private fun retainNode(node: LayerNode) {
        when (node) {
            is LayerNode.Blank -> Unit
            is LayerNode.FullSnapshot -> retainBitmap(node.bitmap)
            is LayerNode.RegionPatch -> {
                node.beforePatch?.let { retainBitmap(it) }
                retainBitmap(node.afterPatch)
            }
        }
    }

    private fun releaseNode(node: LayerNode) {
        when (node) {
            is LayerNode.Blank -> Unit
            is LayerNode.FullSnapshot -> releaseBitmap(node.bitmap, returnToPool = true)
            is LayerNode.RegionPatch -> {
                node.beforePatch?.let { releaseBitmap(it, returnToPool = false) }
                releaseBitmap(node.afterPatch, returnToPool = false)
            }
        }
    }

    private fun retainBitmap(bmp: Bitmap) {
        if (bmp.isRecycled) return
        val prev = bitmapRefCounts[bmp] ?: 0
        if (prev == 0) {
            totalMemoryBytes += bmp.allocationByteCount.toLong()
        }
        bitmapRefCounts[bmp] = prev + 1
    }

    private fun releaseBitmap(bmp: Bitmap, returnToPool: Boolean) {
        val count = bitmapRefCounts[bmp] ?: return
        if (count <= 1) {
            bitmapRefCounts.remove(bmp)
            if (!bmp.isRecycled) {
                totalMemoryBytes = (totalMemoryBytes - bmp.allocationByteCount.toLong()).coerceAtLeast(0L)
                if (returnToPool) {
                    pool.release(bmp)
                } else {
                    bmp.recycle()
                }
            }
        } else {
            bitmapRefCounts[bmp] = count - 1
        }
    }

    private fun copyToPooledBitmap(src: Bitmap): Bitmap {
        val copy = pool.acquire(src.width, src.height, src.config ?: Bitmap.Config.ARGB_8888)
        Canvas(copy).drawBitmap(src, 0f, 0f, srcPaint)
        return copy
    }

    private fun cropBitmap(src: Bitmap, rect: Rect): Bitmap {
        val rw = rect.width().coerceAtLeast(1)
        val rh = rect.height().coerceAtLeast(1)
        val out = Bitmap.createBitmap(rw, rh, Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(src, rect, Rect(0, 0, rw, rh), srcPaint)
        return out
    }

    private var blankCheckRowBuffer: IntArray = IntArray(0)

    /**
     * Comprobación exacta y rápida fila por fila con salida temprana en el primer píxel no transparente.
     * Evita perder trazos pequeños (de 1px) mientras ahorra GB de historial en capas realmente vacías.
     */
    private fun isBitmapSampledBlank(bmp: Bitmap): Boolean {
        if (bmp.isRecycled) return true
        val w = bmp.width
        val h = bmp.height
        if (w <= 0 || h <= 0) return true
        if (blankCheckRowBuffer.size < w) {
            blankCheckRowBuffer = IntArray(w)
        }
        val row = blankCheckRowBuffer
        for (y in 0 until h) {
            bmp.getPixels(row, 0, w, 0, y, w, 1)
            for (x in 0 until w) {
                if ((row[x] ushr 24) != 0) return false
            }
        }
        return true
    }

    companion object {
        private const val MAX_PATCH_RUN = 12

        fun computeDefaultMemoryBudgetBytes(): Long {
            val maxHeap = Runtime.getRuntime().maxMemory().coerceAtLeast(64L * 1024L * 1024L)
            return (maxHeap * 35L / 100L).coerceIn(64L * 1024L * 1024L, 512L * 1024L * 1024L)
        }
    }
}
