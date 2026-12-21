package com.example.ui.panels.color

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ColorMixerHelper
import com.example.model.HsvColor
import com.example.state.EditorState
import com.example.ui.theme.*
import kotlin.math.sqrt

data class PaintBlob(
    val id: Long = System.currentTimeMillis() + (0..1000).random(),
    var x: Float,
    var y: Float,
    val color: Color,
    val radius: Float = 36f
)

@Composable
fun ColorMixerSection(
    editorState: EditorState,
    modifier: Modifier = Modifier
) {
    var blendRatio by remember { mutableFloatStateOf(0.5f) }
    val blendedColor = remember(editorState.currentColor, editorState.secondaryColor, blendRatio) {
        ColorMixerHelper.blendTwoColors(editorState.currentColor, editorState.secondaryColor, blendRatio)
    }

    // Interactive Paint Blobs for 2D Mixing Palette
    val paintBlobs = remember {
        mutableStateListOf(
            PaintBlob(x = 60f, y = 60f, color = Color(0xFF2979FF)),
            PaintBlob(x = 180f, y = 60f, color = Color(0xFFFFD600)),
            PaintBlob(x = 300f, y = 60f, color = Color(0xFFE91E63)),
            PaintBlob(x = 120f, y = 140f, color = Color.White),
            PaintBlob(x = 240f, y = 140f, color = Color.Black)
        )
    }

    var selectedBlobIndex by remember { mutableStateOf<Int?>(null) }
    var mixerCanvasSize by remember { mutableStateOf(Size.Zero) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Dual Color Quick Gradient Bridge (Primary ↔ Secondary)
        Card(
            shape = RoundedCornerShape(10.dp),
            colors = CardDefaults.cardColors(containerColor = ElegantDarkCard),
            border = androidx.compose.foundation.BorderStroke(1.dp, ElegantDarkBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Mezclador Primario ↔ Secundario",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = ElegantDarkPrimary
                    )

                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = blendedColor,
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White),
                        modifier = Modifier
                            .size(width = 44.dp, height = 22.dp)
                            .clickable { editorState.selectColor(blendedColor) }
                    ) {}
                }

                // Interactive Gradient Bar
                var bridgeSize by remember { mutableStateOf(Size.Zero) }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .border(1.dp, ElegantDarkBorder, RoundedCornerShape(6.dp))
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        blendRatio = (offset.x / bridgeSize.width).coerceIn(0f, 1f)
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        blendRatio = (change.position.x / bridgeSize.width).coerceIn(0f, 1f)
                                    }
                                )
                            }
                            .pointerInput(Unit) {
                                detectTapGestures { offset ->
                                    blendRatio = (offset.x / bridgeSize.width).coerceIn(0f, 1f)
                                }
                            }
                    ) {
                        bridgeSize = size
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(editorState.currentColor, editorState.secondaryColor)
                            )
                        )

                        // Thumb
                        val thumbX = blendRatio * size.width
                        drawRoundRect(
                            color = Color.White,
                            topLeft = Offset(thumbX - 6.dp.toPx(), 0f),
                            size = Size(12.dp.toPx(), size.height),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx())
                        )
                        drawRoundRect(
                            color = Color.Black.copy(alpha = 0.5f),
                            topLeft = Offset(thumbX - 6.dp.toPx(), 0f),
                            size = Size(12.dp.toPx(), size.height),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()),
                            style = Stroke(width = 1.5f)
                        )
                    }
                }

                // Quick Step Blend Ratio Chips (10%, 25%, 50%, 75%, 90%)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(0.1f, 0.25f, 0.5f, 0.75f, 0.9f).forEach { ratio ->
                        val stepColor = ColorMixerHelper.blendTwoColors(editorState.currentColor, editorState.secondaryColor, ratio)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(22.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(stepColor)
                                .border(0.5.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(4.dp))
                                .clickable {
                                    blendRatio = ratio
                                    editorState.selectColor(stepColor)
                                }
                        )
                    }
                }
            }
        }

        // 2. 2D Interactive Paint Mixing Palette ("Paleta Húmeda")
        Card(
            shape = RoundedCornerShape(10.dp),
            colors = CardDefaults.cardColors(containerColor = ElegantDarkCard),
            border = androidx.compose.foundation.BorderStroke(1.dp, ElegantDarkBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Palette, null, tint = ElegantDarkPrimary, modifier = Modifier.size(15.dp))
                        Text(
                            text = "Paleta de Mezcla Óleo / Acuarela",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = ElegantDarkPrimary
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        // Deposit Current Color button
                        FilledTonalButton(
                            onClick = {
                                val newBlob = PaintBlob(
                                    x = (30..250).random().toFloat(),
                                    y = (30..150).random().toFloat(),
                                    color = editorState.currentColor
                                )
                                paintBlobs.add(newBlob)
                                editorState.triggerGestureFeedback("Color depositado en mezclador")
                            },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                            shape = RoundedCornerShape(4.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(containerColor = ElegantDarkSurface),
                            modifier = Modifier.height(26.dp)
                        ) {
                            Icon(Icons.Default.Add, null, modifier = Modifier.size(12.dp), tint = ElegantDarkPrimary)
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("Añadir", fontSize = 10.sp, color = ElegantDarkPrimary)
                        }

                        // Clear Mixer
                        IconButton(
                            onClick = {
                                paintBlobs.clear()
                                paintBlobs.addAll(
                                    listOf(
                                        PaintBlob(x = 60f, y = 60f, color = Color(0xFF2979FF)),
                                        PaintBlob(x = 180f, y = 60f, color = Color(0xFFFFD600)),
                                        PaintBlob(x = 300f, y = 60f, color = Color(0xFFE91E63)),
                                        PaintBlob(x = 120f, y = 140f, color = Color.White),
                                        PaintBlob(x = 240f, y = 140f, color = Color.Black)
                                    )
                                )
                                editorState.triggerGestureFeedback("Mezclador reiniciado")
                            },
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(Icons.Default.DeleteOutline, "Limpiar", tint = ElegantDarkMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                // 2D Mixing Board Canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF1E1E24))
                        .border(1.dp, ElegantDarkBorder, RoundedCornerShape(8.dp))
                        .testTag("2d_color_mixer_canvas")
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(paintBlobs.size) {
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        // Check if tapped near an existing blob
                                        val idx = paintBlobs.indexOfLast { blob ->
                                            val dx = offset.x - blob.x
                                            val dy = offset.y - blob.y
                                            sqrt(dx * dx + dy * dy) <= blob.radius * 1.5f
                                        }
                                        if (idx != -1) {
                                            selectedBlobIndex = idx
                                        } else {
                                            // Sample blended color at this position
                                            val sampled = calculateMixedColorAt(offset, paintBlobs)
                                            editorState.selectColor(sampled)
                                        }
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        val idx = selectedBlobIndex
                                        if (idx != null && idx in paintBlobs.indices) {
                                            val current = paintBlobs[idx]
                                            paintBlobs[idx] = current.copy(
                                                x = (current.x + dragAmount.x).coerceIn(20f, mixerCanvasSize.width - 20f),
                                                y = (current.y + dragAmount.y).coerceIn(20f, mixerCanvasSize.height - 20f)
                                            )
                                        }
                                        val sampled = calculateMixedColorAt(change.position, paintBlobs)
                                        editorState.selectColor(sampled)
                                    },
                                    onDragEnd = {
                                        selectedBlobIndex = null
                                    }
                                )
                            }
                            .pointerInput(paintBlobs.size) {
                                detectTapGestures { offset ->
                                    val sampled = calculateMixedColorAt(offset, paintBlobs)
                                    editorState.selectColor(sampled)
                                    editorState.triggerGestureFeedback("Color muestreado: ${HsvColor.fromColor(sampled).toHex()}")
                                }
                            }
                    ) {
                        mixerCanvasSize = size

                        // Draw subtle grid texture
                        val gridSpacing = 20.dp.toPx()
                        var gx = 0f
                        while (gx < size.width) {
                            drawLine(
                                color = Color.White.copy(alpha = 0.03f),
                                start = Offset(gx, 0f),
                                end = Offset(gx, size.height),
                                strokeWidth = 1f
                            )
                            gx += gridSpacing
                        }
                        var gy = 0f
                        while (gy < size.height) {
                            drawLine(
                                color = Color.White.copy(alpha = 0.03f),
                                start = Offset(0f, gy),
                                end = Offset(size.width, gy),
                                strokeWidth = 1f
                            )
                            gy += gridSpacing
                        }

                        // Draw blended halos between blobs
                        for (i in paintBlobs.indices) {
                            for (j in (i + 1) until paintBlobs.size) {
                                val b1 = paintBlobs[i]
                                val b2 = paintBlobs[j]
                                val dist = sqrt((b1.x - b2.x) * (b1.x - b2.x) + (b1.y - b2.y) * (b1.y - b2.y))
                                if (dist < (b1.radius + b2.radius) * 2.5f) {
                                    val mid = Offset((b1.x + b2.x) / 2f, (b1.y + b2.y) / 2f)
                                    val mixed = ColorMixerHelper.blendTwoColors(b1.color, b2.color, 0.5f)
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(mixed.copy(alpha = 0.7f), Color.Transparent),
                                            center = mid,
                                            radius = dist * 0.8f
                                        ),
                                        radius = dist * 0.8f,
                                        center = mid
                                    )
                                }
                            }
                        }

                        // Draw paint blobs
                        paintBlobs.forEach { blob ->
                            // Soft radial gradient for paint spot
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(blob.color, blob.color.copy(alpha = 0.85f), Color.Transparent),
                                    center = Offset(blob.x, blob.y),
                                    radius = blob.radius * 1.4f
                                ),
                                radius = blob.radius * 1.4f,
                                center = Offset(blob.x, blob.y)
                            )
                            // Solid core
                            drawCircle(
                                color = blob.color,
                                radius = blob.radius * 0.65f,
                                center = Offset(blob.x, blob.y)
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = 0.6f),
                                radius = blob.radius * 0.65f,
                                center = Offset(blob.x, blob.y),
                                style = Stroke(width = 1.5f)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun calculateMixedColorAt(point: Offset, blobs: List<PaintBlob>): Color {
    if (blobs.isEmpty()) return Color.Black
    val weights = mutableListOf<Float>()
    val colors = mutableListOf<Color>()

    blobs.forEach { blob ->
        val dx = point.x - blob.x
        val dy = point.y - blob.y
        val dist = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
        val influenceRadius = blob.radius * 3.5f
        if (dist < influenceRadius) {
            val weight = (1f - (dist / influenceRadius)).let { it * it }
            weights.add(weight)
            colors.add(blob.color)
        }
    }

    return if (colors.isNotEmpty()) {
        ColorMixerHelper.blendMultipleColors(colors, weights)
    } else {
        // Find nearest blob
        val nearest = blobs.minByOrNull { b ->
            val dx = point.x - b.x
            val dy = point.y - b.y
            dx * dx + dy * dy
        }
        nearest?.color ?: Color.Black
    }
}
