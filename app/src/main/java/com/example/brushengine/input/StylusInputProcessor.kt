package com.example.brushengine.input

import android.os.Build
import android.view.MotionEvent
import kotlin.math.cos
import kotlin.math.sin

/**
 * Procesador de entrada de stylus y touch para Android.
 * Extrae puntos históricos, calcula vector de inclinación completo (X, Y, magnitud)
 * y normaliza los sensores degradándose con seguridad en hardware sin stylus.
 */
class StylusInputProcessor {

    /**
     * Extrae la lista de muestras crudas de un MotionEvent, incluyendo el lote histórico.
     */
    fun extractSamples(
        event: MotionEvent,
        pointerIndex: Int = 0,
        mapToDocument: (screenX: Float, screenY: Float) -> Pair<Float, Float>
    ): List<RawInputSample> {
        val toolType = event.getToolType(pointerIndex)
        val isStylus = toolType == MotionEvent.TOOL_TYPE_STYLUS || toolType == MotionEvent.TOOL_TYPE_ERASER
        val isEraser = toolType == MotionEvent.TOOL_TYPE_ERASER

        val historySize = event.historySize
        val samples = ArrayList<RawInputSample>(historySize + 1)

        // 1. Extraer muestras históricas intermedias registradas por el digitalizador
        for (h in 0 until historySize) {
            val hx = event.getHistoricalX(pointerIndex, h)
            val hy = event.getHistoricalY(pointerIndex, h)
            val (docX, docY) = mapToDocument(hx, hy)

            val rawPressure = event.getHistoricalPressure(pointerIndex, h)
            val pressure = if (rawPressure > 0f) rawPressure.coerceIn(0.001f, 2.0f) else 1.0f

            val (tiltX, tiltY, tiltMag, orientation) = extractTiltAndOrientation(event, pointerIndex, h)
            val timestamp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                event.getHistoricalEventTimeNanos(h)
            } else {
                event.getHistoricalEventTime(h) * 1_000_000L
            }

            samples.add(
                RawInputSample(
                    x = docX,
                    y = docY,
                    pressure = pressure,
                    tiltX = tiltX,
                    tiltY = tiltY,
                    tiltMagnitude = tiltMag,
                    orientation = orientation,
                    timestampNanos = timestamp,
                    isStylus = isStylus,
                    isEraser = isEraser
                )
            )
        }

        // 2. Extraer la muestra actual
        val cx = event.getX(pointerIndex)
        val cy = event.getY(pointerIndex)
        val (docX, docY) = mapToDocument(cx, cy)

        val rawPressure = event.getPressure(pointerIndex)
        val pressure = if (rawPressure > 0f) rawPressure.coerceIn(0.001f, 2.0f) else 1.0f

        val (tiltX, tiltY, tiltMag, orientation) = extractTiltAndOrientation(event, pointerIndex, -1)
        val timestamp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            event.eventTimeNanos
        } else {
            event.eventTime * 1_000_000L
        }

        samples.add(
            RawInputSample(
                x = docX,
                y = docY,
                pressure = pressure,
                tiltX = tiltX,
                tiltY = tiltY,
                tiltMagnitude = tiltMag,
                orientation = orientation,
                timestampNanos = timestamp,
                isStylus = isStylus,
                isEraser = isEraser
            )
        )

        return samples
    }

    private fun extractTiltAndOrientation(
        event: MotionEvent,
        pointerIndex: Int,
        historicalIndex: Int
    ): TiltOrientationData {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return TiltOrientationData(0f, 0f, 0f, 0f)
        }

        val tiltMag = if (historicalIndex >= 0) {
            event.getHistoricalAxisValue(MotionEvent.AXIS_TILT, pointerIndex, historicalIndex)
        } else {
            event.getAxisValue(MotionEvent.AXIS_TILT, pointerIndex)
        }.coerceIn(0f, Math.PI.toFloat() / 2f)

        val orientation = if (historicalIndex >= 0) {
            event.getHistoricalAxisValue(MotionEvent.AXIS_ORIENTATION, pointerIndex, historicalIndex)
        } else {
            event.getAxisValue(MotionEvent.AXIS_ORIENTATION, pointerIndex)
        }.coerceIn(-Math.PI.toFloat(), Math.PI.toFloat())

        // Vector 3D descomponiendo la magnitud de inclinación según la orientación
        val tiltX = (sin(tiltMag.toDouble()) * sin(orientation.toDouble())).toFloat()
        val tiltY = (sin(tiltMag.toDouble()) * -cos(orientation.toDouble())).toFloat()

        return TiltOrientationData(
            tiltX = tiltX,
            tiltY = tiltY,
            tiltMagnitude = tiltMag,
            orientation = orientation
        )
    }

    private data class TiltOrientationData(
        val tiltX: Float,
        val tiltY: Float,
        val tiltMagnitude: Float,
        val orientation: Float
    )
}
