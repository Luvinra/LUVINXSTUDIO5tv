package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.SelectionMode
import com.example.model.Tool
import com.example.state.EditorState
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkPrimary
import com.example.ui.theme.ElegantDarkSurface

/**
 * ✂️ Barra de Accesos Rápidos y Modos de Selección / Lazo de Alta Precisión (Clip Studio & Photoshop Style).
 * Muestra tanto los modos booleanos no destructivos (Añadir, Restar, Intersectar, Reemplazar)
 * como los operadores de refinamiento (Suavizado, Expandir, Contraer, Invertir, Rellenar, Copiar).
 */
@Composable
fun BoxScope.SelectionQuickLauncherBar(
    editorState: EditorState,
    modifier: Modifier = Modifier
) {
    val isSelectionTool = editorState.selectedTool == Tool.LASSO || editorState.selectedTool == Tool.SELECT
    val isVisible = (editorState.isSelectionActive || isSelectionTool) &&
            editorState.transformSession == null &&
            editorState.selectedTool != Tool.FREE_TRANSFORM

    AnimatedVisibility(
        visible = isVisible,
        enter = fadeIn() + slideInVertically(initialOffsetY = { it / 2 }),
        exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 2 }),
        modifier = modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = 68.dp)
    ) {
        Surface(
            modifier = Modifier
                .shadow(16.dp, RoundedCornerShape(18.dp))
                .clip(RoundedCornerShape(18.dp))
                .border(1.dp, ElegantDarkBorder.copy(alpha = 0.85f), RoundedCornerShape(18.dp)),
            color = ElegantDarkSurface.copy(alpha = 0.95f)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // ROW 1: Selection Boolean Mode Selector (When Lasso/Select tool is active)
                if (isSelectionTool) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "MODO LAZO:",
                            color = ElegantDarkPrimary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(end = 4.dp)
                        )

                        SelectionMode.values().forEach { mode ->
                            val isSelected = editorState.currentSelectionMode == mode
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (isSelected) ElegantDarkPrimary.copy(alpha = 0.25f) else Color.Transparent,
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (isSelected) ElegantDarkPrimary else ElegantDarkBorder.copy(alpha = 0.4f)
                                ),
                                modifier = Modifier
                                    .clickable { editorState.currentSelectionMode = mode }
                                    .testTag("selection_mode_${mode.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = when (mode) {
                                            SelectionMode.REPLACE -> Icons.Default.CropFree
                                            SelectionMode.ADD -> Icons.Default.Add
                                            SelectionMode.SUBTRACT -> Icons.Default.Remove
                                            SelectionMode.INTERSECT -> Icons.Default.FilterFrames
                                        },
                                        contentDescription = mode.label,
                                        tint = if (isSelected) ElegantDarkPrimary else Color.White.copy(alpha = 0.7f),
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = mode.label,
                                        color = if (isSelected) ElegantDarkPrimary else Color.White.copy(alpha = 0.7f),
                                        fontSize = 10.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }

                    if (editorState.isSelectionActive) {
                        HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 2.dp))
                    }
                }

                // ROW 2: Active Selection Actions & Refinements
                if (editorState.isSelectionActive) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        // 1. Deseleccionar
                        IconButton(
                            onClick = { editorState.clearSelection() },
                            modifier = Modifier.size(32.dp).testTag("selection_clear_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Deseleccionar",
                                tint = Color(0xFFFF5252),
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        VerticalDivider(
                            color = ElegantDarkBorder.copy(alpha = 0.6f),
                            modifier = Modifier.height(16.dp).padding(horizontal = 2.dp)
                        )

                        // 2. Suavizado no destructivo (Anti-jitter spline)
                        IconButton(
                            onClick = { editorState.smoothCurrentSelection() },
                            modifier = Modifier.size(32.dp).testTag("selection_smooth_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Gesture,
                                contentDescription = "Suavizar Contorno",
                                tint = ElegantDarkPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        // 3. Expandir (+10px)
                        IconButton(
                            onClick = { editorState.expandSelection(10f) },
                            modifier = Modifier.size(32.dp).testTag("selection_expand_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ZoomOutMap,
                                contentDescription = "Expandir Selección +10px",
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        // 4. Contraer (-10px)
                        IconButton(
                            onClick = { editorState.contractSelection(10f) },
                            modifier = Modifier.size(32.dp).testTag("selection_contract_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ZoomInMap,
                                contentDescription = "Contraer Selección -10px",
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        // 5. Invertir Selección
                        IconButton(
                            onClick = { editorState.invertSelection() },
                            modifier = Modifier.size(32.dp).testTag("selection_invert_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.InvertColors,
                                contentDescription = "Invertir Selección",
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        VerticalDivider(
                            color = ElegantDarkBorder.copy(alpha = 0.6f),
                            modifier = Modifier.height(16.dp).padding(horizontal = 2.dp)
                        )

                        // 6. Rellenar Selección
                        IconButton(
                            onClick = { editorState.fillCurrentSelection() },
                            modifier = Modifier.size(32.dp).testTag("selection_fill_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.FormatColorFill,
                                contentDescription = "Rellenar con Color Activo",
                                tint = ElegantDarkPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        // 7. Borrar contenido de selección
                        IconButton(
                            onClick = { editorState.clearSelectionPixels() },
                            modifier = Modifier.size(32.dp).testTag("selection_delete_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Borrar Píxeles de Selección",
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        // 8. Copiar y Pegar a nueva capa
                        IconButton(
                            onClick = { editorState.copyPasteSelectionToNewLayer() },
                            modifier = Modifier.size(32.dp).testTag("selection_copy_paste_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Copiar y Pegar a Nueva Capa",
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        // 9. Escalar / Rotar / Transformar Selección
                        IconButton(
                            onClick = { editorState.startFreeTransform() },
                            modifier = Modifier.size(32.dp).testTag("selection_transform_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Transform,
                                contentDescription = "Transformación Libre",
                                tint = ElegantDarkPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
