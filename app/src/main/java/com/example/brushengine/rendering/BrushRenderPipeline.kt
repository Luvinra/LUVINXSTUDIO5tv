package com.example.brushengine.rendering

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Rect
import android.graphics.RectF
import com.example.brushengine.blending.BrushBlendMode
import com.example.brushengine.blending.ColorMixerEngine
import com.example.brushengine.blending.WetEdgeProcessor
import com.example.brushengine.dynamics.BrushDynamicsConfig
import com.example.brushengine.dynamics.DynamicsEvaluator
import com.example.brushengine.input.RawInputSample
import com.example.brushengine.input.StrokePredictor
import com.example.brushengine.input.StylusInputProcessor
import com.example.brushengine.smoothing.InterpolatedPoint
import com.example.brushengine.smoothing.OneEuroFilter
import com.example.brushengine.smoothing.StabilizationMode
import com.example.brushengine.smoothing.StrokeInterpolator
import com.example.brushengine.smoothing.StrokeStabilizer
import com.example.brushengine.textures.CanvasGrain
import com.example.brushengine.textures.CanvasGrainEngine
import com.example.brushengine.tips.BrushTipDefinition
import com.example.brushengine.tips.ProceduralTipGenerator

/**
 * Pipeline completo de procesamiento y renderizado de trazos para pinceles profesionales.
 */
class BrushRenderPipeline(
    private val tipGenerator: ProceduralTipGenerator = ProceduralTipGenerator(),
    private val dynamicsEvaluator: DynamicsEvaluator = DynamicsEvaluator(),
    private val colorMixer: ColorMixerEngine = ColorMixerEngine(),
    private val wetEdgeProcessor: WetEdgeProcessor = WetEdgeProcessor(),
    private val grainEngine: CanvasGrainEngine = CanvasGrainEngine()
) {
    val stylusProcessor = StylusInputProcessor()
    val stabilizer = StrokeStabilizer()
    val interpolator = StrokeInterpolator()
    val predictor = StrokePredictor()
    val dirtyRectCollector = DirtyRectCollector()

    private var previousSample: RawInputSample? = null
    private val dabPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val dabMatrix = Matrix()
    private val dstRectF = RectF()

    fun beginStroke(
        initialSample: RawInputSample,
        brushColor: Int,
        stabilizationMode: StabilizationMode,
        stabilizationWeight: Float
    ) {
        stabilizer.mode = stabilizationMode
        stabilizer.weight = stabilizationWeight
        stabilizer.reset()

        interpolator.reset()
        predictor.reset()
        dirtyRectCollector.reset()
        colorMixer.resetStroke(brushColor)

        val stabilized = stabilizer.process(initialSample)
        predictor.addSample(stabilized)
        previousSample = stabilized
    }

    /**
     * Procesa una nueva muestra de entrada, generando e imprimiendo los dabs sobre el target Canvas.
     */
    fun processMoveSample(
        rawSample: RawInputSample,
        targetCanvas: Canvas,
        layerBitmap: Bitmap,
        tipDef: BrushTipDefinition,
        dynamicsConfig: BrushDynamicsConfig,
        baseSize: Float,
        baseOpacity: Float,
        baseFlow: Float,
        baseAngle: Float,
        baseScatter: Float,
        spacingRatio: Float,
        brushColor: Int,
        blendMode: BrushBlendMode,
        wetEdgeStrength: Float,
        canvasGrain: CanvasGrain,
        clipRect: Rect? = null
    ): List<ProcessedDab> {
        val p0 = previousSample ?: rawSample
        val stabilized = stabilizer.process(rawSample)
        predictor.addSample(stabilized)
        previousSample = stabilized

        // Calcular espaciado dinámico basado en tamaño de pincel
        val targetSpacing = (baseSize * spacingRatio).coerceIn(0.5f, 500f)
        val interpolatedPoints = interpolator.interpolateSegment(p0, stabilized, targetSpacing)

        val renderedDabs = ArrayList<ProcessedDab>(interpolatedPoints.size)

        for (pt in interpolatedPoints) {
            val dabParams = dynamicsEvaluator.evaluateDab(
                baseSize = baseSize,
                baseOpacity = baseOpacity,
                baseFlow = baseFlow,
                baseAngle = baseAngle,
                baseScatter = baseScatter,
                config = dynamicsConfig,
                point = pt
            )

            // Muestreo de grano de lienzo
            val grainFactor = grainEngine.sampleGlobalGrainFactor(canvasGrain, pt.x, pt.y)
            val effectiveOpacity = (dabParams.opacity * dabParams.flow * grainFactor).coerceIn(0.01f, 1.0f)

            // Muestreo de color y mezcla con lienzo
            val dabCenterX = pt.x + dabParams.scatterOffsetX
            val dabCenterY = pt.y + dabParams.scatterOffsetY

            var sampledCanvasColor = Color.TRANSPARENT
            val ix = dabCenterX.toInt()
            val iy = dabCenterY.toInt()
            if (ix in 0 until layerBitmap.width && iy in 0 until layerBitmap.height) {
                sampledCanvasColor = layerBitmap.getPixel(ix, iy)
            }

            val finalColor = colorMixer.mixColorWithCanvas(brushColor, sampledCanvasColor, 0f)

            // Obtener o generar la máscara de la punta
            val tipDiameter = dabParams.size.toInt().coerceAtLeast(4)
            var tipMask = tipGenerator.getOrCreateProceduralTip(tipDef, tipDiameter)
            if (wetEdgeStrength > 0.05f) {
                tipMask = wetEdgeProcessor.applyWetEdgeProfile(tipMask, wetEdgeStrength)
            }

            val dab = ProcessedDab(
                x = dabCenterX,
                y = dabCenterY,
                size = dabParams.size,
                opacity = effectiveOpacity,
                flow = dabParams.flow,
                angleDegrees = dabParams.angleDegrees,
                color = finalColor,
                blendMode = blendMode,
                tipMask = tipMask,
                scatterX = dabParams.scatterOffsetX,
                scatterY = dabParams.scatterOffsetY
            )

            renderSingleDab(dab, targetCanvas)
            dirtyRectCollector.includeDab(dabCenterX, dabCenterY, dabParams.size / 2f)
            renderedDabs.add(dab)
        }

        return renderedDabs
    }

    private fun renderSingleDab(dab: ProcessedDab, canvas: Canvas) {
        val mask = dab.tipMask ?: return
        val radius = dab.size / 2f

        dabPaint.reset()
        dabPaint.isAntiAlias = true
        dabPaint.isFilterBitmap = true
        dabPaint.alpha = (dab.opacity * 255).toInt().coerceIn(1, 255)
        dabPaint.colorFilter = PorterDuffColorFilter(dab.color, PorterDuff.Mode.SRC_IN)
        dabPaint.xfermode = colorMixer.getXfermode(dab.blendMode)

        dabMatrix.reset()
        val scaleX = dab.size / mask.width.toFloat()
        val scaleY = dab.size / mask.height.toFloat()

        dabMatrix.postScale(scaleX, scaleY)
        dabMatrix.postRotate(dab.angleDegrees, dab.size / 2f, dab.size / 2f)
        dabMatrix.postTranslate(dab.x - radius, dab.y - radius)

        canvas.drawBitmap(mask, dabMatrix, dabPaint)
    }

    fun endStroke(): Rect? {
        val dirty = dirtyRectCollector.getDirtyRect()
        previousSample = null
        return dirty
    }
}
