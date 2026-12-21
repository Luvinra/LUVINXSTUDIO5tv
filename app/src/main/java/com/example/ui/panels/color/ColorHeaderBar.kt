package com.example.ui.panels.color

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.EyedropperSampleMode
import com.example.model.HsvColor
import com.example.model.Tool
import com.example.state.EditorState
import com.example.ui.theme.*

@Composable
fun ColorHeaderBar(
    editorState: EditorState,
    modifier: Modifier = Modifier
) {
    val isFav = editorState.favoriteColors.contains(editorState.currentColor)
    var showEyedropperMenu by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
    ) {
        // Top row: Primary/Secondary chips, Swap, Reset, Eyedropper, Favorite Star, and Hex Label
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Foreground & Background Color Dual Chips
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Primary Color Box
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(editorState.currentColor)
                        .border(2.dp, Color.White, RoundedCornerShape(8.dp))
                        .shadow(4.dp, RoundedCornerShape(8.dp))
                        .testTag("primary_color_chip")
                )

                // Swap Button
                IconButton(
                    onClick = { editorState.swapPrimarySecondaryColors() },
                    modifier = Modifier
                        .size(28.dp)
                        .testTag("swap_colors_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = "Intercambiar Primer Plano y Fondo",
                        tint = ElegantDarkText,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Secondary Color Box (Click to make it primary or edit)
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(editorState.secondaryColor)
                        .border(1.dp, ElegantDarkBorder, RoundedCornerShape(6.dp))
                        .clickable { editorState.swapColors() }
                        .testTag("secondary_color_chip")
                )

                // Reset to Default (Black/White) Button
                IconButton(
                    onClick = { editorState.resetToDefaultColors() },
                    modifier = Modifier
                        .size(28.dp)
                        .testTag("reset_default_colors_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.RestartAlt,
                        contentDescription = "Restablecer Colores (Negro/Blanco)",
                        tint = ElegantDarkMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Hex and Action tools (Eyedropper, Favorite Star)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Hex Pill Badge
                val hexStr = remember(editorState.currentColor) {
                    HsvColor.fromColor(editorState.currentColor).toHex(includeAlpha = editorState.currentColor.alpha < 0.99f)
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = ElegantDarkCard,
                    border = androidx.compose.foundation.BorderStroke(1.dp, ElegantDarkBorder),
                    modifier = Modifier.padding(end = 2.dp)
                ) {
                    Text(
                        text = hexStr,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        color = ElegantDarkText,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }

                // Eyedropper Button with mode menu
                Box {
                    FilledTonalIconButton(
                        onClick = {
                            editorState.previousToolBeforeEyedropper = editorState.selectedTool
                            editorState.selectTool(Tool.COLOR_PICKER)
                            editorState.triggerGestureFeedback("Cuentagotas: Toca el lienzo para tomar color")
                        },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = if (editorState.selectedTool == Tool.COLOR_PICKER) ElegantDarkPrimary else ElegantDarkCard,
                            contentColor = if (editorState.selectedTool == Tool.COLOR_PICKER) Color.Black else ElegantDarkText
                        ),
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("eyedropper_tool_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Colorize,
                            contentDescription = "Cuentagotas",
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    // Long click or dropdown for sampling mode
                    DropdownMenu(
                        expanded = showEyedropperMenu,
                        onDismissRequest = { showEyedropperMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Todas las capas visibles") },
                            leadingIcon = {
                                if (editorState.eyedropperSampleMode == EyedropperSampleMode.ALL_VISIBLE_LAYERS) {
                                    Icon(Icons.Default.Check, null)
                                }
                            },
                            onClick = {
                                editorState.eyedropperSampleMode = EyedropperSampleMode.ALL_VISIBLE_LAYERS
                                showEyedropperMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Capa activa únicamente") },
                            leadingIcon = {
                                if (editorState.eyedropperSampleMode == EyedropperSampleMode.CURRENT_LAYER) {
                                    Icon(Icons.Default.Check, null)
                                }
                            },
                            onClick = {
                                editorState.eyedropperSampleMode = EyedropperSampleMode.CURRENT_LAYER
                                showEyedropperMenu = false
                            }
                        )
                    }
                }

                // Toggle sample mode quick button
                IconButton(
                    onClick = {
                        editorState.eyedropperSampleMode = if (editorState.eyedropperSampleMode == EyedropperSampleMode.ALL_VISIBLE_LAYERS) {
                            EyedropperSampleMode.CURRENT_LAYER
                        } else {
                            EyedropperSampleMode.ALL_VISIBLE_LAYERS
                        }
                        editorState.triggerGestureFeedback("Muestreo: ${editorState.eyedropperSampleMode.label}")
                    },
                    modifier = Modifier.size(28.dp).testTag("toggle_eyedropper_mode_btn")
                ) {
                    Icon(
                        imageVector = if (editorState.eyedropperSampleMode == EyedropperSampleMode.ALL_VISIBLE_LAYERS) Icons.Default.Layers else Icons.Default.LayersClear,
                        contentDescription = "Modo de Muestreo",
                        tint = if (editorState.eyedropperSampleMode == EyedropperSampleMode.ALL_VISIBLE_LAYERS) ElegantDarkPrimary else ElegantDarkMuted,
                        modifier = Modifier.size(15.dp)
                    )
                }

                // Bookmark / Favorite Star Button
                IconButton(
                    onClick = { editorState.toggleFavoriteColor(editorState.currentColor) },
                    modifier = Modifier
                        .size(32.dp)
                        .testTag("toggle_favorite_color_btn")
                ) {
                    Icon(
                        imageVector = if (isFav) Icons.Default.Star else Icons.Outlined.StarOutline,
                        contentDescription = if (isFav) "Quitar de favoritos" else "Guardar en favoritos",
                        tint = if (isFav) Color(0xFFFFD700) else ElegantDarkMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Recent & Favorite Swatches Scrollable Quick Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Recientes",
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = ElegantDarkMuted,
                modifier = Modifier.padding(end = 6.dp)
            )

            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Add current color quick button
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(ElegantDarkCard)
                        .border(1.dp, ElegantDarkBorder, CircleShape)
                        .clickable { editorState.addColorToActivePalette(editorState.currentColor) }
                        .testTag("quick_add_color_swatch_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Añadir color",
                        tint = ElegantDarkPrimary,
                        modifier = Modifier.size(12.dp)
                    )
                }

                // Recent colors
                editorState.recentColors.take(12).forEach { color ->
                    val isSelected = color == editorState.currentColor
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) ElegantDarkPrimary else Color.White.copy(alpha = 0.2f),
                                shape = CircleShape
                            )
                            .clickable { editorState.selectColor(color) }
                    )
                }

                if (editorState.favoriteColors.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(16.dp)
                            .background(ElegantDarkBorder)
                    )
                    Spacer(modifier = Modifier.width(4.dp))

                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = Color(0xFFFFD700),
                        modifier = Modifier.size(12.dp)
                    )

                    editorState.favoriteColors.take(8).forEach { favColor ->
                        val isSelected = favColor == editorState.currentColor
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(favColor)
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) Color(0xFFFFD700) else Color.White.copy(alpha = 0.2f),
                                    shape = CircleShape
                                )
                                .clickable { editorState.selectColor(favColor) }
                        )
                    }
                }
            }
        }
    }
}
