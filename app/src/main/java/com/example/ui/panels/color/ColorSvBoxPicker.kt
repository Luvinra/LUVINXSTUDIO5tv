package com.example.ui.panels.color

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.HsvColor
import com.example.ui.theme.*
import kotlin.math.roundToInt

@Composable
fun ColorSvBoxPicker(
    hsvColor: HsvColor,
    onColorChanged: (HsvColor) -> Unit,
    modifier: Modifier = Modifier
) {
    var boxSize by remember { mutableStateOf(Size.Zero) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. 2D Saturation-Value Box
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, ElegantDarkBorder, RoundedCornerShape(10.dp))
                .testTag("sv_box_canvas")
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(hsvColor.hue) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                val sat = (offset.x / boxSize.width).coerceIn(0f, 1f)
                                val value = (1f - offset.y / boxSize.height).coerceIn(0f, 1f)
                                onColorChanged(hsvColor.copy(saturation = sat, value = value))
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val sat = (change.position.x / boxSize.width).coerceIn(0f, 1f)
                                val value = (1f - change.position.y / boxSize.height).coerceIn(0f, 1f)
                                onColorChanged(hsvColor.copy(saturation = sat, value = value))
                            }
                        )
                    }
                    .pointerInput(hsvColor.hue) {
                        detectTapGestures { offset ->
                            val sat = (offset.x / boxSize.width).coerceIn(0f, 1f)
                            val value = (1f - offset.y / boxSize.height).coerceIn(0f, 1f)
                            onColorChanged(hsvColor.copy(saturation = sat, value = value))
                        }
                    }
            ) {
                boxSize = size
                val pureHueColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(hsvColor.hue, 1f, 1f)))

                // Horizontal gradient: White -> Pure Hue
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.White, pureHueColor),
                        startX = 0f,
                        endX = size.width
                    )
                )

                // Vertical gradient: Transparent -> Black
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black),
                        startY = 0f,
                        endY = size.height
                    ),
                    blendMode = BlendMode.SrcOver
                )

                // SV Selector Thumb
                val thumbX = hsvColor.saturation * size.width
                val thumbY = (1f - hsvColor.value) * size.height
                val thumbPos = Offset(thumbX, thumbY)

                drawCircle(
                    color = Color.White,
                    radius = 9.dp.toPx(),
                    center = thumbPos
                )
                drawCircle(
                    color = hsvColor.toColor(),
                    radius = 6.5.dp.toPx(),
                    center = thumbPos
                )
                drawCircle(
                    color = Color.Black.copy(alpha = 0.6f),
                    radius = 9.dp.toPx(),
                    center = thumbPos,
                    style = Stroke(width = 2f)
                )
            }
        }

        // 2. Hue Rainbow Slider Bar
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Tono (Hue)",
                    fontSize = 11.sp,
                    color = ElegantDarkText,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "${hsvColor.hue.roundToInt()}°",
                    fontSize = 11.sp,
                    color = ElegantDarkMuted,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                )
            }

            var hueBarSize by remember { mutableStateOf(Size.Zero) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, ElegantDarkBorder, RoundedCornerShape(8.dp))
                    .testTag("hue_rainbow_slider")
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    val h = (offset.x / hueBarSize.width * 360f).coerceIn(0f, 360f)
                                    onColorChanged(hsvColor.copy(hue = if (h >= 360f) 0f else h))
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val h = (change.position.x / hueBarSize.width * 360f).coerceIn(0f, 360f)
                                    onColorChanged(hsvColor.copy(hue = if (h >= 360f) 0f else h))
                                }
                            )
                        }
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                val h = (offset.x / hueBarSize.width * 360f).coerceIn(0f, 360f)
                                onColorChanged(hsvColor.copy(hue = if (h >= 360f) 0f else h))
                            }
                        }
                ) {
                    hueBarSize = size
                    val rainbowGradient = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Red, Color.Yellow, Color.Green,
                            Color.Cyan, Color.Blue, Color.Magenta, Color.Red
                        )
                    )
                    drawRect(brush = rainbowGradient)

                    // Thumb
                    val thumbX = (hsvColor.hue / 360f) * size.width
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(thumbX - 6.dp.toPx(), 0f),
                        size = Size(12.dp.toPx(), size.height),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx())
                    )
                    drawRoundRect(
                        color = Color.Black.copy(alpha = 0.5f),
                        topLeft = Offset(thumbX - 6.dp.toPx(), 0f),
                        size = Size(12.dp.toPx(), size.height),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()),
                        style = Stroke(width = 1.5f)
                    )
                }
            }
        }

        // 3. Alpha / Transparency Slider Bar
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Opacidad / Alfa",
                    fontSize = 11.sp,
                    color = ElegantDarkText,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "${(hsvColor.alpha * 100).roundToInt()}%",
                    fontSize = 11.sp,
                    color = ElegantDarkMuted,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                )
            }

            var alphaBarSize by remember { mutableStateOf(Size.Zero) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, ElegantDarkBorder, RoundedCornerShape(8.dp))
                    .testTag("alpha_slider")
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(hsvColor.hue, hsvColor.saturation, hsvColor.value) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    val a = (offset.x / alphaBarSize.width).coerceIn(0f, 1f)
                                    onColorChanged(hsvColor.copy(alpha = a))
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val a = (change.position.x / alphaBarSize.width).coerceIn(0f, 1f)
                                    onColorChanged(hsvColor.copy(alpha = a))
                                }
                            )
                        }
                        .pointerInput(hsvColor.hue, hsvColor.saturation, hsvColor.value) {
                            detectTapGestures { offset ->
                                val a = (offset.x / alphaBarSize.width).coerceIn(0f, 1f)
                                onColorChanged(hsvColor.copy(alpha = a))
                            }
                        }
                ) {
                    alphaBarSize = size

                    // Draw checkerboard background for transparency
                    val checkSize = 6.dp.toPx()
                    var x = 0f
                    var row = 0
                    while (row * checkSize < size.height) {
                        x = 0f
                        var col = 0
                        while (x < size.width) {
                            val isEven = (row + col) % 2 == 0
                            drawRect(
                                color = if (isEven) Color(0xFF404040) else Color(0xFF606060),
                                topLeft = Offset(x, row * checkSize),
                                size = Size(checkSize, checkSize)
                            )
                            x += checkSize
                            col++
                        }
                        row++
                    }

                    // Base color gradient from transparent to full opacity
                    val opaqueColor = hsvColor.copy(alpha = 1f).toColor()
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(opaqueColor.copy(alpha = 0f), opaqueColor)
                        )
                    )

                    // Thumb
                    val thumbX = hsvColor.alpha * size.width
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(thumbX - 6.dp.toPx(), 0f),
                        size = Size(12.dp.toPx(), size.height),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx())
                    )
                    drawRoundRect(
                        color = Color.Black.copy(alpha = 0.5f),
                        topLeft = Offset(thumbX - 6.dp.toPx(), 0f),
                        size = Size(12.dp.toPx(), size.height),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()),
                        style = Stroke(width = 1.5f)
                    )
                }
            }
        }
    }
}
