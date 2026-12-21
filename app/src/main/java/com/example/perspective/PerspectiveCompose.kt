package com.example.perspective

import android.graphics.RectF
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity

/**
 * Puente entre PerspectiveTool y Compose.
 * Compose no observa los campos normales de la herramienta, por eso `tick` es un estado:
 * leerlo dentro del bloque de dibujo del Canvas hace que se repinte cuando cambia.
 */
class PerspectiveUiState(val tool: PerspectiveTool) {
    /** Activa o desactiva la herramienta (botón del panel). */
    var enabled by mutableStateOf(false)

    var tick by mutableIntStateOf(0)
        private set

    fun invalidate() { tick++ }

    /** Cambia opciones y repinta: persp.update { use = PerspUse.GUIDED; showRow = true } */
    fun update(block: PerspectiveTool.() -> Unit) {
        tool.block()
        invalidate()
    }
}

@Composable
fun rememberPerspective(docWidth: Int, docHeight: Int): PerspectiveUiState {
    val density = LocalDensity.current.density
    val state = remember {
        PerspectiveUiState(PerspectiveTool(docWidth.toFloat(), docHeight.toFloat(), density))
    }
    LaunchedEffect(docWidth, docHeight) {
        state.tool.resize(docWidth.toFloat(), docHeight.toFloat())
        state.invalidate()
    }
    return state
}

/**
 * Pasa un MotionEvent por la herramienta. Devuelve true si las guías lo consumieron
 * (agarraron un punto de fuga o el cubo): en ese caso NO se empieza ni continúa un trazo.
 * `screenToDoc` = tu conversión pantalla → documento (la misma que ya usas para los trazos).
 */
fun PerspectiveUiState.guideTouch(ev: MotionEvent, zoom: Float, screenToDoc: (Offset) -> Offset): Boolean {
    if (!enabled) return false
    tool.uiScale = if (zoom > 0.0001f) 1f / zoom else 1f
    val p = screenToDoc(Offset(ev.x, ev.y))
    return when (ev.actionMasked) {
        MotionEvent.ACTION_DOWN -> tool.pointerDown(p.x, p.y).also { if (it) invalidate() }
        MotionEvent.ACTION_MOVE -> if (tool.isDragging) {
            tool.pointerMove(p.x, p.y)
            invalidate()
            true
        } else false
        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
            val was = tool.isDragging
            tool.pointerUp()
            if (was) invalidate()
            was
        }
        else -> tool.isDragging
    }
}

/** Inicio de un trazo (coordenadas del documento). */
fun PerspectiveUiState.beginStroke(doc: Offset) {
    if (!enabled) return
    tool.beginStroke(doc.x, doc.y)
}

/**
 * Punto del pincel ya pegado a la regla si el uso es GUIDED (en FREE devuelve el mismo punto).
 * Úsalo con el punto actual Y con cada punto histórico del lote (120/240 Hz).
 */
fun PerspectiveUiState.brushPoint(doc: Offset): Offset {
    if (!enabled) return doc
    val q = tool.constrain(doc.x, doc.y)
    return Offset(q.x, q.y)
}

fun PerspectiveUiState.endStroke() {
    if (!enabled) return
    tool.endStroke()
    invalidate()
}

/** Dibuja guías, suelo y cubo. Llamar DENTRO de tu withTransform / scale { } (zoom/paneo/rotación). */
fun PerspectiveUiState.draw(scope: DrawScope, canvasSize: Size, zoom: Float, screenToDoc: (Offset) -> Offset) {
    if (!enabled) return
    tick // lee el estado para que el Canvas se repinte
    tool.uiScale = if (zoom > 0.0001f) 1f / zoom else 1f
    tool.updateViewBounds(canvasSize, screenToDoc)
    scope.drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas
        native.save()
        native.translate(-tool.width / 2f, -tool.height / 2f)
        tool.draw(native)
        native.restore()
    }
}

/**
 * Zona visible del lienzo en coordenadas del documento (caja que envuelve las 4 esquinas de la pantalla;
 * con rotación es algo mayor que lo visible). Sirve para que las asas de las fugas lejanas se peguen
 * al borde de lo que se ve, no al borde del documento.
 */
fun PerspectiveTool.updateViewBounds(canvasSize: Size, screenToDoc: (Offset) -> Offset) {
    val pts = listOf(
        Offset(0f, 0f),
        Offset(canvasSize.width, 0f),
        Offset(0f, canvasSize.height),
        Offset(canvasSize.width, canvasSize.height)
    ).map(screenToDoc)
    viewBounds = RectF(
        pts.minOf { it.x },
        pts.minOf { it.y },
        pts.maxOf { it.x },
        pts.maxOf { it.y }
    )
}
