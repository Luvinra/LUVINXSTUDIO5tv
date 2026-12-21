package com.example.brushengine.textures

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.floor

/**
 * Motor de muestreo de grano de lienzo fijado a coordenadas globales del documento.
 */
class CanvasGrainEngine {

    /**
     * Muestrea el factor de grano para una coordenada absoluta en el documento (docX, docY).
     * Retorna un multiplicador de opacidad (0.0..1.0).
     */
    fun sampleGlobalGrainFactor(
        grain: CanvasGrain,
        docX: Float,
        docY: Float
    ): Float {
        if (!grain.isEnabled || grain.grainBitmap == null) return 1.0f

        val bmp = grain.grainBitmap
        val w = bmp.width
        val h = bmp.height
        if (w == 0 || h == 0) return 1.0f

        val scaledX = (docX / grain.scale.coerceAtLeast(0.1f))
        val scaledY = (docY / grain.scale.coerceAtLeast(0.1f))

        // Coordenadas con wrapping periódico
        var sampleX = (scaledX.toInt() % w)
        if (sampleX < 0) sampleX += w
        var sampleY = (scaledY.toInt() % h)
        if (sampleY < 0) sampleY += h

        val pixel = bmp.getPixel(sampleX, sampleY)
        val r = Color.red(pixel)
        val g = Color.green(pixel)
        val b = Color.blue(pixel)
        val lum = (0.299f * r + 0.587f * g + 0.114f * b) / 255f

        // Modular opacidad según la rugosidad e intensidad del grano
        val grainResponse = 1.0f - (1.0f - lum) * grain.intensity
        return grainResponse.coerceIn(0.05f, 1.0f)
    }
}
