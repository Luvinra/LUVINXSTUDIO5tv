package com.example.ui.studio10

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.AutoFixOff
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CropRotate
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FormatColorFill
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Gradient
import androidx.compose.material.icons.rounded.Grid4x4
import androidx.compose.material.icons.rounded.HighlightAlt
import androidx.compose.material.icons.rounded.LinearScale
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.ViewQuilt
import androidx.compose.material.icons.rounded.ZoomIn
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ProjectType
import com.example.model.Tool
import com.example.state.EditorState
import com.example.ui.theme.Studio10Theme
import kotlin.math.roundToInt

private data class Studio10ToolEntry(
    val tool: Tool,
    val shortLabel: String,
    val fullName: String,
    val icon: ImageVector
)

private data class Studio10ToolGroup(
    val id: String,
    val items: List<Studio10ToolEntry>
)

/**
 * STUDIO 1.0 — Consola Izquierda Ergonómica para Tableta Horizontal:
 * 1. Riel de herramientas redondeadas con micro-etiquetas y flyout de sub-herramientas.
 * 2. Tira táctil vertical para el pulgar izquierdo (Tamaño, Opacidad y Deshacer/Rehacer rápido).
 */
@Composable
fun Studio10ToolDock(
    editorState: EditorState,
    modifier: Modifier = Modifier
) {
    val isAnimation = editorState.document?.projectType == ProjectType.ANIMATION
    val accent = if (isAnimation) Studio10Theme.animAccent else Studio10Theme.drawAccent

    val toolGroups = remember {
        listOf(
            Studio10ToolGroup(
                id = "draw",
                items = listOf(
                    Studio10ToolEntry(Tool.BRUSH, "Pincel", "Pincel (B)", Icons.Rounded.Brush),
                    Studio10ToolEntry(Tool.PENCIL, "Lápiz", "Lápiz Técnico", Icons.Rounded.Edit)
                )
            ),
            Studio10ToolGroup(
                id = "erase",
                items = listOf(
                    Studio10ToolEntry(Tool.ERASER, "Goma", "Borrador (E)", Icons.Rounded.AutoFixOff)
                )
            ),
            Studio10ToolGroup(
                id = "blend",
                items = listOf(
                    Studio10ToolEntry(Tool.SMUDGE, "Difum.", "Difuminar", Icons.Rounded.BlurOn),
                    Studio10ToolEntry(Tool.CLONE, "Clonar", "Tampón Clonar", Icons.Rounded.ContentCopy)
                )
            ),
            Studio10ToolGroup(
                id = "select",
                items = listOf(
                    Studio10ToolEntry(Tool.LASSO, "Lazo", "Lazo Libre (L)", Icons.Rounded.Gesture),
                    Studio10ToolEntry(Tool.SELECT, "Marco", "Marco Selección (M)", Icons.Rounded.HighlightAlt),
                    Studio10ToolEntry(Tool.MAGIC_WAND, "Varita", "Varita Mágica (W)", Icons.Rounded.AutoFixHigh)
                )
            ),
            Studio10ToolGroup(
                id = "fill",
                items = listOf(
                    Studio10ToolEntry(Tool.FILL, "Relleno", "Bote de Pintura (G)", Icons.Rounded.FormatColorFill),
                    Studio10ToolEntry(Tool.GRADIENT, "Degrad.", "Degradado", Icons.Rounded.Gradient)
                )
            ),
            Studio10ToolGroup(
                id = "vector",
                items = listOf(
                    Studio10ToolEntry(Tool.SHAPES, "Formas", "Formas Geométricas (U)", Icons.Rounded.Category),
                    Studio10ToolEntry(Tool.TEXT, "Texto", "Texto (T)", Icons.Rounded.TextFields),
                    Studio10ToolEntry(Tool.PERSPECTIVE, "Persp.", "Guías de Perspectiva", Icons.Rounded.Grid4x4)
                )
            ),
            Studio10ToolGroup(
                id = "manga",
                items = listOf(
                    Studio10ToolEntry(Tool.FRAME_BORDER, "Viñetas", "Viñetas Cómic", Icons.Rounded.ViewQuilt),
                    Studio10ToolEntry(Tool.SPEECH_BALLOON, "Globos", "Globos Diálogo", Icons.Rounded.ChatBubble)
                )
            ),
            Studio10ToolGroup(
                id = "nav",
                items = listOf(
                    Studio10ToolEntry(Tool.MOVE, "Mover", "Mover Capa (V)", Icons.Rounded.OpenWith),
                    Studio10ToolEntry(Tool.TRANSFORM, "Transf.", "Transformación Libre (Ctrl+T)", Icons.Rounded.CropRotate),
                    Studio10ToolEntry(Tool.HAND, "Mano", "Mano Navegación", Icons.Rounded.PanTool),
                    Studio10ToolEntry(Tool.ZOOM, "Zoom", "Zoom", Icons.Rounded.ZoomIn)
                )
            )
        )
    }

    Row(
        modifier = modifier
            .fillMaxHeight()
            .padding(start = 10.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // ============================================================
        // COLUMNA A: RIEL FLOTANTE DE HERRAMIENTAS STUDIO 1.0
        // ============================================================
        Surface(
            modifier = Modifier
                .width(Studio10Theme.toolRailWidth)
                .fillMaxHeight()
                .border(1.dp, Studio10Theme.border, Studio10Theme.deckCorner),
            shape = Studio10Theme.deckCorner,
            color = Studio10Theme.deckSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top: Dual-Ring Color Orb
                Studio10ColorOrb(
                    primaryColor = editorState.currentColor,
                    secondaryColor = editorState.secondaryColor,
                    accent = accent,
                    onOpenColorPanel = {
                        editorState.studio10InspectorTab = "color"
                        editorState.studio10InspectorCollapsed = false
                    },
                    onSwapColors = { editorState.toggleColors() }
                )

                // Middle: Scrollable Tool Groups
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 6.dp)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    toolGroups.forEach { group ->
                        Studio10ToolGroupButton(
                            group = group,
                            selectedTool = editorState.selectedTool,
                            accent = accent,
                            onSelectTool = { editorState.selectTool(it) }
                        )
                    }
                }

                // Bottom: Quick Eyedropper + Sliders Toggle
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val isPicker = editorState.selectedTool == Tool.COLOR_PICKER
                    Surface(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(Studio10Theme.toolCorner)
                            .clickable { editorState.selectTool(Tool.COLOR_PICKER) }
                            .border(
                                width = 1.dp,
                                color = if (isPicker) accent else Studio10Theme.borderSubtle,
                                shape = Studio10Theme.toolCorner
                            )
                            .testTag("studio10_tool_COLOR_PICKER"),
                        color = if (isPicker) accent.copy(alpha = 0.22f) else Studio10Theme.cardSurface
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Colorize,
                                contentDescription = "Cuentagotas",
                                tint = if (isPicker) accent else Studio10Theme.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = { editorState.studio10ShowSliders = !editorState.studio10ShowSliders },
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("studio10_toggle_sliders_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LinearScale,
                            contentDescription = "Mostrar/Ocultar Deslizadores",
                            tint = if (editorState.studio10ShowSliders) accent else Studio10Theme.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // ============================================================
        // COLUMNA B: TIRA TÁCTIL VERTICAL PARA EL PULGAR (TAMAÑO / OPACIDAD)
        // ============================================================
        AnimatedVisibility(
            visible = editorState.studio10ShowSliders,
            enter = slideInHorizontally() + fadeIn(),
            exit = slideOutHorizontally() + fadeOut()
        ) {
            Studio10VerticalBrushSliders(
                editorState = editorState,
                accent = accent
            )
        }
    }
}

@Composable
private fun Studio10ColorOrb(
    primaryColor: Color,
    secondaryColor: Color,
    accent: Color,
    onOpenColorPanel: () -> Unit,
    onSwapColors: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(46.dp)
            .testTag("studio10_color_orb"),
        contentAlignment = Alignment.Center
    ) {
        // Secondary outer color ring / mini circle
        Box(
            modifier = Modifier
                .size(20.dp)
                .align(Alignment.BottomEnd)
                .clip(CircleShape)
                .background(secondaryColor)
                .border(1.5.dp, Studio10Theme.border, CircleShape)
                .clickable(onClick = onSwapColors)
        )

        // Primary color orb
        Box(
            modifier = Modifier
                .size(34.dp)
                .align(Alignment.TopStart)
                .clip(CircleShape)
                .background(primaryColor)
                .border(2.dp, accent, CircleShape)
                .clickable(onClick = onOpenColorPanel)
        )

        // Tiny swap pill badge at top-end
        Box(
            modifier = Modifier
                .size(16.dp)
                .align(Alignment.TopEnd)
                .clip(CircleShape)
                .background(Studio10Theme.cardSurface)
                .border(1.dp, Studio10Theme.border, CircleShape)
                .clickable(onClick = onSwapColors),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.SwapVert,
                contentDescription = "Intercambiar colores",
                tint = Studio10Theme.textSecondary,
                modifier = Modifier.size(10.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Studio10ToolGroupButton(
    group: Studio10ToolGroup,
    selectedTool: Tool,
    accent: Color,
    onSelectTool: (Tool) -> Unit
) {
    val activeItem = group.items.find { it.tool == selectedTool } ?: group.items.first()
    val isActive = group.items.any { it.tool == selectedTool }
    var showFlyout by remember { mutableStateOf(false) }

    Box {
        Surface(
            modifier = Modifier
                .width(50.dp)
                .height(46.dp)
                .clip(Studio10Theme.toolCorner)
                .combinedClickable(
                    onClick = {
                        if (isActive && group.items.size > 1) {
                            showFlyout = true
                        } else {
                            onSelectTool(activeItem.tool)
                        }
                    },
                    onLongClick = {
                        if (group.items.size > 1) showFlyout = true
                    }
                )
                .border(
                    width = if (isActive) 1.5.dp else 0.5.dp,
                    color = if (isActive) accent else Color.Transparent,
                    shape = Studio10Theme.toolCorner
                )
                .testTag("studio10_tool_${activeItem.tool.name}"),
            color = if (isActive) accent.copy(alpha = 0.20f) else Color.Transparent,
            shape = Studio10Theme.toolCorner
        ) {
            Box(modifier = Modifier.padding(vertical = 3.dp, horizontal = 2.dp)) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Icon(
                        imageVector = activeItem.icon,
                        contentDescription = activeItem.fullName,
                        tint = if (isActive) accent else Studio10Theme.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = activeItem.shortLabel,
                        color = if (isActive) accent else Studio10Theme.textMuted,
                        fontSize = 8.5.sp,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Clip
                    )
                }

                // Multi-tool indicator dot on corner
                if (group.items.size > 1) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .align(Alignment.TopEnd)
                            .offset(x = (-3).dp, y = 2.dp)
                            .clip(CircleShape)
                            .background(if (isActive) accent else Studio10Theme.textMuted.copy(alpha = 0.6f))
                    )
                }
            }
        }

        // Studio 1.0 Flyout Sub-tool Menu
        if (group.items.size > 1) {
            DropdownMenu(
                expanded = showFlyout,
                onDismissRequest = { showFlyout = false },
                modifier = Modifier
                    .background(Studio10Theme.cardSurface)
                    .border(1.dp, Studio10Theme.border)
            ) {
                group.items.forEach { item ->
                    val isItemActive = item.tool == selectedTool
                    DropdownMenuItem(
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.fullName,
                                    tint = if (isItemActive) accent else Studio10Theme.textPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = item.fullName,
                                    color = if (isItemActive) accent else Studio10Theme.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = if (isItemActive) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        },
                        onClick = {
                            onSelectTool(item.tool)
                            showFlyout = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun Studio10VerticalBrushSliders(
    editorState: EditorState,
    accent: Color
) {
    val brush = editorState.activeBrush
    val sizeFraction = ((brush.size - 1f) / 499f).coerceIn(0f, 1f)
    val opacityFraction = brush.opacity.coerceIn(0.01f, 1f)

    Surface(
        modifier = Modifier
            .width(Studio10Theme.sliderStripWidth)
            .fillMaxHeight(0.76f)
            .border(1.dp, Studio10Theme.border, Studio10Theme.deckCorner),
        shape = Studio10Theme.deckCorner,
        color = Studio10Theme.deckSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // 1. Brush Size Vertical Slider
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "${brush.size.roundToInt()}",
                    color = accent,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                TactileVerticalTrack(
                    fraction = sizeFraction,
                    accent = accent,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("studio10_size_slider"),
                    onFractionChange = { f ->
                        val newSize = (1f + f * 499f).coerceIn(1f, 500f)
                        editorState.activeBrush = brush.copy(size = newSize)
                    }
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = "TAM", color = Studio10Theme.textMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 2. Brush Opacity Vertical Slider
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "${(opacityFraction * 100).roundToInt()}%",
                    color = Studio10Theme.textPrimary,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                TactileVerticalTrack(
                    fraction = opacityFraction,
                    accent = accent,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("studio10_opacity_slider"),
                    onFractionChange = { f ->
                        val newOpacity = f.coerceIn(0.01f, 1f)
                        editorState.activeBrush = brush.copy(opacity = newOpacity)
                    }
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = "OPAC", color = Studio10Theme.textMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 3. Thumb Undo / Redo Stack
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = { editorState.undo() },
                    enabled = editorState.canUndo,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = "Deshacer",
                        tint = if (editorState.canUndo) Studio10Theme.textPrimary else Studio10Theme.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(
                    onClick = { editorState.redo() },
                    enabled = editorState.canRedo,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Redo,
                        contentDescription = "Rehacer",
                        tint = if (editorState.canRedo) Studio10Theme.textPrimary else Studio10Theme.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TactileVerticalTrack(
    fraction: Float,
    accent: Color,
    modifier: Modifier = Modifier,
    onFractionChange: (Float) -> Unit
) {
    var trackHeightPx by remember { mutableStateOf(1f) }
    Box(
        modifier = modifier
            .onSizeChanged { trackHeightPx = it.height.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                detectVerticalDragGestures { change, _ ->
                    change.consume()
                    val y = change.position.y.coerceIn(0f, trackHeightPx)
                    val newFraction = 1f - (y / trackHeightPx)
                    onFractionChange(newFraction.coerceIn(0f, 1f))
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .width(16.dp)
                .fillMaxHeight()
        ) {
            val trackW = 6.dp.toPx()
            val trackX = (size.width - trackW) / 2f
            // Background track
            drawRoundRect(
                color = Studio10Theme.cardSurface,
                topLeft = Offset(trackX, 0f),
                size = Size(trackW, size.height),
                cornerRadius = CornerRadius(trackW / 2f)
            )
            // Filled active track from bottom
            val filledH = size.height * fraction
            drawRoundRect(
                color = accent,
                topLeft = Offset(trackX, size.height - filledH),
                size = Size(trackW, filledH),
                cornerRadius = CornerRadius(trackW / 2f)
            )
            // Tactile thumb knob
            val thumbY = (size.height - filledH).coerceIn(6.dp.toPx(), size.height - 6.dp.toPx())
            drawCircle(
                color = Color.White,
                radius = 6.dp.toPx(),
                center = Offset(size.width / 2f, thumbY)
            )
            drawCircle(
                color = accent,
                radius = 3.5.dp.toPx(),
                center = Offset(size.width / 2f, thumbY)
            )
        }
    }
}
