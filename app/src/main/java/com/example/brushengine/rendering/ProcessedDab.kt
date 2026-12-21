package com.example.brushengine.rendering

import android.graphics.Bitmap
import android.graphics.Color
import com.example.brushengine.blending.BrushBlendMode

/**
 * Parámetros finales calculados de un dab listo para su rasterizado en GPU/Canvas.
 */
data class ProcessedDab(
    val x: Float,
    val y: Float,
    val size: Float,
    val opacity: Float,
    val flow: Float,
    val angleDegrees: Float,
    val color: Int,
    val blendMode: BrushBlendMode,
    val tipMask: Bitmap?,
    val scatterX: Float = 0f,
    val scatterY: Float = 0f
)
