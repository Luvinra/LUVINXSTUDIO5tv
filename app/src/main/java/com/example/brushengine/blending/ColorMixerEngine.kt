package com.example.brushengine.blending

import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Xfermode

enum class BrushBlendMode {
    NORMAL,
    MULTIPLY,
    SCREEN,
    OVERLAY,
    DARKEN,
    LIGHTEN,
    COLOR_BURN,
    COLOR_DODGE,
    LINEAR_BURN,
    SOFT_LIGHT,
    HARD_LIGHT,
    DIFFERENCE,
    EXCLUSION,
    LINEAR_DODGE_ADD,
    ADD_GLOW,
    SUBTRACT,
    HUE,
    SATURATION,
    COLOR,
    LUMINOSITY,
    ERASE,
    ALPHA_LOCK
}

data class ColorMixParams(
    val mixRate: Float = 0.0f,      // 0.0 (color puro) a 1.0 (arrastra todo el color del lienzo)
    val colorStretch: Float = 0.5f, // Longitud en que el color recogido se desvanece
    val paintLoad: Float = 1.0f,    // Cantidad inicial de pintura en el pincel
    val wetEdgeFringe: Float = 0.0f // 0.0 a 1.0 (oscurecimiento de bordes estilo acuarela)
)

/**
 * Motor de mezcla de colores y pintura húmeda sobre lienzo estilo Krita / Clip Studio.
 */
class ColorMixerEngine {

    private var currentHeldColor: Int = Color.BLACK
    private var isHoldingColor = false

    fun resetStroke(initialBrushColor: Int) {
        currentHeldColor = initialBrushColor
        isHoldingColor = true
    }

    /**
     * Mezcla el color cargado en el pincel con el color muestreado debajo del dab en el lienzo.
     */
    fun mixColorWithCanvas(
        targetColor: Int,
        sampledCanvasColor: Int,
        mixRate: Float
    ): Int {
        if (mixRate <= 0.001f || Color.alpha(sampledCanvasColor) == 0) {
            return targetColor
        }

        val canvasA = Color.alpha(sampledCanvasColor) / 255f
        val effectiveMix = (mixRate * canvasA).coerceIn(0f, 1f)

        val r1 = Color.red(targetColor)
        val g1 = Color.green(targetColor)
        val b1 = Color.blue(targetColor)

        val r2 = Color.red(sampledCanvasColor)
        val g2 = Color.green(sampledCanvasColor)
        val b2 = Color.blue(sampledCanvasColor)

        val mixedR = (r1 * (1f - effectiveMix) + r2 * effectiveMix).toInt().coerceIn(0, 255)
        val mixedG = (g1 * (1f - effectiveMix) + g2 * effectiveMix).toInt().coerceIn(0, 255)
        val mixedB = (b1 * (1f - effectiveMix) + b2 * effectiveMix).toInt().coerceIn(0, 255)

        val finalColor = Color.argb(Color.alpha(targetColor), mixedR, mixedG, mixedB)
        currentHeldColor = finalColor
        return finalColor
    }

    fun getXfermode(blendMode: BrushBlendMode): Xfermode? {
        return when (blendMode) {
            BrushBlendMode.NORMAL -> null
            BrushBlendMode.MULTIPLY -> PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
            BrushBlendMode.SCREEN -> PorterDuffXfermode(PorterDuff.Mode.SCREEN)
            BrushBlendMode.OVERLAY -> PorterDuffXfermode(PorterDuff.Mode.OVERLAY)
            BrushBlendMode.DARKEN -> PorterDuffXfermode(PorterDuff.Mode.DARKEN)
            BrushBlendMode.LIGHTEN -> PorterDuffXfermode(PorterDuff.Mode.LIGHTEN)
            BrushBlendMode.LINEAR_DODGE_ADD,
            BrushBlendMode.ADD_GLOW -> PorterDuffXfermode(PorterDuff.Mode.ADD)
            BrushBlendMode.ERASE -> PorterDuffXfermode(PorterDuff.Mode.CLEAR)
            BrushBlendMode.ALPHA_LOCK -> PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
            BrushBlendMode.COLOR_BURN,
            BrushBlendMode.COLOR_DODGE,
            BrushBlendMode.LINEAR_BURN,
            BrushBlendMode.SOFT_LIGHT,
            BrushBlendMode.HARD_LIGHT,
            BrushBlendMode.DIFFERENCE,
            BrushBlendMode.EXCLUSION,
            BrushBlendMode.SUBTRACT,
            BrushBlendMode.HUE,
            BrushBlendMode.SATURATION,
            BrushBlendMode.COLOR,
            BrushBlendMode.LUMINOSITY -> PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
        }
    }
}
