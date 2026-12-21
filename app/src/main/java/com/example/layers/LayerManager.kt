package com.example.layers

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import com.example.model.BlendMode
import com.example.model.Document
import com.example.model.Layer
import com.example.model.LayerFolder
import java.util.Collections

/**
 * Gestor maestro del sistema de capas, carpetas, máscaras y modos de fusión.
 */
class LayerManager(
    private val createBitmap: (width: Int, height: Int) -> Bitmap
) {

    /**
     * Crea una nueva capa de dibujo y la inserta en la posición especificada o sobre la activa.
     */
    fun createLayer(
        document: Document,
        name: String? = null,
        insertIndex: Int? = null,
        parentFolderId: Long? = null
    ): Pair<Document, Layer> {
        val newId = System.currentTimeMillis()
        val layerName = name ?: "Capa ${document.layers.size + 1}"
        val bmp = createBitmap(document.settings.width, document.settings.height)

        val newLayer = Layer(
            id = newId,
            name = layerName,
            visible = true,
            opacity = 1f,
            blendMode = BlendMode.NORMAL,
            parentFolderId = parentFolderId,
            bitmap = bmp
        )

        val mutableList = document.layers.toMutableList()
        val targetIdx = insertIndex?.coerceIn(0, mutableList.size)
            ?: (mutableList.indexOfFirst { it.id == document.activeLayerId } + 1).coerceIn(0, mutableList.size)

        mutableList.add(targetIdx, newLayer)

        val updatedDoc = document.copy(
            layers = mutableList,
            activeLayerId = newId,
            modifiedAt = System.currentTimeMillis()
        )

        return Pair(updatedDoc, newLayer)
    }

    /**
     * Duplica la capa seleccionada con todos sus píxeles y atributos.
     */
    fun duplicateLayer(document: Document, layerId: Long): Pair<Document, Layer?> {
        val src = document.layers.find { it.id == layerId } ?: return Pair(document, null)
        val newId = System.currentTimeMillis()
        val copyBmp = src.bitmap?.let { Bitmap.createBitmap(it) } ?: createBitmap(document.settings.width, document.settings.height)
        val copyMask = src.maskBitmap?.let { Bitmap.createBitmap(it) }

        val duplicated = src.copy(
            id = newId,
            name = "${src.name} (Copia)",
            bitmap = copyBmp,
            maskBitmap = copyMask
        )

        val list = document.layers.toMutableList()
        val idx = list.indexOfFirst { it.id == layerId }
        list.add(idx + 1, duplicated)

        val updatedDoc = document.copy(
            layers = list,
            activeLayerId = newId,
            modifiedAt = System.currentTimeMillis()
        )
        return Pair(updatedDoc, duplicated)
    }

    /**
     * Elimina una capa del documento. Siempre conserva al menos 1 capa activa.
     */
    fun deleteLayer(document: Document, layerId: Long): Document {
        if (document.layers.size <= 1) return document
        val list = document.layers.filter { it.id != layerId }
        val newActiveId = if (document.activeLayerId == layerId) {
            list.last().id
        } else {
            document.activeLayerId
        }
        return document.copy(
            layers = list,
            activeLayerId = newActiveId,
            modifiedAt = System.currentTimeMillis()
        )
    }

    /**
     * Reordena la capa a una nueva posición en la pila.
     */
    fun reorderLayer(document: Document, fromIndex: Int, toIndex: Int): Document {
        if (fromIndex !in document.layers.indices || toIndex !in document.layers.indices) return document
        val list = document.layers.toMutableList()
        val item = list.removeAt(fromIndex)
        list.add(toIndex, item)
        return document.copy(layers = list, modifiedAt = System.currentTimeMillis())
    }

    fun moveLayerUp(document: Document, layerId: Long): Document {
        val list = document.layers.toMutableList()
        val idx = list.indexOfFirst { it.id == layerId }
        if (idx >= 0 && idx < list.size - 1) {
            Collections.swap(list, idx, idx + 1)
            return document.copy(layers = list, modifiedAt = System.currentTimeMillis())
        }
        return document
    }

    fun moveLayerDown(document: Document, layerId: Long): Document {
        val list = document.layers.toMutableList()
        val idx = list.indexOfFirst { it.id == layerId }
        if (idx > 0) {
            Collections.swap(list, idx, idx - 1)
            return document.copy(layers = list, modifiedAt = System.currentTimeMillis())
        }
        return document
    }

    fun renameLayer(document: Document, layerId: Long, newName: String): Document {
        val updated = document.layers.map { if (it.id == layerId) it.copy(name = newName) else it }
        return document.copy(layers = updated)
    }

    fun toggleLayerVisibility(document: Document, layerId: Long): Document {
        val updated = document.layers.map { if (it.id == layerId) it.copy(visible = !it.visible) else it }
        return document.copy(layers = updated)
    }

    fun toggleLayerLock(document: Document, layerId: Long): Document {
        val updated = document.layers.map { if (it.id == layerId) it.copy(locked = !it.locked) else it }
        return document.copy(layers = updated)
    }

    fun toggleAlphaLock(document: Document, layerId: Long): Document {
        val updated = document.layers.map { if (it.id == layerId) it.copy(alphaLocked = !it.alphaLocked) else it }
        return document.copy(layers = updated)
    }

    fun toggleClippingMask(document: Document, layerId: Long): Document {
        val updated = document.layers.map {
            if (it.id == layerId) {
                val newClip = !it.clipToBelow
                it.copy(clipToBelow = newClip, isClippingMask = newClip)
            } else it
        }
        return document.copy(layers = updated)
    }

    fun setLayerOpacity(document: Document, layerId: Long, opacity: Float): Document {
        val updated = document.layers.map {
            if (it.id == layerId) it.copy(opacity = opacity.coerceIn(0f, 1f)) else it
        }
        return document.copy(layers = updated)
    }

    fun setLayerBlendMode(document: Document, layerId: Long, mode: BlendMode): Document {
        val updated = document.layers.map {
            if (it.id == layerId) it.copy(blendMode = mode) else it
        }
        return document.copy(layers = updated)
    }

    /**
     * Fusiona la capa seleccionada con la capa inmediatamente inferior (Merge Down).
     */
    fun mergeDown(document: Document, layerId: Long): Document {
        val idx = document.layers.indexOfFirst { it.id == layerId }
        if (idx <= 0) return document // No se puede fusionar la capa inferior

        val topLayer = document.layers[idx]
        val bottomLayer = document.layers[idx - 1]

        val bottomBmp = bottomLayer.bitmap ?: return document
        val topBmp = topLayer.bitmap ?: return document

        val topMask = if (topLayer.maskEnabled && topLayer.maskBitmap != null && !topLayer.maskBitmap!!.isRecycled) {
            topLayer.maskBitmap
        } else {
            null
        }
        val clipBase = if (topLayer.clipToBelow || topLayer.isClippingMask) bottomBmp else null

        com.example.engine.LayerBlendEngine.defaultInstance.blendBitmaps(
            dstBitmap = bottomBmp,
            srcBitmap = topBmp,
            opacity = topLayer.opacity,
            mode = topLayer.blendMode,
            maskBitmap = topMask,
            clipBaseBitmap = clipBase
        )

        val mutable = document.layers.toMutableList()
        mutable.removeAt(idx) // Quitar la capa superior ya combinada

        return document.copy(
            layers = mutable,
            activeLayerId = bottomLayer.id,
            modifiedAt = System.currentTimeMillis()
        )
    }

    // ============================================================
    // 🎭 MÁSCARAS DE CAPA (LAYER MASKS)
    // ============================================================

    fun addLayerMask(document: Document, layerId: Long): Document {
        val target = document.layers.find { it.id == layerId } ?: return document
        if (target.maskBitmap != null) return document // Ya tiene máscara

        val maskBmp = createBitmap(document.settings.width, document.settings.height)
        maskBmp.eraseColor(android.graphics.Color.WHITE) // Inicializar con blanco (100% visible)

        val updated = document.layers.map {
            if (it.id == layerId) it.copy(maskBitmap = maskBmp, maskEnabled = true, isMaskActive = true) else it
        }
        return document.copy(layers = updated)
    }

    fun deleteLayerMask(document: Document, layerId: Long): Document {
        val updated = document.layers.map {
            if (it.id == layerId) it.copy(maskBitmap = null, maskEnabled = false, isMaskActive = false) else it
        }
        return document.copy(layers = updated)
    }

    fun toggleLayerMask(document: Document, layerId: Long): Document {
        val updated = document.layers.map {
            if (it.id == layerId) it.copy(maskEnabled = !it.maskEnabled) else it
        }
        return document.copy(layers = updated)
    }

    fun invertLayerMask(document: Document, layerId: Long): Document {
        val target = document.layers.find { it.id == layerId } ?: return document
        val maskBmp = target.maskBitmap ?: return document

        val canvas = Canvas(maskBmp)
        val paint = Paint().apply {
            val cm = ColorMatrix(
                floatArrayOf(
                    -1f, 0f, 0f, 0f, 255f,
                    0f, -1f, 0f, 0f, 255f,
                    0f, 0f, -1f, 0f, 255f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            colorFilter = ColorMatrixColorFilter(cm)
        }
        canvas.drawBitmap(maskBmp, 0f, 0f, paint)
        return document.copy(modifiedAt = System.currentTimeMillis())
    }

    fun setMaskEditingActive(document: Document, layerId: Long, isMaskActive: Boolean): Document {
        val updated = document.layers.map {
            if (it.id == layerId) it.copy(isMaskActive = isMaskActive) else it
        }
        return document.copy(layers = updated)
    }

    fun applyLayerMask(document: Document, layerId: Long): Document {
        val target = document.layers.find { it.id == layerId } ?: return document
        val layerBmp = target.bitmap ?: return document
        val maskBmp = target.maskBitmap ?: return document

        val canvas = Canvas(layerBmp)
        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        }
        canvas.drawBitmap(maskBmp, 0f, 0f, maskPaint)

        val updated = document.layers.map {
            if (it.id == layerId) it.copy(maskBitmap = null, maskEnabled = false, isMaskActive = false) else it
        }
        return document.copy(layers = updated, modifiedAt = System.currentTimeMillis())
    }

    // ============================================================
    // 📁 GESTIÓN DE CARPETAS / GRUPOS
    // ============================================================

    fun createFolder(document: Document, name: String = "Carpeta"): Pair<Document, LayerFolder> {
        val newFolder = LayerFolder(
            id = System.currentTimeMillis(),
            name = "$name ${document.folders.size + 1}",
            isExpanded = true,
            visible = true,
            opacity = 1f,
            blendMode = BlendMode.NORMAL
        )
        val updatedDoc = document.copy(
            folders = document.folders + newFolder,
            modifiedAt = System.currentTimeMillis()
        )
        return Pair(updatedDoc, newFolder)
    }

    fun deleteFolder(document: Document, folderId: Long): Document {
        val updatedLayers = document.layers.map {
            if (it.parentFolderId == folderId) it.copy(parentFolderId = null) else it
        }
        return document.copy(
            folders = document.folders.filter { it.id != folderId },
            layers = updatedLayers,
            modifiedAt = System.currentTimeMillis()
        )
    }

    fun toggleFolderVisibility(document: Document, folderId: Long): Document {
        val updated = document.folders.map {
            if (it.id == folderId) it.copy(visible = !it.visible) else it
        }
        return document.copy(folders = updated)
    }

    fun toggleFolderExpanded(document: Document, folderId: Long): Document {
        val updated = document.folders.map {
            if (it.id == folderId) it.copy(isExpanded = !it.isExpanded) else it
        }
        return document.copy(folders = updated)
    }

    fun renameFolder(document: Document, folderId: Long, newName: String): Document {
        val updated = document.folders.map {
            if (it.id == folderId) it.copy(name = newName) else it
        }
        return document.copy(folders = updated)
    }

    fun moveLayerToFolder(document: Document, layerId: Long, folderId: Long?): Document {
        val updated = document.layers.map {
            if (it.id == layerId) it.copy(parentFolderId = folderId) else it
        }
        return document.copy(layers = updated)
    }
}
