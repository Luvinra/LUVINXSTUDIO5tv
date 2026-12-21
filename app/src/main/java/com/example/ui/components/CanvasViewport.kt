package com.example.ui.components

import android.view.MotionEvent
import androidx.compose.ui.graphics.toArgb
import kotlin.math.roundToInt
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.RotateLeft
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BrushEdgeMode
import com.example.model.BrushTipShape
import com.example.model.Tool
import com.example.state.EditorState
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkCanvasBg
import com.example.ui.theme.ElegantDarkMuted
import com.example.ui.theme.ElegantDarkOnPrimary
import com.example.ui.theme.ElegantDarkPrimary
import com.example.ui.theme.ElegantDarkSurface
import com.example.perspective.beginStroke
import com.example.perspective.brushPoint
import com.example.perspective.draw
import com.example.perspective.endStroke
import com.example.perspective.guideTouch
import kotlinx.coroutines.delay
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun CanvasViewport(
    editorState: EditorState,
    modifier: Modifier = Modifier
) {
    val comp = editorState.compositeBitmap
    val version = editorState.compositeVersion
    val imgBmp = remember(comp, version) {
        if (comp != null && !comp.isRecycled) comp.asImageBitmap() else null
    }
    val selectedTool = editorState.selectedTool
    val activeBrush = editorState.activeBrush

    var viewportWidth by remember { mutableFloatStateOf(1f) }
    var viewportHeight by remember { mutableFloatStateOf(1f) }
    val bgDots = remember(viewportWidth, viewportHeight) {
        val spacing = 28f
        val list = ArrayList<Offset>(((viewportWidth / spacing).toInt() + 1) * ((viewportHeight / spacing).toInt() + 1))
        var x = 0f
        while (x < viewportWidth) {
            var y = 0f
            while (y < viewportHeight) {
                list.add(Offset(x, y))
                y += spacing
            }
            x += spacing
        }
        list
    }

    // Live brush touch cursor tracking
    var isTouchActive by remember { mutableStateOf(false) }
    var isHoverActive by remember { mutableStateOf(false) }
    var touchScreenPos by remember { mutableStateOf(Offset.Zero) }
    var activeStylusPointerId by remember { mutableStateOf<Int?>(null) }

    // Multi-touch pinch-to-zoom, pan and 360-degree rotation gesture state
    var isMultiTouching by remember { mutableStateOf(false) }
    var initialPinchDistance by remember { mutableFloatStateOf(0f) }
    var initialPinchZoom by remember { mutableFloatStateOf(1f) }
    var initialPinchAngle by remember { mutableFloatStateOf(0f) }
    var initialCanvasRotation by remember { mutableFloatStateOf(0f) }
    var previousPinchCenter by remember { mutableStateOf(Offset.Zero) }
    var multiTouchDownTime by remember { mutableStateOf(0L) }
    var multiTouchMoved by remember { mutableStateOf(false) }
    var multiTouchFingerCount by remember { mutableStateOf(0) }

    // Zero-allocation reusable buffers for high-rate stylus / touch input batches
    val batchXs = remember { FloatArray(256) }
    val batchYs = remember { FloatArray(256) }
    val batchPs = remember { FloatArray(256) }
    val batchTs = remember { FloatArray(256) }

    // Transient HUD feedback timer
    LaunchedEffect(editorState.gestureFeedbackMessage) {
        if (editorState.gestureFeedbackMessage != null) {
            delay(1200)
            editorState.gestureFeedbackMessage = null
        }
    }

    // Keep perspective guides synchronized with document dimensions
    val currentDoc = editorState.document
    val currentDocW = currentDoc?.settings?.width?.toFloat() ?: 1080f
    val currentDocH = currentDoc?.settings?.height?.toFloat() ?: 1920f
    LaunchedEffect(currentDocW, currentDocH) {
        editorState.perspectiveState.tool.resize(currentDocW, currentDocH)
        editorState.perspectiveState.invalidate()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ElegantDarkCanvasBg)
            .clipToBounds()
            .testTag("canvas_viewport")
            .pointerInput(selectedTool) {
                if (selectedTool == Tool.HAND || selectedTool == Tool.ZOOM) {
                    detectTransformGestures { _, pan, zoomChange, rotationChange ->
                        editorState.panOffset += pan
                        editorState.zoom = (editorState.zoom * zoomChange).coerceIn(0.1f, 15f)
                        editorState.canvasRotation = (editorState.canvasRotation + rotationChange) % 360f
                    }
                }
            }
            .pointerInteropFilter { motionEvent ->
                if (selectedTool == Tool.HAND || selectedTool == Tool.ZOOM) {
                    return@pointerInteropFilter false
                }

                val doc = editorState.document ?: return@pointerInteropFilter false
                val docW = doc.settings.width.toFloat()
                val docH = doc.settings.height.toFloat()

                val baseScale = (minOf(viewportWidth / docW, viewportHeight / docH) * editorState.zoom).coerceAtLeast(0.001f)
                val centerX = viewportWidth / 2f + editorState.panOffset.x
                val centerY = viewportHeight / 2f + editorState.panOffset.y

                val rad = Math.toRadians(-editorState.canvasRotation.toDouble())
                val cosA = cos(rad).toFloat()
                val sinA = sin(rad).toFloat()

                // Full 360° coordinate un-mapping from screen to document (precalculated trig)
                fun mapScreenToDoc(screenX: Float, screenY: Float): Offset {
                    val dx = screenX - centerX
                    val dy = screenY - centerY
                    val rotX = dx * cosA - dy * sinA
                    val rotY = dx * sinA + dy * cosA

                    var docX = rotX / baseScale + (docW / 2f)
                    var docY = rotY / baseScale + (docH / 2f)

                    if (editorState.isFlippedHorizontally) {
                        docX = docW - docX
                    }
                    if (editorState.isFlippedVertically) {
                        docY = docH - docY
                    }
                    val safeX = if (docX.isNaN() || docX.isInfinite()) 0f else docX
                    val safeY = if (docY.isNaN() || docY.isInfinite()) 0f else docY
                    return Offset(safeX, safeY)
                }

                val pointerCount = motionEvent.pointerCount
                val actionMasked = motionEvent.actionMasked
                val actionIndex = motionEvent.actionIndex

                val persp = editorState.perspectiveState
                val screenToDoc: (Offset) -> Offset = { Offset(mapScreenToDoc(it.x, it.y).x, mapScreenToDoc(it.x, it.y).y) }

                // Cancel guide dragging immediately if multi-touch gesture occurs to prevent conflict
                if (pointerCount >= 2 && persp.tool.isDragging) {
                    persp.tool.pointerUp()
                    persp.invalidate()
                }

                // 1) Las guías tienen prioridad en single-touch: si agarraron un punto de fuga o el cubo, no se dibuja
                if (persp.enabled && pointerCount == 1 && persp.guideTouch(motionEvent, baseScale, screenToDoc)) {
                    return@pointerInteropFilter true
                }

                // Check for Stylus presence across all active pointers
                var stylusIndex: Int? = null
                for (idx in 0 until pointerCount) {
                    val tt = motionEvent.getToolType(idx)
                    if (tt == MotionEvent.TOOL_TYPE_STYLUS || tt == MotionEvent.TOOL_TYPE_ERASER) {
                        stylusIndex = idx
                        break
                    }
                }

                // ============================================================
                // 1. PALM REJECTION & STYLUS ISOLATION
                // When Palm Rejection is active and a stylus is down, IGNORE all fingers/palms!
                // ============================================================
                val isPalmRejectionActive = editorState.tabletSettings.palmRejection
                if (isPalmRejectionActive && (stylusIndex != null || activeStylusPointerId != null)) {
                    val targetStylusIndex = stylusIndex ?: (0 until pointerCount).firstOrNull {
                        motionEvent.getPointerId(it) == activeStylusPointerId
                    }

                    if (targetStylusIndex != null) {
                        val stylusPointerId = motionEvent.getPointerId(targetStylusIndex)
                        activeStylusPointerId = stylusPointerId

                        // If a secondary finger touches down or lifts, DO NOT interrupt the stylus!
                        if (actionMasked == MotionEvent.ACTION_POINTER_DOWN || actionMasked == MotionEvent.ACTION_POINTER_UP) {
                            if (actionIndex != targetStylusIndex) {
                                // Ignore non-stylus pointer changes completely
                                return@pointerInteropFilter true
                            }
                        }

                        val sx = motionEvent.getX(targetStylusIndex)
                        val sy = motionEvent.getY(targetStylusIndex)
                        val docPoint = mapScreenToDoc(sx, sy)
                        touchScreenPos = Offset(sx, sy)

                        val rawPressure = motionEvent.getPressure(targetStylusIndex)
                        val pressure = if (rawPressure > 0f) rawPressure else 1f
                        val tiltX = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                            motionEvent.getAxisValue(MotionEvent.AXIS_TILT, targetStylusIndex)
                        } else 0f

                        when (actionMasked) {
                            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                                isTouchActive = true
                                isMultiTouching = false
                                if (persp.enabled) persp.beginStroke(docPoint)
                                val constrained = persp.brushPoint(docPoint)
                                editorState.onTouchDown(constrained, pressure, tiltX, 0f)
                                return@pointerInteropFilter true
                            }
                            MotionEvent.ACTION_MOVE -> {
                                isTouchActive = true
                                val historySize = motionEvent.historySize
                                if (historySize > 0) {
                                    val totalCount = minOf(historySize + 1, batchXs.size)
                                    for (h in 0 until (totalCount - 1)) {
                                        val hx = motionEvent.getHistoricalX(targetStylusIndex, h)
                                        val hy = motionEvent.getHistoricalY(targetStylusIndex, h)
                                        val hp = motionEvent.getHistoricalPressure(targetStylusIndex, h)
                                        val rawHPoint = mapScreenToDoc(hx, hy)
                                        val hPoint = persp.brushPoint(rawHPoint)
                                        batchXs[h] = hPoint.x
                                        batchYs[h] = hPoint.y
                                        batchPs[h] = if (hp > 0f) hp else pressure
                                        batchTs[h] = tiltX
                                    }
                                    val finalPoint = persp.brushPoint(docPoint)
                                    batchXs[totalCount - 1] = finalPoint.x
                                    batchYs[totalCount - 1] = finalPoint.y
                                    batchPs[totalCount - 1] = pressure
                                    batchTs[totalCount - 1] = tiltX
                                    editorState.onTouchMoveBatch(batchXs, batchYs, batchPs, batchTs, totalCount)
                                } else {
                                    val finalPoint = persp.brushPoint(docPoint)
                                    editorState.onTouchMove(finalPoint, pressure, tiltX, 0f)
                                }
                                return@pointerInteropFilter true
                            }
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_UP -> {
                                if (actionMasked != MotionEvent.ACTION_POINTER_UP || actionIndex == targetStylusIndex) {
                                    isTouchActive = false
                                    activeStylusPointerId = null
                                    persp.endStroke()
                                    editorState.onTouchUp()
                                }
                                return@pointerInteropFilter true
                            }
                        }
                    }
                }

                // If stylus was lifted, clear stylus tracking
                if (actionMasked == MotionEvent.ACTION_UP || actionMasked == MotionEvent.ACTION_CANCEL) {
                    activeStylusPointerId = null
                }

                // ============================================================
                // 2. MULTI-TOUCH GESTURES (Only when NO active stylus is drawing)
                // Pinch-to-Zoom, 2-Finger Pan, 360-Degree Rotation, 2/3 Finger Undo/Redo
                // ============================================================
                if (pointerCount >= 2) {
                    val p0 = Offset(motionEvent.getX(0), motionEvent.getY(0))
                    val p1 = Offset(motionEvent.getX(1), motionEvent.getY(1))
                    val currentDistance = hypot(p1.x - p0.x, p1.y - p0.y)
                    val currentCenter = Offset((p0.x + p1.x) / 2f, (p0.y + p1.y) / 2f)
                    val currentAngle = Math.toDegrees(atan2((p1.y - p0.y).toDouble(), (p1.x - p0.x).toDouble())).toFloat()

                    when (actionMasked) {
                        MotionEvent.ACTION_POINTER_DOWN -> {
                            if (persp.enabled) persp.endStroke()
                            editorState.cancelCurrentStroke()
                            isTouchActive = false
                            isMultiTouching = true
                            initialPinchDistance = currentDistance
                            initialPinchZoom = editorState.zoom
                            initialPinchAngle = currentAngle
                            initialCanvasRotation = editorState.canvasRotation
                            previousPinchCenter = currentCenter
                            multiTouchDownTime = System.currentTimeMillis()
                            multiTouchMoved = false
                            multiTouchFingerCount = pointerCount
                        }
                        MotionEvent.ACTION_MOVE -> {
                            if (isMultiTouching && initialPinchDistance > 10f) {
                                val distanceDiff = kotlin.math.abs(currentDistance - initialPinchDistance)
                                val panDiff = (currentCenter - previousPinchCenter).getDistance()
                                val angleDiff = kotlin.math.abs(currentAngle - initialPinchAngle)

                                if (distanceDiff > 8f || panDiff > 8f || angleDiff > 4f) {
                                    multiTouchMoved = true
                                }

                                // 1. Smooth Zoom
                                val scaleFactor = (currentDistance / initialPinchDistance).coerceIn(0.2f, 5f)
                                editorState.zoom = (initialPinchZoom * scaleFactor).coerceIn(0.1f, 15f)

                                // 2. Smooth Pan
                                val panDelta = currentCenter - previousPinchCenter
                                editorState.panOffset += panDelta
                                previousPinchCenter = currentCenter

                                // 3. Smooth 360-Degree Canvas Rotation
                                val deltaRotation = currentAngle - initialPinchAngle
                                var newRotation = (initialCanvasRotation + deltaRotation) % 360f
                                if (newRotation < 0f) newRotation += 360f

                                // Magnetic snap near 0°, 90°, 180°, 270° within 3 degrees
                                val snapThreshold = 3f
                                when {
                                    newRotation in 0f..snapThreshold || newRotation >= 360f - snapThreshold -> newRotation = 0f
                                    kotlin.math.abs(newRotation - 90f) <= snapThreshold -> newRotation = 90f
                                    kotlin.math.abs(newRotation - 180f) <= snapThreshold -> newRotation = 180f
                                    kotlin.math.abs(newRotation - 270f) <= snapThreshold -> newRotation = 270f
                                }
                                editorState.canvasRotation = newRotation
                            }
                        }
                        MotionEvent.ACTION_POINTER_UP -> {
                            val duration = System.currentTimeMillis() - multiTouchDownTime
                            if (!multiTouchMoved && duration < 350 && editorState.tabletSettings.multiTouchGesturesEnabled) {
                                when (multiTouchFingerCount) {
                                    2 -> {
                                        if (editorState.canUndo) {
                                            editorState.undo()
                                            editorState.triggerGestureFeedback("↩ Deshacer")
                                        }
                                    }
                                    3 -> {
                                        if (editorState.canRedo) {
                                            editorState.redo()
                                            editorState.triggerGestureFeedback("↪ Rehacer")
                                        }
                                    }
                                    4 -> {
                                        editorState.isFocusMode = !editorState.isFocusMode
                                        editorState.triggerGestureFeedback(if (editorState.isFocusMode) "Modo Enfoque" else "Mostrar Paneles")
                                    }
                                }
                            }
                            isMultiTouching = false
                        }
                    }
                    return@pointerInteropFilter true
                }

                // If exiting multi-touch
                if (isMultiTouching) {
                    if (actionMasked == MotionEvent.ACTION_UP || actionMasked == MotionEvent.ACTION_CANCEL) {
                        isMultiTouching = false
                    }
                    return@pointerInteropFilter true
                }

                // Palm Rejection: Ignore large accidental palm contacts if no stylus
                if (isPalmRejectionActive && stylusIndex == null && motionEvent.size > 0.45f) {
                    return@pointerInteropFilter true
                }

                // ============================================================
                // 3. SINGLE TOUCH DRAWING & EYEDROPPER PIPELINE
                // ============================================================
                val docPoint = mapScreenToDoc(motionEvent.x, motionEvent.y)
                touchScreenPos = Offset(motionEvent.x, motionEvent.y)

                if (selectedTool == Tool.COLOR_PICKER || editorState.isEyedropperActive) {
                    val sampled = editorState.sampleCanvasColorAt(docPoint.x.toInt(), docPoint.y.toInt(), editorState.eyedropperSampleMode)
                    return@pointerInteropFilter when (actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            editorState.isEyedropperActive = true
                            editorState.eyedropperPreviousColor = editorState.currentColor
                            editorState.eyedropperLiveColor = sampled
                            editorState.eyedropperScreenPosition = touchScreenPos
                            editorState.eyedropperDocPosition = docPoint
                            true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            editorState.isEyedropperActive = true
                            editorState.eyedropperLiveColor = sampled
                            editorState.eyedropperScreenPosition = touchScreenPos
                            editorState.eyedropperDocPosition = docPoint
                            true
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            editorState.isEyedropperActive = false
                            if (sampled != Color.Transparent) {
                                editorState.selectColor(sampled)
                                val hex = com.example.model.HsvColor.fromColor(sampled).toHex()
                                editorState.triggerGestureFeedback("Color Tomado: $hex")
                            }
                            if (editorState.previousToolBeforeEyedropper != null) {
                                editorState.selectTool(editorState.previousToolBeforeEyedropper!!)
                                editorState.previousToolBeforeEyedropper = null
                            }
                            true
                        }
                        else -> false
                    }
                }

                val rawPressure = motionEvent.pressure
                val pressure = if (rawPressure > 0f) rawPressure else 1f
                val tiltX = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    motionEvent.getAxisValue(MotionEvent.AXIS_TILT)
                } else 0f

                when (actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        isTouchActive = true
                        if (persp.enabled) persp.beginStroke(docPoint)
                        val constrained = persp.brushPoint(docPoint)
                        editorState.onTouchDown(constrained, pressure, tiltX, 0f)
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        isTouchActive = true
                        val historySize = motionEvent.historySize
                        if (historySize > 0) {
                            val totalCount = minOf(historySize + 1, batchXs.size)
                            for (h in 0 until (totalCount - 1)) {
                                val rawHPoint = mapScreenToDoc(motionEvent.getHistoricalX(h), motionEvent.getHistoricalY(h))
                                val hPoint = persp.brushPoint(rawHPoint)
                                batchXs[h] = hPoint.x
                                batchYs[h] = hPoint.y
                                val hPressure = motionEvent.getHistoricalPressure(h)
                                batchPs[h] = if (hPressure > 0f) hPressure else pressure
                                batchTs[h] = tiltX
                            }
                            val finalPoint = persp.brushPoint(docPoint)
                            batchXs[totalCount - 1] = finalPoint.x
                            batchYs[totalCount - 1] = finalPoint.y
                            batchPs[totalCount - 1] = pressure
                            batchTs[totalCount - 1] = tiltX
                            editorState.onTouchMoveBatch(batchXs, batchYs, batchPs, batchTs, totalCount)
                        } else {
                            val finalPoint = persp.brushPoint(docPoint)
                            editorState.onTouchMove(finalPoint, pressure, tiltX, 0f)
                        }
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        isTouchActive = false
                        persp.endStroke()
                        editorState.onTouchUp()
                        true
                    }
                    MotionEvent.ACTION_HOVER_MOVE, MotionEvent.ACTION_HOVER_ENTER -> {
                        touchScreenPos = Offset(motionEvent.x, motionEvent.y)
                        isHoverActive = true
                        true
                    }
                    MotionEvent.ACTION_HOVER_EXIT -> {
                        isHoverActive = false
                        true
                    }
                    else -> false
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            viewportWidth = size.width
            viewportHeight = size.height

            val doc = editorState.document ?: return@Canvas
            val docW = doc.settings.width.toFloat()
            val docH = doc.settings.height.toFloat()

            val baseScale = minOf(size.width / docW, size.height / docH) * editorState.zoom
            val centerX = size.width / 2f + editorState.panOffset.x
            val centerY = size.height / 2f + editorState.panOffset.y

            val canvasRad = Math.toRadians(-editorState.canvasRotation.toDouble())
            val canvasCosA = cos(canvasRad).toFloat()
            val canvasSinA = sin(canvasRad).toFloat()
            fun canvasScreenToDoc(screen: Offset): Offset {
                val dx = screen.x - centerX
                val dy = screen.y - centerY
                val rotX = dx * canvasCosA - dy * canvasSinA
                val rotY = dx * canvasSinA + dy * canvasCosA
                var docX = rotX / baseScale + (docW / 2f)
                var docY = rotY / baseScale + (docH / 2f)
                if (editorState.isFlippedHorizontally) docX = docW - docX
                if (editorState.isFlippedVertically) docY = docH - docY
                val safeX = if (docX.isNaN() || docX.isInfinite()) 0f else docX
                val safeY = if (docY.isNaN() || docY.isInfinite()) 0f else docY
                return Offset(safeX, safeY)
            }

            // Subtle dot pattern in workspace (batched)
            if (bgDots.isNotEmpty()) {
                drawPoints(
                    points = bgDots,
                    pointMode = PointMode.Points,
                    color = Color.White.copy(alpha = 0.045f),
                    strokeWidth = 2.2f,
                    cap = StrokeCap.Round
                )
            }

            // Observe live stroke & transform versions inside draw scope (zero recomposition per move)
            val strokeTick = editorState.liveStrokeVersion
            val transformTick = editorState.transformVersion

            // Draw composite bitmap with Scale, 360-Degree Rotation & Translate
            translate(centerX, centerY) {
                rotate(degrees = editorState.canvasRotation, pivot = Offset.Zero) {
                    val targetW = docW * baseScale
                    val targetH = docH * baseScale

                    // Draw canvas border shadow & outline
                    drawRect(
                        color = Color.Black.copy(alpha = 0.5f),
                        topLeft = Offset(-targetW / 2f - 4f, -targetH / 2f - 4f),
                        size = Size(targetW + 8f, targetH + 8f)
                    )

                    if (imgBmp != null && version >= 0 && transformTick >= 0) {
                        val useNearest = baseScale >= 3.5f ||
                            (activeBrush.tipShape == BrushTipShape.SQUARE && activeBrush.edgeMode == BrushEdgeMode.DURA)
                        scale(
                            scaleX = if (editorState.isFlippedHorizontally) -baseScale else baseScale,
                            scaleY = if (editorState.isFlippedVertically) -baseScale else baseScale,
                            pivot = Offset.Zero
                        ) {
                            // 🧅 Onion Skin Rendering (Exclusive to Animation Mode when not playing)
                            if (doc.projectType == com.example.model.ProjectType.ANIMATION &&
                                doc.animationSettings.onionSkin.enabled &&
                                !editorState.animationEngine.isPlaying
                            ) {
                                val nativeCanvas = drawContext.canvas.nativeCanvas
                                nativeCanvas.save()
                                nativeCanvas.translate(-docW / 2f, -docH / 2f)
                                editorState.animationEngine.drawOnionSkin(
                                    canvas = nativeCanvas,
                                    doc = doc,
                                    destWidth = docW.toInt(),
                                    destHeight = docH.toInt()
                                )
                                nativeCanvas.restore()
                            }

                            drawImage(
                                image = imgBmp,
                                dstOffset = IntOffset((-docW / 2f).toInt(), (-docH / 2f).toInt()),
                                dstSize = IntSize(docW.toInt(), docH.toInt()),
                                filterQuality = if (useNearest) FilterQuality.None else FilterQuality.High
                            )

                            // Live stroke overlay (StrokeRenderer zero-latency preview)
                            if (strokeTick >= 0 && editorState.drawingEngine.strokeRenderer.isActive) {
                                val nativeCanvas = drawContext.canvas.nativeCanvas
                                nativeCanvas.save()
                                nativeCanvas.translate(-docW / 2f, -docH / 2f)
                                editorState.drawingEngine.strokeRenderer.drawPreview(nativeCanvas)
                                nativeCanvas.restore()
                            }

                            // 🔷 Live Shape Drag Preview (Temporary layer preview without touching the real layer)
                            if (selectedTool == Tool.SHAPES) {
                                val sStart = editorState.shapeStartPoint
                                val sEnd = editorState.shapeEndPoint
                                if (sStart != null && sEnd != null) {
                                    val nativeCanvas = drawContext.canvas.nativeCanvas
                                    nativeCanvas.save()
                                    nativeCanvas.translate(-docW / 2f, -docH / 2f)

                                    val left = minOf(sStart.x, sEnd.x)
                                    val top = minOf(sStart.y, sEnd.y)
                                    val right = maxOf(sStart.x, sEnd.x)
                                    val bottom = maxOf(sStart.y, sEnd.y)
                                    val shapeW = right - left
                                    val shapeH = bottom - top

                                    val previewPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.DITHER_FLAG).apply {
                                        color = activeBrush.color.toArgb()
                                        alpha = (activeBrush.opacity.coerceIn(0f, 1f) * 255).roundToInt()
                                        style = if (editorState.fillSettings.mode == com.example.model.FillMode.SOLID) android.graphics.Paint.Style.FILL else android.graphics.Paint.Style.STROKE
                                        strokeWidth = activeBrush.size
                                        strokeCap = android.graphics.Paint.Cap.ROUND
                                        strokeJoin = android.graphics.Paint.Join.ROUND
                                    }

                                    when (editorState.selectedShape) {
                                        com.example.model.ShapeType.LINE -> nativeCanvas.drawLine(sStart.x, sStart.y, sEnd.x, sEnd.y, previewPaint)
                                        com.example.model.ShapeType.RECTANGLE -> nativeCanvas.drawRect(left, top, right, bottom, previewPaint)
                                        com.example.model.ShapeType.CIRCLE -> {
                                            val r = maxOf(shapeW, shapeH) / 2f
                                            nativeCanvas.drawCircle((sStart.x + sEnd.x) / 2f, (sStart.y + sEnd.y) / 2f, r, previewPaint)
                                        }
                                        com.example.model.ShapeType.OVAL -> nativeCanvas.drawOval(left, top, right, bottom, previewPaint)
                                        com.example.model.ShapeType.STAR -> {
                                            val cx = (sStart.x + sEnd.x) / 2f
                                            val cy = (sStart.y + sEnd.y) / 2f
                                            val big = maxOf(shapeW, shapeH) / 2f
                                            val small = big * 0.45f
                                            val starPath = android.graphics.Path()
                                            for (k in 0 until 10) {
                                                val ang = -Math.PI / 2 + k * Math.PI / 5
                                                val rad = if (k % 2 == 0) big else small
                                                val px = (cx + kotlin.math.cos(ang) * rad).toFloat()
                                                val py = (cy + kotlin.math.sin(ang) * rad).toFloat()
                                                if (k == 0) starPath.moveTo(px, py) else starPath.lineTo(px, py)
                                            }
                                            starPath.close()
                                            nativeCanvas.drawPath(starPath, previewPaint)
                                        }
                                        com.example.model.ShapeType.ARROW -> {
                                            val arrowPath = android.graphics.Path()
                                            arrowPath.moveTo(sStart.x, sStart.y)
                                            arrowPath.lineTo(sEnd.x, sEnd.y)
                                            val len = kotlin.math.hypot((sEnd.x - sStart.x).toDouble(), (sEnd.y - sStart.y).toDouble()).toFloat()
                                            val head = (activeBrush.size * 2f).coerceIn(12f, maxOf(12f, len * 0.4f))
                                            val a = kotlin.math.atan2((sEnd.y - sStart.y).toDouble(), (sEnd.x - sStart.x).toDouble())
                                            val h1x = (sEnd.x - head * kotlin.math.cos(a - Math.PI / 6)).toFloat()
                                            val h1y = (sEnd.y - head * kotlin.math.sin(a - Math.PI / 6)).toFloat()
                                            val h2x = (sEnd.x - head * kotlin.math.cos(a + Math.PI / 6)).toFloat()
                                            val h2y = (sEnd.y - head * kotlin.math.sin(a + Math.PI / 6)).toFloat()
                                            arrowPath.moveTo(h1x, h1y)
                                            arrowPath.lineTo(sEnd.x, sEnd.y)
                                            arrowPath.lineTo(h2x, h2y)
                                            nativeCanvas.drawPath(arrowPath, previewPaint)
                                        }
                                    }
                                    nativeCanvas.restore()
                                }
                            }

                            // 🔄 Live Transform / Move Floating Bitmap Preview
                            val session = editorState.transformSession
                            if (session != null && !session.floatingBitmap.isRecycled) {
                                val activeLayer = doc.layers.find { it.id == doc.activeLayerId }
                                val layerAlpha = (activeLayer?.opacity ?: 1f).coerceIn(0f, 1f)

                                drawContext.canvas.save()
                                drawContext.canvas.translate(-docW / 2f, -docH / 2f)
                                val androidCanvas = drawContext.canvas.nativeCanvas

                                val matrix = android.graphics.Matrix()
                                matrix.postTranslate(session.sourceBounds.left, session.sourceBounds.top)
                                val sessionMatrix = session.buildMatrix()
                                sessionMatrix.preTranslate(-session.sourceBounds.left, -session.sourceBounds.top)
                                matrix.postConcat(sessionMatrix)

                                val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG).apply {
                                    alpha = (layerAlpha * 255).toInt().coerceIn(0, 255)
                                }
                                androidCanvas.drawBitmap(session.floatingBitmap, matrix, p)
                                drawContext.canvas.restore()
                            }

                            // ✂️ Selection Outline & Real-time Visual Feedback (High-Contrast Dual Contour & Tint)
                            val isLassoActive = editorState.activeLassoPoints.size >= 2
                            val isRectSelecting = editorState.selectedTool == com.example.model.Tool.SELECT &&
                                    editorState.shapeStartPoint != null && editorState.shapeEndPoint != null

                            // 1. Live Lasso Drawing Feedback
                            if (isLassoActive) {
                                val pts = editorState.activeLassoPoints
                                val livePath = androidx.compose.ui.graphics.Path().apply {
                                    moveTo(pts[0].x - docW / 2f, pts[0].y - docH / 2f)
                                    for (i in 1 until pts.size) {
                                        lineTo(pts[i].x - docW / 2f, pts[i].y - docH / 2f)
                                    }
                                }

                                // Soft translucent fill if polygon has area
                                if (pts.size >= 3) {
                                    val closedPath = androidx.compose.ui.graphics.Path().apply {
                                        addPath(livePath)
                                        close()
                                    }
                                    drawPath(
                                        path = closedPath,
                                        color = Color(0x3500E5FF)
                                    )
                                }

                                // Outer High-Contrast Dark Border
                                drawPath(
                                    path = livePath,
                                    color = Color(0xEE000000),
                                    style = Stroke(width = 5.0f / baseScale)
                                )
                                // Inner Bright White / Cyan Dashed Line
                                drawPath(
                                    path = livePath,
                                    color = Color(0xFF00E5FF),
                                    style = Stroke(
                                        width = 2.4f / baseScale,
                                        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                                            floatArrayOf(8f / baseScale, 8f / baseScale),
                                            0f
                                        )
                                    )
                                )

                                // Closing guide line back to start point
                                val closeGuidePath = androidx.compose.ui.graphics.Path().apply {
                                    moveTo(pts.last().x - docW / 2f, pts.last().y - docH / 2f)
                                    lineTo(pts.first().x - docW / 2f, pts.first().y - docH / 2f)
                                }
                                drawPath(
                                    path = closeGuidePath,
                                    color = Color.White.copy(alpha = 0.7f),
                                    style = Stroke(
                                        width = 1.8f / baseScale,
                                        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                                            floatArrayOf(6f / baseScale, 6f / baseScale),
                                            0f
                                        )
                                    )
                                )

                                // Starting anchor dot indicator
                                drawCircle(
                                    color = Color.Black,
                                    radius = 6f / baseScale,
                                    center = Offset(pts.first().x - docW / 2f, pts.first().y - docH / 2f)
                                )
                                drawCircle(
                                    color = Color(0xFF00E5FF),
                                    radius = 4.5f / baseScale,
                                    center = Offset(pts.first().x - docW / 2f, pts.first().y - docH / 2f)
                                )
                            }

                            // 2. Live Rectangular Selection Feedback
                            if (isRectSelecting) {
                                val p1 = editorState.shapeStartPoint!!
                                val p2 = editorState.shapeEndPoint!!
                                val left = minOf(p1.x, p2.x) - docW / 2f
                                val top = minOf(p1.y, p2.y) - docH / 2f
                                val rectW = kotlin.math.abs(p2.x - p1.x)
                                val rectH = kotlin.math.abs(p2.y - p1.y)

                                if (rectW > 1f && rectH > 1f) {
                                    // Translucent fill
                                    drawRect(
                                        color = Color(0x3500E5FF),
                                        topLeft = Offset(left, top),
                                        size = androidx.compose.ui.geometry.Size(rectW, rectH)
                                    )
                                    // Outer dark border
                                    drawRect(
                                        color = Color(0xEE000000),
                                        topLeft = Offset(left, top),
                                        size = androidx.compose.ui.geometry.Size(rectW, rectH),
                                        style = Stroke(width = 5.0f / baseScale)
                                    )
                                    // Middle white dashed stroke
                                    drawRect(
                                        color = Color.White,
                                        topLeft = Offset(left, top),
                                        size = androidx.compose.ui.geometry.Size(rectW, rectH),
                                        style = Stroke(
                                            width = 2.4f / baseScale,
                                            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                                                floatArrayOf(8f / baseScale, 8f / baseScale),
                                                0f
                                            )
                                        )
                                    )
                                    // Inner cyan dash
                                    drawRect(
                                        color = Color(0xFF00E5FF),
                                        topLeft = Offset(left, top),
                                        size = androidx.compose.ui.geometry.Size(rectW, rectH),
                                        style = Stroke(
                                            width = 2.4f / baseScale,
                                            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                                                floatArrayOf(8f / baseScale, 8f / baseScale),
                                                8f / baseScale
                                            )
                                        )
                                    )
                                }
                            }

                            // 3. Committed Active Selection (Marching Ants High-Contrast Dual Contour & Tint)
                            if (editorState.isSelectionActive && editorState.selectionData.points.size >= 3) {
                                val pts = editorState.selectionData.points
                                val selPath = androidx.compose.ui.graphics.Path().apply {
                                    moveTo(pts[0].x - docW / 2f, pts[0].y - docH / 2f)
                                    for (i in 1 until pts.size) {
                                        lineTo(pts[i].x - docW / 2f, pts[i].y - docH / 2f)
                                    }
                                    close()
                                }

                                // Soft semi-transparent tinted mask overlay so selected area is crystal clear
                                drawPath(
                                    path = selPath,
                                    color = Color(0x3500E5FF)
                                )

                                // Layer 1: Outer high-contrast black contour (guarantees visibility on white & light backgrounds)
                                drawPath(
                                    path = selPath,
                                    color = Color(0xEE000000),
                                    style = Stroke(width = 5.0f / baseScale)
                                )

                                // Layer 2: Middle crisp white dashed stroke (guarantees visibility on dark & black backgrounds)
                                drawPath(
                                    path = selPath,
                                    color = Color.White,
                                    style = Stroke(
                                        width = 2.4f / baseScale,
                                        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                                            floatArrayOf(8f / baseScale, 8f / baseScale),
                                            0f
                                        )
                                    )
                                )

                                // Layer 3: Inner vibrant electric cyan / theme accent alternating dashes
                                drawPath(
                                    path = selPath,
                                    color = Color(0xFF00E5FF),
                                    style = Stroke(
                                        width = 2.4f / baseScale,
                                        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                                            floatArrayOf(8f / baseScale, 8f / baseScale),
                                            8f / baseScale
                                        )
                                    )
                                )
                            }

                            // 📐 Free Transform & Move Interactive Bounding Box & Handles
                            if (session != null) {
                                val handles = session.getTransformedHandles()
                                val tl = handles[com.example.engine.TransformHandleType.TOP_LEFT] ?: com.example.model.PointF(0f, 0f)
                                val tr = handles[com.example.engine.TransformHandleType.TOP_RIGHT] ?: com.example.model.PointF(0f, 0f)
                                val br = handles[com.example.engine.TransformHandleType.BOTTOM_RIGHT] ?: com.example.model.PointF(0f, 0f)
                                val bl = handles[com.example.engine.TransformHandleType.BOTTOM_LEFT] ?: com.example.model.PointF(0f, 0f)
                                val tc = handles[com.example.engine.TransformHandleType.TOP_CENTER] ?: com.example.model.PointF(0f, 0f)
                                val rc = handles[com.example.engine.TransformHandleType.RIGHT_CENTER] ?: com.example.model.PointF(0f, 0f)
                                val bc = handles[com.example.engine.TransformHandleType.BOTTOM_CENTER] ?: com.example.model.PointF(0f, 0f)
                                val lc = handles[com.example.engine.TransformHandleType.LEFT_CENTER] ?: com.example.model.PointF(0f, 0f)
                                val rot = handles[com.example.engine.TransformHandleType.ROTATION] ?: com.example.model.PointF(0f, 0f)

                                fun toLocal(p: com.example.model.PointF): Offset =
                                    Offset(p.x - docW / 2f, p.y - docH / 2f)

                                val pTL = toLocal(tl)
                                val pTR = toLocal(tr)
                                val pBR = toLocal(br)
                                val pBL = toLocal(bl)
                                val pTC = toLocal(tc)
                                val pRC = toLocal(rc)
                                val pBC = toLocal(bc)
                                val pLC = toLocal(lc)
                                val pRot = toLocal(rot)

                                // 1. Bounding box lines & subtle tint
                                val boxPath = androidx.compose.ui.graphics.Path().apply {
                                    moveTo(pTL.x, pTL.y)
                                    lineTo(pTR.x, pTR.y)
                                    lineTo(pBR.x, pBR.y)
                                    lineTo(pBL.x, pBL.y)
                                    close()
                                }
                                drawPath(
                                    path = boxPath,
                                    color = Color(0x1800E5FF)
                                )
                                drawPath(
                                    path = boxPath,
                                    color = Color.Black.copy(alpha = 0.7f),
                                    style = Stroke(width = 3.5f / baseScale)
                                )
                                drawPath(
                                    path = boxPath,
                                    color = Color(0xFF00E5FF),
                                    style = Stroke(width = 2f / baseScale)
                                )

                                if (session.isMoveOnly) {
                                    // 🚀 Move Mode: Sleek Corner Pins & Center Move Crosshair Direction Indicator
                                    val cornerRadius = 6.5f / baseScale
                                    for (cp in listOf(pTL, pTR, pBR, pBL)) {
                                        drawCircle(color = Color.Black, radius = cornerRadius + (1.5f / baseScale), center = cp)
                                        drawCircle(color = Color(0xFF00E5FF), radius = cornerRadius, center = cp)
                                        drawCircle(color = Color.White, radius = cornerRadius * 0.5f, center = cp)
                                    }

                                    // Center Move Badge with 4-directional arrow cross
                                    val pv = toLocal(com.example.model.PointF(session.pivot.x + session.translationX, session.pivot.y + session.translationY))
                                    val badgeRadius = 14f / baseScale
                                    drawCircle(color = Color.Black.copy(alpha = 0.7f), radius = badgeRadius + (2f / baseScale), center = pv)
                                    drawCircle(color = Color(0xFF00E5FF), radius = badgeRadius, center = pv)
                                    drawCircle(color = Color(0xFF1E293B), radius = badgeRadius * 0.75f, center = pv)
                                    drawCircle(color = Color.White, radius = 2.5f / baseScale, center = pv)

                                    val armLen = 8f / baseScale
                                    // 4 direction arrows
                                    drawLine(color = Color.White, start = Offset(pv.x, pv.y - 3f / baseScale), end = Offset(pv.x, pv.y - armLen), strokeWidth = 2f / baseScale)
                                    drawLine(color = Color.White, start = Offset(pv.x, pv.y + 3f / baseScale), end = Offset(pv.x, pv.y + armLen), strokeWidth = 2f / baseScale)
                                    drawLine(color = Color.White, start = Offset(pv.x - 3f / baseScale, pv.y), end = Offset(pv.x - armLen, pv.y), strokeWidth = 2f / baseScale)
                                    drawLine(color = Color.White, start = Offset(pv.x + 3f / baseScale, pv.y), end = Offset(pv.x + armLen, pv.y), strokeWidth = 2f / baseScale)
                                } else {
                                    // 📐 Free Transform: Rotation Stalk & Scaling Handles
                                    // 2. Rotation Stalk
                                    drawLine(
                                        color = Color(0xFF00E5FF),
                                        start = pTC,
                                        end = pRot,
                                        strokeWidth = 2f / baseScale
                                    )

                                    // 3. Rotation Knob
                                    val rotRadius = 9f / baseScale
                                    drawCircle(color = Color.Black, radius = rotRadius + (2f / baseScale), center = pRot)
                                    drawCircle(color = Color(0xFF00E5FF), radius = rotRadius, center = pRot)
                                    drawCircle(color = Color.White, radius = rotRadius * 0.45f, center = pRot)

                                    // 4. Corner Handles (TL, TR, BR, BL)
                                    val cornerRadius = 8f / baseScale
                                    for (cp in listOf(pTL, pTR, pBR, pBL)) {
                                        drawCircle(color = Color.Black, radius = cornerRadius + (2f / baseScale), center = cp)
                                        drawCircle(color = Color.White, radius = cornerRadius, center = cp)
                                        drawCircle(color = Color(0xFF00E5FF), radius = cornerRadius * 0.5f, center = cp)
                                    }

                                    // 5. Edge Center Handles (TC, RC, BC, LC)
                                    val edgeRadius = 6f / baseScale
                                    for (ep in listOf(pTC, pRC, pBC, pLC)) {
                                        drawCircle(color = Color.Black, radius = edgeRadius + (1.5f / baseScale), center = ep)
                                        drawCircle(color = Color.White, radius = edgeRadius, center = ep)
                                    }

                                    // 6. Pivot Crosshair
                                    val pv = toLocal(com.example.model.PointF(session.pivot.x + session.translationX, session.pivot.y + session.translationY))
                                    val crossSize = 10f / baseScale
                                    drawLine(color = Color.Black, start = Offset(pv.x - crossSize - 1f, pv.y), end = Offset(pv.x + crossSize + 1f, pv.y), strokeWidth = 3f / baseScale)
                                    drawLine(color = Color.Black, start = Offset(pv.x, pv.y - crossSize - 1f), end = Offset(pv.x, pv.y + crossSize + 1f), strokeWidth = 3f / baseScale)
                                    drawLine(color = Color(0xFF00E5FF), start = Offset(pv.x - crossSize, pv.y), end = Offset(pv.x + crossSize, pv.y), strokeWidth = 1.8f / baseScale)
                                    drawLine(color = Color(0xFF00E5FF), start = Offset(pv.x, pv.y - crossSize), end = Offset(pv.x, pv.y + crossSize), strokeWidth = 1.8f / baseScale)
                                }
                            }
                        }

                        // 📐 Perspective Tool Guides Overlay (Vanishing points, Horizon, Rays, Floor grid, 3D Cube)
                        if (editorState.perspectiveState.enabled) {
                            editorState.perspectiveState.draw(this, size, baseScale, ::canvasScreenToDoc)
                        }
                    }
                }
            }

            // Draw Live Brush Cursor Ring with Shape, Roundness & Orientation under active touch/drawing or hover
            if ((isTouchActive || isHoverActive) && (selectedTool == Tool.BRUSH || selectedTool == Tool.PENCIL || selectedTool == Tool.ERASER || selectedTool == Tool.SMUDGE)) {
                val cursorRadius = (activeBrush.size * baseScale) / 2f
                if (cursorRadius > 1.5f) {
                    val cursorAngle = activeBrush.angle + editorState.canvasRotation
                    val cursorRoundness = activeBrush.roundness.coerceIn(0.05f, 1.0f)

                    translate(touchScreenPos.x, touchScreenPos.y) {
                        rotate(degrees = cursorAngle, pivot = Offset.Zero) {
                            scale(scaleX = 1f, scaleY = cursorRoundness, pivot = Offset.Zero) {
                                when (activeBrush.tipShape) {
                                    com.example.model.BrushTipShape.SQUARE -> {
                                        drawRect(
                                            color = Color.White.copy(alpha = 0.8f),
                                            topLeft = Offset(-cursorRadius, -cursorRadius),
                                            size = Size(cursorRadius * 2, cursorRadius * 2),
                                            style = Stroke(width = 1.5f)
                                        )
                                        drawRect(
                                            color = Color.Black.copy(alpha = 0.4f),
                                            topLeft = Offset(-cursorRadius + 1f, -cursorRadius + 1f),
                                            size = Size((cursorRadius - 1f) * 2, (cursorRadius - 1f) * 2),
                                            style = Stroke(width = 1.0f)
                                        )
                                    }
                                    com.example.model.BrushTipShape.CALLIGRAPHY -> {
                                        val chiselH = (cursorRadius * 0.25f).coerceAtLeast(1.5f)
                                        drawRect(
                                            color = Color.White.copy(alpha = 0.85f),
                                            topLeft = Offset(-cursorRadius, -chiselH),
                                            size = Size(cursorRadius * 2, chiselH * 2),
                                            style = Stroke(width = 1.5f)
                                        )
                                        drawRect(
                                            color = Color.Black.copy(alpha = 0.4f),
                                            topLeft = Offset(-cursorRadius + 1f, -chiselH + 1f),
                                            size = Size((cursorRadius - 1f) * 2, (chiselH - 1f) * 2),
                                            style = Stroke(width = 1.0f)
                                        )
                                    }
                                    else -> {
                                        drawCircle(
                                            color = Color.White.copy(alpha = 0.85f),
                                            radius = cursorRadius,
                                            center = Offset.Zero,
                                            style = Stroke(width = 1.5f)
                                        )
                                        drawCircle(
                                            color = Color.Black.copy(alpha = 0.4f),
                                            radius = (cursorRadius - 1.5f).coerceAtLeast(1f),
                                            center = Offset.Zero,
                                            style = Stroke(width = 1.0f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating Gesture HUD Pill
        AnimatedVisibility(
            visible = editorState.gestureFeedbackMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 16.dp)
        ) {
            Surface(
                modifier = Modifier
                    .clip(CircleShape)
                    .border(1.dp, ElegantDarkPrimary.copy(alpha = 0.6f), CircleShape)
                    .shadow(12.dp, CircleShape),
                color = ElegantDarkSurface.copy(alpha = 0.92f)
            ) {
                Text(
                    text = editorState.gestureFeedbackMessage ?: "",
                    color = ElegantDarkPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                )
            }
        }

        // Quick On-Canvas View HUD & Reset Controls (Shows when zoomed, panned or rotated)
        val isRotated = kotlin.math.abs(editorState.canvasRotation) > 0.5f
        val isTransformed = editorState.zoom != 1f || editorState.panOffset != Offset.Zero || isRotated || editorState.isFlippedHorizontally

        if (isTransformed) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(14.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, ElegantDarkBorder, RoundedCornerShape(12.dp))
                    .shadow(8.dp, RoundedCornerShape(12.dp)),
                color = ElegantDarkSurface.copy(alpha = 0.92f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${(editorState.zoom * 100).toInt()}%",
                        color = ElegantDarkMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )

                    if (isRotated) {
                        Text(
                            text = "${editorState.canvasRotation.toInt()}°",
                            color = ElegantDarkPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )

                        IconButton(
                            onClick = {
                                editorState.canvasRotation = 0f
                                editorState.triggerGestureFeedback("Rotación 0°")
                            },
                            modifier = Modifier.size(28.dp).testTag("quick_reset_rotation_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.RotateLeft,
                                contentDescription = "Enderezar Lienzo",
                                tint = ElegantDarkPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            editorState.resetView()
                            editorState.triggerGestureFeedback("Lienzo Ajustado")
                        },
                        modifier = Modifier.size(28.dp).testTag("quick_fit_canvas_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FitScreen,
                            contentDescription = "Ajustar al 100%",
                            tint = ElegantDarkMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // On-Canvas Eyedropper Magnifier Reticle & Color Comparison Loupe
        EyedropperMagnifierOverlay(editorState = editorState)

        // Floating Transform HUD Controls
        TransformControlBar(editorState = editorState)

        // Floating Selection Launcher Bar (Clip Studio Paint Style)
        SelectionQuickLauncherBar(editorState = editorState)

        // Floating Perspective Tool Control Bar
        PerspectiveControlBar(editorState = editorState)
    }
}


