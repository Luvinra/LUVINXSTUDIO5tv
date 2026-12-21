package com.example.ui.studio10

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.BlendMode
import com.example.model.FillMode
import com.example.model.ProjectType
import com.example.model.SelectionMode
import com.example.model.Tool
import com.example.perspective.PerspMode
import com.example.state.EditorState
import com.example.ui.theme.Studio10Theme
import kotlin.math.roundToInt

/**
 * STUDIO 1.0 — Barra Superior Flotante de Comandos para Tableta Horizontal.
 * Divide los controles en 3 islas flotantes ergonómicas:
 * 1. Izquierda: Marca Studio 1.0, Galería/Guardar/Nuevo y Selector directo Dibujo ⇄ Animación.
 * 2. Centro: Cápsula contextual en vivo (pincel, selección, transformación, forma, texto o perspectiva).
 * 3. Derecha: Cambio rápido a Diseño Clásico, Deshacer/Rehacer, Voltear Lienzo, Enfoque, Exportar y Ajustes.
 */
@Composable
fun Studio10TopDeck(
    editorState: EditorState,
    modifier: Modifier = Modifier
) {
    val doc = editorState.document
    val isAnimation = doc?.projectType == ProjectType.ANIMATION
    val accentColor by animateColorAsState(
        targetValue = if (isAnimation) Studio10Theme.animAccent else Studio10Theme.drawAccent,
        label = "studio10_mode_accent"
    )
    val zoomPct = (editorState.zoom * 100).roundToInt()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        when {
            maxWidth >= 920.dp -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Studio10IdentityIsland(editorState = editorState, isAnimation = isAnimation, accentColor = accentColor)
                    Studio10ContextIsland(
                        editorState = editorState,
                        accentColor = accentColor,
                        modifier = Modifier.weight(1f)
                    )
                    Studio10ActionsIsland(
                        editorState = editorState,
                        isAnimation = isAnimation,
                        accentColor = accentColor,
                        zoomPct = zoomPct
                    )
                }
            }
            maxWidth >= 680.dp -> {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Studio10IdentityIsland(editorState = editorState, isAnimation = isAnimation, accentColor = accentColor)
                        Studio10ActionsIsland(
                            editorState = editorState,
                            isAnimation = isAnimation,
                            accentColor = accentColor,
                            zoomPct = zoomPct
                        )
                    }
                    Studio10ContextIsland(
                        editorState = editorState,
                        accentColor = accentColor,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            else -> {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Studio10IdentityIsland(editorState = editorState, isAnimation = isAnimation, accentColor = accentColor)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Studio10ActionsIsland(
                            editorState = editorState,
                            isAnimation = isAnimation,
                            accentColor = accentColor,
                            zoomPct = zoomPct
                        )
                    }
                    Studio10ContextIsland(
                        editorState = editorState,
                        accentColor = accentColor,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun Studio10IdentityIsland(
    editorState: EditorState,
    isAnimation: Boolean,
    accentColor: Color
) {
    val doc = editorState.document
    Surface(
        modifier = Modifier
            .height(Studio10Theme.topDeckHeight)
            .border(1.dp, Studio10Theme.border, Studio10Theme.deckCorner),
        shape = Studio10Theme.deckCorner,
        color = Studio10Theme.deckSurface
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(Studio10Theme.cardCorner)
                    .background(
                        Brush.linearGradient(
                            listOf(accentColor, Studio10Theme.drawAccentDeep)
                        )
                    )
                    .clickable { editorState.showProjectsGallery = true }
                    .padding(horizontal = 9.dp, vertical = 5.dp)
                    .testTag("studio10_logo_gallery_btn"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = "Galería",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "1.0",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.clickable { editorState.showProjectsGallery = true }
            ) {
                if (editorState.isDirty || editorState.canUndo) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                }
                Text(
                    text = doc?.name ?: "Sin título",
                    color = Studio10Theme.textPrimary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(86.dp)
                )
            }

            TopDeckIconButton(
                icon = Icons.Rounded.Save,
                description = stringResource(R.string.action_save),
                tint = Studio10Theme.textSecondary,
                onClick = { editorState.saveCurrentProject(showToast = true) },
                testTag = "studio10_btn_save"
            )
            TopDeckIconButton(
                icon = Icons.Rounded.Add,
                description = stringResource(R.string.action_new),
                tint = Studio10Theme.textSecondary,
                onClick = { editorState.showNewCanvasDialog = true },
                testTag = "studio10_btn_new"
            )

            Surface(
                shape = Studio10Theme.pillCorner,
                color = Studio10Theme.cardSurface,
                border = androidx.compose.foundation.BorderStroke(1.dp, Studio10Theme.border)
            ) {
                Row(
                    modifier = Modifier.padding(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    ModeChip(
                        label = stringResource(R.string.mode_drawing),
                        icon = Icons.Rounded.Brush,
                        selected = !isAnimation,
                        activeColor = Studio10Theme.drawAccent,
                        onClick = { editorState.switchDocumentToDrawingOrAnimation(false) },
                        testTag = "studio10_mode_drawing"
                    )
                    ModeChip(
                        label = stringResource(R.string.mode_animation),
                        icon = Icons.Rounded.Movie,
                        selected = isAnimation,
                        activeColor = Studio10Theme.animAccent,
                        onClick = { editorState.switchDocumentToDrawingOrAnimation(true) },
                        testTag = "studio10_mode_animation"
                    )
                }
            }
        }
    }
}

@Composable
private fun Studio10ContextIsland(
    editorState: EditorState,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(Studio10Theme.topDeckHeight)
            .border(1.dp, Studio10Theme.border, Studio10Theme.deckCorner),
        shape = Studio10Theme.deckCorner,
        color = Studio10Theme.deckSurface
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 10.dp)
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Studio10ContextualStrip(editorState = editorState, accentColor = accentColor)
        }
    }
}

@Composable
private fun Studio10ActionsIsland(
    editorState: EditorState,
    isAnimation: Boolean,
    accentColor: Color,
    zoomPct: Int
) {
    Surface(
        modifier = Modifier
            .height(Studio10Theme.topDeckHeight)
            .border(1.dp, Studio10Theme.border, Studio10Theme.deckCorner),
        shape = Studio10Theme.deckCorner,
        color = Studio10Theme.deckSurface
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Surface(
                modifier = Modifier
                    .clip(Studio10Theme.pillCorner)
                    .clickable { editorState.toggleStudio10Design() }
                    .border(1.dp, accentColor.copy(alpha = 0.55f), Studio10Theme.pillCorner)
                    .testTag("studio10_switch_classic_btn"),
                color = accentColor.copy(alpha = 0.14f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = stringResource(R.string.switch_to_classic),
                        tint = accentColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Clásico",
                        color = Studio10Theme.textPrimary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            TopDeckIconButton(
                icon = Icons.AutoMirrored.Rounded.Undo,
                description = stringResource(R.string.action_undo),
                tint = if (editorState.canUndo) Studio10Theme.textPrimary else Studio10Theme.textMuted,
                enabled = editorState.canUndo,
                onClick = { editorState.undo() },
                testTag = "studio10_btn_undo"
            )
            TopDeckIconButton(
                icon = Icons.AutoMirrored.Rounded.Redo,
                description = stringResource(R.string.action_redo),
                tint = if (editorState.canRedo) Studio10Theme.textPrimary else Studio10Theme.textMuted,
                enabled = editorState.canRedo,
                onClick = { editorState.redo() },
                testTag = "studio10_btn_redo"
            )
            TopDeckIconButton(
                icon = Icons.Rounded.Flip,
                description = stringResource(R.string.studio10_flip_canvas),
                tint = if (editorState.isFlippedHorizontally) accentColor else Studio10Theme.textSecondary,
                onClick = { editorState.isFlippedHorizontally = !editorState.isFlippedHorizontally },
                testTag = "studio10_btn_flip"
            )

            Surface(
                modifier = Modifier
                    .clip(Studio10Theme.pillCorner)
                    .clickable { editorState.resetView() }
                    .testTag("studio10_btn_zoom_reset"),
                color = Studio10Theme.cardSurface
            ) {
                Text(
                    text = "$zoomPct%",
                    color = Studio10Theme.textPrimary,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            TopDeckIconButton(
                icon = Icons.Rounded.Fullscreen,
                description = stringResource(R.string.action_focus_mode),
                tint = Studio10Theme.textSecondary,
                onClick = { editorState.isFocusMode = true },
                testTag = "studio10_btn_focus"
            )
            TopDeckIconButton(
                icon = if (isAnimation) Icons.Rounded.Movie else Icons.Rounded.IosShare,
                description = stringResource(R.string.action_export),
                tint = if (isAnimation) Studio10Theme.animAccent else accentColor,
                onClick = {
                    if (isAnimation) editorState.showAnimationExportDialog = true
                    else editorState.showExportDialog = true
                },
                testTag = "studio10_btn_export"
            )
            TopDeckIconButton(
                icon = Icons.Rounded.Settings,
                description = stringResource(R.string.action_preferences),
                tint = Studio10Theme.textSecondary,
                onClick = { editorState.showStudioSettingsDialog = true },
                testTag = "studio10_btn_settings"
            )
        }
    }
}

@Composable
private fun ModeChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        modifier = Modifier
            .clip(Studio10Theme.pillCorner)
            .clickable(onClick = onClick)
            .testTag(testTag),
        color = if (selected) activeColor else Color.Transparent,
        shape = Studio10Theme.pillCorner
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) Color.White else Studio10Theme.textSecondary,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                color = if (selected) Color.White else Studio10Theme.textSecondary,
                fontSize = 10.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}

@Composable
private fun TopDeckIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    tint: Color,
    enabled: Boolean = true,
    onClick: () -> Unit,
    testTag: String
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .size(34.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun Studio10ContextualStrip(
    editorState: EditorState,
    accentColor: Color
) {
    when (editorState.selectedTool) {
        Tool.BRUSH, Tool.PENCIL, Tool.ERASER, Tool.SMUDGE, Tool.CLONE -> {
            val brush = editorState.activeBrush
            val previewDiameter = (brush.size / 14f).coerceIn(6f, 22f).dp
            var showBlendMenu by remember { mutableStateOf(false) }

            // Live brush preview badge + name -> opens Brush Editor
            Surface(
                modifier = Modifier
                    .clip(Studio10Theme.pillCorner)
                    .clickable { editorState.showBrushEditorDialog = true }
                    .border(1.dp, Studio10Theme.border, Studio10Theme.pillCorner)
                    .testTag("studio10_active_brush_pill"),
                color = Studio10Theme.cardSurface
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Studio10Theme.stageBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(previewDiameter)
                                .clip(CircleShape)
                                .background(
                                    if (editorState.selectedTool == Tool.ERASER) Studio10Theme.textSecondary
                                    else editorState.currentColor
                                )
                        )
                    }
                    Text(
                        text = brush.name,
                        color = Studio10Theme.textPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Editar Pincel",
                        tint = accentColor,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }

            // 4-State Edge Selector (Dura / Regular / Suave / Difu)
            com.example.ui.components.BrushEdgeModeSelector(
                selectedMode = brush.edgeMode,
                onSelectMode = { editorState.setBrushEdgeMode(it) },
                accentColor = accentColor,
                containerColor = Studio10Theme.cardSurface,
                borderColor = Studio10Theme.border,
                textColor = Studio10Theme.textPrimary,
                mutedTextColor = Studio10Theme.textSecondary,
                showLabel = false,
                compact = true
            )

            // Metrics chips (Size, Opacity, Flow, Stabilization)
            ContextMetricChip(
                label = "Tam",
                value = "${brush.size.roundToInt()}px",
                accent = accentColor,
                onClick = { editorState.studio10InspectorTab = "brushes"; editorState.studio10InspectorCollapsed = false }
            )
            ContextMetricChip(
                label = "Opac",
                value = "${(brush.opacity * 100).roundToInt()}%",
                accent = accentColor,
                onClick = { editorState.studio10ShowSliders = !editorState.studio10ShowSliders }
            )
            ContextMetricChip(
                label = "Flujo",
                value = "${(brush.flow * 100).roundToInt()}%",
                accent = accentColor,
                onClick = {
                    val next = if (brush.flow >= 0.95f) 0.5f else if (brush.flow >= 0.45f) 0.25f else 1f
                    editorState.activeBrush = brush.copy(flow = next)
                }
            )
            ContextMetricChip(
                label = "Estab",
                value = "${(brush.smoothing * 100).roundToInt()}%",
                accent = accentColor,
                onClick = {
                    val next = when {
                        brush.smoothing < 0.2f -> 0.4f
                        brush.smoothing < 0.6f -> 0.75f
                        else -> 0.1f
                    }
                    editorState.activeBrush = brush.copy(smoothing = next)
                }
            )

            // Blend Mode Selector Chip
            Box {
                Surface(
                    modifier = Modifier
                        .clip(Studio10Theme.pillCorner)
                        .clickable { showBlendMenu = true }
                        .border(1.dp, Studio10Theme.border, Studio10Theme.pillCorner),
                    color = Studio10Theme.cardSurface
                ) {
                    Text(
                        text = "Fusión: ${brush.brushBlendMode.label}",
                        color = Studio10Theme.textSecondary,
                        fontSize = 10.5.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                DropdownMenu(
                    expanded = showBlendMenu,
                    onDismissRequest = { showBlendMenu = false },
                    modifier = Modifier.background(Studio10Theme.cardSurface)
                ) {
                    listOf(
                        BlendMode.NORMAL,
                        BlendMode.MULTIPLY,
                        BlendMode.SCREEN,
                        BlendMode.OVERLAY,
                        BlendMode.ADD,
                        BlendMode.SOFT_LIGHT
                    ).forEach { mode ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = mode.label,
                                    color = if (brush.brushBlendMode == mode) accentColor else Studio10Theme.textPrimary,
                                    fontSize = 12.sp
                                )
                            },
                            onClick = {
                                editorState.activeBrush = brush.copy(brushBlendMode = mode)
                                showBlendMenu = false
                            }
                        )
                    }
                }
            }
        }

        Tool.SELECT, Tool.LASSO, Tool.MAGIC_WAND -> {
            Text(
                text = "Selección:",
                color = Studio10Theme.textSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
            SelectionMode.entries.forEach { mode ->
                val isSel = editorState.currentSelectionMode == mode
                Surface(
                    modifier = Modifier
                        .clip(Studio10Theme.pillCorner)
                        .clickable { editorState.setSelectionMode(mode) },
                    color = if (isSel) accentColor else Studio10Theme.cardSurface
                ) {
                    Text(
                        text = mode.shortLabel,
                        color = if (isSel) Color.White else Studio10Theme.textSecondary,
                        fontSize = 10.5.sp,
                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
            if (editorState.isSelectionActive) {
                Surface(
                    modifier = Modifier
                        .clip(Studio10Theme.pillCorner)
                        .clickable { editorState.invertSelection() },
                    color = Studio10Theme.pillSurface
                ) {
                    Text(
                        text = "Invertir",
                        color = Studio10Theme.textPrimary,
                        fontSize = 10.5.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    modifier = Modifier
                        .clip(Studio10Theme.pillCorner)
                        .clickable { editorState.clearSelection() },
                    color = Studio10Theme.dangerAccent.copy(alpha = 0.2f)
                ) {
                    Text(
                        text = "Deseleccionar",
                        color = Studio10Theme.dangerAccent,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Tool.TRANSFORM, Tool.FREE_TRANSFORM, Tool.MOVE -> {
            Text(
                text = if (editorState.selectedTool == Tool.MOVE) "Mover Capa" else "Transformar",
                color = accentColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Surface(
                modifier = Modifier
                    .clip(Studio10Theme.pillCorner)
                    .clickable { editorState.resetTransform() },
                color = Studio10Theme.cardSurface
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = Studio10Theme.textSecondary, modifier = Modifier.size(13.dp))
                    Text("Restablecer", color = Studio10Theme.textPrimary, fontSize = 10.5.sp)
                }
            }
            Surface(
                modifier = Modifier
                    .clip(Studio10Theme.pillCorner)
                    .clickable { editorState.commitTransform() },
                color = Studio10Theme.successAccent
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                    Text("Aplicar", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                }
            }
            Surface(
                modifier = Modifier
                    .clip(Studio10Theme.pillCorner)
                    .clickable { editorState.cancelTransform() },
                color = Studio10Theme.dangerAccent.copy(alpha = 0.2f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, tint = Studio10Theme.dangerAccent, modifier = Modifier.size(13.dp))
                    Text("Cancelar", color = Studio10Theme.dangerAccent, fontSize = 10.5.sp)
                }
            }
        }

        Tool.FILL, Tool.GRADIENT -> {
            val fSettings = editorState.fillSettings
            listOf(
                FillMode.SOLID to "Color Sólido",
                FillMode.LINEAR_GRADIENT to "Lineal",
                FillMode.RADIAL_GRADIENT to "Radial"
            ).forEach { (mode, label) ->
                val active = fSettings.mode == mode
                Surface(
                    modifier = Modifier
                        .clip(Studio10Theme.pillCorner)
                        .clickable { editorState.fillSettings = fSettings.copy(mode = mode) },
                    color = if (active) accentColor else Studio10Theme.cardSurface
                ) {
                    Text(
                        text = label,
                        color = if (active) Color.White else Studio10Theme.textSecondary,
                        fontSize = 10.5.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
            ContextMetricChip(
                label = "Tolerancia",
                value = "${fSettings.tolerance.roundToInt()}",
                accent = accentColor,
                onClick = {
                    val next = ((fSettings.tolerance + 15f) % 90f).coerceAtLeast(10f)
                    editorState.fillSettings = fSettings.copy(tolerance = next)
                }
            )
        }

        Tool.PERSPECTIVE -> {
            val pState = editorState.perspectiveState
            listOf(
                PerspMode.ONE to "1 Punto",
                PerspMode.TWO to "2 Puntos",
                PerspMode.THREE to "3 Puntos"
            ).forEach { (mode, label) ->
                val isSel = pState.tool.mode == mode
                Surface(
                    modifier = Modifier
                        .clip(Studio10Theme.pillCorner)
                        .clickable { pState.update { changeMode(mode) } },
                    color = if (isSel) accentColor else Studio10Theme.cardSurface
                ) {
                    Text(
                        text = label,
                        color = if (isSel) Color.White else Studio10Theme.textSecondary,
                        fontSize = 10.5.sp,
                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Tool.TEXT -> {
            Surface(
                modifier = Modifier
                    .clip(Studio10Theme.pillCorner)
                    .clickable { editorState.showTextDialog = true },
                color = accentColor
            ) {
                Text(
                    text = "+ Insertar / Editar Texto",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }

        Tool.SHAPES -> {
            com.example.model.ShapeType.entries.forEach { shape ->
                val isSel = editorState.selectedShape == shape
                Surface(
                    modifier = Modifier
                        .clip(Studio10Theme.pillCorner)
                        .clickable { editorState.selectedShape = shape },
                    color = if (isSel) accentColor else Studio10Theme.cardSurface
                ) {
                    Text(
                        text = shape.label,
                        color = if (isSel) Color.White else Studio10Theme.textSecondary,
                        fontSize = 10.5.sp,
                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Tool.FRAME_BORDER, Tool.SPEECH_BALLOON, Tool.MANGA_TONE -> {
            Surface(
                modifier = Modifier
                    .clip(Studio10Theme.pillCorner)
                    .clickable {
                        editorState.studio10InspectorTab = "more"
                        editorState.studio10InspectorCollapsed = false
                    },
                color = accentColor.copy(alpha = 0.2f)
            ) {
                Text(
                    text = "Abrir Estudio Cómic & Tramas",
                    color = accentColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        else -> {
            Text(
                text = "Herramienta: ${editorState.selectedTool.label}",
                color = Studio10Theme.textPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Pellizca para zoom y rotación libre",
                color = Studio10Theme.textMuted,
                fontSize = 10.5.sp
            )
        }
    }
}

@Composable
private fun ContextMetricChip(
    label: String,
    value: String,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(Studio10Theme.pillCorner)
            .clickable(onClick = onClick)
            .border(1.dp, Studio10Theme.border, Studio10Theme.pillCorner),
        color = Studio10Theme.cardSurface
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(text = label, color = Studio10Theme.textMuted, fontSize = 10.sp)
            Text(text = value, color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
        }
    }
}
