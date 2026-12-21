package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.state.EditorState
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkCard
import com.example.ui.theme.ElegantDarkMuted
import com.example.ui.theme.ElegantDarkPrimary
import com.example.ui.theme.ElegantDarkSurface
import com.example.ui.theme.ElegantDarkSurfaceContainer
import com.example.ui.theme.ElegantDarkText
import kotlin.math.roundToInt

/**
 * Modern, ergonomic Quick Brush Size & Opacity Control Bar.
 * Provides instant tactile control for brush diameter and opacity right alongside the workspace.
 */
@Composable
fun QuickBrushControlBar(
    editorState: EditorState,
    modifier: Modifier = Modifier,
    isStudioMode: Boolean = false
) {
    val currentSize = editorState.brushSize
    val currentOpacity = editorState.brushOpacity
    var showPresets by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, ElegantDarkBorder.copy(alpha = 0.8f), RoundedCornerShape(16.dp))
            .shadow(8.dp, RoundedCornerShape(16.dp))
            .testTag("brush_quick_controls_bar"),
        color = ElegantDarkSurface.copy(alpha = 0.95f),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .width(48.dp)
                .padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top: Live Brush Tip Visualizer
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(ElegantDarkSurfaceContainer)
                    .border(1.dp, ElegantDarkBorder, CircleShape)
                    .clickable { showPresets = !showPresets }
                    .testTag("quick_brush_tip_preview"),
                contentAlignment = Alignment.Center
            ) {
                val tipBmp = editorState.activeBrush.customTipBitmap
                if (tipBmp != null && !tipBmp.isRecycled) {
                    androidx.compose.foundation.Image(
                        bitmap = tipBmp.asImageBitmap(),
                        contentDescription = "Punta Activa",
                        modifier = Modifier.size(28.dp)
                    )
                } else {
                    val previewRadius = (currentSize / 500f * 32f).coerceIn(3f, 32f)
                    Box(
                        modifier = Modifier
                            .size(previewRadius.dp)
                            .clip(CircleShape)
                            .background(editorState.currentColor.copy(alpha = currentOpacity.coerceIn(0.1f, 1f)))
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Size Control Column with Vertical Track
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                // Size Badge
                Text(
                    text = "${currentSize.roundToInt()}",
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = ElegantDarkPrimary
                )
                Text(
                    text = "px",
                    fontSize = 8.sp,
                    fontFamily = FontFamily.Monospace,
                    color = ElegantDarkMuted
                )

                Spacer(Modifier.height(4.dp))

                // Vertical Scrub Slider for Size
                VerticalScrubSlider(
                    value = currentSize,
                    valueRange = 1f..500f,
                    isExponential = true,
                    onValueChange = { editorState.setBrushSize(it) },
                    modifier = Modifier
                        .weight(1f)
                        .width(26.dp)
                        .testTag("quick_size_slider")
                )
            }

            Spacer(Modifier.height(8.dp))

            // Opacity Control Column with Vertical Track
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                // Opacity Badge
                Text(
                    text = "${(currentOpacity * 100).roundToInt()}%",
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = ElegantDarkText
                )

                Spacer(Modifier.height(4.dp))

                // Vertical Scrub Slider for Opacity
                VerticalScrubSlider(
                    value = currentOpacity,
                    valueRange = 0.01f..1.0f,
                    isExponential = false,
                    onValueChange = { editorState.setBrushOpacity(it) },
                    modifier = Modifier
                        .weight(1f)
                        .width(26.dp)
                        .testTag("quick_opacity_slider")
                )
            }

            Spacer(Modifier.height(6.dp))

            // Preset Toggle Button
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (showPresets) ElegantDarkPrimary.copy(alpha = 0.25f) else Color.Transparent)
                    .clickable { showPresets = !showPresets }
                    .testTag("quick_presets_toggle_btn"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = "Presets Rápidos",
                    tint = if (showPresets) ElegantDarkPrimary else ElegantDarkMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }

    // Quick Presets Flyout Box (Shows when toggle clicked)
    if (showPresets) {
        QuickPresetsPopup(
            editorState = editorState,
            onDismiss = { showPresets = false }
        )
    }
}

/**
 * Vertical scrubber widget for high-precision size and opacity adjustment.
 */
@Composable
fun VerticalScrubSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    isExponential: Boolean,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val min = valueRange.start
    val max = valueRange.endInclusive

    // Normalized progress 0f..1f (0 = bottom, 1 = top)
    val progress = if (isExponential) {
        val minLog = kotlin.math.ln(min.toDouble())
        val maxLog = kotlin.math.ln(max.toDouble())
        val currLog = kotlin.math.ln(value.coerceIn(min, max).toDouble())
        ((currLog - minLog) / (maxLog - minLog)).toFloat().coerceIn(0f, 1f)
    } else {
        ((value - min) / (max - min)).coerceIn(0f, 1f)
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(13.dp))
            .background(ElegantDarkSurfaceContainer)
            .border(1.dp, ElegantDarkBorder.copy(alpha = 0.6f), RoundedCornerShape(13.dp))
            .pointerInput(min, max, isExponential) {
                detectVerticalDragGestures(
                    onDragStart = { offset ->
                        val h = size.height.toFloat()
                        if (h > 0) {
                            val newProgress = (1f - (offset.y / h)).coerceIn(0f, 1f)
                            val newVal = if (isExponential) {
                                val minLog = kotlin.math.ln(min.toDouble())
                                val maxLog = kotlin.math.ln(max.toDouble())
                                kotlin.math.exp(minLog + newProgress * (maxLog - minLog)).toFloat()
                            } else {
                                min + newProgress * (max - min)
                            }
                            onValueChange(newVal.coerceIn(min, max))
                        }
                    },
                    onVerticalDrag = { change, _ ->
                        change.consume()
                        val h = size.height.toFloat()
                        if (h > 0) {
                            val newProgress = (1f - (change.position.y / h)).coerceIn(0f, 1f)
                            val newVal = if (isExponential) {
                                val minLog = kotlin.math.ln(min.toDouble())
                                val maxLog = kotlin.math.ln(max.toDouble())
                                kotlin.math.exp(minLog + newProgress * (maxLog - minLog)).toFloat()
                            } else {
                                min + newProgress * (max - min)
                            }
                            onValueChange(newVal.coerceIn(min, max))
                        }
                    }
                )
            },
        contentAlignment = Alignment.BottomCenter
    ) {
        // Filled height indicator from bottom up
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(fraction = progress.coerceIn(0.02f, 1f))
                .clip(RoundedCornerShape(bottomStart = 13.dp, bottomEnd = 13.dp))
                .background(ElegantDarkPrimary.copy(alpha = 0.85f))
        )

        // Thumb bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(Color.White)
        )
    }
}

/**
 * Flyout popup for immediate quick selection of sizes and opacities.
 */
@Composable
fun QuickPresetsPopup(
    editorState: EditorState,
    onDismiss: () -> Unit
) {
    val sizePresets = listOf(2f, 6f, 12f, 25f, 50f, 100f, 200f)
    val opacityPresets = listOf(0.15f, 0.35f, 0.50f, 0.75f, 1.0f)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ElegantDarkSurface,
        border = androidx.compose.foundation.BorderStroke(1.dp, ElegantDarkBorder),
        modifier = Modifier
            .padding(start = 58.dp, top = 60.dp)
            .shadow(12.dp, RoundedCornerShape(16.dp))
            .testTag("quick_presets_popup")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Tamaños Rápidos",
                color = ElegantDarkMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                sizePresets.forEach { sz ->
                    val isSelected = (editorState.brushSize - sz).let { it >= -2f && it <= 2f }
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) ElegantDarkPrimary else ElegantDarkSurfaceContainer)
                            .clickable {
                                editorState.setBrushSize(sz)
                                onDismiss()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${sz.toInt()}",
                            color = if (isSelected) Color.Black else ElegantDarkText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Text(
                text = "Opacidades Rápidas",
                color = ElegantDarkMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                opacityPresets.forEach { op ->
                    val isSelected = (editorState.brushOpacity - op).let { it >= -0.05f && it <= 0.05f }
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) ElegantDarkPrimary else ElegantDarkSurfaceContainer)
                            .clickable {
                                editorState.setBrushOpacity(op)
                                onDismiss()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${(op * 100).toInt()}%",
                            color = if (isSelected) Color.Black else ElegantDarkText,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Text(
                text = "Estabilización CSP (手ブレ補正)",
                color = ElegantDarkMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0f, 0.35f, 0.65f, 0.85f).forEach { sm ->
                    val isSelected = (editorState.activeBrush.smoothing - sm).let { it >= -0.08f && it <= 0.08f }
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) Color(0xFFA78BFA) else ElegantDarkSurfaceContainer)
                            .clickable {
                                editorState.setBrushSmoothing(sm)
                                onDismiss()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${(sm * 100).toInt()}%",
                            color = if (isSelected) Color.Black else ElegantDarkText,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
