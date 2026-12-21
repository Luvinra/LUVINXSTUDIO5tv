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
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkCard
import kotlin.math.*

/**
 * Selector de Color en Rueda de Escala de Grises / Monocromo (Krita / Manga Studio style).
 * Representa el modo blanco y negro visto en las capturas proporcionadas por el usuario.
 */
@Composable
fun ColorGrayscaleWheelPicker(
    hsvColor: HsvColor,
    onColorChanged: (HsvColor) -> Unit,
    modifier: Modifier = Modifier,
    sideSwatches: List<Color> = emptyList(),
    onSwatchSelected: ((Color) -> Unit)? = null,
    onSwapColors: (() -> Unit)? = null,
    onResetColors: (() -> Unit)? = null
) {
    var canvasSize by remember { mutableStateOf(Size.Zero) }

    // Grayscale tone angle: calculate from current value (0..360)
    val currentGrayValue = remember(hsvColor) {
        hsvColor.value.coerceIn(0f, 1f)
    }

    // Current angle on the grayscale ring (top = 270° is white, bottom = 90° is black)
    var ringAngle by remember(currentGrayValue) {
        // Map 1.0 (white) to 270° and 0.0 (black) to 90°
        mutableFloatStateOf((270f + (1f - currentGrayValue) * 180f) % 360f)
    }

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
            // Rueda de Escala de Grises con Triángulo Interior
            Box(
                modifier = Modifier
                    .weight(1f)
                    .aspectRatio(1f)
                    .padding(4.dp)
                    .testTag("color_grayscale_wheel_canvas_box")
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(currentGrayValue) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    handleGrayscaleTouch(offset, canvasSize, hsvColor, onColorChanged) { angle ->
                                        ringAngle = angle
                                    }
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    handleGrayscaleTouch(change.position, canvasSize, hsvColor, onColorChanged) { angle ->
                                        ringAngle = angle
                                    }
                                }
                            )
                        }
                        .pointerInput(currentGrayValue) {
                            detectTapGestures { offset ->
                                handleGrayscaleTouch(offset, canvasSize, hsvColor, onColorChanged) { angle ->
                                    ringAngle = angle
                                }
                            }
                        }
                ) {
                    canvasSize = size
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val outerRadius = min(size.width, size.height) / 2f - 6f
                    val ringWidth = 22.dp.toPx()
                    val innerRadius = outerRadius - ringWidth

                    // 1. Dibujar anillo exterior de escala de grises
                    // Blanco arriba (270°), Gris a los lados, Negro abajo (90°)
                    val sweepGradient = Brush.sweepGradient(
                        colors = listOf(
                            Color(0xFF808080), // 0° (derecha)
                            Color(0xFF101010), // 90° (abajo - negro)
                            Color(0xFF808080), // 180° (izquierda)
                            Color(0xFFFFFFFF), // 270° (arriba - blanco)
                            Color(0xFF808080)  // 360° (derecha)
                        ),
                        center = center
                    )

                    drawCircle(
                        brush = sweepGradient,
                        radius = outerRadius - ringWidth / 2f,
                        center = center,
                        style = Stroke(width = ringWidth)
                    )

                    // Bordes del anillo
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

                    // 2. Cursor indicador del anillo de grises (Línea / aguja como en la imagen 1)
                    val angleRad = Math.toRadians(ringAngle.toDouble())
                    val needleInner = innerRadius - 2f
                    val needleOuter = outerRadius + 2f
                    val needleStart = Offset(
                        (center.x + needleInner * cos(angleRad)).toFloat(),
                        (center.y + needleInner * sin(angleRad)).toFloat()
                    )
                    val needleEnd = Offset(
                        (center.x + needleOuter * cos(angleRad)).toFloat(),
                        (center.y + needleOuter * sin(angleRad)).toFloat()
                    )

                    // Línea sombra negra y aguja blanca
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

                    // 3. Triángulo Interior de Shading Monocromo
                    val triRadius = innerRadius - 8.dp.toPx()
                    val (vTop, vBottomLeft, vBottomRight) = getGrayscaleTriangleVertices(center, triRadius, ringAngle)

                    drawGrayscaleTriangle(vTop, vBottomLeft, vBottomRight, currentGrayValue)

                    // Borde del triángulo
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

                    // 4. Selector / Thumb en el triángulo interior
                    val svThumbPos = getTrianglePointFromGrayscale(
                        vTop = vTop,
                        vWhite = vBottomLeft,
                        vBlack = vBottomRight,
                        value = currentGrayValue
                    )

                    drawCircle(
                        color = Color.White,
                        radius = 8.dp.toPx(),
                        center = svThumbPos
                    )
                    drawCircle(
                        color = Color(currentGrayValue, currentGrayValue, currentGrayValue),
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

            // Tira vertical de muestras en el lateral derecho (como en las imágenes de referencia)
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
                                .border(0.75.dp, if (swatch == hsvColor.toColor()) Color.White else Color.Black.copy(alpha = 0.5f), RoundedCornerShape(2.dp))
                                .clickable { onSwatchSelected?.invoke(swatch) }
                                .testTag("side_swatch_gray_$idx")
                        )
                    }
                }
            }
        }

        // 3 Barras de Control Fino inferiores para Escala de Grises
        ColorToneBars(
            hsvColor = hsvColor.copy(saturation = 0f),
            onColorChanged = onColorChanged,
            isGrayscaleMode = true,
            quickSwatches = sideSwatches,
            onSwatchSelected = onSwatchSelected,
            onSwapColors = onSwapColors,
            onResetColors = onResetColors,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private fun getGrayscaleTriangleVertices(center: Offset, radius: Float, angle: Float): Triple<Offset, Offset, Offset> {
    val topAngle = Math.toRadians(angle.toDouble())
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

private fun DrawScope.drawGrayscaleTriangle(
    vTop: Offset,
    vWhite: Offset,
    vBlack: Offset,
    currentVal: Float
) {
    val path = Path().apply {
        moveTo(vTop.x, vTop.y)
        lineTo(vWhite.x, vWhite.y)
        lineTo(vBlack.x, vBlack.y)
        close()
    }

    val topGray = Color(currentVal, currentVal, currentVal)

    // Base: Top gray tone
    drawPath(path = path, color = topGray)

    // Capa blanca hacia vértice izquierdo
    drawPath(
        path = path,
        brush = Brush.linearGradient(
            colors = listOf(Color.White, Color.Transparent),
            start = vWhite,
            end = Offset((vTop.x + vBlack.x) / 2f, (vTop.y + vBlack.y) / 2f)
        ),
        blendMode = BlendMode.SrcOver
    )

    // Capa negra hacia vértice derecho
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

private fun getTrianglePointFromGrayscale(
    vTop: Offset,
    vWhite: Offset,
    vBlack: Offset,
    value: Float
): Offset {
    val v = value.coerceIn(0f, 1f)
    // Coordenadas baricéntricas: v = 1 -> blanco / top, v = 0 -> negro
    val wWhite = v * 0.5f
    val wTop = v * 0.5f
    val wBlack = 1f - v

    val x = wTop * vTop.x + wWhite * vWhite.x + wBlack * vBlack.x
    val y = wTop * vTop.y + wWhite * vWhite.y + wBlack * vBlack.y
    return Offset(x, y)
}

private fun handleGrayscaleTouch(
    pos: Offset,
    canvasSize: Size,
    currentHsv: HsvColor,
    onColorChanged: (HsvColor) -> Unit,
    onAngleChanged: (Float) -> Unit
) {
    if (canvasSize.width <= 0 || canvasSize.height <= 0) return
    val center = Offset(canvasSize.width / 2f, canvasSize.height / 2f)
    val outerRadius = min(canvasSize.width, canvasSize.height) / 2f - 6f
    val ringWidth = 22.dp.value * 2.5f
    val innerRadius = outerRadius - ringWidth

    val dx = pos.x - center.x
    val dy = pos.y - center.y
    val dist = sqrt(dx * dx + dy * dy)

    if (dist >= innerRadius - 10f) {
        // Tocado en el anillo de grises
        var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
        if (angle < 0) angle += 360f
        onAngleChanged(angle)

        // Calcular valor según ángulo (Blanco arriba a 270°, Negro abajo a 90°)
        // Distancia angular desde 90° (negro) hacia 270° (blanco)
        val normalizedDiff = ((angle - 90f + 360f) % 360f)
        val grayVal = if (normalizedDiff <= 180f) {
            normalizedDiff / 180f
        } else {
            (360f - normalizedDiff) / 180f
        }
        onColorChanged(currentHsv.copy(hue = 0f, saturation = 0f, value = grayVal.coerceIn(0f, 1f)))
    } else {
        // Tocado en el triángulo
        val triRadius = innerRadius - 8.dp.value * 2.5f
        val topAngle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
        val (vTop, vWhite, vBlack) = getGrayscaleTriangleVertices(center, triRadius, if (topAngle < 0) topAngle + 360f else topAngle)

        val coords = computeBarycentricGrayscale(pos, vTop, vWhite, vBlack)
        val wTop = coords.first.coerceIn(0f, 1f)
        val wWhite = coords.second.coerceIn(0f, 1f)
        val wBlack = coords.third.coerceIn(0f, 1f)

        val total = wTop + wWhite + wBlack
        val nwTop = if (total > 0) wTop / total else 0f
        val nwWhite = if (total > 0) wWhite / total else 0f

        val value = (nwTop + nwWhite).coerceIn(0f, 1f)
        onColorChanged(currentHsv.copy(hue = 0f, saturation = 0f, value = value))
    }
}

private fun computeBarycentricGrayscale(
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
