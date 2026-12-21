package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.HsvColor
import com.example.state.EditorState
import com.example.ui.theme.*
import kotlin.math.roundToInt

@Composable
fun EyedropperMagnifierOverlay(
    editorState: EditorState,
    modifier: Modifier = Modifier
) {
    if (!editorState.isEyedropperActive) return

    val density = LocalDensity.current
    val liveColor = editorState.eyedropperLiveColor ?: editorState.currentColor
    val prevColor = editorState.eyedropperPreviousColor
    val screenPos = editorState.eyedropperScreenPosition

    // Offset loupe by -80dp Y so finger/stylus doesn't obstruct it
    val loupeOffsetY = with(density) { -85.dp.toPx() }
    val loupeSizePx = with(density) { 96.dp.toPx() }

    val posX = (screenPos.x - loupeSizePx / 2f).coerceAtLeast(10f)
    val posY = (screenPos.y + loupeOffsetY).coerceAtLeast(10f)

    Box(
        modifier = modifier
            .fillMaxSize()
    ) {
        // Floating Loupe Container
        Box(
            modifier = Modifier
                .offset { IntOffset(posX.roundToInt(), posY.roundToInt()) }
                .size(96.dp),
            contentAlignment = Alignment.Center
        ) {
            // Loupe Lens Canvas (Split Ring comparison: Upper = Live Color, Lower = Previous Color)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = size.width / 2f - 4f
                val ringThickness = 12.dp.toPx()

                // Background shadow disc
                drawCircle(
                    color = Color.Black.copy(alpha = 0.6f),
                    radius = radius + 3f,
                    center = center
                )

                // Central zoom viewing circle (Live sampled color)
                drawCircle(
                    color = liveColor,
                    radius = radius - ringThickness,
                    center = center
                )

                // Upper Half Ring: Live Sampled Color (180 deg sweep)
                drawArc(
                    color = liveColor,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2, radius * 2),
                    style = Stroke(width = ringThickness)
                )

                // Lower Half Ring: Previous Color (180 deg sweep)
                drawArc(
                    color = prevColor,
                    startAngle = 0f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2, radius * 2),
                    style = Stroke(width = ringThickness)
                )

                // Divider line between upper and lower halves
                drawLine(
                    color = Color.Black.copy(alpha = 0.6f),
                    start = Offset(center.x - radius, center.y),
                    end = Offset(center.x + radius, center.y),
                    strokeWidth = 2f
                )

                // Crosshair Reticle in center
                val crosshairSize = 8.dp.toPx()
                drawLine(
                    color = Color.White,
                    start = Offset(center.x - crosshairSize, center.y),
                    end = Offset(center.x + crosshairSize, center.y),
                    strokeWidth = 1.5f
                )
                drawLine(
                    color = Color.White,
                    start = Offset(center.x, center.y - crosshairSize),
                    end = Offset(center.x, center.y + crosshairSize),
                    strokeWidth = 1.5f
                )

                // Target center pixel box
                drawRect(
                    color = Color.Black,
                    topLeft = Offset(center.x - 2f, center.y - 2f),
                    size = Size(4f, 4f),
                    style = Stroke(width = 1f)
                )

                // Outer border ring
                drawCircle(
                    color = Color.White,
                    radius = radius,
                    center = center,
                    style = Stroke(width = 2f)
                )
                drawCircle(
                    color = Color.Black.copy(alpha = 0.5f),
                    radius = radius - ringThickness,
                    center = center,
                    style = Stroke(width = 1.5f)
                )
            }
        }

        // Info Badge Pill below/above Loupe
        val hexStr = remember(liveColor) { HsvColor.fromColor(liveColor).toHex() }
        val rgb = remember(liveColor) { HsvColor.fromColor(liveColor).toRgb() }

        Surface(
            modifier = Modifier
                .offset { IntOffset((posX - 20f).roundToInt().coerceAtLeast(10), (posY + loupeSizePx + 8f).roundToInt()) }
                .clip(RoundedCornerShape(8.dp))
                .border(1.dp, ElegantDarkBorder, RoundedCornerShape(8.dp))
                .shadow(8.dp, RoundedCornerShape(8.dp)),
            color = ElegantDarkSurface.copy(alpha = 0.94f)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = hexStr,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = ElegantDarkPrimary
                )
                Text(
                    text = "RGB(${rgb.red}, ${rgb.green}, ${rgb.blue})",
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    color = ElegantDarkText
                )
                Text(
                    text = editorState.eyedropperSampleMode.label,
                    fontSize = 8.sp,
                    color = ElegantDarkMuted
                )
            }
        }
    }
}
