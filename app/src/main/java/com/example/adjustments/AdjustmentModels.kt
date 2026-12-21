package com.example.adjustments

import android.graphics.PointF
import androidx.compose.ui.graphics.Color

/**
 * Data structures for Non-Destructive Adjustment Layers & Advanced Live Filters
 */

enum class AdjustmentLayerType(val label: String, val iconName: String) {
    TONE_CURVE("Curvas Tonales", "show_chart"),
    COLOR_BALANCE("Balance de Color", "tune"),
    GRADIENT_MAP("Mapa de Degradado", "gradient"),
    POSTERIZE("Posterización", "grain"),
    BRIGHTNESS_CONTRAST("Brillo y Contraste", "brightness_6"),
    HUE_SATURATION("Tono y Saturación", "palette")
}

data class CurveControlPoint(val x: Float, val y: Float)

data class ToneCurveData(
    val masterPoints: List<CurveControlPoint> = listOf(CurveControlPoint(0f, 0f), CurveControlPoint(1f, 1f)),
    val redPoints: List<CurveControlPoint> = listOf(CurveControlPoint(0f, 0f), CurveControlPoint(1f, 1f)),
    val greenPoints: List<CurveControlPoint> = listOf(CurveControlPoint(0f, 0f), CurveControlPoint(1f, 1f)),
    val bluePoints: List<CurveControlPoint> = listOf(CurveControlPoint(0f, 0f), CurveControlPoint(1f, 1f))
)

data class ColorBalanceToneRange(
    val cyanRed: Float = 0f,       // -100 (Cyan) to +100 (Red)
    val magentaGreen: Float = 0f,  // -100 (Magenta) to +100 (Green)
    val yellowBlue: Float = 0f     // -100 (Yellow) to +100 (Blue)
)

data class ColorBalanceData(
    val shadows: ColorBalanceToneRange = ColorBalanceToneRange(),
    val midtones: ColorBalanceToneRange = ColorBalanceToneRange(),
    val highlights: ColorBalanceToneRange = ColorBalanceToneRange(),
    val preserveLuminosity: Boolean = true
)

data class GradientMapStop(
    val position: Float, // 0.0f to 1.0f
    val color: Color
)

data class GradientMapData(
    val name: String = "Manga Sepia",
    val stops: List<GradientMapStop> = listOf(
        GradientMapStop(0f, Color(0xFF1B120C)),
        GradientMapStop(0.5f, Color(0xFF8D5B36)),
        GradientMapStop(1f, Color(0xFFFFF6E6))
    ),
    val reverse: Boolean = false
)

data class PosterizeData(
    val levels: Int = 4 // 2 to 32 levels
)

data class AdjustmentLayerConfig(
    val id: Long = System.currentTimeMillis(),
    val name: String = "Capa de Ajuste",
    val type: AdjustmentLayerType = AdjustmentLayerType.TONE_CURVE,
    val enabled: Boolean = true,
    val opacity: Float = 1f,
    val toneCurve: ToneCurveData = ToneCurveData(),
    val colorBalance: ColorBalanceData = ColorBalanceData(),
    val gradientMap: GradientMapData = GradientMapData(),
    val posterize: PosterizeData = PosterizeData()
)

// ============================================================
// 🔮 ADVANCED FILTER DEFINITIONS
// ============================================================

enum class AdvancedFilterType(val label: String) {
    RADIAL_BLUR("Desenfoque Radial"),
    MOTION_BLUR("Desenfoque de Movimiento"),
    CHROMATIC_ABERRATION("Aberración Cromática"),
    GAUSSIAN_BLUR("Desenfoque Gaussiano"),
    UNSHARP_MASK("Máscara de Enfoque")
}

enum class RadialBlurMode(val label: String) {
    ZOOM("Zoom (Expansión)"),
    SPIN("Giro (Rotacional)")
}

data class RadialBlurConfig(
    val mode: RadialBlurMode = RadialBlurMode.ZOOM,
    val amount: Float = 15f,     // 1 to 50
    val centerX: Float = 0.5f,   // 0.0 to 1.0 relative
    val centerY: Float = 0.5f,   // 0.0 to 1.0 relative
    val quality: Int = 16        // Sample steps
)

data class MotionBlurConfig(
    val angleDegrees: Float = 0f, // 0 to 360
    val distance: Float = 20f,    // 1 to 100 pixels
    val quality: Int = 18
)

data class ChromaticAberrationConfig(
    val amount: Float = 12f,      // Displacement in pixels
    val angleDegrees: Float = 45f,
    val radialFalloff: Boolean = false // Disperse stronger near corners
)
