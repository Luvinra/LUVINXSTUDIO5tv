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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.HsvColor
import kotlin.math.*

@Composable
fun ColorWheelSquarePicker(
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
            // Rueda + Cuadrado
            Box(
                modifier = Modifier
                    .weight(1f)
                    .aspectRatio(1f)
                    .padding(4.dp)
                    .testTag("color_wheel_square_picker")
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(hsvColor.hue, hsvColor.saturation, hsvColor.value) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    handleWheelSquareTouch(offset, canvasSize, hsvColor, onColorChanged)
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    handleWheelSquareTouch(change.position, canvasSize, hsvColor, onColorChanged)
                                }
                            )
                        }
                        .pointerInput(hsvColor.hue, hsvColor.saturation, hsvColor.value) {
                            detectTapGestures { offset ->
                                handleWheelSquareTouch(offset, canvasSize, hsvColor, onColorChanged)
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

                    // Ring borders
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

                    // 2. Draw Hue Ring Needle / Marker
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

                    // 3. Draw Inner SV Square
                    val squareSide = (innerRadius * 1.35f).coerceAtLeast(10f)
                    val sqLeft = center.x - squareSide / 2f
                    val sqTop = center.y - squareSide / 2f
                    val sqRect = Rect(sqLeft, sqTop, sqLeft + squareSide, sqTop + squareSide)

                    val pureHueColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(hsvColor.hue, 1f, 1f)))

                    // Base layer: Horizontal gradient (White -> Pure Hue)
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.White, pureHueColor),
                            startX = sqRect.left,
                            endX = sqRect.right
                        ),
                        topLeft = Offset(sqRect.left, sqRect.top),
                        size = Size(sqRect.width, sqRect.height)
                    )

                    // Overlay: Vertical gradient (Transparent -> Black)
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black),
                            startY = sqRect.top,
                            endY = sqRect.bottom
                        ),
                        topLeft = Offset(sqRect.left, sqRect.top),
                        size = Size(sqRect.width, sqRect.height),
                        blendMode = BlendMode.SrcOver
                    )

                    // Outline around square
                    drawRect(
                        color = Color.White.copy(alpha = 0.35f),
                        topLeft = Offset(sqRect.left, sqRect.top),
                        size = Size(sqRect.width, sqRect.height),
                        style = Stroke(width = 1.5f)
                    )

                    // 4. SV Selector Thumb inside the square
                    val thumbX = sqRect.left + hsvColor.saturation * sqRect.width
                    val thumbY = sqRect.top + (1f - hsvColor.value) * sqRect.height
                    val svThumbPos = Offset(thumbX, thumbY)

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

            // Tira vertical de muestras en el lateral derecho (como en la Imagen 2)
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
                                .testTag("side_swatch_square_$idx")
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

private fun handleWheelSquareTouch(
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
        // Inner square touch
        val squareSide = (innerRadius * 1.35f).coerceAtLeast(10f)
        val sqLeft = center.x - squareSide / 2f
        val sqTop = center.y - squareSide / 2f

        val sat = ((pos.x - sqLeft) / squareSide).coerceIn(0f, 1f)
        val value = (1f - (pos.y - sqTop) / squareSide).coerceIn(0f, 1f)

        onColorChanged(currentHsv.copy(saturation = sat, value = value))
    }
}
