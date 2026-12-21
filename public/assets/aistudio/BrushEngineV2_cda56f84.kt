package com.luvinxstudioz.brush   // ← cambia al paquete real (el mismo de BrushPreset)

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.graphics.toArgb
import java.nio.ByteBuffer
import kotlin.math.*

/*
 * =====================================================================================
 *  BrushPreset: CAMBIOS (modifica tu data class, no dupliques la clase)
 *
 *  QUITAR:  brushTextureEnabled, brushTextureDepth,
 *           canvasPaperTextureEnabled, canvasPaperTextureDepth, canvasPaperTextureScale
 *           (eran dos texturas que hacían lo mismo, y el "papel" no es propiedad del pincel)
 *
 *  AÑADIR (con estos valores por defecto):
 *      val pressureOpacity: Float = 0.75f,    // cuánto baja la opacidad con poca presión (0 = nada)
 *      val grain: GrainType = GrainType.NONE, // textura de grano del pincel
 *      val grainDepth: Float = 0.5f,          // 0..1 profundidad del grano
 *      val grainScale: Float = 1f,            // 0.25..4 tamaño del grano
 *      val grainMoving: Boolean = false,      // false = grano fijo al lienzo (papel); true = se mueve con el pincel
 *      val wetEdges: Boolean = false,         // borde húmedo (acuarela), se aplica al soltar el lápiz
 *      val wetEdgesIntensity: Float = 0.5f,
 *
 *  MIGRACIÓN de los pinceles actuales:
 *      canvasPaperTextureEnabled -> grain = GrainType.PAPER,  grainDepth = canvasPaperTextureDepth, grainScale = canvasPaperTextureScale
 *      brushTextureEnabled       -> grain = GrainType.CHARCOAL, grainDepth = brushTextureDepth, grainMoving = true
 *      opacity = opacidad MÁXIMA del trazo completo; flow = alfa de cada sello
 * =====================================================================================
 */

enum class GrainType { NONE, PAPER, CANVAS, CHARCOAL }

/** Dinámica de presión (misma fórmula de tamaño que tenías, con la presión limitada a 0..1 y la curva aplicada a todo). */
object BrushDynamics {
    fun curve(pressure: Float, exponent: Float): Float =
        pressure.coerceIn(0.001f, 1f).pow(exponent.coerceIn(0.2f, 3f))

    fun size(b: BrushPreset, pressure: Float, tilt: Float, exponent: Float): Float {
        val p = if (b.pressureSensitivity > 0f) curve(pressure, exponent) else 1f
        val minR = b.minSizeRatio.coerceIn(0.01f, 1f)
        val response = minR + (1f - minR) * (p * b.pressureSensitivity + (1f - b.pressureSensitivity))
        val tiltMul = 1f + tilt.coerceIn(0f, 1.5f) * b.tiltSensitivity * 0.35f
        return (b.size * response * tiltMul).coerceIn(0.5f, 600f)
    }

    /** Alfa de CADA sello (flujo). La opacidad máxima del trazo se aplica al soltar, no aquí. */
    fun flow(b: BrushPreset, pressure: Float, exponent: Float): Float {
        if (b.pressureSensitivity <= 0f || b.pressureOpacity <= 0f) return b.flow.coerceIn(0.01f, 1f)
        val p = curve(pressure, exponent)
        return (b.flow * (1f - b.pressureOpacity * (1f - p))).coerceIn(0.01f, 1f)
    }
}

/** Granos procedurales sin costuras (ALPHA_8, 256x256), con la profundidad ya aplicada y en caché. */
object Grain {
    private const val N = 256
    private val cache = HashMap<Int, Bitmap>()

    fun get(type: GrainType, depth: Float): Bitmap {
        val d = (depth.coerceIn(0f, 1f) * 100).roundToInt()
        return cache.getOrPut(type.ordinal * 1000 + d) { build(type, d / 100f) }
    }

    private fun hash01(i: Int, seed: Int): Float {
        var h = i * 374761393 + seed * 668265263
        h = (h xor (h ushr 13)) * 1274126177.toInt()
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
            val x0 = fx.toInt(); val y0 = fy.toInt()
            val tx = smooth(fx - x0); val ty = smooth(fy - y0)
            val x1 = (x0 + 1) % cells; val y1 = (y0 + 1) % cells
            val a = lat[y0 * cells + x0] + (lat[y0 * cells + x1] - lat[y0 * cells + x0]) * tx
            val b = lat[y1 * cells + x0] + (lat[y1 * cells + x1] - lat[y1 * cells + x0]) * tx
            out[y * N + x] = a + (b - a) * ty
        }
        return out
    }

    private fun build(type: GrainType, depth: Float): Bitmap {
        val v = FloatArray(N * N)
        when (type) {
            GrainType.PAPER -> { val a = noise(64, 1); val b = noise(128, 2); for (i in v.indices) v[i] = a[i] * 0.55f + b[i] * 0.45f }
            GrainType.CHARCOAL -> { val a = noise(16, 3); val b = noise(64, 4); val c = noise(128, 5)
                for (i in v.indices) v[i] = a[i] * 0.3f + b[i] * 0.4f + c[i] * 0.3f }
            GrainType.CANVAS -> { val a = noise(128, 6)           // trama de lienzo: hilos cada 8 px + algo de ruido
                for (y in 0 until N) for (x in 0 until N) {
                    val w = (sin(x * 2 * PI / 8).toFloat() * sin(y * 2 * PI / 8).toFloat()) * 0.5f + 0.5f
                    v[y * N + x] = w * 0.7f + a[y * N + x] * 0.3f
                } }
            GrainType.NONE -> v.fill(1f)
        }
        val mn = v.minOrNull() ?: 0f; val mx = v.maxOrNull() ?: 1f
        val bytes = ByteArray(N * N)
        for (i in v.indices) {
            var g = if (mx > mn) (v[i] - mn) / (mx - mn) else 1f
            if (type != GrainType.CANVAS) g = smooth(((g - 0.25f) / 0.5f).coerceIn(0f, 1f))   // más contraste
            bytes[i] = ((1f - depth * (1f - g)) * 255f).roundToInt().coerceIn(0, 255).toByte()
        }
        val bmp = Bitmap.createBitmap(N, N, Bitmap.Config.ALPHA_8)
        bmp.copyPixelsFromBuffer(ByteBuffer.wrap(bytes))
        return bmp
    }
}

/**
 * Motor de trazo. Uso desde DrawingEngine:
 *
 *   begin(layerBitmap, preset, pressureCurve)      // ACTION_DOWN
 *   addPoint(x, y, pressure, tilt)                 // cada punto (incluye los históricos); coordenadas del documento
 *   val dirty = end()                              // ACTION_UP: confirma el trazo en la capa; devuelve el área modificada
 *   drawPreview(canvas)                            // en tu composición, justo DESPUÉS de dibujar la capa activa
 *
 * Qué corrige respecto al motor anterior:
 *  - El trazo se acumula en un búfer (ALPHA_8) y se confirma con la opacidad como TOPE: "opacidad 50 %" ya no llega a 100 %.
 *  - Los sellos se colocan cada `spacing` px a lo largo de la curva (distancia acumulada): la densidad ya no depende
 *    de la velocidad ni de la frecuencia del lápiz.
 *  - Spline Catmull-Rom con un punto de retraso: sin quiebres en las uniones (el retraso es de 1 muestra, ~4-8 ms).
 *  - Dureza continua (antes solo había dos estados), grano real por píxel y borde húmedo de todo el trazo.
 *  - Sin objetos nuevos por sello: no hay basura que frene el dibujo a 120/240 Hz.
 */
class StrokeRenderer {
    var isActive = false
        private set

    private enum class Tip { HARD, SOFT, CUSTOM }

    private lateinit var brush: BrushPreset
    private var layerCanvas: Canvas? = null
    private var docW = 0
    private var docH = 0
    private var buffer: Bitmap? = null
    private var bufCanvas: Canvas? = null
    private var target: Canvas? = null
    private var eraser = false
    private var tip = Tip.HARD
    private var roundness = 1f
    private var curveExp = 1f
    private var smooth = 0f
    private var grainShader: BitmapShader? = null
    private var grainScale = 1f

    // ventana de 4 muestras (p0..p3) ya suavizadas
    private val sx = FloatArray(4); private val sy = FloatArray(4)
    private val sp = FloatArray(4); private val st = FloatArray(4)
    private var count = 0
    private var fx = 0f; private var fy = 0f; private var fp = 0f; private var ft = 0f
    private var lastX = 0f; private var lastY = 0f; private var lastP = 0f; private var lastT = 0f
    private var distToNext = 0f
    private var dabIndex = 0
    private val dirty = RectF()

    private val dstOut = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
    private val hardPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val softPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
    private val tipPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val blitPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val commitPaint = Paint()
    private val previewPaint = Paint()
    private val grainPaint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
    private val clearPaint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }
    private val gm = Matrix()
    private val tmpRectF = RectF()
    private val tmpRect = Rect()
    private val prevRect = Rect()      // aparte: drawPreview puede ejecutarse en el hilo de render
    private val scratch: Bitmap by lazy { Bitmap.createBitmap(SCRATCH, SCRATCH, Bitmap.Config.ALPHA_8) }
    private val scratchCanvas: Canvas by lazy { Canvas(scratch) }

    // ---------------------------------------------------------------- API
    fun begin(layer: Bitmap, preset: BrushPreset, pressureCurve: Float = 1f, smoothing: Float = preset.smoothing) {
        brush = preset
        curveExp = pressureCurve
        smooth = smoothing.coerceIn(0f, 0.95f)
        roundness = preset.roundness.coerceIn(0.05f, 1f)
        eraser = preset.isEraser
        layerCanvas = Canvas(layer)
        docW = layer.width; docH = layer.height

        if (eraser) target = layerCanvas else {
            var buf = buffer
            if (buf == null || buf.width != layer.width || buf.height != layer.height) {
                buf?.recycle()
                buf = Bitmap.createBitmap(layer.width, layer.height, Bitmap.Config.ALPHA_8)
                buffer = buf; bufCanvas = Canvas(buf)
            }
            target = bufCanvas
        }

        val custom = preset.customTipBitmap
        tip = when {
            preset.tipShape == BrushTipShape.CUSTOM_IMAGE && custom != null -> Tip.CUSTOM
            preset.tipShape == BrushTipShape.AIRBRUSH || preset.hardness < 0.99f -> Tip.SOFT
            else -> Tip.HARD
        }
        if (tip == Tip.SOFT) softPaint.shader = softShader(preset.hardness)

        if (preset.grain != GrainType.NONE) {
            grainShader = BitmapShader(Grain.get(preset.grain, preset.grainDepth), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
            grainPaint.shader = grainShader
            grainScale = preset.grainScale.coerceIn(0.25f, 4f)
        } else { grainShader = null; grainPaint.shader = null }

        count = 0; distToNext = 0f; dabIndex = 0; dirty.setEmpty()
        isActive = true
    }

    fun addPoint(x: Float, y: Float, pressure: Float, tilt: Float = 0f) {
        if (!isActive) return
        lastX = x; lastY = y; lastP = pressure; lastT = tilt
        if (count == 0) {
            fx = x; fy = y; fp = pressure; ft = tilt
            for (i in 0 until 4) { sx[i] = x; sy[i] = y; sp[i] = pressure; st[i] = tilt }
            count = 1
            stamp(x, y, pressure, tilt, 0f)                       // un toque sin mover también deja marca
            distToNext = spacingFor(pressure, tilt)
            return
        }
        val k = 1f - smooth * 0.85f                               // estabilizador (suavizado exponencial)
        fx += (x - fx) * k; fy += (y - fy) * k
        fp += (pressure - fp) * max(k, 0.5f); ft += (tilt - ft) * max(k, 0.5f)
        push(fx, fy, fp, ft)
        drawSegment()
    }

    /** Confirma el trazo en la capa. Devuelve el área modificada (para invalidar y para el deshacer), o null. */
    fun end(): Rect? {
        if (!isActive) return null
        if (count > 0) {                                          // vacía el retraso y llega hasta el último punto real
            push(lastX, lastY, lastP, lastT); drawSegment()
            push(lastX, lastY, lastP, lastT); drawSegment()
        }
        isActive = false
        if (dirty.isEmpty) return null
        dirty.roundOut(tmpRect)
        val area = Rect(tmpRect)
        if (!area.intersect(0, 0, docW, docH)) {                  // todo el trazo quedó fuera del lienzo
            if (!eraser) bufCanvas?.drawRect(tmpRect, clearPaint)
            return null
        }
        if (!eraser) {
            val buf = buffer ?: return area
            if (brush.wetEdges && brush.wetEdgesIntensity > 0.01f) applyWetEdges(buf, area)
            commitPaint.color = brush.color.toArgb()
            commitPaint.alpha = (brush.opacity.coerceIn(0f, 1f) * 255).roundToInt()
            // Aquí puedes mapear brush.brushBlendMode a un Xfermode (MULTIPLY, SCREEN…); NORMAL = SRC_OVER.
            layerCanvas?.drawBitmap(buf, area, area, commitPaint)
            bufCanvas?.drawRect(area, clearPaint)
        }
        return area
    }

    fun cancel() {
        if (!isActive) return
        isActive = false
        if (!eraser && !dirty.isEmpty) { dirty.roundOut(tmpRect); bufCanvas?.drawRect(tmpRect, clearPaint) }
    }

    /** Dibuja el trazo en curso (con su opacidad máxima) encima de la capa activa durante la composición. */
    fun drawPreview(c: Canvas) {
        val buf = buffer ?: return
        if (!isActive || eraser || dirty.isEmpty) return
        dirty.roundOut(prevRect)
        if (!prevRect.intersect(0, 0, docW, docH)) return
        previewPaint.color = brush.color.toArgb()
        previewPaint.alpha = (brush.opacity.coerceIn(0f, 1f) * 255).roundToInt()
        c.drawBitmap(buf, prevRect, prevRect, previewPaint)
    }

    // ---------------------------------------------------------------- interior
    private fun push(x: Float, y: Float, p: Float, t: Float) {
        for (i in 0 until 3) { sx[i] = sx[i + 1]; sy[i] = sy[i + 1]; sp[i] = sp[i + 1]; st[i] = st[i + 1] }
        sx[3] = x; sy[3] = y; sp[3] = p; st[3] = t
    }

    private fun cr(a: Float, b: Float, c: Float, d: Float, t: Float): Float {
        val t2 = t * t; val t3 = t2 * t
        return 0.5f * ((2f * b) + (-a + c) * t + (2f * a - 5f * b + 4f * c - d) * t2 + (-a + 3f * b - 3f * c + d) * t3)
    }

    private fun spacingFor(pressure: Float, tilt: Float): Float =
        (brush.spacing.coerceIn(0.01f, 0.5f) * BrushDynamics.size(brush, pressure, tilt, curveExp)).coerceAtLeast(0.75f)

    /** Dibuja el tramo p1 -> p2 de la curva colocando sellos a distancia constante (acumulada entre tramos). */
    private fun drawSegment() {
        val dx = sx[2] - sx[1]; val dy = sy[2] - sy[1]
        val len = hypot(dx, dy)
        if (len < 1e-3f) return
        val segAngle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
        val chords = ceil(len / 1.5f).toInt().coerceIn(1, 64)
        var ax = sx[1]; var ay = sy[1]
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
                stamp(ax + (bx - ax) * f, ay + (by - ay) * f, press, tilt, segAngle)
                distToNext = spacingFor(press, tilt)
            }
            distToNext -= (cl - used)
            ax = bx; ay = by
        }
    }

    private fun stamp(x: Float, y: Float, pressure: Float, tilt: Float, segAngle: Float) {
        val c = target ?: return
        val size = BrushDynamics.size(brush, pressure, tilt, curveExp)
        val alpha = BrushDynamics.flow(brush, pressure, curveExp) * (if (eraser) brush.opacity else 1f)
        val a255 = (alpha * 255f).roundToInt().coerceIn(1, 255)
        val angle = brush.angle + if (brush.followStroke) segAngle else 0f
        val r = size * 0.5f
        dirty.union(x - r - 2f, y - r - 2f, x + r + 2f, y + r + 2f)
        if (grainShader != null && size + 4f <= SCRATCH) stampGrain(c, x, y, r, angle, a255)
        else drawTip(c, x, y, r, angle, a255, eraser)
        dabIndex++
    }

    private fun drawTip(c: Canvas, x: Float, y: Float, r: Float, angle: Float, a: Int, erase: Boolean) {
        val xf = if (erase) dstOut else null
        c.save()
        c.translate(x, y)
        if (angle != 0f) c.rotate(angle)
        if (roundness != 1f) c.scale(1f, roundness)
        when (tip) {
            Tip.HARD -> { hardPaint.alpha = a; hardPaint.xfermode = xf; c.drawCircle(0f, 0f, r, hardPaint) }
            Tip.SOFT -> { softPaint.alpha = a; softPaint.xfermode = xf; c.scale(r, r); c.drawCircle(0f, 0f, 1f, softPaint) }
            Tip.CUSTOM -> { tipPaint.alpha = a; tipPaint.xfermode = xf; tmpRectF.set(-r, -r, r, r); c.drawBitmap(brush.customTipBitmap!!, null, tmpRectF, tipPaint) }
        }
        c.restore()
    }

    /** Sello con grano: se dibuja en un lienzo pequeño, se multiplica por el grano (por píxel) y se estampa. */
    private fun stampGrain(c: Canvas, x: Float, y: Float, r: Float, angle: Float, a: Int) {
        val left = floor(x - r - 2f).toInt(); val top = floor(y - r - 2f).toInt()
        val w = ceil(2f * r + 4f).toInt().coerceIn(2, SCRATCH)
        scratchCanvas.drawRect(0f, 0f, w.toFloat(), w.toFloat(), clearPaint)
        drawTip(scratchCanvas, x - left, y - top, r, angle, 255, false)
        gm.setScale(grainScale, grainScale)
        if (brush.grainMoving) {                                  // el grano acompaña al pincel (con desfase al azar por sello)
            val h = (dabIndex * 2654435761L).toInt()
            gm.postTranslate((h and 255).toFloat(), ((h shr 8) and 255).toFloat())
        } else gm.postTranslate(-left.toFloat(), -top.toFloat())  // grano fijo al lienzo: no se mueve con el trazo
        grainShader?.setLocalMatrix(gm)
        scratchCanvas.drawRect(0f, 0f, w.toFloat(), w.toFloat(), grainPaint)
        blitPaint.alpha = a
        blitPaint.xfermode = if (eraser) dstOut else null
        tmpRect.set(0, 0, w, w)
        tmpRectF.set(left.toFloat(), top.toFloat(), (left + w).toFloat(), (top + w).toFloat())
        c.drawBitmap(scratch, tmpRect, tmpRectF, blitPaint)
    }

    /** Degradado radial en coordenadas unitarias (se escala con el sello): curva suave entre `hardness` y el borde. */
    private fun softShader(hardness: Float): RadialGradient {
        val k = hardness.coerceIn(0f, 0.98f)
        val t = floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f)
        val al = floatArrayOf(1f, 0.844f, 0.5f, 0.156f, 0f)       // suavizado tipo smoothstep
        val pos = FloatArray(5) { k + (1f - k) * t[it] }
        val col = IntArray(5) { ((al[it] * 255f).roundToInt() shl 24) }
        return RadialGradient(0f, 0f, 1f, col, pos, Shader.TileMode.CLAMP)
    }

    /** Borde húmedo de TODO el trazo (no de cada sello): el interior se aclara y el contorno conserva el pigmento. */
    private fun applyWetEdges(buf: Bitmap, area: Rect) {
        val w = area.width(); val h = area.height()
        if (w < 2 || h < 2) return
        val blurPaint = Paint().apply { maskFilter = BlurMaskFilter((brush.size * 0.12f).coerceIn(1.5f, 24f), BlurMaskFilter.Blur.NORMAL) }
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

    private companion object { const val SCRATCH = 512 }
}
