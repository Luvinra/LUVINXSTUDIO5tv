package com.example.brushengine.veyra.cache

import android.graphics.Bitmap
import android.util.Log
import java.util.ArrayDeque

/**
 * Bitmap Pool de alto rendimiento para el motor Veyra.
 * Reutiliza instancias de Bitmap para evitar la recolección de basura (GC pauses)
 * durante el dibujo, gestión de capas, y capturas de historial Undo/Redo.
 */
class VeyraBitmapPool(
    private val maxPoolSizeBytes: Long = 64L * 1024L * 1024L
) {
    private val lock = Any()
    private val pool = ArrayDeque<Bitmap>()
    private var currentPoolSizeBytes: Long = 0L

    /**
     * Obtiene un Bitmap reciclado con las dimensiones y configuración especificadas,
     * o crea uno nuevo si no hay ninguno compatible disponible en el pool.
     */
    fun acquire(width: Int, height: Int, config: Bitmap.Config = Bitmap.Config.ARGB_8888): Bitmap {
        synchronized(lock) {
            val iterator = pool.iterator()
            while (iterator.hasNext()) {
                val candidate = iterator.next()
                if (!candidate.isRecycled &&
                    candidate.width == width &&
                    candidate.height == height &&
                    candidate.config == config
                ) {
                    iterator.remove()
                    currentPoolSizeBytes -= candidate.byteCount
                    candidate.eraseColor(android.graphics.Color.TRANSPARENT)
                    return candidate
                }
            }
        }
        val safeW = kotlin.math.max(1, kotlin.math.min(width, 8192))
        val safeH = kotlin.math.max(1, kotlin.math.min(height, 8192))
        return Bitmap.createBitmap(safeW, safeH, config)
    }

    /**
     * Devuelve un Bitmap al pool para su reutilización posterior.
     */
    fun release(bitmap: Bitmap?) {
        if (bitmap == null || bitmap.isRecycled) return
        if (!bitmap.isMutable) {
            bitmap.recycle()
            return
        }

        synchronized(lock) {
            if (currentPoolSizeBytes + bitmap.byteCount > maxPoolSizeBytes) {
                // Si el pool supera el tamaño máximo permitido, descartar el más viejo
                trimToSize(maxPoolSizeBytes - bitmap.byteCount)
            }

            if (currentPoolSizeBytes + bitmap.byteCount <= maxPoolSizeBytes) {
                pool.addLast(bitmap)
                currentPoolSizeBytes += bitmap.byteCount
            } else {
                bitmap.recycle()
            }
        }
    }

    /**
     * Libera un porcentaje o todo el pool cuando el sistema reporta presión de memoria.
     */
    fun trimMemory(keepRatio: Float = 0f) {
        synchronized(lock) {
            val target = (currentPoolSizeBytes * keepRatio.coerceIn(0f, 1f)).toLong()
            trimToSize(target)
        }
    }

    /**
     * Limpia completamente todos los bitmaps del pool liberando memoria nativa inmediatamente.
     */
    fun clear() {
        synchronized(lock) {
            for (bmp in pool) {
                if (!bmp.isRecycled) {
                    bmp.recycle()
                }
            }
            pool.clear()
            currentPoolSizeBytes = 0L
        }
    }

    private fun trimToSize(targetSizeBytes: Long) {
        while (currentPoolSizeBytes > targetSizeBytes && pool.isNotEmpty()) {
            val oldest = pool.removeFirst()
            if (!oldest.isRecycled) {
                currentPoolSizeBytes -= oldest.byteCount
                oldest.recycle()
            }
        }
    }

    companion object {
        val defaultInstance = VeyraBitmapPool()
    }
}
