package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.Tool
import com.example.state.EditorState
import com.example.ui.theme.PsTheme

/**
 * 1. Barra de menús superior estilo Photoshop (36-40 dp):
 * Logo LUVINX · Menús desplegables: Archivo, Editar, Imagen, Capa, Selección, Filtro, Vista
 * A la derecha: Deshacer, Rehacer, Compartir/Exportar, Ajustes.
 */
@Composable
fun PsTopMenuBar(
    editorState: EditorState,
    modifier: Modifier = Modifier
) {
    var activeMenu by remember { mutableStateOf<String?>(null) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(PsTheme.topMenuBarHeight)
            .border(width = 1.dp, color = PsTheme.border),
        color = PsTheme.barBg
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left: Logo + Desktop Dropdown Menus
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                // Logo LUVINX Studio Badge
                Box(
                    modifier = Modifier
                        .clip(PsTheme.shapeCornerSm)
                        .background(PsTheme.accent)
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                        .clickable { editorState.showProjectsGallery = true }
                        .testTag("ps_menu_logo"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Ps",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Menú Archivo
                MenuTextButton(
                    title = stringResource(R.string.menu_file),
                    isOpen = activeMenu == "file",
                    onClick = { activeMenu = if (activeMenu == "file") null else "file" },
                    testTag = "ps_menu_file"
                ) {
                    DropdownMenuItem(
                        text = { MenuItemRow(stringResource(R.string.action_new), "Ctrl+N") },
                        onClick = {
                            activeMenu = null
                            editorState.showNewCanvasDialog = true
                        }
                    )
                    DropdownMenuItem(
                        text = { MenuItemRow(stringResource(R.string.action_open), "Ctrl+O") },
                        onClick = {
                            activeMenu = null
                            editorState.showProjectsGallery = true
                        }
                    )
                    HorizontalDivider(color = PsTheme.border)
                    DropdownMenuItem(
                        text = { MenuItemRow(stringResource(R.string.action_save), "Ctrl+S") },
                        onClick = {
                            activeMenu = null
                            editorState.saveCurrentProject(showToast = true)
                        }
                    )
                    DropdownMenuItem(
                        text = { MenuItemRow(stringResource(R.string.action_export), "Ctrl+Shift+E") },
                        onClick = {
                            activeMenu = null
                            editorState.showExportDialog = true
                        }
                    )
                    DropdownMenuItem(
                        text = { MenuItemRow(stringResource(R.string.action_gallery), "") },
                        onClick = {
                            activeMenu = null
                            editorState.showProjectsGallery = true
                        }
                    )
                }

                // Menú Editar
                MenuTextButton(
                    title = stringResource(R.string.menu_edit),
                    isOpen = activeMenu == "edit",
                    onClick = { activeMenu = if (activeMenu == "edit") null else "edit" },
                    testTag = "ps_menu_edit"
                ) {
                    DropdownMenuItem(
                        text = { MenuItemRow(stringResource(R.string.action_undo), "Ctrl+Z") },
                        enabled = editorState.canUndo,
                        onClick = {
                            activeMenu = null
                            editorState.undo()
                        }
                    )
                    DropdownMenuItem(
                        text = { MenuItemRow(stringResource(R.string.action_redo), "Ctrl+Shift+Z") },
                        enabled = editorState.canRedo,
                        onClick = {
                            activeMenu = null
                            editorState.redo()
                        }
                    )
                    HorizontalDivider(color = PsTheme.border)
                    DropdownMenuItem(
                        text = { MenuItemRow(stringResource(R.string.action_free_transform), "Ctrl+T") },
                        onClick = {
                            activeMenu = null
                            editorState.selectTool(Tool.TRANSFORM)
                        }
                    )
                    // Relleno generativo (IA) - Deshabilitado "Próximamente"
                    DropdownMenuItem(
                        text = {
                            MenuItemRow(
                                title = stringResource(R.string.action_generative_fill),
                                shortcut = "",
                                isComingSoon = true
                            )
                        },
                        enabled = false,
                        onClick = { /* Próximamente */ }
                    )
                    HorizontalDivider(color = PsTheme.border)
                    DropdownMenuItem(
                        text = { MenuItemRow(stringResource(R.string.action_preferences), "") },
                        onClick = {
                            activeMenu = null
                            editorState.showStudioSettingsDialog = true
                        }
                    )
                }

                // Menú Imagen
                MenuTextButton(
                    title = stringResource(R.string.menu_image),
                    isOpen = activeMenu == "image",
                    onClick = { activeMenu = if (activeMenu == "image") null else "image" },
                    testTag = "ps_menu_image"
                ) {
                    DropdownMenuItem(
                        text = { MenuItemRow(stringResource(R.string.action_adjustments), "▸") },
                        onClick = {
                            activeMenu = null
                            editorState.panelManager.setPanelVisibility("adjustments", true)
                        }
                    )
                    HorizontalDivider(color = PsTheme.border)
                    DropdownMenuItem(
                        text = { MenuItemRow(stringResource(R.string.action_flip_horizontal), "") },
                        onClick = {
                            activeMenu = null
                            editorState.isFlippedHorizontally = !editorState.isFlippedHorizontally
                        }
                    )
                    DropdownMenuItem(
                        text = { MenuItemRow(stringResource(R.string.action_flip_vertical), "") },
                        onClick = {
                            activeMenu = null
                            editorState.isFlippedVertically = !editorState.isFlippedVertically
                        }
                    )
                    DropdownMenuItem(
                        text = { MenuItemRow(stringResource(R.string.action_rotate_90_cw), "") },
                        onClick = {
                            activeMenu = null
                            editorState.canvasRotation = (editorState.canvasRotation + 90f) % 360f
                        }
                    )
                    DropdownMenuItem(
                        text = { MenuItemRow(stringResource(R.string.action_rotate_90_ccw), "") },
                        onClick = {
                            activeMenu = null
                            editorState.canvasRotation = (editorState.canvasRotation - 90f + 360f) % 360f
                        }
                    )
                }

                // Menú Capa
                MenuTextButton(
                    title = stringResource(R.string.menu_layer),
                    isOpen = activeMenu == "layer",
                    onClick = { activeMenu = if (activeMenu == "layer") null else "layer" },
                    testTag = "ps_menu_layer"
                ) {
                    DropdownMenuItem(
                        text = { MenuItemRow(stringResource(R.string.action_new_layer), "Ctrl+Shift+N") },
                        onClick = {
                            activeMenu = null
                            editorState.addLayer()
                        }
                    )
                    DropdownMenuItem(
                        text = { MenuItemRow(stringResource(R.string.action_new_folder), "") },
                        onClick = {
                            activeMenu = null
                            editorState.createFolder()
                        }
                    )
                    DropdownMenuItem(
                        text = { MenuItemRow(stringResource(R.string.action_duplicate_layer), "Ctrl+J") },
                        onClick = {
                            activeMenu = null
                            editorState.document?.activeLayerId?.let { editorState.duplicateLayer(it) }
                        }
                    )
                    DropdownMenuItem(
                        text = { MenuItemRow(stringResource(R.string.action_delete_layer), "") },
                        onClick = {
                            activeMenu = null
                            editorState.document?.activeLayerId?.let { editorState.deleteLayer(it) }
                        }
                    )
                    HorizontalDivider(color = PsTheme.border)
                    DropdownMenuItem(
                        text = { MenuItemRow(stringResource(R.string.action_add_mask), "") },
                        onClick = {
                            activeMenu = null
                            editorState.document?.activeLayerId?.let { editorState.addLayerMask(it) }
                        }
                    )
                    DropdownMenuItem(
                        text = { MenuItemRow(stringResource(R.string.action_merge_down), "Ctrl+E") },
                        onClick = {
                            activeMenu = null
                            editorState.document?.activeLayerId?.let { editorState.mergeDownLayer(it) }
                        }
                    )
                }

                // Menú Selección
                MenuTextButton(
                    title = stringResource(R.string.menu_select),
                    isOpen = activeMenu == "select",
                    onClick = { activeMenu = if (activeMenu == "select") null else "select" },
                    testTag = "ps_menu_select"
                ) {
                    DropdownMenuItem(
                        text = { MenuItemRow(stringResource(R.string.action_select_all), "Ctrl+A") },
                        onClick = {
                            activeMenu = null
                            editorState.document?.settings?.let { s ->
                                editorState.selectionData = com.example.model.SelectionData(
                                    points = listOf(
                                        com.example.model.PointF(0f, 0f),
                                        com.example.model.PointF(s.width.toFloat(), 0f),
                                        com.example.model.PointF(s.width.toFloat(), s.height.toFloat()),
                                        com.example.model.PointF(0f, s.height.toFloat())
                                    ),
                                    isActive = true
                                )
                            }
                        }
                    )
                    DropdownMenuItem(
                        text = { MenuItemRow(stringResource(R.string.action_deselect), "Ctrl+D") },
                        enabled = editorState.isSelectionActive,
                        onClick = {
                            activeMenu = null
                            editorState.clearSelection()
                        }
                    )
                    DropdownMenuItem(
                        text = { MenuItemRow(stringResource(R.string.action_invert_selection), "Ctrl+Shift+I") },
                        enabled = editorState.isSelectionActive,
                        onClick = {
                            activeMenu = null
                            editorState.invertSelection()
                        }
                    )
                }

                // Menú Filtro
                MenuTextButton(
                    title = stringResource(R.string.menu_filter),
                    isOpen = activeMenu == "filter",
                    onClick = { activeMenu = if (activeMenu == "filter") null else "filter" },
                    testTag = "ps_menu_filter"
                ) {
                    DropdownMenuItem(
                        text = { MenuItemRow(stringResource(R.string.action_gaussian_blur), "") },
                        onClick = {
                            activeMenu = null
                            editorState.panelManager.setPanelVisibility("adjustments", true)
                        }
                    )
                    DropdownMenuItem(
                        text = { MenuItemRow(stringResource(R.string.action_screentones), "") },
                        onClick = {
                            activeMenu = null
                            editorState.showMangaToneDialog = true
                        }
                    )
                    DropdownMenuItem(
                        text = { MenuItemRow(stringResource(R.string.action_manga_frames), "") },
                        onClick = {
                            activeMenu = null
                            editorState.panelManager.setPanelVisibility("manga_comic", true)
                        }
                    )
                }

                // Menú Vista
                MenuTextButton(
                    title = stringResource(R.string.menu_view),
                    isOpen = activeMenu == "view",
                    onClick = { activeMenu = if (activeMenu == "view") null else "view" },
                    testTag = "ps_menu_view"
                ) {
                    DropdownMenuItem(
                        text = { MenuItemRow(stringResource(R.string.action_fit_screen), "Ctrl+0") },
                        onClick = {
                            activeMenu = null
                            editorState.zoom = 1f
                            editorState.panOffset = androidx.compose.ui.geometry.Offset.Zero
                        }
                    )
                    DropdownMenuItem(
                        text = { MenuItemRow(stringResource(R.string.action_actual_pixels), "Ctrl+1") },
                        onClick = {
                            activeMenu = null
                            editorState.zoom = 1f
                        }
                    )
                    DropdownMenuItem(
                        text = { MenuItemRow(stringResource(R.string.action_reset_rotation), "") },
                        onClick = {
                            activeMenu = null
                            editorState.canvasRotation = 0f
                        }
                    )
                    HorizontalDivider(color = PsTheme.border)
                    DropdownMenuItem(
                        text = { MenuItemRow(stringResource(R.string.action_focus_mode), "Tab") },
                        onClick = {
                            activeMenu = null
                            editorState.isFocusMode = !editorState.isFocusMode
                        }
                    )
                    HorizontalDivider(color = PsTheme.border)
                    DropdownMenuItem(
                        text = { MenuItemRow(stringResource(R.string.switch_to_studio_1_0), "") },
                        onClick = {
                            activeMenu = null
                            editorState.toggleStudio10Design()
                        }
                    )
                }
            }

            // Right side: Studio 1.0 Switcher + Quick Action Buttons (Undo, Redo, Share, Settings)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                // Quick Switch to Studio 1.0 Design
                Surface(
                    modifier = Modifier
                        .clip(PsTheme.shapeCornerSm)
                        .clickable { editorState.toggleStudio10Design() }
                        .border(1.dp, PsTheme.accent.copy(alpha = 0.6f), PsTheme.shapeCornerSm)
                        .testTag("ps_switch_studio10_btn"),
                    color = PsTheme.accent.copy(alpha = 0.14f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SwapHoriz,
                            contentDescription = stringResource(R.string.switch_to_studio_1_0),
                            tint = PsTheme.accent,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = stringResource(R.string.design_studio_1_0),
                            color = PsTheme.text,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.width(4.dp))

                // Deshacer
                IconButton(
                    onClick = { editorState.undo() },
                    enabled = editorState.canUndo,
                    modifier = Modifier.size(34.dp).testTag("ps_btn_undo")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Undo,
                        contentDescription = stringResource(R.string.action_undo),
                        tint = if (editorState.canUndo) PsTheme.text else PsTheme.disabled,
                        modifier = Modifier.size(PsTheme.iconSize)
                    )
                }

                // Rehacer
                IconButton(
                    onClick = { editorState.redo() },
                    enabled = editorState.canRedo,
                    modifier = Modifier.size(34.dp).testTag("ps_btn_redo")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Redo,
                        contentDescription = stringResource(R.string.action_redo),
                        tint = if (editorState.canRedo) PsTheme.text else PsTheme.disabled,
                        modifier = Modifier.size(PsTheme.iconSize)
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                // Exportar / Compartir
                IconButton(
                    onClick = { editorState.showExportDialog = true },
                    modifier = Modifier.size(34.dp).testTag("ps_btn_export")
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = stringResource(R.string.action_export),
                        tint = PsTheme.text,
                        modifier = Modifier.size(PsTheme.iconSize)
                    )
                }

                // Ajustes
                IconButton(
                    onClick = { editorState.showStudioSettingsDialog = true },
                    modifier = Modifier.size(34.dp).testTag("ps_btn_settings")
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = stringResource(R.string.action_preferences),
                        tint = PsTheme.text,
                        modifier = Modifier.size(PsTheme.iconSize)
                    )
                }
            }
        }
    }
}

@Composable
private fun MenuTextButton(
    title: String,
    isOpen: Boolean,
    onClick: () -> Unit,
    testTag: String,
    content: @Composable () -> Unit
) {
    Box {
        Surface(
            modifier = Modifier
                .clip(PsTheme.shapeCornerSm)
                .clickable(onClick = onClick)
                .testTag(testTag),
            color = if (isOpen) PsTheme.surfaceHighlight else Color.Transparent
        ) {
            Text(
                text = title,
                color = if (isOpen) PsTheme.accent else PsTheme.text,
                fontSize = PsTheme.fontRegular,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
            )
        }

        DropdownMenu(
            expanded = isOpen,
            onDismissRequest = onClick,
            modifier = Modifier
                .background(PsTheme.panelBg)
                .border(1.dp, PsTheme.border)
        ) {
            content()
        }
    }
}

@Composable
private fun MenuItemRow(
    title: String,
    shortcut: String,
    isComingSoon: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = title,
                color = if (isComingSoon) PsTheme.disabled else PsTheme.text,
                fontSize = PsTheme.fontRegular
            )
            if (isComingSoon) {
                Surface(
                    color = PsTheme.surfacePressed,
                    shape = RoundedCornerShape(2.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, PsTheme.border)
                ) {
                    Text(
                        text = stringResource(R.string.coming_soon),
                        color = PsTheme.accent,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
        }
        if (shortcut.isNotEmpty()) {
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                text = shortcut,
                color = PsTheme.textSecondary,
                fontSize = PsTheme.fontCompact
            )
        }
    }
}
