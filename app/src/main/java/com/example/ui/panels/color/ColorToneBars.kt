package com.example.ui.panels.color

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.HsvColor
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkMuted
import com.example.ui.theme.ElegantDarkText
import kotlin.math.roundToInt

/**
 * 3 Barras horizontales de control fino de Tono (Hue), Saturación y Brillo (Value)
 * idénticas al selector avanzado de ilustración digital (Krita / Clip Studio / Paint Tool SAI).
 */
@Composable
fun ColorToneBars(
    hsvColor: HsvColor,
    onColorChanged: (HsvColor) -> Unit,
    modifier: Modifier = Modifier,
    isGrayscaleMode: Boolean = false,
    quickSwatches: List<Color> = emptyList(),
    onSwatchSelected: ((Color) -> Unit)? = null,
    onSwapColors: (() -> Unit)? = null,
    onResetColors: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (!isGrayscaleMode) {
            // 1. Barra de Tono (Hue)
            SingleToneBar(
                label = "H",
                valueFraction = (hsvColor.hue / 360f).coerceIn(0f, 1f),
                displayValue = "${hsvColor.hue.roundToInt()}°",
                gradientBrush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Red, Color.Yellow, Color.Green,
                        Color.Cyan, Color.Blue, Color.Magenta, Color.Red
                    )
                ),
                onFractionChanged = { fraction ->
                    val newHue = (fraction * 360f).coerceIn(0f, 360f)
                    onColorChanged(hsvColor.copy(hue = newHue))
                },
                testTag = "tone_bar_hue"
            )

            // 2. Barra de Saturación (Saturation)
            val satStartColor = remember(hsvColor.hue, hsvColor.value) {
                hsvColor.copy(saturation = 0f).toColor()
            }
            val satEndColor = remember(hsvColor.hue, hsvColor.value) {
                hsvColor.copy(saturation = 1f).toColor()
            }
            SingleToneBar(
                label = "S",
                valueFraction = hsvColor.saturation.coerceIn(0f, 1f),
                displayValue = "${(hsvColor.saturation * 100).roundToInt()}%",
                gradientBrush = Brush.horizontalGradient(
                    colors = listOf(satStartColor, satEndColor)
                ),
                onFractionChanged = { fraction ->
                    onColorChanged(hsvColor.copy(saturation = fraction.coerceIn(0f, 1f)))
                },
                testTag = "tone_bar_saturation"
            )

            // 3. Barra de Brillo / Valor (Value / Brightness)
            val valEndColor = remember(hsvColor.hue, hsvColor.saturation) {
                hsvColor.copy(value = 1f).toColor()
            }
            SingleToneBar(
                label = "V",
                valueFraction = hsvColor.value.coerceIn(0f, 1f),
                displayValue = "${(hsvColor.value * 100).roundToInt()}%",
                gradientBrush = Brush.horizontalGradient(
                    colors = listOf(Color.Black, valEndColor)
                ),
                onFractionChanged = { fraction ->
                    onColorChanged(hsvColor.copy(value = fraction.coerceIn(0f, 1f)))
                },
                testTag = "tone_bar_value"
            )
        } else {
            // Modo Escala de Grises: 3 Barras tonales especializadas
            // Barra 1: Tono de Gris (0..100% Luminancia)
            SingleToneBar(
                label = "G",
                valueFraction = hsvColor.value.coerceIn(0f, 1f),
                displayValue = "${(hsvColor.value * 100).roundToInt()}%",
                gradientBrush = Brush.horizontalGradient(
                    colors = listOf(Color.Black, Color(0xFF404040), Color(0xFF808080), Color(0xFFC0C0C0), Color.White)
                ),
                onFractionChanged = { fraction ->
                    onColorChanged(hsvColor.copy(saturation = 0f, value = fraction.coerceIn(0f, 1f)))
                },
                testTag = "tone_bar_grayscale_val"
            )

            // Barra 2: Trama / Nivel de Sombra Manga
            SingleToneBar(
                label = "S",
                valueFraction = (1f - hsvColor.value).coerceIn(0f, 1f),
                displayValue = "Trama ${( (1f - hsvColor.value) * 100).roundToInt()}%",
                gradientBrush = Brush.horizontalGradient(
                    colors = listOf(Color.White, Color(0xFF808080), Color.Black)
                ),
                onFractionChanged = { fraction ->
                    val newVal = (1f - fraction).coerceIn(0f, 1f)
                    onColorChanged(hsvColor.copy(saturation = 0f, value = newVal))
                },
                testTag = "tone_bar_grayscale_shade"
            )

            // Barra 3: Brillo especular
            SingleToneBar(
                label = "L",
                valueFraction = hsvColor.value.coerceIn(0f, 1f),
                displayValue = "${(hsvColor.value * 255).roundToInt()} / 255",
                gradientBrush = Brush.horizontalGradient(
                    colors = listOf(Color(0xFF101010), Color(0xFFE0E0E0))
                ),
                onFractionChanged = { fraction ->
                    onColorChanged(hsvColor.copy(saturation = 0f, value = fraction.coerceIn(0f, 1f)))
                },
                testTag = "tone_bar_grayscale_raw"
            )
        }

        // Fila inferior: Botones de intercambio/reset y tira de muestras rápidas (como en la referencia)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (onSwapColors != null || onResetColors != null) {
                IconButton(
                    onClick = { onSwapColors?.invoke() ?: onResetColors?.invoke() },
                    modifier = Modifier
                        .size(24.dp)
                        .testTag("quick_swap_tone_btn")
                ) {
                    Icon(
                        imageVector = if (onSwapColors != null) Icons.Default.SwapHoriz else Icons.Default.RestartAlt,
                        contentDescription = "Intercambiar",
                        tint = ElegantDarkMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Muestras rápidas horizontales
            if (quickSwatches.isNotEmpty()) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    quickSwatches.take(12).forEachIndexed { index, color ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(16.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(color)
                                .border(
                                    0.75.dp,
                                    if (color == hsvColor.toColor()) Color.White else Color.Black.copy(alpha = 0.4f),
                                    RoundedCornerShape(2.dp)
                                )
                                .clickable { onSwatchSelected?.invoke(color) }
                                .testTag("quick_swatch_bottom_$index")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SingleToneBar(
    label: String,
    valueFraction: Float,
    displayValue: String,
    gradientBrush: Brush,
    onFractionChanged: (Float) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "single_tone_bar"
) {
    var barWidth by remember { mutableFloatStateOf(1f) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Etiqueta mínima (H, S, V)
        Text(
            text = label,
            color = ElegantDarkMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.width(10.dp)
        )

        // Pista de la barra con gradiente y cursor rectangular
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(3.dp))
                .border(1.dp, ElegantDarkBorder, RoundedCornerShape(3.dp))
                .testTag(testTag)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val fraction = (offset.x / size.width).coerceIn(0f, 1f)
                            onFractionChanged(fraction)
                        }
                    }
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                val fraction = (offset.x / size.width).coerceIn(0f, 1f)
                                onFractionChanged(fraction)
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val fraction = (change.position.x / size.width).coerceIn(0f, 1f)
                                onFractionChanged(fraction)
                            }
                        )
                    }
            ) {
                barWidth = size.width

                // 1. Dibujar fondo de gradiente
                drawRect(brush = gradientBrush)

                // 2. Dibujar cursor rectangular (como en el Advanced Color Selector)
                val cursorWidth = 8.dp.toPx()
                val cursorX = (valueFraction * (size.width - cursorWidth)).coerceIn(0f, size.width - cursorWidth)

                // Rectángulo exterior con borde blanco y centro transparente/invertido
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.8f),
                    topLeft = Offset(cursorX, 0f),
                    size = Size(cursorWidth, size.height),
                    cornerRadius = CornerRadius(2f, 2f)
                )
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(cursorX + 1f, 1f),
                    size = Size(cursorWidth - 2f, size.height - 2f),
                    style = Stroke(width = 1.5f),
                    cornerRadius = CornerRadius(2f, 2f)
                )
            }
        }

        // Valor numérico
        Text(
            text = displayValue,
            color = ElegantDarkText,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.width(42.dp)
        )
    }
}
