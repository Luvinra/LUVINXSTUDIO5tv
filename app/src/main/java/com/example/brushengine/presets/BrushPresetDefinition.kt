package com.example.brushengine.presets

import com.example.brushengine.blending.BrushBlendMode
import com.example.brushengine.blending.ColorMixParams
import com.example.brushengine.dynamics.BrushDynamicsConfig
import com.example.brushengine.dynamics.CurveTransferFunction
import com.example.brushengine.dynamics.DynamicConnector
import com.example.brushengine.dynamics.DynamicInputSource
import com.example.brushengine.smoothing.StabilizationMode
import com.example.brushengine.textures.BrushTexture
import com.example.brushengine.textures.CanvasGrain
import com.example.brushengine.tips.BrushTipDefinition
import com.example.brushengine.tips.TipShapeType
import com.example.model.BrushEdgeMode
import com.example.model.GrainType

/**
 * Definición serializable y exhaustiva de un preset de pincel profesional.
 */
data class BrushPresetDefinition(
    val id: String,
    val name: String,
    val category: String = "General",
    val diameter: Float = 24f,
    val spacingRatio: Float = 0.08f,
    val opacity: Float = 1.0f,
    val flow: Float = 1.0f,
    val angle: Float = 0.0f,
    val scatter: Float = 0.0f,
    val blendMode: BrushBlendMode = BrushBlendMode.NORMAL,
    val tip: BrushTipDefinition = BrushTipDefinition(),
    val dynamics: BrushDynamicsConfig = BrushDynamicsConfig(),
    val stabilizationMode: StabilizationMode = StabilizationMode.NORMAL,
    val stabilizationWeight: Float = 0.5f,
    val colorMix: ColorMixParams = ColorMixParams(),
    val texture: BrushTexture = BrushTexture(),
    val grain: CanvasGrain = CanvasGrain(),
    val edgeMode: BrushEdgeMode = BrushEdgeMode.fromHardness(tip.hardness),
    val minSizeRatio: Float = 0.1f,
    val pressureSensitivity: Float = 1.2f,
    val tiltSensitivity: Float = 0.5f,
    val followStroke: Boolean = false,
    val jitterSize: Float = 0.0f,
    val jitterAngle: Float = 0.0f,
    val scatterCount: Int = 1,
    val grainType: GrainType = GrainType.NONE,
    val grainDepth: Float = 0.5f,
    val grainScale: Float = 1.0f,
    val grainMoving: Boolean = false,
    val wetEdges: Boolean = false,
    val wetEdgesIntensity: Float = 0.5f,
    val pressureCurveExponent: Float = 1.0f,
    val customGrainBitmap: android.graphics.Bitmap? = null,
    val importAnalysisSummary: String? = null
)
