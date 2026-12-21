package com.example.brushengine.tips

import android.graphics.Bitmap

enum class TipShapeType {
    ROUND_SOFT,
    ROUND_HARD,
    ELLIPSE,
    SQUARE,
    CALLIGRAPHY_CHISEL,
    BRISTLE_FLAT,
    SPLATTER,
    SAMPLED_BITMAP
}

/**
 * Definición de la punta de pincel.
 */
data class BrushTipDefinition(
    val type: TipShapeType = TipShapeType.ROUND_SOFT,
    val hardness: Float = 0.8f,        // 0.0 (muy suave/difuso) a 1.0 (borde nítido)
    val roundness: Float = 1.0f,       // 0.1 (elipse aplanada) a 1.0 (círculo perfecto)
    val angleOffset: Float = 0.0f,     // Ángulo de inclinación base de la punta
    val sampledMask: Bitmap? = null,   // Máscara Alpha A8 o ARGB si es SAMPLED_BITMAP
    val bristleCount: Int = 12         // Para BRISTLE_FLAT
)
