package com.example.brushengine.input

import android.os.Build
import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset
import com.example.brushengine.smoothing.StabilizationMode
import com.example.brushengine.smoothing.StrokeStabilizer
import com.example.model.FingerTouchAction
import com.example.model.MouseTouchAction
import com.example.model.PalmRejectionSensitivity
import com.example.model.StylusTouchAction
import com.example.model.TabletSettings
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Evento procesado emitido por StylusInputManager hacia el motor de dibujo.
 */
sealed class InputGestureEvent {
    data class StrokeDown(
        val point: RawInputSample,
        val isEraser: Boolean,
        val isStylus: Boolean
    ) : InputGestureEvent()

    data class StrokeMove(
        val points: List<RawInputSample>,
        val predictedPoints: List<RawInputSample> = emptyList()
    ) : InputGestureEvent()

    data class StrokeUp(
        val finalPoint: RawInputSample,
        val allCommittedPoints: List<RawInputSample>
    ) : InputGestureEvent()

    object StrokeCancel : InputGestureEvent()

    data class Navigate(
        val panDelta: Offset,
        val zoomFactor: Float,
        val rotationDelta: Float,
        val focalPoint: Offset
    ) : InputGestureEvent()

    data class ColorPickRequest(val docX: Float, val docY: Float) : InputGestureEvent()

    object UndoGesture : InputGestureEvent()
    object RedoGesture : InputGestureEvent()
}

/**
 * Gestor integral de entrada de Stylus, multitouch y palm rejection profesional.
 */
class StylusInputManager(
    private val stabilizer: StrokeStabilizer = StrokeStabilizer(),
    private val predictor: StrokePredictor = StrokePredictor()
) {
    var tabletSettings: TabletSettings = TabletSettings()
    var stabilizerMode: StabilizationMode = StabilizationMode.NORMAL
    var stabilizerStrength: Float = 0.5f

    // Estado del trazo activo
    private var isStrokeActive = false
    private var activePointerId: Int = -1
    private var activeToolType: Int = MotionEvent.TOOL_TYPE_UNKNOWN
    private val currentStrokeSamples = mutableListOf<RawInputSample>()

    // Palm rejection
    private var lastStylusContactTime: Long = 0L
    private val STYLUS_COOLDOWN_MS = 350L

    // Multitouch navigation state
    private var isNavigating = false
    private var prevTouchDistance = 0f
    private var prevTouchAngle = 0f
    private var prevTouchCenter = Offset.Zero
    private var multiTouchPointers = 0
    private var multiTouchDownTime = 0L
    private var multiTouchMoved = false

    fun reset() {
        isStrokeActive = false
        activePointerId = -1
        activeToolType = MotionEvent.TOOL_TYPE_UNKNOWN
        currentStrokeSamples.clear()
        stabilizer.reset()
        predictor.reset()
        isNavigating = false
        multiTouchPointers = 0
    }

    /**
     * Procesa un MotionEvent y despacha los eventos correspondientes al callback.
     */
    fun onTouchEvent(
        event: MotionEvent,
        mapScreenToDoc: (screenX: Float, screenY: Float) -> Pair<Float, Float>,
        onGestureEvent: (InputGestureEvent) -> Unit
    ): Boolean {
        val action = event.actionMasked
        val pointerCount = event.pointerCount

        // 1. Detección de gestos multi-touch (2 o 3 dedos para navegación y tap undo/redo)
        if (pointerCount >= 2 && !isStrokeActive) {
            handleMultiTouchNavigation(event, onGestureEvent)
            return true
        }

        // Si se levantaron todos los punteros multitouch
        if (isNavigating && (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL)) {
            isNavigating = false
            return true
        }

        val actionIndex = event.actionIndex
        val toolType = event.getToolType(actionIndex)
        val isStylus = toolType == MotionEvent.TOOL_TYPE_STYLUS || toolType == MotionEvent.TOOL_TYPE_ERASER
        val isEraser = toolType == MotionEvent.TOOL_TYPE_ERASER
        val isMouse = toolType == MotionEvent.TOOL_TYPE_MOUSE
        val isFinger = toolType == MotionEvent.TOOL_TYPE_FINGER

        if (isStylus) {
            lastStylusContactTime = System.currentTimeMillis()
        }

        // 2. Palm Rejection
        if (tabletSettings.palmRejection && !isStylus && isStylusActiveRecently()) {
            // Rechazar toques accidentales de palma/dedo si el stylus está en uso reciente
            return true
        }

        // Filtro por tamaño de contacto (rechazar manchas grandes de palma)
        if (isFinger && tabletSettings.palmRejection) {
            val touchSize = event.getSize(actionIndex)
            val threshold = tabletSettings.palmRejectionSensitivity.minSizeThreshold
            if (touchSize > threshold) {
                return true // Ignorado por tamaño de palma
            }
        }

        // 3. Comportamiento según el tipo de herramienta configurado
        if (isFinger) {
            when (tabletSettings.fingerAction) {
                FingerTouchAction.DISABLED -> return false
                FingerTouchAction.CANVAS_NAVIGATION -> {
                    // Permitir navegación 1-dedo si está configurado
                    handleSingleFingerNavigation(event, onGestureEvent)
                    return true
                }
                FingerTouchAction.COLOR_PICKER -> {
                    if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
                        val (docX, docY) = mapScreenToDoc(event.x, event.y)
                        onGestureEvent(InputGestureEvent.ColorPickRequest(docX, docY))
                    }
                    return true
                }
                FingerTouchAction.DRAW -> { /* Continua flujo normal de dibujo */ }
            }
        }

        if (isMouse && tabletSettings.mouseAction == MouseTouchAction.CANVAS_NAVIGATION) {
            handleSingleFingerNavigation(event, onGestureEvent)
            return true
        }

        // 4. Flujo de Trazo (Stylus / Finger / Mouse Drawing)
        when (action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                if (isStrokeActive) return true // Ya hay un trazo en progreso
                activePointerId = event.getPointerId(actionIndex)
                activeToolType = toolType
                isStrokeActive = true
                currentStrokeSamples.clear()

                stabilizer.mode = stabilizerMode
                stabilizer.weight = stabilizerStrength
                stabilizer.reset()
                predictor.reset()

                val rawSample = extractSingleSample(event, actionIndex, mapScreenToDoc, isStylus, isEraser)
                val stabilized = stabilizer.process(rawSample)
                predictor.addSample(stabilized)
                currentStrokeSamples.add(stabilized)

                onGestureEvent(
                    InputGestureEvent.StrokeDown(
                        point = stabilized,
                        isEraser = isEraser,
                        isStylus = isStylus
                    )
                )
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (!isStrokeActive) return true
                val ptrIdx = event.findPointerIndex(activePointerId)
                if (ptrIdx < 0) return true

                val historySize = event.historySize
                val batch = ArrayList<RawInputSample>(historySize + 1)

                // Extraer muestras intermedias de alta frecuencia registradas por el digitalizador
                for (h in 0 until historySize) {
                    val historicalSample = extractHistoricalSample(event, ptrIdx, h, mapScreenToDoc, isStylus, isEraser)
                    val stab = stabilizer.process(historicalSample)
                    predictor.addSample(stab)
                    currentStrokeSamples.add(stab)
                    batch.add(stab)
                }

                // Muestra actual
                val currentSample = extractSingleSample(event, ptrIdx, mapScreenToDoc, isStylus, isEraser)
                val stabCurrent = stabilizer.process(currentSample)
                predictor.addSample(stabCurrent)
                currentStrokeSamples.add(stabCurrent)
                batch.add(stabCurrent)

                // Predicción cinemática para visualización ultra-fluida de baja latencia
                val predicted = if (tabletSettings.strokePredictionEnabled) {
                    predictor.predict(
                        predictionMs = tabletSettings.strokePredictionLeadMs.toFloat(),
                        steps = 2
                    )
                } else {
                    emptyList()
                }

                onGestureEvent(InputGestureEvent.StrokeMove(batch, predicted))
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val ptrId = event.getPointerId(actionIndex)
                if (isStrokeActive && ptrId == activePointerId) {
                    val ptrIdx = event.findPointerIndex(activePointerId)
                    if (ptrIdx >= 0) {
                        val finalSample = extractSingleSample(event, ptrIdx, mapScreenToDoc, isStylus, isEraser)
                        val stabFinal = stabilizer.process(finalSample)
                        currentStrokeSamples.add(stabFinal)

                        // Post-corrección opcional si el modo está configurado
                        val finalCommittedList = if (stabilizerMode == StabilizationMode.POST_CORRECTION) {
                            stabilizer.applyPostCorrection(currentStrokeSamples, stabilizerStrength)
                        } else {
                            currentStrokeSamples.toList()
                        }

                        onGestureEvent(InputGestureEvent.StrokeUp(stabFinal, finalCommittedList))
                    }
                    isStrokeActive = false
                    activePointerId = -1
                    currentStrokeSamples.clear()
                    return true
                }
            }

            MotionEvent.ACTION_CANCEL -> {
                if (isStrokeActive) {
                    isStrokeActive = false
                    activePointerId = -1
                    currentStrokeSamples.clear()
                    onGestureEvent(InputGestureEvent.StrokeCancel)
                }
                return true
            }
        }

        return false
    }

    private fun isStylusActiveRecently(): Boolean {
        return (System.currentTimeMillis() - lastStylusContactTime) < STYLUS_COOLDOWN_MS
    }

    private fun extractSingleSample(
        event: MotionEvent,
        pointerIndex: Int,
        mapToDocument: (Float, Float) -> Pair<Float, Float>,
        isStylus: Boolean,
        isEraser: Boolean
    ): RawInputSample {
        val sx = event.getX(pointerIndex)
        val sy = event.getY(pointerIndex)
        val (docX, docY) = mapToDocument(sx, sy)

        val rawPressure = event.getPressure(pointerIndex)
        val pressure = normalizePressure(rawPressure, isStylus)

        val (tiltX, tiltY, tiltMag, orient) = extractTilt(event, pointerIndex, -1)
        val timestamp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            event.eventTimeNanos
        } else {
            event.eventTime * 1_000_000L
        }

        return RawInputSample(
            x = docX,
            y = docY,
            pressure = pressure,
            tiltX = tiltX,
            tiltY = tiltY,
            tiltMagnitude = tiltMag,
            orientation = orient,
            timestampNanos = timestamp,
            isStylus = isStylus,
            isEraser = isEraser
        )
    }

    private fun extractHistoricalSample(
        event: MotionEvent,
        pointerIndex: Int,
        historyPos: Int,
        mapToDocument: (Float, Float) -> Pair<Float, Float>,
        isStylus: Boolean,
        isEraser: Boolean
    ): RawInputSample {
        val hx = event.getHistoricalX(pointerIndex, historyPos)
        val hy = event.getHistoricalY(pointerIndex, historyPos)
        val (docX, docY) = mapToDocument(hx, hy)

        val rawPressure = event.getHistoricalPressure(pointerIndex, historyPos)
        val pressure = normalizePressure(rawPressure, isStylus)

        val (tiltX, tiltY, tiltMag, orient) = extractTilt(event, pointerIndex, historyPos)
        val timestamp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            event.getHistoricalEventTimeNanos(historyPos)
        } else {
            event.getHistoricalEventTime(historyPos) * 1_000_000L
        }

        return RawInputSample(
            x = docX,
            y = docY,
            pressure = pressure,
            tiltX = tiltX,
            tiltY = tiltY,
            tiltMagnitude = tiltMag,
            orientation = orient,
            timestampNanos = timestamp,
            isStylus = isStylus,
            isEraser = isEraser
        )
    }

    private fun normalizePressure(rawPressure: Float, isStylus: Boolean): Float {
        if (!tabletSettings.pressureSensitivityEnabled || rawPressure <= 0f) {
            return 1.0f
        }
        val clamped = rawPressure.coerceIn(0.001f, 1.5f)
        val curve = tabletSettings.pressureCurve.coerceIn(0.2f, 3.0f)
        // Mapeo no lineal mediante exponente de la curva de presión
        return (clamped.toDouble().pow(curve.toDouble())).toFloat().coerceIn(0.01f, 1.0f)
    }

    private fun extractTilt(event: MotionEvent, pointerIndex: Int, historyPos: Int): TiltData {
        if (!tabletSettings.tiltSensitivityEnabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return TiltData(0f, 0f, 0f, 0f)
        }
        val tilt = if (historyPos >= 0) {
            event.getHistoricalAxisValue(MotionEvent.AXIS_TILT, pointerIndex, historyPos)
        } else {
            event.getAxisValue(MotionEvent.AXIS_TILT, pointerIndex)
        }.coerceIn(0f, (PI / 2.0).toFloat())

        val orientation = if (historyPos >= 0) {
            event.getHistoricalAxisValue(MotionEvent.AXIS_ORIENTATION, pointerIndex, historyPos)
        } else {
            event.getAxisValue(MotionEvent.AXIS_ORIENTATION, pointerIndex)
        }.coerceIn((-PI).toFloat(), PI.toFloat())

        val tiltX = (sin(tilt.toDouble()) * sin(orientation.toDouble())).toFloat()
        val tiltY = (sin(tilt.toDouble()) * -cos(orientation.toDouble())).toFloat()

        return TiltData(tiltX, tiltY, tilt, orientation)
    }

    // ============================================================
    // 🖐️ MULTITOUCH NAVIGATION & GESTURES
    // ============================================================

    private fun handleMultiTouchNavigation(event: MotionEvent, onGestureEvent: (InputGestureEvent) -> Unit) {
        val action = event.actionMasked
        val count = event.pointerCount

        when (action) {
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (count == 2 || count == 3) {
                    isNavigating = true
                    multiTouchPointers = count
                    multiTouchDownTime = System.currentTimeMillis()
                    multiTouchMoved = false

                    val p1 = Offset(event.getX(0), event.getY(0))
                    val p2 = Offset(event.getX(1), event.getY(1))
                    prevTouchDistance = hypot((p2.x - p1.x).toDouble(), (p2.y - p1.y).toDouble()).toFloat()
                    prevTouchAngle = (atan2((p2.y - p1.y).toDouble(), (p2.x - p1.x).toDouble()) * 180 / PI).toFloat()
                    prevTouchCenter = Offset((p1.x + p2.x) / 2f, (p1.y + p2.y) / 2f)
                }
            }

            MotionEvent.ACTION_MOVE -> {
                if (!isNavigating || count < 2) return

                val p1 = Offset(event.getX(0), event.getY(0))
                val p2 = Offset(event.getX(1), event.getY(1))
                val currentDistance = hypot((p2.x - p1.x).toDouble(), (p2.y - p1.y).toDouble()).toFloat()
                val currentAngle = (atan2((p2.y - p1.y).toDouble(), (p2.x - p1.x).toDouble()) * 180 / PI).toFloat()
                val currentCenter = Offset((p1.x + p2.x) / 2f, (p1.y + p2.y) / 2f)

                val panDelta = currentCenter - prevTouchCenter
                val zoomFactor = if (prevTouchDistance > 10f) currentDistance / prevTouchDistance else 1f
                var angleDelta = currentAngle - prevTouchAngle
                if (angleDelta > 180f) angleDelta -= 360f
                if (angleDelta < -180f) angleDelta += 360f

                if (panDelta.getDistance() > 3f || abs(zoomFactor - 1f) > 0.01f || abs(angleDelta) > 1f) {
                    multiTouchMoved = true
                }

                onGestureEvent(
                    InputGestureEvent.Navigate(
                        panDelta = panDelta,
                        zoomFactor = zoomFactor,
                        rotationDelta = angleDelta,
                        focalPoint = currentCenter
                    )
                )

                prevTouchDistance = currentDistance
                prevTouchAngle = currentAngle
                prevTouchCenter = currentCenter
            }

            MotionEvent.ACTION_POINTER_UP -> {
                val duration = System.currentTimeMillis() - multiTouchDownTime
                if (!multiTouchMoved && duration < 300) {
                    // Tap rápido con 2 dedos -> UNDO
                    // Tap rápido con 3 dedos -> REDO
                    if (multiTouchPointers == 2) {
                        onGestureEvent(InputGestureEvent.UndoGesture)
                    } else if (multiTouchPointers >= 3) {
                        onGestureEvent(InputGestureEvent.RedoGesture)
                    }
                }
            }
        }
    }

    private var singleTouchPrev = Offset.Zero
    private var isSingleNavigating = false

    private fun handleSingleFingerNavigation(event: MotionEvent, onGestureEvent: (InputGestureEvent) -> Unit) {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                singleTouchPrev = Offset(event.x, event.y)
                isSingleNavigating = true
            }
            MotionEvent.ACTION_MOVE -> {
                if (isSingleNavigating) {
                    val current = Offset(event.x, event.y)
                    val delta = current - singleTouchPrev
                    singleTouchPrev = current
                    onGestureEvent(
                        InputGestureEvent.Navigate(
                            panDelta = delta,
                            zoomFactor = 1.0f,
                            rotationDelta = 0.0f,
                            focalPoint = current
                        )
                    )
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isSingleNavigating = false
            }
        }
    }

    private data class TiltData(
        val tiltX: Float,
        val tiltY: Float,
        val tiltMagnitude: Float,
        val orientation: Float
    )
}
