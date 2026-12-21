package com.example.brushengine.blending

import android.graphics.Bitmap
import android.graphics.Color

/**
 * Procesador de bordes húmedos (Wet Edges) para acuarelas y tintas aguadas.
 * Realza la concentración de pigmento en los bordes de la máscara alpha.
 */
class WetEdgeProcessor {

    fun applyWetEdgeProfile(sourceMask: Bitmap, fringeStrength: Float): Bitmap {
        if (fringeStrength <= 0.05f) return sourceMask

        val w = sourceMask.width
        val h = sourceMask.height
        val outputMask = Bitmap.createBitmap(w, h, Bitmap.Config.ALPHA_8)

        val pixels = ByteArray(w * h)
        val buffer = java.nio.ByteBuffer.wrap(pixels)
        sourceMask.copyPixelsToBuffer(buffer)
        buffer.rewind()

        val outputPixels = ByteArray(w * h)
        val fringe = fringeStrength.coerceIn(0f, 1f)

        for (i in pixels.indices) {
            val alpha = (pixels[i].toInt() and 0xFF) / 255f
            if (alpha > 0.02f) {
                // Función cuadrática que acentúa la frontera exterior [0.3..0.8]
                val borderFringe = 4f * alpha * (1f - alpha) * fringe
                val modifiedAlpha = (alpha + borderFringe * 0.4f).coerceIn(0f, 1f)
                outputPixels[i] = (modifiedAlpha * 255).toInt().toByte()
            } else {
                outputPixels[i] = 0
            }
        }

        val outBuffer = java.nio.ByteBuffer.wrap(outputPixels)
        outputMask.copyPixelsFromBuffer(outBuffer)
        return outputMask
    }
}
