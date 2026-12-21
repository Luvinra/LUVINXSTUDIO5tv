package com.example.ui.panels.color

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.example.model.HslColor
import com.example.model.HsvColor
import com.example.model.RgbColor
import com.example.ui.theme.*
import kotlin.math.roundToInt

enum class SliderSubMode(val label: String) {
    HSV("HSV"),
    HSL("HSL"),
    RGB("RGB")
}

@Composable
fun ColorSlidersPicker(
    hsvColor: HsvColor,
    onColorChanged: (HsvColor) -> Unit,
    modifier: Modifier = Modifier
) {
    var subMode by remember { mutableStateOf(SliderSubMode.HSV) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Sub-mode Switcher (HSV / HSL / RGB)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(ElegantDarkCard)
                .border(1.dp, ElegantDarkBorder, RoundedCornerShape(8.dp))
                .padding(2.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            SliderSubMode.values().forEach { mode ->
                val isSelected = subMode == mode
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isSelected) ElegantDarkPrimary else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 2.dp)
                ) {
                    TextButton(
                        onClick = { subMode = mode },
                        contentPadding = PaddingValues(vertical = 4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = mode.label,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) Color.Black else ElegantDarkMuted
                        )
                    }
                }
            }
        }

        when (subMode) {
            SliderSubMode.HSV -> {
                // Hue Slider
                InteractiveColorSlider(
                    label = "H (Tono)",
                    valueFormatted = "${hsvColor.hue.roundToInt()}°",
                    progress = hsvColor.hue / 360f,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Red, Color.Yellow, Color.Green,
                            Color.Cyan, Color.Blue, Color.Magenta, Color.Red
                        )
                    ),
                    onProgressChanged = { p ->
                        val h = (p * 360f).coerceIn(0f, 360f)
                        onColorChanged(hsvColor.copy(hue = if (h >= 360f) 0f else h))
                    }
                )

                // Saturation Slider (White -> Pure Hue)
                val baseHueColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(hsvColor.hue, 1f, hsvColor.value)))
                val desatColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(hsvColor.hue, 0f, hsvColor.value)))
                InteractiveColorSlider(
                    label = "S (Saturación)",
                    valueFormatted = "${(hsvColor.saturation * 100).roundToInt()}%",
                    progress = hsvColor.saturation,
                    brush = Brush.horizontalGradient(colors = listOf(desatColor, baseHueColor)),
                    onProgressChanged = { p ->
                        onColorChanged(hsvColor.copy(saturation = p.coerceIn(0f, 1f)))
                    }
                )

                // Value / Brightness Slider (Black -> Pure Hue/Sat)
                val fullValColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(hsvColor.hue, hsvColor.saturation, 1f)))
                InteractiveColorSlider(
                    label = "V (Brillo / Luminosidad)",
                    valueFormatted = "${(hsvColor.value * 100).roundToInt()}%",
                    progress = hsvColor.value,
                    brush = Brush.horizontalGradient(colors = listOf(Color.Black, fullValColor)),
                    onProgressChanged = { p ->
                        onColorChanged(hsvColor.copy(value = p.coerceIn(0f, 1f)))
                    }
                )
            }

            SliderSubMode.HSL -> {
                val hsl = remember(hsvColor) { hsvColor.toHsl() }

                // Hue
                InteractiveColorSlider(
                    label = "H (Tono)",
                    valueFormatted = "${hsl.hue.roundToInt()}°",
                    progress = hsl.hue / 360f,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Red, Color.Yellow, Color.Green,
                            Color.Cyan, Color.Blue, Color.Magenta, Color.Red
                        )
                    ),
                    onProgressChanged = { p ->
                        val h = (p * 360f).coerceIn(0f, 360f)
                        val newHsl = hsl.copy(hue = if (h >= 360f) 0f else h)
                        onColorChanged(newHsl.toHsv())
                    }
                )

                // Saturation (HSL)
                val grayHsl = HslColor(hsl.hue, 0f, hsl.lightness, hsl.alpha).toColor()
                val fullSatHsl = HslColor(hsl.hue, 1f, hsl.lightness, hsl.alpha).toColor()
                InteractiveColorSlider(
                    label = "S (Saturación HSL)",
                    valueFormatted = "${(hsl.saturation * 100).roundToInt()}%",
                    progress = hsl.saturation,
                    brush = Brush.horizontalGradient(colors = listOf(grayHsl, fullSatHsl)),
                    onProgressChanged = { p ->
                        val newHsl = hsl.copy(saturation = p.coerceIn(0f, 1f))
                        onColorChanged(newHsl.toHsv())
                    }
                )

                // Lightness (Black -> Color -> White)
                val pureHsl = HslColor(hsl.hue, hsl.saturation, 0.5f, hsl.alpha).toColor()
                InteractiveColorSlider(
                    label = "L (Claridad / Lightness)",
                    valueFormatted = "${(hsl.lightness * 100).roundToInt()}%",
                    progress = hsl.lightness,
                    brush = Brush.horizontalGradient(colors = listOf(Color.Black, pureHsl, Color.White)),
                    onProgressChanged = { p ->
                        val newHsl = hsl.copy(lightness = p.coerceIn(0f, 1f))
                        onColorChanged(newHsl.toHsv())
                    }
                )
            }

            SliderSubMode.RGB -> {
                val rgb = remember(hsvColor) { hsvColor.toRgb() }

                // Red Slider
                InteractiveColorSlider(
                    label = "R (Rojo)",
                    valueFormatted = "${rgb.red}",
                    progress = rgb.red / 255f,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color(0, rgb.green, rgb.blue),
                            Color(255, rgb.green, rgb.blue)
                        )
                    ),
                    onProgressChanged = { p ->
                        val r = (p * 255).roundToInt().coerceIn(0, 255)
                        val newRgb = rgb.copy(red = r)
                        onColorChanged(newRgb.toHsv())
                    }
                )

                // Green Slider
                InteractiveColorSlider(
                    label = "G (Verde)",
                    valueFormatted = "${rgb.green}",
                    progress = rgb.green / 255f,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color(rgb.red, 0, rgb.blue),
                            Color(rgb.red, 255, rgb.blue)
                        )
                    ),
                    onProgressChanged = { p ->
                        val g = (p * 255).roundToInt().coerceIn(0, 255)
                        val newRgb = rgb.copy(green = g)
                        onColorChanged(newRgb.toHsv())
                    }
                )

                // Blue Slider
                InteractiveColorSlider(
                    label = "B (Azul)",
                    valueFormatted = "${rgb.blue}",
                    progress = rgb.blue / 255f,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color(rgb.red, rgb.green, 0),
                            Color(rgb.red, rgb.green, 255)
                        )
                    ),
                    onProgressChanged = { p ->
                        val b = (p * 255).roundToInt().coerceIn(0, 255)
                        val newRgb = rgb.copy(blue = b)
                        onColorChanged(newRgb.toHsv())
                    }
                )
            }
        }

        // Alpha Slider (Common to all modes)
        InteractiveColorSlider(
            label = "A (Opacidad / Transparencia)",
            valueFormatted = "${(hsvColor.alpha * 100).roundToInt()}%",
            progress = hsvColor.alpha,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    hsvColor.copy(alpha = 0f).toColor(),
                    hsvColor.copy(alpha = 1f).toColor()
                )
            ),
            isAlpha = true,
            onProgressChanged = { p ->
                onColorChanged(hsvColor.copy(alpha = p.coerceIn(0f, 1f)))
            }
        )
    }
}

@Composable
fun InteractiveColorSlider(
    label: String,
    valueFormatted: String,
    progress: Float,
    brush: Brush,
    isAlpha: Boolean = false,
    onProgressChanged: (Float) -> Unit
) {
    var barSize by remember { mutableStateOf(Size.Zero) }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                fontSize = 11.sp,
                color = ElegantDarkText,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = valueFormatted,
                fontSize = 11.sp,
                color = ElegantDarkMuted,
                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .clip(RoundedCornerShape(6.dp))
                .border(1.dp, ElegantDarkBorder, RoundedCornerShape(6.dp))
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(progress) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                val p = (offset.x / barSize.width).coerceIn(0f, 1f)
                                onProgressChanged(p)
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val p = (change.position.x / barSize.width).coerceIn(0f, 1f)
                                onProgressChanged(p)
                            }
                        )
                    }
                    .pointerInput(progress) {
                        detectTapGestures { offset ->
                            val p = (offset.x / barSize.width).coerceIn(0f, 1f)
                            onProgressChanged(p)
                        }
                    }
            ) {
                barSize = size

                if (isAlpha) {
                    // Checkerboard
                    val checkSize = 5.dp.toPx()
                    var x = 0f
                    var row = 0
                    while (row * checkSize < size.height) {
                        x = 0f
                        var col = 0
                        while (x < size.width) {
                            val isEven = (row + col) % 2 == 0
                            drawRect(
                                color = if (isEven) Color(0xFF353535) else Color(0xFF555555),
                                topLeft = Offset(x, row * checkSize),
                                size = Size(checkSize, checkSize)
                            )
                            x += checkSize
                            col++
                        }
                        row++
                    }
                }

                drawRect(brush = brush)

                // Slider Thumb
                val thumbX = progress.coerceIn(0f, 1f) * size.width
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(thumbX - 5.dp.toPx(), 0f),
                    size = Size(10.dp.toPx(), size.height),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx())
                )
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.5f),
                    topLeft = Offset(thumbX - 5.dp.toPx(), 0f),
                    size = Size(10.dp.toPx(), size.height),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()),
                    style = Stroke(width = 1.5f)
                )
            }
        }
    }
}
