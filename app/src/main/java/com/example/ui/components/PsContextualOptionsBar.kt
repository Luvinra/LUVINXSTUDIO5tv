package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LinearScale
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import com.example.model.BlendMode
import com.example.model.FillMode
import com.example.model.SelectionMode
import com.example.model.ShapeType
import com.example.model.Tool
import com.example.perspective.PerspMode
import com.example.state.EditorState
import com.example.ui.theme.PsTheme
import kotlin.math.roundToInt

/**
 * 3. Barra de opciones contextual estilo Photoshop (44 dp):
 * Cambia según la herramienta activa (Pincel, Selección, Formas, Texto, Relleno, Mover, etc.).
 * Reemplaza QuickBrushControlBar y PerspectiveControlBar.
 */
@Composable
fun PsContextualOptionsBar(
    editorState: EditorState,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(PsTheme.optionsBarHeight)
            .border(width = 1.dp, color = PsTheme.border),
        color = PsTheme.panelBg
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (editorState.selectedTool) {
                Tool.BRUSH, Tool.PENCIL, Tool.ERASER, Tool.SMUDGE, Tool.CLONE -> {
                    BrushOptionsControls(editorState = editorState)
                }
                Tool.SELECT, Tool.LASSO, Tool.MAGIC_WAND -> {
                    SelectionOptionsControls(editorState = editorState)
                }
                Tool.SHAPES -> {
                    ShapeOptionsControls(editorState = editorState)
                }
                Tool.TEXT -> {
                    TextOptionsControls(editorState = editorState)
                }
                Tool.FILL, Tool.GRADIENT -> {
                    FillOptionsControls(editorState = editorState)
                }
                Tool.COLOR_PICKER -> {
                    EyedropperOptionsControls(editorState = editorState)
                }
                Tool.MOVE, Tool.TRANSFORM, Tool.FREE_TRANSFORM -> {
                    TransformOptionsControls(editorState = editorState)
                }
                Tool.PERSPECTIVE -> {
                    PerspectiveOptionsControls(editorState = editorState)
                }
                Tool.FRAME_BORDER, Tool.SPEECH_BALLOON, Tool.MANGA_TONE -> {
                    MangaOptionsControls(editorState = editorState)
                }
                Tool.HAND, Tool.ZOOM -> {
                    NavigationOptionsControls(editorState = editorState)
                }
                else -> {
                    Text(
                        text = editorState.selectedTool.label,
                        color = PsTheme.text,
                        fontSize = PsTheme.fontRegular
                    )
                }
            }
        }
    }
}

@Composable
private fun BrushOptionsControls(editorState: EditorState) {
    val brush = editorState.activeBrush
    var showBlendMenu by remember { mutableStateOf(false) }

    // Active Brush Preset Badge
    Surface(
        modifier = Modifier
            .clip(PsTheme.shapeCornerSm)
            .border(1.dp, PsTheme.border, PsTheme.shapeCornerSm)
            .clickable { editorState.showBrushEditorDialog = true }
            .testTag("ps_opt_brush_chip"),
        color = PsTheme.surfaceHighlight
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Brush,
                contentDescription = null,
                tint = PsTheme.accent,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = brush.name,
                color = PsTheme.text,
                fontSize = PsTheme.fontCompact,
                fontWeight = FontWeight.Medium
            )
        }
    }

    // 4-State Edge Selector (Dura / Regular / Suave / Difu)
    BrushEdgeModeSelector(
        selectedMode = brush.edgeMode,
        onSelectMode = { editorState.setBrushEdgeMode(it) },
        accentColor = PsTheme.accent,
        containerColor = PsTheme.inputBg,
        borderColor = PsTheme.border,
        textColor = PsTheme.text,
        mutedTextColor = PsTheme.textSecondary,
        showLabel = true,
        compact = true
    )

    // Size Slider
    OptionNumberSlider(
        label = stringResource(R.string.option_size),
        valueText = "${brush.size.roundToInt()} px",
        value = (brush.size / 300f).coerceIn(0f, 1f),
        onValueChange = { norm ->
            val newSize = (norm * 300f).coerceAtLeast(1f)
            editorState.activeBrush = brush.copy(size = newSize)
        },
        sliderWidth = 80.dp
    )

    // Opacity Slider
    OptionNumberSlider(
        label = stringResource(R.string.option_opacity),
        valueText = "${(brush.opacity * 100).roundToInt()}%",
        value = brush.opacity,
        onValueChange = {
            editorState.activeBrush = brush.copy(opacity = it)
        },
        sliderWidth = 70.dp
    )

    // Flow Slider
    OptionNumberSlider(
        label = stringResource(R.string.option_flow),
        valueText = "${(brush.flow * 100).roundToInt()}%",
        value = brush.flow,
        onValueChange = {
            editorState.activeBrush = brush.copy(flow = it)
        },
        sliderWidth = 70.dp
    )

    // Hardness Slider
    OptionNumberSlider(
        label = stringResource(R.string.option_hardness),
        valueText = "${(brush.hardness * 100).roundToInt()}%",
        value = brush.hardness,
        onValueChange = {
            editorState.activeBrush = brush.copy(
                hardness = it,
                edgeMode = com.example.model.BrushEdgeMode.fromHardness(it, brush.tipShape)
            )
        },
        sliderWidth = 70.dp
    )

    // Smoothing Slider
    OptionNumberSlider(
        label = stringResource(R.string.option_smoothing),
        valueText = "${(brush.smoothing * 100).roundToInt()}%",
        value = brush.smoothing,
        onValueChange = {
            editorState.activeBrush = brush.copy(smoothing = it)
        },
        sliderWidth = 60.dp
    )

    // Blend Mode Dropdown
    Box {
        Surface(
            modifier = Modifier
                .clip(PsTheme.shapeCornerSm)
                .border(1.dp, PsTheme.border, PsTheme.shapeCornerSm)
                .clickable { showBlendMenu = true }
                .testTag("ps_opt_blend_mode"),
            color = PsTheme.inputBg
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Modo: ${brush.brushBlendMode.label}",
                    color = PsTheme.text,
                    fontSize = PsTheme.fontCompact
                )
            }
        }

        DropdownMenu(
            expanded = showBlendMenu,
            onDismissRequest = { showBlendMenu = false },
            modifier = Modifier.background(PsTheme.panelBg).border(1.dp, PsTheme.border)
        ) {
            BlendMode.values().forEach { mode ->
                DropdownMenuItem(
                    text = { Text(mode.label, color = PsTheme.text, fontSize = PsTheme.fontCompact) },
                    onClick = {
                        editorState.activeBrush = brush.copy(brushBlendMode = mode)
                        showBlendMenu = false
                    }
                )
            }
        }
    }

    // Brush Studio Settings button
    IconButton(
        onClick = { editorState.showBrushEditorDialog = true },
        modifier = Modifier.size(28.dp).testTag("ps_opt_brush_studio")
    ) {
        Icon(
            imageVector = Icons.Default.Tune,
            contentDescription = "Ajustes de Pincel",
            tint = PsTheme.accent,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun SelectionOptionsControls(editorState: EditorState) {
    val sel = editorState.selectionData

    Text(
        text = "Modo Selección:",
        color = PsTheme.textSecondary,
        fontSize = PsTheme.fontCompact
    )

    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        SelectionMode.values().forEach { mode ->
            val isSelected = sel.selectionMode == mode
            Surface(
                modifier = Modifier
                    .clip(PsTheme.shapeCornerSm)
                    .clickable { editorState.selectionData = sel.copy(selectionMode = mode) }
                    .border(1.dp, if (isSelected) PsTheme.accent else PsTheme.border, PsTheme.shapeCornerSm)
                    .testTag("ps_opt_sel_mode_${mode.name}"),
                color = if (isSelected) PsTheme.accent.copy(alpha = 0.2f) else PsTheme.inputBg
            ) {
                Text(
                    text = mode.shortLabel,
                    color = if (isSelected) PsTheme.accent else PsTheme.text,
                    fontSize = 10.sp,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }
        }
    }

    if (editorState.selectedTool == Tool.MAGIC_WAND) {
        OptionNumberSlider(
            label = "Tolerancia:",
            valueText = "${editorState.fillSettings.tolerance.roundToInt()}",
            value = (editorState.fillSettings.tolerance / 100f).coerceIn(0f, 1f),
            onValueChange = {
                editorState.fillSettings = editorState.fillSettings.copy(tolerance = it * 100f)
            },
            sliderWidth = 70.dp
        )
    }

    // Deselect / Invert buttons
    Surface(
        modifier = Modifier
            .clip(PsTheme.shapeCornerSm)
            .clickable(enabled = editorState.isSelectionActive) { editorState.clearSelection() }
            .border(1.dp, PsTheme.border, PsTheme.shapeCornerSm),
        color = PsTheme.surfaceHighlight
    ) {
        Text(
            text = "Deseleccionar",
            color = if (editorState.isSelectionActive) PsTheme.text else PsTheme.disabled,
            fontSize = 10.sp,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }

    Surface(
        modifier = Modifier
            .clip(PsTheme.shapeCornerSm)
            .clickable(enabled = editorState.isSelectionActive) { editorState.invertSelection() }
            .border(1.dp, PsTheme.border, PsTheme.shapeCornerSm),
        color = PsTheme.surfaceHighlight
    ) {
        Text(
            text = "Invertir",
            color = if (editorState.isSelectionActive) PsTheme.text else PsTheme.disabled,
            fontSize = 10.sp,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun ShapeOptionsControls(editorState: EditorState) {
    Text(text = "Forma:", color = PsTheme.textSecondary, fontSize = PsTheme.fontCompact)

    val shapes = listOf(
        ShapeType.RECTANGLE to Icons.Default.CropSquare,
        ShapeType.CIRCLE to Icons.Default.RadioButtonUnchecked,
        ShapeType.LINE to Icons.Default.LinearScale,
        ShapeType.STAR to Icons.Default.Star
    )

    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        shapes.forEach { (sType, icon) ->
            val isSel = editorState.selectedShape == sType
            Surface(
                modifier = Modifier
                    .size(26.dp)
                    .clip(PsTheme.shapeCornerSm)
                    .clickable { editorState.selectedShape = sType }
                    .border(1.dp, if (isSel) PsTheme.accent else PsTheme.border, PsTheme.shapeCornerSm),
                color = if (isSel) PsTheme.accent.copy(alpha = 0.2f) else PsTheme.inputBg
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = sType.name,
                        tint = if (isSel) PsTheme.accent else PsTheme.text,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }

    // Fill vs Stroke
    val isFill = editorState.fillSettings.mode == FillMode.SOLID
    Surface(
        modifier = Modifier
            .clip(PsTheme.shapeCornerSm)
            .clickable {
                editorState.fillSettings = editorState.fillSettings.copy(
                    mode = if (isFill) FillMode.LINEAR_GRADIENT else FillMode.SOLID
                )
            }
            .border(1.dp, PsTheme.border, PsTheme.shapeCornerSm),
        color = if (isFill) PsTheme.accent.copy(alpha = 0.2f) else PsTheme.surfaceHighlight
    ) {
        Text(
            text = if (isFill) "Relleno Sólido" else "Trazo Contorno",
            color = if (isFill) PsTheme.accent else PsTheme.text,
            fontSize = 10.sp,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }

    OptionNumberSlider(
        label = "Grosor:",
        valueText = "${editorState.activeBrush.size.roundToInt()} px",
        value = (editorState.activeBrush.size / 100f).coerceIn(0f, 1f),
        onValueChange = {
            editorState.activeBrush = editorState.activeBrush.copy(size = (it * 100f).coerceAtLeast(1f))
        },
        sliderWidth = 80.dp
    )
}

@Composable
private fun TextOptionsControls(editorState: EditorState) {
    Surface(
        modifier = Modifier
            .clip(PsTheme.shapeCornerSm)
            .clickable { editorState.showTextDialog = true }
            .border(1.dp, PsTheme.accent, PsTheme.shapeCornerSm),
        color = PsTheme.accent.copy(alpha = 0.2f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(Icons.Default.Edit, contentDescription = null, tint = PsTheme.accent, modifier = Modifier.size(14.dp))
            Text("Editar Texto", color = PsTheme.accent, fontSize = PsTheme.fontCompact, fontWeight = FontWeight.Bold)
        }
    }

    OptionNumberSlider(
        label = "Tamaño:",
        valueText = "${editorState.activeBrush.size.roundToInt()} pt",
        value = (editorState.activeBrush.size / 150f).coerceIn(0f, 1f),
        onValueChange = {
            editorState.activeBrush = editorState.activeBrush.copy(size = (it * 150f).coerceAtLeast(8f))
        },
        sliderWidth = 80.dp
    )
}

@Composable
private fun FillOptionsControls(editorState: EditorState) {
    OptionNumberSlider(
        label = "Tolerancia:",
        valueText = "${editorState.fillSettings.tolerance.roundToInt()}",
        value = (editorState.fillSettings.tolerance / 100f).coerceIn(0f, 1f),
        onValueChange = {
            editorState.fillSettings = editorState.fillSettings.copy(tolerance = it * 100f)
        },
        sliderWidth = 80.dp
    )

    Surface(
        modifier = Modifier
            .clip(PsTheme.shapeCornerSm)
            .clickable {
                editorState.fillSettings = editorState.fillSettings.copy(sampleAllLayers = !editorState.fillSettings.sampleAllLayers)
            }
            .border(1.dp, if (editorState.fillSettings.sampleAllLayers) PsTheme.accent else PsTheme.border, PsTheme.shapeCornerSm),
        color = if (editorState.fillSettings.sampleAllLayers) PsTheme.accent.copy(alpha = 0.2f) else PsTheme.inputBg
    ) {
        Text(
            text = "Todas las capas",
            color = if (editorState.fillSettings.sampleAllLayers) PsTheme.accent else PsTheme.textSecondary,
            fontSize = 10.sp,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun EyedropperOptionsControls(editorState: EditorState) {
    Text(text = "Muestra:", color = PsTheme.textSecondary, fontSize = PsTheme.fontCompact)
    Surface(
        modifier = Modifier
            .clip(PsTheme.shapeCornerSm)
            .border(1.dp, PsTheme.border, PsTheme.shapeCornerSm),
        color = PsTheme.inputBg
    ) {
        Text(
            text = "Todas las capas visibles (Punto 1x1)",
            color = PsTheme.text,
            fontSize = 10.sp,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun TransformOptionsControls(editorState: EditorState) {
    Text(text = "Transformación Libre", color = PsTheme.text, fontSize = PsTheme.fontCompact, fontWeight = FontWeight.Bold)

    Surface(
        modifier = Modifier
            .clip(PsTheme.shapeCornerSm)
            .clickable { editorState.resetTransform() }
            .border(1.dp, PsTheme.border, PsTheme.shapeCornerSm),
        color = PsTheme.surfaceHighlight
    ) {
        Text(text = "Restablecer", color = PsTheme.text, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
    }

    IconButton(
        onClick = { editorState.commitTransform() },
        modifier = Modifier.size(28.dp)
    ) {
        Icon(Icons.Default.Check, contentDescription = "Aplicar", tint = PsTheme.accent, modifier = Modifier.size(18.dp))
    }

    IconButton(
        onClick = { editorState.cancelTransform() },
        modifier = Modifier.size(28.dp)
    ) {
        Icon(Icons.Default.Close, contentDescription = "Cancelar", tint = PsTheme.disabled, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun PerspectiveOptionsControls(editorState: EditorState) {
    val pState = editorState.perspectiveState

    Surface(
        modifier = Modifier
            .clip(PsTheme.shapeCornerSm)
            .clickable { pState.enabled = !pState.enabled }
            .border(1.dp, if (pState.enabled) PsTheme.accent else PsTheme.border, PsTheme.shapeCornerSm),
        color = if (pState.enabled) PsTheme.accent.copy(alpha = 0.2f) else PsTheme.inputBg
    ) {
        Text(
            text = if (pState.enabled) "Guías Activas" else "Guías Inactivas",
            color = if (pState.enabled) PsTheme.accent else PsTheme.textSecondary,
            fontSize = 10.sp,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }

    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        listOf(
            PerspMode.ONE to "1 Punto",
            PerspMode.TWO to "2 Puntos",
            PerspMode.THREE to "3 Puntos"
        ).forEach { (mode, label) ->
            val isSel = pState.tool.mode == mode
            Surface(
                modifier = Modifier
                    .clip(PsTheme.shapeCornerSm)
                    .clickable { pState.update { changeMode(mode) } }
                    .border(1.dp, if (isSel) PsTheme.accent else PsTheme.border, PsTheme.shapeCornerSm),
                color = if (isSel) PsTheme.accent.copy(alpha = 0.2f) else PsTheme.inputBg
            ) {
                Text(
                    text = label,
                    color = if (isSel) PsTheme.accent else PsTheme.text,
                    fontSize = 10.sp,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun MangaOptionsControls(editorState: EditorState) {
    Surface(
        modifier = Modifier
            .clip(PsTheme.shapeCornerSm)
            .clickable { editorState.panelManager.setPanelVisibility("manga_comic", true) }
            .border(1.dp, PsTheme.accent, PsTheme.shapeCornerSm),
        color = PsTheme.accent.copy(alpha = 0.2f)
    ) {
        Text(
            text = "Abrir Estudio Manga / Cómic",
            color = PsTheme.accent,
            fontSize = PsTheme.fontCompact,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun NavigationOptionsControls(editorState: EditorState) {
    Surface(
        modifier = Modifier
            .clip(PsTheme.shapeCornerSm)
            .clickable { editorState.zoom = 1f; editorState.panOffset = androidx.compose.ui.geometry.Offset.Zero }
            .border(1.dp, PsTheme.border, PsTheme.shapeCornerSm),
        color = PsTheme.surfaceHighlight
    ) {
        Text(text = "100%", color = PsTheme.text, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
    }

    Surface(
        modifier = Modifier
            .clip(PsTheme.shapeCornerSm)
            .clickable { editorState.canvasRotation = 0f }
            .border(1.dp, PsTheme.border, PsTheme.shapeCornerSm),
        color = PsTheme.surfaceHighlight
    ) {
        Text(text = "Rotación 0°", color = PsTheme.text, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
    }
}

@Composable
private fun OptionNumberSlider(
    label: String,
    valueText: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    sliderWidth: androidx.compose.ui.unit.Dp
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(text = label, color = PsTheme.textSecondary, fontSize = PsTheme.fontCompact)
        Slider(
            value = value.coerceIn(0f, 1f),
            onValueChange = onValueChange,
            modifier = Modifier.width(sliderWidth).height(20.dp),
            colors = SliderDefaults.colors(
                thumbColor = PsTheme.accent,
                activeTrackColor = PsTheme.accent,
                inactiveTrackColor = PsTheme.inputBg
            )
        )
        Surface(
            modifier = Modifier
                .clip(PsTheme.shapeCornerSm)
                .background(PsTheme.inputBg)
                .border(1.dp, PsTheme.border, PsTheme.shapeCornerSm)
                .padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            Text(
                text = valueText,
                color = PsTheme.text,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
