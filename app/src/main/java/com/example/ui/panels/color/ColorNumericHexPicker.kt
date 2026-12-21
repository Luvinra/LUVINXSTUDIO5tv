package com.example.ui.panels.color

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.HsvColor
import com.example.model.RgbColor
import com.example.ui.theme.*
import kotlin.math.roundToInt

@Composable
fun ColorNumericHexPicker(
    hsvColor: HsvColor,
    onColorChanged: (HsvColor) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val rgb = remember(hsvColor) { hsvColor.toRgb() }

    var hexText by remember(hsvColor) {
        mutableStateOf(hsvColor.toHex(includeAlpha = hsvColor.alpha < 0.99f))
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. HEX Input Section with Copy / Paste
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
                Text(
                    text = "Código Hexadecimal (HEX)",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ElegantDarkPrimary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = hexText,
                        onValueChange = { input ->
                            hexText = input
                            val clean = input.trim()
                            if (clean.matches(Regex("^#?([0-9a-fA-F]{3}|[0-9a-fA-F]{6}|[0-9a-fA-F]{8})$"))) {
                                val parsed = HsvColor.fromHex(clean)
                                onColorChanged(parsed)
                            }
                        },
                        singleLine = true,
                        textStyle = LocalTextStyle.current.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = ElegantDarkText
                        ),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            autoCorrect = false,
                            keyboardType = KeyboardType.Ascii,
                            imeAction = ImeAction.Done
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hex_color_input_field"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElegantDarkPrimary,
                            unfocusedBorderColor = ElegantDarkBorder,
                            focusedContainerColor = ElegantDarkSurface,
                            unfocusedContainerColor = ElegantDarkSurface
                        )
                    )

                    // Copy Hex
                    IconButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val clip = ClipData.newPlainText("Color Hex", hexText)
                            clipboard?.setPrimaryClip(clip)
                        },
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("copy_hex_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copiar Hex",
                            tint = ElegantDarkPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    // Paste Hex
                    IconButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val pasteData = clipboard?.primaryClip?.getItemAt(0)?.text?.toString()
                            if (!pasteData.isNullOrBlank()) {
                                hexText = pasteData.trim()
                                val parsed = HsvColor.fromHex(pasteData)
                                onColorChanged(parsed)
                            }
                        },
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("paste_hex_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentPaste,
                            contentDescription = "Pegar Hex",
                            tint = ElegantDarkText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // 2. RGB Numeric Controls (Red, Green, Blue, Alpha)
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
                Text(
                    text = "Canales Numéricos RGB (0 - 255)",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ElegantDarkPrimary
                )

                RgbNumericRow(
                    label = "R (Rojo)",
                    value = rgb.red,
                    colorAccent = Color(0xFFEF5350),
                    onValueChange = { newVal ->
                        val newRgb = rgb.copy(red = newVal.coerceIn(0, 255))
                        onColorChanged(newRgb.toHsv())
                    }
                )

                RgbNumericRow(
                    label = "G (Verde)",
                    value = rgb.green,
                    colorAccent = Color(0xFF66BB6A),
                    onValueChange = { newVal ->
                        val newRgb = rgb.copy(green = newVal.coerceIn(0, 255))
                        onColorChanged(newRgb.toHsv())
                    }
                )

                RgbNumericRow(
                    label = "B (Azul)",
                    value = rgb.blue,
                    colorAccent = Color(0xFF42A5F5),
                    onValueChange = { newVal ->
                        val newRgb = rgb.copy(blue = newVal.coerceIn(0, 255))
                        onColorChanged(newRgb.toHsv())
                    }
                )

                RgbNumericRow(
                    label = "A (Alfa)",
                    value = (rgb.alpha * 255).roundToInt(),
                    colorAccent = Color(0xFFAB47BC),
                    onValueChange = { newVal ->
                        val a = (newVal.coerceIn(0, 255) / 255f)
                        onColorChanged(hsvColor.copy(alpha = a))
                    }
                )
            }
        }
    }
}

@Composable
fun RgbNumericRow(
    label: String,
    value: Int,
    colorAccent: Color,
    onValueChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.width(90.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(colorAccent)
            )
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = ElegantDarkText
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // -10 button
            FilledTonalButton(
                onClick = { onValueChange(value - 10) },
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                shape = RoundedCornerShape(4.dp),
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = ElegantDarkSurface),
                modifier = Modifier.height(28.dp)
            ) {
                Text("-10", fontSize = 10.sp, color = ElegantDarkMuted)
            }

            // -1 button
            FilledTonalButton(
                onClick = { onValueChange(value - 1) },
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                shape = RoundedCornerShape(4.dp),
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = ElegantDarkSurface),
                modifier = Modifier.height(28.dp)
            ) {
                Text("-1", fontSize = 10.sp, color = ElegantDarkMuted)
            }

            // Value Display Box
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = ElegantDarkSurface,
                border = androidx.compose.foundation.BorderStroke(1.dp, ElegantDarkBorder),
                modifier = Modifier.width(42.dp).height(28.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "$value",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = ElegantDarkText
                    )
                }
            }

            // +1 button
            FilledTonalButton(
                onClick = { onValueChange(value + 1) },
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                shape = RoundedCornerShape(4.dp),
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = ElegantDarkSurface),
                modifier = Modifier.height(28.dp)
            ) {
                Text("+1", fontSize = 10.sp, color = ElegantDarkPrimary)
            }

            // +10 button
            FilledTonalButton(
                onClick = { onValueChange(value + 10) },
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                shape = RoundedCornerShape(4.dp),
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = ElegantDarkSurface),
                modifier = Modifier.height(28.dp)
            ) {
                Text("+10", fontSize = 10.sp, color = ElegantDarkPrimary)
            }
        }
    }
}
