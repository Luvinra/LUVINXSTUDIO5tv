package com.example.ui.animation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.model.OnionSkinConfig
import com.example.state.EditorState

/**
 * 🧅 Advanced Onion Skin Configuration Dialog
 * Allows artists to customize tint colors for past (previous) and future (next) frames independently,
 * adjust frame depth (1-5 frames), initial opacity, and falloff.
 */
@Composable
fun OnionSkinDialog(
    editorState: EditorState,
    onDismiss: () -> Unit
) {
    val currentConfig = editorState.document?.animationSettings?.onionSkin ?: OnionSkinConfig()
    var enabled by remember { mutableStateOf(currentConfig.enabled) }
    var prevColor by remember { mutableStateOf(currentConfig.prevFrameColor) }
    var nextColor by remember { mutableStateOf(currentConfig.nextFrameColor) }
    var prevCount by remember { mutableFloatStateOf(currentConfig.prevFramesCount.toFloat()) }
    var nextCount by remember { mutableFloatStateOf(currentConfig.nextFramesCount.toFloat()) }
    var opacity by remember { mutableFloatStateOf(currentConfig.startOpacity) }
    var falloff by remember { mutableFloatStateOf(currentConfig.falloff) }

    val presetColors = listOf(
        Color(0xFFFF3366), // Coral Red / Pink
        Color(0xFFFF6D00), // Vivid Orange
        Color(0xFFFFD600), // Yellow
        Color(0xFF00E5FF), // Cyan
        Color(0xFF2979FF), // Vivid Blue
        Color(0xFF00E676), // Bright Green
        Color(0xFFD500F9), // Purple / Magenta
        Color(0xFF37474F)  // Slate Charcoal
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF181C26),
            tonalElevation = 8.dp,
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2E384D)),
            modifier = Modifier.fillMaxWidth().padding(8.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Title
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            tint = Color(0xFF00E5FF),
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Ajustes de Papel Cebolla",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Switch(
                        checked = enabled,
                        onCheckedChange = { enabled = it }
                    )
                }

                Divider(color = Color(0xFF2E384D))

                // 1. PREVIOUS FRAME COLOR (Past Frames)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Color Fotograma Anterior (Pasado)",
                            color = Color(0xFFCBD5E1),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(prevColor)
                                .border(1.dp, Color.White, CircleShape)
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        presetColors.forEach { col ->
                            val isSelected = prevColor == col
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(col)
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) Color.White else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable { prevColor = col },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Count slider
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Fotogramas anteriores: ${prevCount.toInt()}", color = Color(0xFF94A3B8), fontSize = 12.sp)
                    }
                    Slider(
                        value = prevCount,
                        onValueChange = { prevCount = it },
                        valueRange = 1f..5f,
                        steps = 3,
                        modifier = Modifier.height(24.dp)
                    )
                }

                // 2. NEXT FRAME COLOR (Future Frames)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Color Fotograma Siguiente (Futuro)",
                            color = Color(0xFFCBD5E1),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(nextColor)
                                .border(1.dp, Color.White, CircleShape)
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        presetColors.forEach { col ->
                            val isSelected = nextColor == col
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(col)
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) Color.White else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable { nextColor = col },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Count slider
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Fotogramas siguientes: ${nextCount.toInt()}", color = Color(0xFF94A3B8), fontSize = 12.sp)
                    }
                    Slider(
                        value = nextCount,
                        onValueChange = { nextCount = it },
                        valueRange = 1f..5f,
                        steps = 3,
                        modifier = Modifier.height(24.dp)
                    )
                }

                // 3. OPACITY & FALLOFF
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Opacidad base: ${(opacity * 100).toInt()}%", color = Color(0xFFCBD5E1), fontSize = 12.sp)
                        Text("Atenuación: ${(falloff * 100).toInt()}%", color = Color(0xFFCBD5E1), fontSize = 12.sp)
                    }
                    Slider(
                        value = opacity,
                        onValueChange = { opacity = it },
                        valueRange = 0.1f..0.9f,
                        modifier = Modifier.height(24.dp)
                    )
                }

                // Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancelar", color = Color(0xFF94A3B8))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val newConfig = OnionSkinConfig(
                                enabled = enabled,
                                prevFramesCount = prevCount.toInt(),
                                nextFramesCount = nextCount.toInt(),
                                prevFrameColor = prevColor,
                                nextFrameColor = nextColor,
                                startOpacity = opacity,
                                falloff = falloff
                            )
                            editorState.setOnionSkinConfig(newConfig)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2979FF))
                    ) {
                        Text("Aplicar", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
