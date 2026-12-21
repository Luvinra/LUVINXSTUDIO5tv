package com.example.perspective

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import java.util.Locale
import kotlin.math.*

/*
 * HERRAMIENTA DE PERSPECTIVA (1, 2 y 3 puntos) con uso libre y guiado y cubo guía.
 *
 * Cámara estenopeica real: los puntos de fuga definen tres ejes perpendiculares, así el cubo
 * se encoge y se deforma con la distancia como en perspectiva correcta.
 *
 * TRABAJA EN COORDENADAS DEL DOCUMENTO (las mismas del bitmap de tu DrawingEngine):
 *  - dibújala DENTRO de tu transformación (zoom/paneo/rotación) con drawIntoCanvas { tool.draw(it.nativeCanvas) };
 *  - convierte los toques de pantalla a documento con tu función existente antes de llamar a la API;
 *  - pon tool.uiScale = 1f / zoom para que asas y líneas midan igual en pantalla a cualquier zoom.
 * Ejemplo completo de conexión en PerspectiveCompose.kt.
 *
 * Modo GUIDED: el trazo se bloquea a la regla más cercana (punto de fuga, o vertical/horizontal
 * en fugas del infinito) y constrain() devuelve puntos sobre esa recta, así tu motor dibuja en vivo.
 *
 * En modo FREE, constrain() devuelve el mismo punto (dibujo a mano alzada con las reglas de fondo).
 * En modo GUIDED el trazo es una recta que sale del punto inicial hacia el punto de fuga más cercano
 * (o vertical/horizontal en las fugas del infinito).
 */

enum class PerspMode { ONE, TWO, THREE }
enum class PerspUse { FREE, GUIDED }
enum class PerspView { BIRD, EYE, WORM }

class PerspectiveTool(
    private var w: Float = 1080f,
    private var h: Float = 1920f,
    private val density: Float = 1f
) {
    val width: Float get() = w
    val height: Float get() = h

    // ---------- opciones públicas ----------
    var mode = PerspMode.TWO
        private set
    var use = PerspUse.FREE
    var snapDeg = 14.0            // tolerancia del imán en guiado (90 = siempre se pega)
    var rayCount = 22             // rayos por punto de fuga
    var showRays = true
    var showFloor = true
    var showCube = true
    var showRow = false           // fila de cubos alejándose
    var cubeSize = 1.0            // lado del cubo
    var eyeH = 1.6                // altura del ojo sobre el suelo (en lados de cubo)
    var focal = 0.9               // solo 1 punto: distancia del ojo / ancho del documento
    var uiScale = 1f              // 1 / zoom del lienzo: asas y líneas con tamaño constante en pantalla
    var viewBounds: RectF? = null // zona visible en coords. del documento; las asas se pegan a ella (null = documento)
    var lockRay = true            // guiado: la regla se bloquea al empezar el trazo
    var previewStroke = false     // true: dibuja la recta de vista previa (si tu motor solo pinta al soltar)

    // ---------- estado interno ----------
    private var lastView = PerspView.EYE
    private var hy = 0.0          // línea del horizonte
    private var pcx = 0.0         // 1 punto: x del punto central
    private var f1x = 0.0
    private var f2x = 0.0
    private var f3x = 0.0
    private var f3y = 0.0
    private var cubeA = 0.0       // posición del cubo en el suelo
    private var cubeB = 5.0

    class Dir(val dx: Double, val dy: Double, val color: Int)
    class Stroke(val p0: PointF, val dirs: List<Dir>) {
        var q: PointF? = null
        var active = -1
    }
    private class Drag(val id: String, var x: Float, var y: Float, var off: Boolean, val ox: Float = 0f, val oy: Float = 0f)
    private class Cam(val px: Double, val py: Double, val d: Double, val e1: DoubleArray, val e2: DoubleArray, val e3: DoubleArray)
    private class Proj(val x: Double, val y: Double, val z: Double, val X: DoubleArray)
    private class Vp(val id: String?, val x: Double, val y: Double, val dx: Double, val dy: Double, val color: Int, val name: String) {
        val infinite: Boolean get() = id == null
    }
    private class Handle(val x: Float, val y: Float, val off: Boolean)

    var stroke: Stroke? = null
        private set
    private var drag: Drag? = null
    val isDragging: Boolean get() = drag != null

    private val W: Double get() = w.toDouble()
    private val H: Double get() = h.toDouble()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val u: Float get() = density * uiScale   // 1 dp en unidades del documento

    companion object {
        private val RED = Color.parseColor("#DD3333")
        private val BLUE = Color.parseColor("#3366CC")
        private val GREEN = Color.parseColor("#22AA88")
        private val ORANGE = Color.parseColor("#E08600")
    }

    init { changeView(PerspView.EYE) }

    // =============== puntos de vista y modo ===============
    fun resize(newW: Float, newH: Float) {
        if (newW <= 0f || newH <= 0f) return
        w = newW; h = newH
        changeView(lastView)
    }

    fun changeView(v: PerspView) {
        lastView = v
        val k = when (v) {
            PerspView.BIRD -> 0.15
            PerspView.EYE -> 0.5
            PerspView.WORM -> 0.85
        }
        hy = H * k
        eyeH = when (v) {
            PerspView.BIRD -> 3.0
            PerspView.EYE -> 1.6
            PerspView.WORM -> 0.5
        }
        pcx = W / 2
        f1x = -0.35 * W
        f2x = 1.35 * W
        f3x = W / 2
        f3y = hy - 1.6 * sqrt(-(f3x - f1x) * (f3x - f2x))
        fix(); placeCube()
    }

    fun changeMode(m: PerspMode) { mode = m; fix(); placeCube() }

    /** Mantiene una geometría válida (ejes perpendiculares). */
    private fun fix() {
        hy = hy.coerceIn(5.0, max(5.0, H - 5.0))
        f1x = min(f1x, f2x - 0.05 * W)
        val span = f2x - f1x
        f3x = f3x.coerceIn(f1x + span * 0.15, f2x - span * 0.15)
        val qmin = 1.15 * sqrt(-(f3x - f1x) * (f3x - f2x))
        var q = f3y - hy
        if (abs(q) < qmin) q = (if (q >= 0) 1.0 else -1.0) * qmin
        f3y = hy + q
    }

    // =============== cámara ===============
    private fun norm(v: DoubleArray): DoubleArray {
        val l = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])
        return doubleArrayOf(v[0] / l, v[1] / l, v[2] / l)
    }
    private fun dot(u: DoubleArray, v: DoubleArray) = u[0] * v[0] + u[1] * v[1] + u[2] * v[2]

    private fun cam(): Cam {
        val px: Double
        var py = hy
        val d: Double
        var e3 = doubleArrayOf(0.0, -1.0, 0.0)
        val e1: DoubleArray
        val e2: DoubleArray
        if (mode == PerspMode.ONE) {
            px = pcx; d = focal * W
            e1 = doubleArrayOf(1.0, 0.0, 0.0); e2 = doubleArrayOf(0.0, 0.0, 1.0)
        } else {
            val a = f1x
            val b = f2x
            if (mode == PerspMode.TWO) {
                px = (W / 2).coerceIn(a + (b - a) * 0.1, b - (b - a) * 0.1)
                d = sqrt(-(a - px) * (b - px))
            } else { // 3 puntos: el punto principal es el ortocentro del triángulo de fugas
                val m = (f3x - a) * (f3x - b)
                val q = f3y - hy
                px = f3x
                py = hy - m / q
                d = sqrt(max(1.0, -((a - px) * (b - px) + (hy - py).pow(2))))
                e3 = norm(doubleArrayOf(f3x - px, f3y - py, d))
                if (e3[1] > 0) e3 = doubleArrayOf(-e3[0], -e3[1], -e3[2])
            }
            e1 = norm(doubleArrayOf(a - px, hy - py, d))
            e2 = norm(doubleArrayOf(b - px, hy - py, d))
        }
        return Cam(px, py, d, e1, e2, e3)
    }

    /** Punto (a,b) del suelo a altura hgt → pantalla. */
    private fun toScreen(a: Double, b: Double, hgt: Double, c: Cam): Proj {
        val k = hgt - eyeH
        val X = DoubleArray(3) { i -> a * c.e1[i] + b * c.e2[i] + k * c.e3[i] }
        return Proj(c.px + c.d * X[0] / X[2], c.py + c.d * X[1] / X[2], X[2], X)
    }

    /** Pantalla → suelo (a,b); null si el punto está por encima del horizonte. */
    private fun toGround(x: Double, y: Double, c: Cam = cam()): Pair<Double, Double>? {
        val r = doubleArrayOf(x - c.px, y - c.py, c.d)
        val rc = dot(r, c.e3)
        if (rc >= -1e-6) return null
        val t = -eyeH / rc
        return Pair(t * dot(r, c.e1), t * dot(r, c.e2))
    }

    private fun placeCube() { // lo coloca a una distancia donde mida ~12 % del lado menor del documento
        val sy = (hy + 0.12 * min(W, H) * eyeH / cubeSize).coerceIn(hy + 25.0, max(hy + 25.0, H * 0.92))
        val g = toGround(W / 2, sy, cam())
        cubeA = g?.first ?: 0.0
        cubeB = g?.second ?: 5.0
    }

    // =============== puntos de fuga ===============
    private fun vps(): List<Vp> = when (mode) {
        PerspMode.ONE -> listOf(
            Vp("pc", pcx, hy, 0.0, 0.0, RED, "PF"),
            Vp(null, 0.0, 0.0, 1.0, 0.0, BLUE, ""),
            Vp(null, 0.0, 0.0, 0.0, 1.0, GREEN, ""))
        PerspMode.TWO -> listOf(
            Vp("f1", f1x, hy, 0.0, 0.0, RED, "PF1"),
            Vp("f2", f2x, hy, 0.0, 0.0, BLUE, "PF2"),
            Vp(null, 0.0, 0.0, 0.0, 1.0, GREEN, ""))
        PerspMode.THREE -> listOf(
            Vp("f1", f1x, hy, 0.0, 0.0, RED, "PF1"),
            Vp("f2", f2x, hy, 0.0, 0.0, BLUE, "PF2"),
            Vp("f3", f3x, f3y, 0.0, 0.0, GREEN, "PF3"))
    }

    /** Si la fuga queda fuera de la vista, el asa se pega al borde. */
    private fun handlePos(v: Vp): Handle {
        val m = 16.0 * u
        val bd = viewBounds
        val l = (bd?.left ?: 0f).toDouble() + m
        val t = (bd?.top ?: 0f).toDouble() + m
        val r = (bd?.right ?: w).toDouble() - m
        val bt = (bd?.bottom ?: h).toDouble() - m
        val x = v.x.coerceIn(l, max(l, r))
        val y = v.y.coerceIn(t, max(t, bt))
        return Handle(x.toFloat(), y.toFloat(), x != v.x || y != v.y)
    }

    // =============== interacción con las guías ===============
    /** true si el dedo agarró un punto de fuga o el cubo (entonces NO empieces un trazo). */
    fun pointerDown(x: Float, y: Float): Boolean {
        for (v in vps()) {
            val id = v.id ?: continue
            val hd = handlePos(v)
            if (hypot((hd.x - x).toDouble(), (hd.y - y).toDouble()) < 24.0 * u) {
                drag = Drag(id, x, y, hd.off); return true
            }
        }
        if (showCube) {
            val c = cam()
            val p = cubePts(cubeA, cubeB, c)
            if (p.all { it.z > c.d * 0.05 }) {
                val xd = x.toDouble(); val yd = y.toDouble()
                val inside = xd >= p.minOf { it.x } && xd <= p.maxOf { it.x } &&
                             yd >= p.minOf { it.y } && yd <= p.maxOf { it.y }
                if (inside) {
                    val base = toScreen(cubeA, cubeB, 0.0, c)
                    drag = Drag("cube", x, y, false, (xd - base.x).toFloat(), (yd - base.y).toFloat())
                    return true
                }
            }
        }
        return false
    }

    fun pointerMove(x: Float, y: Float): Boolean {
        val d = drag ?: return false
        if (d.id == "cube") {
            toGround((x - d.ox).toDouble(), (y - d.oy).toDouble())?.let { cubeA = it.first; cubeB = it.second }
        } else {
            val k = if (d.off) 4.0 else 1.0       // las fugas fuera de la vista se mueven más rápido
            val dx = (x - d.x) * k
            val dy = (y - d.y) * k
            when (d.id) {
                "pc" -> { pcx += dx; hy += dy }
                "f1" -> { f1x += dx; hy += dy }
                "f2" -> { f2x += dx; hy += dy }
                "f3" -> { f3x += dx; f3y += dy }
            }
            fix()
            vps().firstOrNull { it.id == d.id }?.let { d.off = handlePos(it).off }
        }
        d.x = x; d.y = y
        return true
    }

    fun pointerUp() { drag = null }

    // =============== trazo guiado ===============
    fun beginStroke(x: Float, y: Float) {
        val dirs = vps().map { v ->
            if (v.infinite) Dir(v.dx, v.dy, v.color)
            else {
                val dx = v.x - x
                val dy = v.y - y
                val l = hypot(dx, dy).let { if (it == 0.0) 1.0 else it }
                Dir(dx / l, dy / l, v.color)
            }
        }
        stroke = Stroke(PointF(x, y), dirs)
    }

    /** Devuelve el punto ya pegado a la regla más cercana (solo en modo GUIDED). */
    fun constrain(x: Float, y: Float): PointF {
        var out = PointF(x, y)
        val s = stroke ?: return out
        s.q = out
        if (!lockRay) s.active = -1
        if (use != PerspUse.GUIDED) return out
        val vx = (x - s.p0.x).toDouble()
        val vy = (y - s.p0.y).toDouble()
        val len = hypot(vx, vy)
        if (len < 6.0 * u) return out
        var best = if (lockRay) s.active else -1
        if (best < 0) {
            var bestAng = 1e9
            s.dirs.forEachIndexed { i, d ->
                val ang = Math.toDegrees(acos(min(1.0, abs(vx * d.dx + vy * d.dy) / len)))
                if (ang < bestAng) { bestAng = ang; best = i }
            }
            if (bestAng > snapDeg) return out
        }
        val d = s.dirs[best]
        val t = vx * d.dx + vy * d.dy
        s.active = best
        out = PointF((s.p0.x + d.dx * t).toFloat(), (s.p0.y + d.dy * t).toFloat())
        s.q = out
        return out
    }

    fun endStroke(): Stroke? { val s = stroke; stroke = null; return s }

    // =============== dibujo ===============
    fun draw(c: Canvas) {
        val cm = cam()
        if (showFloor) drawFloor(c, cm)
        if (showRays) drawRays(c)
        if (showCube) drawCubes(c, cm)
        drawStroke(c)
        drawHandles(c)
    }

    private fun line(c: Canvas, x1: Double, y1: Double, x2: Double, y2: Double) =
        c.drawLine(x1.toFloat(), y1.toFloat(), x2.toFloat(), y2.toFloat(), paint)

    private fun style(color: Int, alpha: Float, width: Float, dashed: Boolean = false) {
        paint.style = Paint.Style.STROKE
        paint.color = color
        paint.alpha = (alpha * 255).toInt()
        paint.strokeWidth = width * u
        paint.strokeCap = Paint.Cap.ROUND
        paint.pathEffect = if (dashed) DashPathEffect(floatArrayOf(8f * u, 6f * u), 0f) else null
    }

    private fun drawFloor(c: Canvas, cm: Cam) {
        val s = cubeSize
        val n = 24
        val near = cm.d * 0.05
        style(Color.BLACK, 0.14f, 1f)
        fun pt(a: Double, b: Double) = DoubleArray(3) { i -> a * cm.e1[i] + b * cm.e2[i] - eyeH * cm.e3[i] }
        fun cut(p: DoubleArray, q: DoubleArray): DoubleArray {
            val t = (near - p[2]) / (q[2] - p[2])
            return DoubleArray(3) { i -> p[i] + t * (q[i] - p[i]) }
        }
        fun seg(a0: DoubleArray, b0: DoubleArray) {
            var a = a0
            var b = b0
            if (a[2] < near && b[2] < near) return
            if (a[2] < near) a = cut(a, b) else if (b[2] < near) b = cut(b, a)
            line(c, cm.px + cm.d * a[0] / a[2], cm.py + cm.d * a[1] / a[2],
                    cm.px + cm.d * b[0] / b[2], cm.py + cm.d * b[1] / b[2])
        }
        for (i in -n..n) {
            seg(pt(i * s, -n * s), pt(i * s, n * s))
            seg(pt(-n * s, i * s), pt(n * s, i * s))
        }
    }

    private fun drawRays(c: Canvas) {
        style(Color.BLACK, 0.55f, 1f, true)           // horizonte
        line(c, 0.0, hy, W, hy)
        val a = if (use == PerspUse.GUIDED) 0.22f else 0.5f
        for (v in vps()) {
            style(v.color, a, 1f)
            if (v.infinite) {                          // fuga en el infinito: rectas paralelas
                for (i in 0..14) {
                    if (v.dx != 0.0) line(c, 0.0, H * i / 14, W, H * i / 14)
                    else line(c, W * i / 14, 0.0, W * i / 14, H)
                }
                continue
            }
            val inside = v.x in 0.0..W && v.y in 0.0..H
            var lo = -PI
            var hi = PI
            var base = 0.0
            if (!inside) {                             // abanico solo hacia la vista
                base = atan2(H / 2 - v.y, W / 2 - v.x)
                val offs = listOf(0.0 to 0.0, W to 0.0, 0.0 to H, W to H).map { (x, y) ->
                    val t = atan2(y - v.y, x - v.x) - base
                    atan2(sin(t), cos(t))
                }
                lo = offs.minOrNull() ?: -PI
                hi = offs.maxOrNull() ?: PI
            }
            val r = hypot(v.x - W / 2, v.y - H / 2) + hypot(W, H)
            for (k in 0..rayCount) {
                val t = base + lo + (hi - lo) * k / rayCount
                line(c, v.x, v.y, v.x + r * cos(t), v.y + r * sin(t))
            }
        }
    }

    private fun cubePts(a: Double, b: Double, c: Cam): List<Proj> {
        val s = cubeSize
        return List(8) { i ->
            toScreen(a + (if ((i and 1) != 0) s / 2 else -s / 2),
                     b + (if ((i and 2) != 0) s / 2 else -s / 2),
                     if ((i and 4) != 0) s else 0.0, c)
        }
    }

    private fun drawCubes(c: Canvas, cm: Cam) {
        if (showRow) { // cubos fantasma alejándose: se ve cómo se encogen y se deforman
            val sg = if (cm.e2[2] >= 0) 1.0 else -1.0
            for (k in 5 downTo 1) drawCube(c, cm, cubeA, cubeB + sg * k * cubeSize * 1.8, 0.45f)
        }
        drawCube(c, cm, cubeA, cubeB, 1f)
    }

    private fun drawCube(c: Canvas, cm: Cam, a: Double, b: Double, alpha: Float) {
        val p = cubePts(a, b, cm)
        if (p.any { it.z < cm.d * 0.05 }) return          // detrás de la cámara
        val e = arrayOf(cm.e1, cm.e2, cm.e3)
        val faceIx = arrayOf(intArrayOf(0, 2, 6, 4), intArrayOf(1, 3, 7, 5), intArrayOf(0, 1, 5, 4),
                             intArrayOf(2, 3, 7, 6), intArrayOf(0, 1, 3, 2), intArrayOf(4, 5, 7, 6))
        val axis = intArrayOf(0, 0, 1, 1, 2, 2)
        val sign = intArrayOf(-1, 1, -1, 1, -1, 1)
        val vis = BooleanArray(6) { f ->                    // cara visible = mira hacia el ojo
            val cen = DoubleArray(3) { j -> faceIx[f].fold(0.0) { s, i -> s + p[i].X[j] } / 4 }
            sign[f] * dot(e[axis[f]], cen) < 0
        }
        paint.style = Paint.Style.FILL
        paint.pathEffect = null
        for (f in 0 until 6) if (vis[f]) {
            path.reset()
            faceIx[f].forEachIndexed { k, i ->
                if (k == 0) path.moveTo(p[i].x.toFloat(), p[i].y.toFloat()) else path.lineTo(p[i].x.toFloat(), p[i].y.toFloat())
            }
            path.close()
            paint.color = Color.argb((0.16f * alpha * 255).toInt(), 255, 170, 0)
            c.drawPath(path, paint)
        }
        for (i in 0 until 8) for (bit in intArrayOf(1, 2, 4)) {
            if ((i and bit) != 0) continue
            val j = i or bit
            val visible = (0 until 6).any { vis[it] && i in faceIx[it] && j in faceIx[it] }
            style(ORANGE, if (visible) alpha else alpha * 0.6f, 2f, !visible)
            line(c, p[i].x, p[i].y, p[j].x, p[j].y)
        }
        val z = (p[0].X[2] + p[7].X[2]) / 2 / cubeSize     // distancia al ojo en lados de cubo
        textPaint.color = Color.parseColor("#7A4A00")
        textPaint.alpha = (alpha * 255).toInt()
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 12f * u
        c.drawText(String.format(Locale.US, "%.1f", z),
            ((p[0].x + p[1].x) / 2).toFloat(),
            (maxOf(p[0].y, p[1].y, p[2].y, p[3].y) + 15 * u).toFloat(), textPaint)
    }

    private fun drawStroke(c: Canvas) { // reglas desde el punto inicial y vista previa del trazo guiado
        val s = stroke ?: return
        if (use != PerspUse.GUIDED) return
        val r = hypot(W, H)
        s.dirs.forEachIndexed { i, d ->
            style(d.color, if (i == s.active) 0.95f else 0.3f, if (i == s.active) 2f else 1f)
            line(c, s.p0.x - d.dx * r, s.p0.y - d.dy * r, s.p0.x + d.dx * r, s.p0.y + d.dy * r)
        }
        if (previewStroke) s.q?.let { style(Color.parseColor("#222222"), 1f, 3f); line(c, s.p0.x.toDouble(), s.p0.y.toDouble(), it.x.toDouble(), it.y.toDouble()) }
    }

    private fun drawHandles(c: Canvas) {
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 12f * u
        for (v in vps()) {
            if (v.id == null) continue
            val hd = handlePos(v)
            paint.style = Paint.Style.FILL; paint.pathEffect = null; paint.color = v.color
            c.drawCircle(hd.x, hd.y, 11f * u, paint)
            style(Color.WHITE, 1f, 2.5f)
            c.drawCircle(hd.x, hd.y, 11f * u, paint)
            if (hd.off) { style(v.color, 1f, 1.5f, true); c.drawCircle(hd.x, hd.y, 16f * u, paint) }
            textPaint.color = v.color; textPaint.alpha = 255
            c.drawText(v.name, hd.x, if (hd.y < 40 * u) hd.y + 30 * u else hd.y - 18 * u, textPaint)
        }
    }
}
