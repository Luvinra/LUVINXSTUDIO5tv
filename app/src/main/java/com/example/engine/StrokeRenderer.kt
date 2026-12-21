package com.example.engine

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.graphics.toArgb
import com.example.model.BlendMode
import com.example.model.BrushEdgeMode
import com.example.model.BrushPreset
import com.example.model.BrushTipShape
import com.example.model.GrainType
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Dinámica de presión (fórmula de tamaño y flujo con curva configurable).
 */
object BrushDynamics {
    fun curve(pressure: Float, exponent: Float): Float =
        pressure.coerceIn(0.001f, 1f).pow(exponent.coerceIn(0.2f, 3f))

    fun size(b: BrushPreset, pressure: Float, tilt: Float, exponent: Float): Float {
        val p = if (b.dynamicsSizeEnabled && b.pressureSensitivity > 0f) curve(pressure, exponent) else 1f
        val minR = b.minSizeRatio.coerceIn(0.01f, 1f)
        val sensitivity = if (b.dynamicsSizeEnabled) b.pressureSensitivity else 0f
        val response = minR + (1f - minR) * (p * sensitivity + (1f - sensitivity))
        val tiltMul = 1f + tilt.coerceIn(0f, 1.5f) * b.tiltSensitivity * 0.35f
        return (b.size * response * tiltMul).coerceIn(0.5f, 600f)
    }

    /** Alfa de CADA sello (flujo). La opacidad máxima del trazo se aplica al soltar, no aquí. */
    fun flow(b: BrushPreset, pressure: Float, exponent: Float): Float {
        val baseFlow = (b.flow * b.edgeMode.flowMultiplier).coerceIn(0.01f, 1f)
        if (!b.dynamicsOpacityEnabled && !b.dynamicsFlowEnabled) return baseFlow
        if (b.pressureSensitivity <= 0f || b.pressureOpacity <= 0f) return baseFlow
        val p = curve(pressure, exponent)
        return (baseFlow * (1f - b.pressureOpacity * (1f - p))).coerceIn(0.01f, 1f)
    }
}

/**
 * Granos procedurales sin costuras (ALPHA_8, 256x256), con la profundidad ya aplicada y en caché.
 */
object Grain {
    private const val N = 256
    private val cache = HashMap<Int, Bitmap>()

    private val customCache = HashMap<Long, Bitmap>()

    @Synchronized
    fun get(type: GrainType, depth: Float): Bitmap {
        val d = (depth.coerceIn(0f, 1f) * 100).roundToInt()
        return cache.getOrPut(type.ordinal * 1000 + d) { build(type, d / 100f) }
    }

    @Synchronized
    fun getCustom(src: Bitmap, depth: Float): Bitmap {
        val d = (depth.coerceIn(0f, 1f) * 100).roundToInt()
        val key = (System.identityHashCode(src).toLong() shl 16) or d.toLong()
        val cached = customCache[key]
        if (cached != null && !cached.isRecycled) return cached
        val w = src.width.coerceAtLeast(1)
        val h = src.height.coerceAtLeast(1)
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        val depthF = d / 100f
        for (i in pixels.indices) {
            val rawA = (pixels[i] ushr 24) and 0xFF
            val g = rawA / 255f
            val modA = ((1f - depthF * (1f - g)) * 255f).roundToInt().coerceIn(0, 255)
            pixels[i] = (modA shl 24) or 0x00FFFFFF
        }
        val out = Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
        customCache[key] = out
        return out
    }

    private fun hash01(i: Int, seed: Int): Float {
        var h = i * 374761393 + seed * 668265263
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return (h and 0xFFFF) / 65535f
    }

    private fun smooth(t: Float) = t * t * (3f - 2f * t)

    /** Ruido de valor que se repite sin costuras cada N píxeles. */
    private fun noise(cells: Int, seed: Int): FloatArray {
        val lat = FloatArray(cells * cells) { hash01(it, seed) }
        val out = FloatArray(N * N)
        for (y in 0 until N) for (x in 0 until N) {
            val fx = x.toFloat() / N * cells
            val fy = y.toFloat() / N * cells
            val x0 = fx.toInt()
            val y0 = fy.toInt()
            val tx = smooth(fx - x0)
            val ty = smooth(fy - y0)
            val x1 = (x0 + 1) % cells
            val y1 = (y0 + 1) % cells
            val a = lat[y0 * cells + x0] + (lat[y0 * cells + x1] - lat[y0 * cells + x0]) * tx
            val b = lat[y1 * cells + x0] + (lat[y1 * cells + x1] - lat[y1 * cells + x0]) * tx
            out[y * N + x] = a + (b - a) * ty
        }
        return out
    }

    private fun build(type: GrainType, depth: Float): Bitmap {
        val v = FloatArray(N * N)
        when (type) {
            GrainType.PAPER -> {
                val a = noise(64, 1)
                val b = noise(128, 2)
                for (i in v.indices) v[i] = a[i] * 0.55f + b[i] * 0.45f
            }
            GrainType.CHARCOAL -> {
                val a = noise(16, 3)
                val b = noise(64, 4)
                val c = noise(128, 5)
                for (i in v.indices) v[i] = a[i] * 0.3f + b[i] * 0.4f + c[i] * 0.3f
            }
            GrainType.CANVAS -> {
                val a = noise(128, 6)
                for (y in 0 until N) for (x in 0 until N) {
                    val w = (sin(x * 2 * PI / 8).toFloat() * sin(y * 2 * PI / 8).toFloat()) * 0.5f + 0.5f
                    v[y * N + x] = w * 0.7f + a[y * N + x] * 0.3f
                }
            }
            GrainType.NONE -> v.fill(1f)
        }
        val mn = v.minOrNull() ?: 0f
        val mx = v.maxOrNull() ?: 1f
        val argb = IntArray(N * N)
        for (i in v.indices) {
            var g = if (mx > mn) (v[i] - mn) / (mx - mn) else 1f
            if (type != GrainType.CANVAS) g = smooth(((g - 0.25f) / 0.5f).coerceIn(0f, 1f))
            val a = ((1f - depth * (1f - g)) * 255f).roundToInt().coerceIn(0, 255)
            argb[i] = (a shl 24) or 0x00FFFFFF
        }
        val bmp = Bitmap.createBitmap(N, N, Bitmap.Config.ARGB_8888)
        bmp.setPixels(argb, 0, N, 0, 0, N, N)
        return bmp
    }
}

/**
 * Caché de máscaras radiales ALPHA_8 con tramado ordenado Bayer 4x4.
 * Evita anillos concéntricos ("banding") en modos Suave y Difu/Aerógrafo.
 */
object SoftStampCache {
    private const val SIZE = 256
    private val cache = HashMap<Int, Bitmap>()
    private val bayer4x4 = arrayOf(
        floatArrayOf(0f / 16f, 8f / 16f, 2f / 16f, 10f / 16f),
        floatArrayOf(12f / 16f, 4f / 16f, 14f / 16f, 6f / 16f),
        floatArrayOf(3f / 16f, 11f / 16f, 1f / 16f, 9f / 16f),
        floatArrayOf(15f / 16f, 7f / 16f, 13f / 16f, 5f / 16f)
    )

    @Synchronized
    fun getRadialMask(edgeMode: BrushEdgeMode, hardness: Float): Bitmap {
        val hStep = (hardness.coerceIn(0f, 1f) * 40f).roundToInt()
        val key = edgeMode.ordinal * 100 + hStep
        return cache.getOrPut(key) { buildRadialMask(edgeMode, hStep / 40f) }
    }

    private fun buildRadialMask(edgeMode: BrushEdgeMode, hardness: Float): Bitmap {
        val argb = IntArray(SIZE * SIZE)
        val half = SIZE * 0.5f
        val core = when (edgeMode) {
            BrushEdgeMode.DURA -> max(hardness, 0.92f).coerceIn(0f, 0.98f)
            BrushEdgeMode.REGULAR -> (hardness * 0.75f).coerceIn(0.15f, 0.85f)
            BrushEdgeMode.SUAVE -> (hardness * 0.45f).coerceIn(0.02f, 0.50f)
            BrushEdgeMode.DIFU -> 0.0f
        }

        for (y in 0 until SIZE) {
            val dy = (y + 0.5f - half) / half
            val bRow = bayer4x4[y and 3]
            val rowOff = y * SIZE
            for (x in 0 until SIZE) {
                val dx = (x + 0.5f - half) / half
                val dist = sqrt(dx * dx + dy * dy)
                val alphaFloat = if (dist >= 1f) {
                    0f
                } else if (dist <= core) {
                    1f
                } else {
                    val t = ((dist - core) / (1f - core).coerceAtLeast(1e-4f)).coerceIn(0f, 1f)
                    when (edgeMode) {
                        BrushEdgeMode.DURA -> 1f - t * t
                        BrushEdgeMode.REGULAR -> {
                            val smooth = t * t * (3f - 2f * t)
                            1f - smooth
                        }
                        BrushEdgeMode.SUAVE -> {
                            val cosFalloff = 0.5f + 0.5f * cos(PI * t).toFloat()
                            cosFalloff.pow(1.25f)
                        }
                        BrushEdgeMode.DIFU -> {
                            // Curva gaussiana ultra suave que desvanece a 0 limpio sin anillo exterior
                            val gauss = exp(-3.8f * t * t)
                            val edgeTaper = (1f - t).coerceIn(0f, 1f)
                            (gauss * edgeTaper.pow(0.45f)).coerceIn(0f, 1f)
                        }
                    }
                }
                val dither = (bRow[x and 3] - 0.5f) / 255f
                val a = ((alphaFloat + dither) * 255f).roundToInt().coerceIn(0, 255)
                argb[rowOff + x] = (a shl 24) or 0x00FFFFFF
            }
        }
        val bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        bmp.setPixels(argb, 0, SIZE, 0, 0, SIZE, SIZE)
        return bmp
    }
}

/**
 * Motor de trazo de alta precisión (StrokeRenderer).
 * Soporta los 4 estados del pincel (Dura, Regular, Suave, Difu), puntas procedurales y de mapa de bits,
 * dinámica/dispersión, grano sin costuras, borde húmedo, bloqueo alfa y recorte de selección.
 */
class StrokeRenderer {
    var isActive = false
        private set

    private lateinit var brush: BrushPreset
    private var layerBitmap: Bitmap? = null
    private var layerCanvas: Canvas? = null
    private var docW = 0
    private var docH = 0
    private var buffer: Bitmap? = null
    private var bufCanvas: Canvas? = null
    private var target: Canvas? = null
    private var eraser = false
    private var activeAlphaLocked = false
    private var activeSelectionPath: Path? = null
    private var layerClipSaveCount = 0
    private var bufClipSaveCount = 0
    private var roundness = 1f
    private var curveExp = 1f
    private var smooth = 0f
    private var grainShader: BitmapShader? = null
    private var grainScale = 1f
    private var softMaskBitmap: Bitmap? = null

    // Ventana de 4 muestras (p0..p3) ya suavizadas
    private val sx = FloatArray(4)
    private val sy = FloatArray(4)
    private val sp = FloatArray(4)
    private val st = FloatArray(4)
    private var count = 0
    private var fx = 0f
    private var fy = 0f
    private var fp = 0f
    private var ft = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var lastP = 0f
    private var lastT = 0f
    private var distToNext = 0f
    private var dabIndex = 0
    private val dirty = RectF()

    private val dstOut = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
    private val dstIn = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
    private val hardPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pixelHardPaint = Paint()
    private val softStampPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    private val tipPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    private val blitPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    private val commitPaint = Paint()
    private val previewPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    private val grainPaint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
    private val softVignettePaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
    }
    private val clearPaint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }
    private val gm = Matrix()
    private val tmpRectF = RectF()
    private val tmpRect = Rect()
    private val prevRect = Rect()
    private val scratch: Bitmap by lazy { Bitmap.createBitmap(SCRATCH, SCRATCH, Bitmap.Config.ALPHA_8) }
    private val scratchCanvas: Canvas by lazy { Canvas(scratch) }

    // ---------------------------------------------------------------- API
    @Synchronized
    fun begin(
        layer: Bitmap,
        preset: BrushPreset,
        pressureCurve: Float = 1f,
        smoothing: Float = preset.smoothing,
        alphaLocked: Boolean = false,
        selectionPath: Path? = null
    ) {
        if (isActive) cancel()

        brush = preset
        layerBitmap = layer
        curveExp = (pressureCurve * preset.pressureCurveExponent).coerceIn(0.2f, 3.0f)
        smooth = smoothing.coerceIn(0f, 0.95f)
        roundness = preset.roundness.coerceIn(0.05f, 1f)
        eraser = preset.isEraser
        activeAlphaLocked = alphaLocked
        activeSelectionPath = selectionPath

        val lc = Canvas(layer)
        layerCanvas = lc
        docW = layer.width
        docH = layer.height
        layerClipSaveCount = 0
        bufClipSaveCount = 0

        if (eraser) {
            if (selectionPath != null) {
                layerClipSaveCount = lc.save()
                lc.clipPath(selectionPath)
            }
            target = lc
        } else {
            var buf = buffer
            if (buf == null || buf.isRecycled || buf.width != layer.width || buf.height != layer.height) {
                buf?.recycle()
                buf = Bitmap.createBitmap(layer.width, layer.height, Bitmap.Config.ALPHA_8)
                buffer = buf
                bufCanvas = Canvas(buf)
            }
            val bc = bufCanvas!!
            if (selectionPath != null) {
                bufClipSaveCount = bc.save()
                bc.clipPath(selectionPath)
            }
            target = bc
        }

        softMaskBitmap = if (isSoftStampActive()) {
            SoftStampCache.getRadialMask(preset.edgeMode, preset.hardness)
        } else {
            null
        }

        val customGrain = preset.customGrainBitmap
        if (customGrain != null && !customGrain.isRecycled && preset.grainDepth > 0.01f) {
            grainShader = BitmapShader(Grain.getCustom(customGrain, preset.grainDepth), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
            grainPaint.shader = grainShader
            grainScale = preset.grainScale.coerceIn(0.25f, 4f)
        } else if (preset.grain != GrainType.NONE && preset.grainDepth > 0.01f) {
            grainShader = BitmapShader(Grain.get(preset.grain, preset.grainDepth), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
            grainPaint.shader = grainShader
            grainScale = preset.grainScale.coerceIn(0.25f, 4f)
        } else {
            grainShader = null
            grainPaint.shader = null
        }

        count = 0
        distToNext = 0f
        dabIndex = 0
        dirty.setEmpty()
        isActive = true
    }

    @Synchronized
    fun addPoint(x: Float, y: Float, pressure: Float, tilt: Float = 0f) {
        if (!isActive) return
        lastX = x
        lastY = y
        lastP = pressure
        lastT = tilt
        if (count == 0) {
            fx = x
            fy = y
            fp = pressure
            ft = tilt
            for (i in 0 until 4) {
                sx[i] = x
                sy[i] = y
                sp[i] = pressure
                st[i] = tilt
            }
            count = 1
            stampWithScatter(x, y, pressure, tilt, 0f)
            distToNext = spacingFor(pressure, tilt)
            return
        }
        val k = 1f - smooth * 0.85f
        fx += (x - fx) * k
        fy += (y - fy) * k
        fp += (pressure - fp) * max(k, 0.5f)
        ft += (tilt - ft) * max(k, 0.5f)
        push(fx, fy, fp, ft)
        drawSegment()
    }

    /** Confirma el trazo en la capa. Devuelve el área modificada (para invalidar y para el deshacer), o null. */
    @Synchronized
    fun end(): Rect? {
        if (!isActive) return null
        if (count > 0) {
            push(lastX, lastY, lastP, lastT)
            drawSegment()
            push(lastX, lastY, lastP, lastT)
            drawSegment()
        }
        isActive = false
        restoreCanvasClips()

        if (dirty.isEmpty) return null
        dirty.roundOut(tmpRect)
        val area = Rect(tmpRect)
        if (!area.intersect(0, 0, docW, docH)) {
            if (!eraser) bufCanvas?.drawRect(tmpRect, clearPaint)
            return null
        }
        if (!eraser) {
            val buf = buffer ?: return area
            if (brush.wetEdges && brush.wetEdgesIntensity > 0.01f) {
                applyWetEdges(buf, area)
            }
            if (activeAlphaLocked) {
                applyAlphaLockMask(buf, area)
            }

            commitPaint.reset()
            commitPaint.isAntiAlias = !isPixelSharpMode(brush.size)
            commitPaint.isDither = true
            commitPaint.color = brush.color.toArgb()
            commitPaint.alpha = (brush.opacity.coerceIn(0f, 1f) * 255).roundToInt()
            applyCommitBlendMode(commitPaint, brush.brushBlendMode)

            val lc = layerCanvas
            if (lc != null) {
                val sel = activeSelectionPath
                if (sel != null) {
                    val saveId = lc.save()
                    lc.clipPath(sel)
                    lc.drawBitmap(buf, area, area, commitPaint)
                    lc.restoreToCount(saveId)
                } else {
                    lc.drawBitmap(buf, area, area, commitPaint)
                }
            }
            bufCanvas?.drawRect(area, clearPaint)
        }
        return area
    }

    @Synchronized
    fun cancel() {
        if (!isActive) return
        isActive = false
        restoreCanvasClips()
        if (!eraser && !dirty.isEmpty) {
            dirty.roundOut(tmpRect)
            bufCanvas?.drawRect(tmpRect, clearPaint)
        }
        dirty.setEmpty()
    }

    @Synchronized
    fun releaseBuffer() {
        if (isActive) cancel()
        buffer?.recycle()
        buffer = null
        bufCanvas = null
        layerBitmap = null
        layerCanvas = null
        target = null
        docW = 0
        docH = 0
    }

    private fun restoreCanvasClips() {
        if (bufClipSaveCount > 0) {
            bufCanvas?.restoreToCount(bufClipSaveCount)
            bufClipSaveCount = 0
        }
        if (layerClipSaveCount > 0) {
            layerCanvas?.restoreToCount(layerClipSaveCount)
            layerClipSaveCount = 0
        }
    }

    /** Dibuja el trazo en curso (con su opacidad máxima) encima de la capa activa durante la composición. */
    @Synchronized
    fun drawPreview(c: Canvas) {
        val buf = buffer ?: return
        if (!isActive || eraser || dirty.isEmpty) return
        dirty.roundOut(prevRect)
        if (!prevRect.intersect(0, 0, docW, docH)) return
        previewPaint.reset()
        previewPaint.isAntiAlias = !isPixelSharpMode(brush.size)
        previewPaint.isFilterBitmap = !isPixelSharpMode(brush.size)
        previewPaint.isDither = true
        previewPaint.color = brush.color.toArgb()
        previewPaint.alpha = (brush.opacity.coerceIn(0f, 1f) * 255).roundToInt()

        val sel = activeSelectionPath
        if (sel != null) {
            val saveId = c.save()
            c.clipPath(sel)
            c.drawBitmap(buf, prevRect, prevRect, previewPaint)
            c.restoreToCount(saveId)
        } else {
            c.drawBitmap(buf, prevRect, prevRect, previewPaint)
        }
    }

    private fun applyCommitBlendMode(paint: Paint, mode: BlendMode) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            when (mode) {
                BlendMode.NORMAL -> paint.blendMode = android.graphics.BlendMode.SRC_OVER
                BlendMode.MULTIPLY -> paint.blendMode = android.graphics.BlendMode.MULTIPLY
                BlendMode.SCREEN -> paint.blendMode = android.graphics.BlendMode.SCREEN
                BlendMode.OVERLAY -> paint.blendMode = android.graphics.BlendMode.OVERLAY
                BlendMode.DARKEN -> paint.blendMode = android.graphics.BlendMode.DARKEN
                BlendMode.LIGHTEN -> paint.blendMode = android.graphics.BlendMode.LIGHTEN
                BlendMode.COLOR_DODGE -> paint.blendMode = android.graphics.BlendMode.COLOR_DODGE
                BlendMode.COLOR_BURN -> paint.blendMode = android.graphics.BlendMode.COLOR_BURN
                BlendMode.LINEAR_BURN -> paint.blendMode = android.graphics.BlendMode.DARKEN
                BlendMode.SOFT_LIGHT -> paint.blendMode = android.graphics.BlendMode.SOFT_LIGHT
                BlendMode.HARD_LIGHT -> paint.blendMode = android.graphics.BlendMode.HARD_LIGHT
                BlendMode.DIFFERENCE -> paint.blendMode = android.graphics.BlendMode.DIFFERENCE
                BlendMode.EXCLUSION -> paint.blendMode = android.graphics.BlendMode.EXCLUSION
                BlendMode.ADD -> paint.blendMode = android.graphics.BlendMode.PLUS
                BlendMode.SUBTRACT -> paint.blendMode = android.graphics.BlendMode.DIFFERENCE
                BlendMode.HUE -> paint.blendMode = android.graphics.BlendMode.HUE
                BlendMode.SATURATION -> paint.blendMode = android.graphics.BlendMode.SATURATION
                BlendMode.COLOR -> paint.blendMode = android.graphics.BlendMode.COLOR
                BlendMode.LUMINOSITY -> paint.blendMode = android.graphics.BlendMode.LUMINOSITY
                BlendMode.ERASE -> paint.blendMode = android.graphics.BlendMode.CLEAR
            }
        } else {
            val pdMode = when (mode) {
                BlendMode.NORMAL -> PorterDuff.Mode.SRC_OVER
                BlendMode.MULTIPLY -> PorterDuff.Mode.MULTIPLY
                BlendMode.SCREEN -> PorterDuff.Mode.SCREEN
                BlendMode.DARKEN -> PorterDuff.Mode.DARKEN
                BlendMode.LIGHTEN -> PorterDuff.Mode.LIGHTEN
                BlendMode.ADD -> PorterDuff.Mode.ADD
                BlendMode.ERASE -> PorterDuff.Mode.CLEAR
                else -> PorterDuff.Mode.SRC_OVER
            }
            paint.xfermode = PorterDuffXfermode(pdMode)
        }
    }

    // ---------------------------------------------------------------- interior
    private fun isSoftStampActive(): Boolean =
        brush.edgeMode != BrushEdgeMode.DURA || brush.hardness < 0.90f || brush.tipShape == BrushTipShape.AIRBRUSH

    private fun isPixelSharpMode(size: Float): Boolean =
        brush.tipShape == BrushTipShape.SQUARE && brush.edgeMode == BrushEdgeMode.DURA && brush.hardness >= 0.90f && size <= 24f

    private fun hashSigned(idx: Int, salt: Int): Float {
        var h = idx * 374761393 + salt * 668265263
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return ((h and 0xFFFF) / 32767.5f) - 1f
    }

    private fun push(x: Float, y: Float, p: Float, t: Float) {
        for (i in 0 until 3) {
            sx[i] = sx[i + 1]
            sy[i] = sy[i + 1]
            sp[i] = sp[i + 1]
            st[i] = st[i + 1]
        }
        sx[3] = x
        sy[3] = y
        sp[3] = p
        st[3] = t
    }

    private fun cr(a: Float, b: Float, c: Float, d: Float, t: Float): Float {
        val t2 = t * t
        val t3 = t2 * t
        return 0.5f * ((2f * b) + (-a + c) * t + (2f * a - 5f * b + 4f * c - d) * t2 + (-a + 3f * b - 3f * c + d) * t3)
    }

    private fun spacingFor(pressure: Float, tilt: Float): Float {
        val baseSize = BrushDynamics.size(brush, pressure, tilt, curveExp)
        val effSpacing = when (brush.edgeMode) {
            BrushEdgeMode.DIFU -> brush.spacing.coerceIn(0.02f, 0.14f)
            else -> brush.spacing.coerceIn(0.01f, 0.5f)
        }
        return (effSpacing * baseSize).coerceAtLeast(0.75f)
    }

    /** Dibuja el tramo p1 -> p2 de la curva colocando sellos a distancia constante. */
    private fun drawSegment() {
        val dx = sx[2] - sx[1]
        val dy = sy[2] - sy[1]
        val len = hypot(dx, dy)
        if (len < 1e-3f) return
        val segAngle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
        val chords = ceil(len / 1.5f).toInt().coerceIn(1, 64)
        var ax = sx[1]
        var ay = sy[1]
        for (i in 1..chords) {
            val t = i.toFloat() / chords
            val bx = cr(sx[0], sx[1], sx[2], sx[3], t)
            val by = cr(sy[0], sy[1], sy[2], sy[3], t)
            val cl = hypot(bx - ax, by - ay)
            var used = 0f
            while (cl > 0f && distToNext <= cl - used) {
                used += distToNext
                val f = used / cl
                val tt = (i - 1 + f) / chords
                val press = sp[1] + (sp[2] - sp[1]) * tt
                val tilt = st[1] + (st[2] - st[1]) * tt
                stampWithScatter(ax + (bx - ax) * f, ay + (by - ay) * f, press, tilt, segAngle)
                distToNext = spacingFor(press, tilt)
            }
            distToNext -= (cl - used)
            ax = bx
            ay = by
        }
    }

    private fun stampWithScatter(x: Float, y: Float, pressure: Float, tilt: Float, segAngle: Float) {
        val scatterAmount = brush.scatter.coerceIn(0f, 3f)
        if (scatterAmount <= 0.005f) {
            stamp(x, y, pressure, tilt, segAngle)
            return
        }
        val baseSize = BrushDynamics.size(brush, pressure, tilt, curveExp)
        val count = brush.scatterCount.coerceIn(1, 6)
        val radius = scatterAmount * baseSize * 1.35f
        for (s in 0 until count) {
            val ox = hashSigned(dabIndex * 7 + s, 31) * radius
            val oy = hashSigned(dabIndex * 7 + s, 47) * radius
            stamp(x + ox, y + oy, pressure, tilt, segAngle)
        }
    }

    private fun stamp(x: Float, y: Float, pressure: Float, tilt: Float, segAngle: Float) {
        val c = target ?: return
        var size = BrushDynamics.size(brush, pressure, tilt, curveExp)
        if (brush.jitterSize > 0.001f) {
            size = (size * (1f + hashSigned(dabIndex, 11) * brush.jitterSize.coerceIn(0f, 1f) * 0.55f)).coerceIn(0.5f, 600f)
        }
        val alpha = BrushDynamics.flow(brush, pressure, curveExp) * (if (eraser) brush.opacity else 1f)
        val a255 = (alpha * 255f).roundToInt().coerceIn(1, 255)

        var angle = brush.angle + if (brush.followStroke) segAngle else 0f
        if (brush.jitterAngle > 0.001f) {
            angle += hashSigned(dabIndex, 23) * brush.jitterAngle.coerceIn(0f, 1f) * 180f
        }

        val r = size * 0.5f
        dirty.union(x - r - 2f, y - r - 2f, x + r + 2f, y + r + 2f)

        val needsScratchMask = grainShader != null || (softMaskBitmap != null && needsScratchSoftVignette())
        if (needsScratchMask && size + 4f <= SCRATCH) {
            stampWithScratchBuffer(c, x, y, r, angle, a255)
        } else {
            drawTip(c, x, y, r, angle, a255, eraser)
        }
        dabIndex++
    }

    private fun needsScratchSoftVignette(): Boolean =
        when (brush.tipShape) {
            BrushTipShape.SQUARE,
            BrushTipShape.CALLIGRAPHY,
            BrushTipShape.FLAT_BRISTLE,
            BrushTipShape.SPLATTER -> isSoftStampActive()
            BrushTipShape.CUSTOM_IMAGE -> brush.edgeMode == BrushEdgeMode.DIFU
            else -> false
        }

    private fun drawTip(c: Canvas, x: Float, y: Float, r: Float, angle: Float, a: Int, erase: Boolean) {
        val xf = if (erase) dstOut else null
        val custom = brush.customTipBitmap
        val shape = if (brush.tipShape == BrushTipShape.CUSTOM_IMAGE && (custom == null || custom.isRecycled)) {
            BrushTipShape.ROUND
        } else {
            brush.tipShape
        }
        val pixelSharp = isPixelSharpMode(r * 2f)
        val soft = isSoftStampActive()

        c.save()
        c.translate(x, y)
        if (angle != 0f) c.rotate(angle)
        if (roundness != 1f && shape != BrushTipShape.ELLIPSE) c.scale(1f, roundness)

        when (shape) {
            BrushTipShape.ROUND, BrushTipShape.AIRBRUSH -> {
                val mask = softMaskBitmap
                if (soft && mask != null) {
                    softStampPaint.alpha = a
                    softStampPaint.xfermode = xf
                    tmpRectF.set(-r, -r, r, r)
                    c.drawBitmap(mask, null, tmpRectF, softStampPaint)
                } else {
                    hardPaint.alpha = a
                    hardPaint.xfermode = xf
                    c.drawCircle(0f, 0f, r, hardPaint)
                }
            }
            BrushTipShape.ELLIPSE -> {
                val mask = softMaskBitmap
                c.save()
                c.scale(1f, (roundness * 0.65f).coerceIn(0.15f, 1f))
                if (soft && mask != null) {
                    softStampPaint.alpha = a
                    softStampPaint.xfermode = xf
                    tmpRectF.set(-r, -r, r, r)
                    c.drawBitmap(mask, null, tmpRectF, softStampPaint)
                } else {
                    hardPaint.alpha = a
                    hardPaint.xfermode = xf
                    c.drawCircle(0f, 0f, r, hardPaint)
                }
                c.restore()
            }
            BrushTipShape.SQUARE -> {
                val p = if (pixelSharp) pixelHardPaint else hardPaint
                p.isAntiAlias = !pixelSharp
                p.alpha = a
                p.xfermode = xf
                c.drawRect(-r, -r, r, r, p)
            }
            BrushTipShape.CALLIGRAPHY -> {
                hardPaint.alpha = a
                hardPaint.xfermode = xf
                val chiselHalfH = (r * 0.24f).coerceAtLeast(1.2f)
                tmpRectF.set(-r, -chiselHalfH, r, chiselHalfH)
                c.drawRoundRect(tmpRectF, chiselHalfH * 0.4f, chiselHalfH * 0.4f, hardPaint)
            }
            BrushTipShape.FLAT_BRISTLE -> {
                hardPaint.xfermode = xf
                val strandCount = (r * 0.9f).roundToInt().coerceIn(4, 14)
                val spreadY = r * 0.85f
                for (i in 0 until strandCount) {
                    val frac = if (strandCount <= 1) 0f else (i.toFloat() / (strandCount - 1)) * 2f - 1f
                    val sy = frac * spreadY + hashSigned(dabIndex * 13 + i, 5) * (r * 0.12f)
                    val sx = hashSigned(dabIndex * 13 + i, 7) * (r * 0.2f)
                    val sr = (r * (0.14f + 0.12f * abs(hashSigned(i, 19)))).coerceAtLeast(0.8f)
                    val bristleAlpha = (a * (0.55f + 0.45f * abs(hashSigned(i, 29)))).roundToInt().coerceIn(1, 255)
                    hardPaint.alpha = bristleAlpha
                    c.drawCircle(sx, sy, sr, hardPaint)
                }
            }
            BrushTipShape.SPLATTER -> {
                hardPaint.xfermode = xf
                val dropCount = 7
                for (i in 0 until dropCount) {
                    val dx = hashSigned(dabIndex * 11 + i, 41) * r * 0.9f
                    val dy = hashSigned(dabIndex * 11 + i, 59) * r * 0.9f
                    val dr = (r * (0.16f + 0.22f * abs(hashSigned(dabIndex + i, 67)))).coerceAtLeast(0.9f)
                    hardPaint.alpha = (a * (0.5f + 0.5f * abs(hashSigned(i, 73)))).roundToInt().coerceIn(1, 255)
                    c.drawCircle(dx, dy, dr, hardPaint)
                }
            }
            BrushTipShape.CUSTOM_IMAGE -> {
                tipPaint.alpha = a
                tipPaint.xfermode = xf
                tipPaint.isAntiAlias = !pixelSharp
                tipPaint.isFilterBitmap = !pixelSharp
                tmpRectF.set(-r, -r, r, r)
                custom?.let { c.drawBitmap(it, null, tmpRectF, tipPaint) }
            }
        }
        c.restore()
    }

    /** Sello con grano o suavizado radial en scratch buffer ALPHA_8 y volcado único. */
    private fun stampWithScratchBuffer(c: Canvas, x: Float, y: Float, r: Float, angle: Float, a: Int) {
        val left = floor(x - r - 2f).toInt()
        val top = floor(y - r - 2f).toInt()
        val w = ceil(2f * r + 4f).toInt().coerceIn(2, SCRATCH)
        scratchCanvas.drawRect(0f, 0f, w.toFloat(), w.toFloat(), clearPaint)
        drawTip(scratchCanvas, x - left, y - top, r, angle, 255, false)

        val mask = softMaskBitmap
        if (mask != null && needsScratchSoftVignette()) {
            val halfSpan = (r + 1f)
            tmpRectF.set(
                (x - left) - halfSpan,
                (y - top) - halfSpan,
                (x - left) + halfSpan,
                (y - top) + halfSpan
            )
            scratchCanvas.drawBitmap(mask, null, tmpRectF, softVignettePaint)
        }

        if (grainShader != null) {
            gm.setScale(grainScale, grainScale)
            if (brush.grainMoving) {
                val h = (dabIndex * 2654435761L).toInt()
                gm.postTranslate((h and 255).toFloat(), ((h shr 8) and 255).toFloat())
            } else {
                gm.postTranslate(-left.toFloat(), -top.toFloat())
            }
            grainShader?.setLocalMatrix(gm)
            scratchCanvas.drawRect(0f, 0f, w.toFloat(), w.toFloat(), grainPaint)
        }

        val pixelSharp = isPixelSharpMode(r * 2f)
        blitPaint.isFilterBitmap = !pixelSharp
        blitPaint.isDither = !pixelSharp
        blitPaint.alpha = a
        blitPaint.xfermode = if (eraser) dstOut else null
        tmpRect.set(0, 0, w, w)
        tmpRectF.set(left.toFloat(), top.toFloat(), (left + w).toFloat(), (top + w).toFloat())
        c.drawBitmap(scratch, tmpRect, tmpRectF, blitPaint)
    }

    /** Borde húmedo de TODO el trazo (acuarela): el interior se aclara y el contorno conserva el pigmento. */
    private fun applyWetEdges(buf: Bitmap, area: Rect) {
        val w = area.width()
        val h = area.height()
        if (w < 2 || h < 2) return
        val blurPaint = Paint().apply {
            maskFilter = BlurMaskFilter((brush.size * 0.12f).coerceIn(1.5f, 24f), BlurMaskFilter.Blur.NORMAL)
        }
        val off = IntArray(2)
        val sub = Bitmap.createBitmap(buf, area.left, area.top, w, h)
        val blurred = sub.extractAlpha(blurPaint, off)
        val p = Paint().apply {
            xfermode = dstOut
            alpha = (brush.wetEdgesIntensity.coerceIn(0f, 1f) * 0.6f * 255).roundToInt()
        }
        bufCanvas?.drawBitmap(blurred, (area.left + off[0]).toFloat(), (area.top + off[1]).toFloat(), p)
        blurred.recycle()
        if (sub !== buf) sub.recycle()
    }

    /** Restringe el búfer ALPHA_8 al canal alfa existente de la capa cuando alphaLocked está activo. */
    private fun applyAlphaLockMask(buf: Bitmap, area: Rect) {
        val layer = layerBitmap ?: return
        val w = area.width()
        val h = area.height()
        if (w < 1 || h < 1) return
        val sub = Bitmap.createBitmap(layer, area.left, area.top, w, h)
        val alphaMask = sub.extractAlpha()
        val p = Paint().apply { xfermode = dstIn }
        bufCanvas?.drawBitmap(alphaMask, area.left.toFloat(), area.top.toFloat(), p)
        alphaMask.recycle()
        if (sub !== layer) sub.recycle()
    }

    private companion object {
        const val SCRATCH = 512
    }
}
