package com.example.ui.panels.color

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.HsvColor
import kotlin.math.*

@Composable
fun ColorWheelTrianglePicker(
    hsvColor: HsvColor,
    onColorChanged: (HsvColor) -> Unit,
    modifier: Modifier = Modifier,
    sideSwatches: List<Color> = emptyList(),
    onSwatchSelected: ((Color) -> Unit)? = null,
    onSwapColors: (() -> Unit)? = null,
    onResetColors: (() -> Unit)? = null
) {
    var canvasSize by remember { mutableStateOf(Size.Zero) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Rueda + Triángulo
            Box(
                modifier = Modifier
                    .weight(1f)
                    .aspectRatio(1f)
                    .padding(4.dp)
                    .testTag("color_wheel_triangle_picker")
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(hsvColor.hue, hsvColor.saturation, hsvColor.value) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    handleTouch(offset, canvasSize, hsvColor, onColorChanged)
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    handleTouch(change.position, canvasSize, hsvColor, onColorChanged)
                                }
                            )
                        }
                        .pointerInput(hsvColor.hue, hsvColor.saturation, hsvColor.value) {
                            detectTapGestures { offset ->
                                handleTouch(offset, canvasSize, hsvColor, onColorChanged)
                            }
                        }
                ) {
                    canvasSize = size
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val outerRadius = min(size.width, size.height) / 2f - 6f
                    val ringWidth = 22.dp.toPx()
                    val innerRadius = outerRadius - ringWidth

                    // 1. Draw 360-Degree Hue Ring
                    val sweepGradient = Brush.sweepGradient(
                        colors = listOf(
                            Color.Red, Color.Yellow, Color.Green,
                            Color.Cyan, Color.Blue, Color.Magenta, Color.Red
                        ),
                        center = center
                    )

                    drawCircle(
                        brush = sweepGradient,
                        radius = outerRadius - ringWidth / 2f,
                        center = center,
                        style = Stroke(width = ringWidth)
                    )

                    // Outer and inner border rings
                    drawCircle(
                        color = Color.White.copy(alpha = 0.25f),
                        radius = outerRadius,
                        center = center,
                        style = Stroke(width = 1.5f)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.25f),
                        radius = innerRadius,
                        center = center,
                        style = Stroke(width = 1.5f)
                    )

                    // 2. Draw Hue Ring Indicator / Marker Needle
                    val hueAngleRad = Math.toRadians(hsvColor.hue.toDouble())
                    val needleInner = innerRadius - 2f
                    val needleOuter = outerRadius + 2f
                    val needleStart = Offset(
                        (center.x + needleInner * cos(hueAngleRad)).toFloat(),
                        (center.y + needleInner * sin(hueAngleRad)).toFloat()
                    )
                    val needleEnd = Offset(
                        (center.x + needleOuter * cos(hueAngleRad)).toFloat(),
                        (center.y + needleOuter * sin(hueAngleRad)).toFloat()
                    )

                    // Dual stroke line cursor (like Krita / SAI)
                    drawLine(
                        color = Color.Black,
                        start = needleStart,
                        end = needleEnd,
                        strokeWidth = 4.5f
                    )
                    drawLine(
                        color = Color.White,
                        start = needleStart,
                        end = needleEnd,
                        strokeWidth = 2.5f
                    )

                    // 3. Draw Inner Saturation/Value Triangle
                    val triRadius = innerRadius - 8.dp.toPx()
                    val (vTop, vBottomLeft, vBottomRight) = getTriangleVertices(center, triRadius, hsvColor.hue)

                    drawColorTriangle(vTop, vBottomLeft, vBottomRight, hsvColor.hue)

                    // Draw triangle border outline
                    val triPath = Path().apply {
                        moveTo(vTop.x, vTop.y)
                        lineTo(vBottomLeft.x, vBottomLeft.y)
                        lineTo(vBottomRight.x, vBottomRight.y)
                        close()
                    }
                    drawPath(
                        path = triPath,
                        color = Color.White.copy(alpha = 0.35f),
                        style = Stroke(width = 1.5f)
                    )

                    // 4. Draw SV Position Selector Thumb inside triangle
                    val svThumbPos = getTrianglePointFromSv(
                        vTop = vTop,
                        vWhite = vBottomLeft,
                        vBlack = vBottomRight,
                        sat = hsvColor.saturation,
                        value = hsvColor.value
                    )

                    drawCircle(
                        color = Color.White,
                        radius = 8.dp.toPx(),
                        center = svThumbPos
                    )
                    drawCircle(
                        color = hsvColor.toColor(),
                        radius = 5.5.dp.toPx(),
                        center = svThumbPos
                    )
                    drawCircle(
                        color = Color.Black.copy(alpha = 0.7f),
                        radius = 8.dp.toPx(),
                        center = svThumbPos,
                        style = Stroke(width = 1.5f)
                    )
                }
            }

            // Tira vertical de muestras en el lateral derecho (como en la Imagen 3)
            if (sideSwatches.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .width(22.dp)
                        .fillMaxHeight()
                        .padding(start = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    sideSwatches.take(10).forEachIndexed { idx, swatch ->
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(swatch)
                                .border(
                                    0.75.dp,
                                    if (swatch == hsvColor.toColor()) Color.White else Color.Black.copy(alpha = 0.5f),
                                    RoundedCornerShape(2.dp)
                                )
                                .clickable { onSwatchSelected?.invoke(swatch) }
                                .testTag("side_swatch_triangle_$idx")
                        )
                    }
                }
            }
        }

        // 3 Barras de Control Fino inferiores (Tono, Saturación, Brillo)
        ColorToneBars(
            hsvColor = hsvColor,
            onColorChanged = onColorChanged,
            isGrayscaleMode = false,
            quickSwatches = sideSwatches,
            onSwatchSelected = onSwatchSelected,
            onSwapColors = onSwapColors,
            onResetColors = onResetColors,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private fun getTriangleVertices(center: Offset, radius: Float, hueAngle: Float): Triple<Offset, Offset, Offset> {
    val topAngle = Math.toRadians(hueAngle.toDouble())
    val leftAngle = topAngle + 2.0 * Math.PI / 3.0
    val rightAngle = topAngle + 4.0 * Math.PI / 3.0

    val top = Offset(
        (center.x + radius * cos(topAngle)).toFloat(),
        (center.y + radius * sin(topAngle)).toFloat()
    )
    val left = Offset(
        (center.x + radius * cos(leftAngle)).toFloat(),
        (center.y + radius * sin(leftAngle)).toFloat()
    )
    val right = Offset(
        (center.x + radius * cos(rightAngle)).toFloat(),
        (center.y + radius * sin(rightAngle)).toFloat()
    )
    return Triple(top, left, right)
}

private fun DrawScope.drawColorTriangle(
    vTop: Offset,
    vWhite: Offset,
    vBlack: Offset,
    hue: Float
) {
    val pureHueColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 1f, 1f)))

    val path = Path().apply {
        moveTo(vTop.x, vTop.y)
        lineTo(vWhite.x, vWhite.y)
        lineTo(vBlack.x, vBlack.y)
        close()
    }

    // Layer 1: Base Pure Hue Color
    drawPath(path = path, color = pureHueColor)

    // Layer 2: White gradient towards White corner
    drawPath(
        path = path,
        brush = Brush.linearGradient(
            colors = listOf(Color.White, Color.Transparent),
            start = vWhite,
            end = Offset((vTop.x + vBlack.x) / 2f, (vTop.y + vBlack.y) / 2f)
        ),
        blendMode = BlendMode.SrcOver
    )

    // Layer 3: Black gradient towards Black corner
    drawPath(
        path = path,
        brush = Brush.linearGradient(
            colors = listOf(Color.Black, Color.Transparent),
            start = vBlack,
            end = Offset((vTop.x + vWhite.x) / 2f, (vTop.y + vWhite.y) / 2f)
        ),
        blendMode = BlendMode.SrcOver
    )
}

private fun getTrianglePointFromSv(
    vTop: Offset,
    vWhite: Offset,
    vBlack: Offset,
    sat: Float,
    value: Float
): Offset {
    val s = sat.coerceIn(0f, 1f)
    val v = value.coerceIn(0f, 1f)

    // Barycentric coordinates:
    // wTop (pure hue) = s * v
    // wWhite = (1 - s) * v
    // wBlack = 1 - v
    val wTop = s * v
    val wWhite = (1f - s) * v
    val wBlack = 1f - v

    val x = wTop * vTop.x + wWhite * vWhite.x + wBlack * vBlack.x
    val y = wTop * vTop.y + wWhite * vWhite.y + wBlack * vBlack.y
    return Offset(x, y)
}

private fun handleTouch(
    pos: Offset,
    canvasSize: Size,
    currentHsv: HsvColor,
    onColorChanged: (HsvColor) -> Unit
) {
    if (canvasSize.width <= 0 || canvasSize.height <= 0) return
    val center = Offset(canvasSize.width / 2f, canvasSize.height / 2f)
    val outerRadius = min(canvasSize.width, canvasSize.height) / 2f - 8f
    val ringWidth = 24.dp.value * 2.5f
    val innerRadius = outerRadius - ringWidth

    val dx = pos.x - center.x
    val dy = pos.y - center.y
    val dist = sqrt(dx * dx + dy * dy)

    if (dist >= innerRadius - 10f) {
        // Hue ring touch: calculate angle
        var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
        if (angle < 0) angle += 360f
        onColorChanged(currentHsv.copy(hue = angle))
    } else {
        // Inner triangle touch: compute barycentric coordinates
        val triRadius = innerRadius - 10.dp.value * 2.5f
        val (vTop, vWhite, vBlack) = getTriangleVertices(center, triRadius, currentHsv.hue)

        val coords = computeBarycentricCoords(pos, vTop, vWhite, vBlack)
        val wTop = coords.first.coerceIn(0f, 1f)
        val wWhite = coords.second.coerceIn(0f, 1f)
        val wBlack = coords.third.coerceIn(0f, 1f)

        val total = wTop + wWhite + wBlack
        val nwTop = if (total > 0) wTop / total else 0f
        val nwWhite = if (total > 0) wWhite / total else 0f

        val value = (nwTop + nwWhite).coerceIn(0f, 1f)
        val sat = if (value > 0.001f) (nwTop / value).coerceIn(0f, 1f) else 0f

        onColorChanged(currentHsv.copy(saturation = sat, value = value))
    }
}

private fun computeBarycentricCoords(
    p: Offset,
    a: Offset,
    b: Offset,
    c: Offset
): Triple<Float, Float, Float> {
    val v0 = Offset(b.x - a.x, b.y - a.y)
    val v1 = Offset(c.x - a.x, c.y - a.y)
    val v2 = Offset(p.x - a.x, p.y - a.y)

    val d00 = v0.x * v0.x + v0.y * v0.y
    val d01 = v0.x * v1.x + v0.y * v1.y
    val d11 = v1.x * v1.x + v1.y * v1.y
    val d20 = v2.x * v0.x + v2.y * v0.y
    val d21 = v2.x * v1.x + v2.y * v1.y

    val denom = d00 * d11 - d01 * d01
    if (abs(denom) < 0.0001f) return Triple(0.33f, 0.33f, 0.33f)

    val v = (d11 * d20 - d01 * d21) / denom
    val w = (d00 * d21 - d01 * d20) / denom
    val u = 1.0f - v - w

    return Triple(u, v, w)
}
