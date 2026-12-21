package com.example.brushengine.textures

import android.graphics.Bitmap

enum class TextureApplicationMode {
    MULTIPLY,
    SUBTRACT,
    OVERLAY,
    HEIGHTMAP
}

/**
 * Textura interna ligada al pincel.
 */
data class BrushTexture(
    val patternBitmap: Bitmap? = null,
    val scale: Float = 1.0f,
    val contrast: Float = 1.0f,
    val brightness: Float = 0.0f,
    val depth: Float = 0.5f,
    val mode: TextureApplicationMode = TextureApplicationMode.MULTIPLY,
    val invert: Boolean = false
)

/**
 * Grano de lienzo independiente anclado a coordenadas de documento.
 */
data class CanvasGrain(
    val grainBitmap: Bitmap? = null,
    val scale: Float = 1.0f,
    val intensity: Float = 0.4f,
    val roughness: Float = 0.5f,
    val isEnabled: Boolean = false
)
