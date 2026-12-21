package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.CropRotate
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.model.Tool
import com.example.state.EditorState
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkMuted
import com.example.ui.theme.ElegantDarkOnPrimary
import com.example.ui.theme.ElegantDarkPrimary
import com.example.ui.theme.ElegantDarkRecordBg
import com.example.ui.theme.ElegantDarkSecondary
import com.example.ui.theme.ElegantDarkSurface
import com.example.ui.theme.ElegantDarkSurfaceContainer
import com.example.ui.theme.ElegantDarkText

/**
 * 🖌️ Procreate-style Studio Top Bar
 * Left: "Galería", Acciones (Llave inglesa), Ajustes (Varita), Selección (Lazo), Transformar
 * Center: Nombre de Obra + Deshacer / Rehacer
 * Right: Pincel, Dedo (Smudge), Borrador, Capas, Círculo de Color
 */
@Composable
fun StudioTopBar(editorState: EditorState) {
    val doc = editorState.document
    val isRecording = editorState.timelapseManager.config.isRecording
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameInput by remember(doc?.name) { mutableStateOf(doc?.name ?: "") }
    var showActionsMenu by remember { mutableStateOf(false) }
    val theme = editorState.appTheme

    if (showRenameDialog) {
        Dialog(onDismissRequest = { showRenameDialog = false }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = theme.surface,
                border = androidx.compose.foundation.BorderStroke(1.dp, theme.border),
                modifier = Modifier.padding(16.dp).fillMaxWidth().testTag("rename_document_dialog")
            ) {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("Renombrar Obra", color = theme.text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    OutlinedTextField(
                        value = renameInput,
                        onValueChange = { renameInput = it },
                        singleLine = true,
                        label = { Text("Nombre") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = theme.primary,
                            unfocusedBorderColor = theme.border,
                            focusedTextColor = theme.text,
                            unfocusedTextColor = theme.muted
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("rename_document_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { showRenameDialog = false }) {
                            Text("Cancelar", color = theme.muted)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        androidx.compose.material3.Button(
                            onClick = {
                                if (renameInput.isNotBlank()) {
                                    editorState.renameCurrentDocument(renameInput)
                                }
                                showRenameDialog = false
                            },
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = theme.primary),
                            modifier = Modifier.testTag("confirm_rename_btn")
                        ) {
                            Text("Guardar", color = if (theme.isLight) Color.White else Color(0xFF121214), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .border(1.dp, theme.border.copy(alpha = 0.5f)),
        color = theme.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // ==========================================
            // LEFT: Procreate Actions (Galería, Llave inglesa, Varita, Selección, Transformar)
            // ==========================================
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                // "Galería" Button (Procreate text style)
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .clickable { editorState.exitToGallery() }
                        .testTag("topbar_back_to_gallery_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = theme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Galería",
                            color = theme.text,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                    }
                }

                VerticalDivider(color = theme.border.copy(alpha = 0.6f), modifier = Modifier.height(18.dp).padding(horizontal = 2.dp))

                // 🔧 Acciones (Wrench / Actions dropdown)
                Box {
                    ProcreateTopBarToolIcon(
                        icon = Icons.Default.Build,
                        tooltip = "Acciones",
                        isActive = showActionsMenu,
                        theme = theme,
                        onClick = { showActionsMenu = true },
                        testTag = "topbar_actions_menu_btn"
                    )

                    DropdownMenu(
                        expanded = showActionsMenu,
                        onDismissRequest = { showActionsMenu = false },
                        modifier = Modifier
                            .background(theme.surface)
                            .border(1.dp, theme.border, RoundedCornerShape(10.dp))
                    ) {
                        DropdownMenuItem(
                            text = { Text("Nuevo Lienzo", color = theme.text, fontSize = 12.sp) },
                            onClick = {
                                showActionsMenu = false
                                editorState.showNewCanvasDialog = true
                            },
                            leadingIcon = { Icon(Icons.Default.Add, contentDescription = null, tint = theme.muted, modifier = Modifier.size(15.dp)) }
                        )
                        DropdownMenuItem(
                            text = { Text("Compartir / Exportar", color = theme.text, fontSize = 12.sp) },
                            onClick = {
                                showActionsMenu = false
                                editorState.showExportDialog = true
                            },
                            leadingIcon = { Icon(Icons.Default.Share, contentDescription = null, tint = theme.muted, modifier = Modifier.size(15.dp)) }
                        )
                        DropdownMenuItem(
                            text = { Text("Timelapse Video", color = theme.text, fontSize = 12.sp) },
                            onClick = {
                                showActionsMenu = false
                                editorState.panelManager.togglePanel("timelapse")
                            },
                            leadingIcon = { Icon(Icons.Default.Movie, contentDescription = null, tint = theme.muted, modifier = Modifier.size(15.dp)) }
                        )
                        DropdownMenuItem(
                            text = { Text("Voltear Lienzo (Espejo)", color = theme.text, fontSize = 12.sp) },
                            onClick = {
                                showActionsMenu = false
                                editorState.isFlippedHorizontally = !editorState.isFlippedHorizontally
                            },
                            leadingIcon = { Icon(Icons.Default.CropRotate, contentDescription = null, tint = theme.muted, modifier = Modifier.size(15.dp)) }
                        )
                        DropdownMenuItem(
                            text = { Text("Ajustar Lienzo a Pantalla", color = theme.text, fontSize = 12.sp) },
                            onClick = {
                                showActionsMenu = false
                                editorState.resetView()
                            },
                            leadingIcon = { Icon(Icons.Default.ZoomOutMap, contentDescription = null, tint = theme.muted, modifier = Modifier.size(15.dp)) }
                        )
                        HorizontalDivider(color = theme.border.copy(alpha = 0.5f))
                        DropdownMenuItem(
                            text = { Text("Preferencias del Estudio", color = theme.text, fontSize = 12.sp) },
                            onClick = {
                                showActionsMenu = false
                                editorState.showStudioSettingsDialog = true
                            },
                            leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null, tint = theme.muted, modifier = Modifier.size(15.dp)) }
                        )
                    }
                }

                // 🪄 Ajustes (Magic Wand / Adjustments)
                ProcreateTopBarToolIcon(
                    icon = Icons.Default.AutoFixHigh,
                    tooltip = "Ajustes de Color y Filtros",
                    isActive = editorState.panelManager.getPanel("adjustments")?.isVisible == true,
                    theme = theme,
                    onClick = { editorState.panelManager.togglePanel("adjustments") },
                    testTag = "topbar_adjustments_btn"
                )

                // ✂️ Selección (Lasso / Selection)
                val isSelectActive = editorState.selectedTool == Tool.SELECT || editorState.selectedTool == Tool.LASSO
                ProcreateTopBarToolIcon(
                    icon = Icons.Default.Gesture,
                    tooltip = "Selección",
                    isActive = isSelectActive,
                    theme = theme,
                    onClick = {
                        editorState.selectedTool = if (isSelectActive) Tool.BRUSH else Tool.SELECT
                    },
                    testTag = "topbar_selection_tool_btn"
                )

                // ↗️ Transformar (Transform / Move)
                val isTransformActive = editorState.selectedTool == Tool.TRANSFORM || editorState.selectedTool == Tool.MOVE
                ProcreateTopBarToolIcon(
                    icon = Icons.Default.OpenWith,
                    tooltip = "Transformar",
                    isActive = isTransformActive,
                    theme = theme,
                    onClick = {
                        editorState.selectedTool = if (isTransformActive) Tool.BRUSH else Tool.TRANSFORM
                    },
                    testTag = "topbar_transform_tool_btn"
                )
            }

            // ==========================================
            // CENTER: Document Title & Undo/Redo Controls
            // ==========================================
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Title clickable
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                            renameInput = doc?.name ?: ""
                            showRenameDialog = true
                        }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = doc?.name ?: "Sin Título",
                        color = theme.text,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        maxLines = 1
                    )
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = "Renombrar",
                        tint = theme.muted,
                        modifier = Modifier.size(11.dp)
                    )
                }

                // Undo
                IconButton(
                    onClick = { editorState.undo() },
                    enabled = editorState.canUndo,
                    modifier = Modifier.size(28.dp).clip(CircleShape).testTag("topbar_undo_btn")
                ) {
                    Icon(
                        Icons.Default.Undo,
                        contentDescription = "Deshacer",
                        tint = if (editorState.canUndo) theme.text else theme.border,
                        modifier = Modifier.size(16.dp)
                    )
                }

                // Redo
                IconButton(
                    onClick = { editorState.redo() },
                    enabled = editorState.canRedo,
                    modifier = Modifier.size(28.dp).clip(CircleShape).testTag("topbar_redo_btn")
                ) {
                    Icon(
                        Icons.Default.Redo,
                        contentDescription = "Rehacer",
                        tint = if (editorState.canRedo) theme.text else theme.border,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // ==========================================
            // RIGHT: Procreate Core 5 Tools (Pincel, Dedo, Borrador, Capas, Color)
            // ==========================================
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                // Timelapse REC Indicator (Discreet pill)
                if (isRecording) {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { editorState.panelManager.togglePanel("timelapse") }
                            .padding(end = 4.dp),
                        color = ElegantDarkRecordBg.copy(alpha = 0.15f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(ElegantDarkRecordBg)
                            )
                            Text("REC", color = ElegantDarkRecordBg, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // 🖌️ 1. Pincel (Paint Brush): If not brush, selects brush; if already brush, toggles brush panel!
                val isBrushTool = editorState.selectedTool == Tool.BRUSH
                val isBrushPanelOpen = editorState.panelManager.getPanel("brush")?.isVisible == true
                ProcreateTopBarToolIcon(
                    icon = Icons.Default.Brush,
                    tooltip = "Pincel",
                    isActive = isBrushTool || isBrushPanelOpen,
                    theme = theme,
                    onClick = {
                        if (!isBrushTool) {
                            editorState.selectedTool = Tool.BRUSH
                            editorState.activeBrush = editorState.activeBrush.copy(isEraser = false)
                        } else {
                            editorState.panelManager.togglePanel("brush")
                        }
                    },
                    testTag = "topbar_brush_tool_btn"
                )

                // 👆 2. Dedo / Difuminar (Smudge Tool)
                val isSmudgeActive = editorState.selectedTool == Tool.SMUDGE
                ProcreateTopBarToolIcon(
                    icon = Icons.Default.BlurOn,
                    tooltip = "Difuminar / Dedo",
                    isActive = isSmudgeActive,
                    theme = theme,
                    onClick = {
                        editorState.selectedTool = if (isSmudgeActive) Tool.BRUSH else Tool.SMUDGE
                    },
                    testTag = "topbar_smudge_tool_btn"
                )

                // 🧽 3. Borrador (Eraser Tool)
                val isEraserActive = editorState.selectedTool == Tool.ERASER || editorState.activeBrush.isEraser
                ProcreateTopBarToolIcon(
                    icon = Icons.Default.AutoFixHigh,
                    tooltip = "Borrador",
                    isActive = isEraserActive,
                    theme = theme,
                    onClick = {
                        if (isEraserActive) {
                            editorState.selectedTool = Tool.BRUSH
                            editorState.activeBrush = editorState.activeBrush.copy(isEraser = false)
                        } else {
                            editorState.selectedTool = Tool.ERASER
                            editorState.activeBrush = editorState.activeBrush.copy(isEraser = true)
                        }
                    },
                    testTag = "topbar_eraser_tool_btn"
                )

                // 📑 4. Capas (Layers Panel)
                val isLayersOpen = editorState.panelManager.getPanel("layers")?.isVisible == true
                ProcreateTopBarToolIcon(
                    icon = Icons.Default.Layers,
                    tooltip = "Capas",
                    isActive = isLayersOpen,
                    theme = theme,
                    badgeText = "${editorState.document?.layers?.size ?: 1}",
                    onClick = { editorState.panelManager.togglePanel("layers") },
                    testTag = "topbar_toggle_layers"
                )

                // 🎨 5. Color (Procreate Color Disc Swatch)
                val isColorOpen = editorState.panelManager.getPanel("color")?.isVisible == true
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (isColorOpen) theme.primary.copy(alpha = 0.2f) else Color.Transparent)
                        .clickable { editorState.panelManager.togglePanel("color") }
                        .testTag("topbar_toggle_color"),
                    contentAlignment = Alignment.Center
                ) {
                    // Outer ring + inner active color fill
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, if (isColorOpen) theme.primary else theme.border, CircleShape)
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(editorState.currentColor)
                    )
                }
            }
        }
    }
}

@Composable
private fun ProcreateTopBarToolIcon(
    icon: ImageVector,
    tooltip: String,
    isActive: Boolean,
    theme: com.example.model.AppThemeConfig,
    badgeText: String? = null,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (isActive) theme.primary.copy(alpha = 0.18f) else Color.Transparent)
            .clickable { onClick() }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = tooltip,
            tint = if (isActive) theme.primary else theme.muted,
            modifier = Modifier.size(18.dp)
        )

        if (badgeText != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(if (isActive) theme.primary else theme.surfaceContainer)
                    .padding(horizontal = 3.dp, vertical = 0.5.dp)
            ) {
                Text(
                    text = badgeText,
                    color = if (isActive && !theme.isLight) Color(0xFF121214) else theme.text,
                    fontSize = 7.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
