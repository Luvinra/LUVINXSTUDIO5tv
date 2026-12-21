package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Gradient
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Texture
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.Transform
import androidx.compose.material.icons.filled.ZoomIn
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Tool
import com.example.state.EditorState
import com.example.ui.theme.PsTheme

/**
 * 4. Barra de herramientas izquierda estilo Photoshop (52 dp de ancho):
 * Herramientas agrupadas con flyout al mantener pulsado.
 * Al fondo: Cuadros de color frontal/fondo superpuestos con conmutador (X) y B/N por defecto (D).
 */
data class PsToolItem(
    val tool: Tool,
    val name: String,
    val shortcut: String,
    val icon: ImageVector
)

data class PsToolGroup(
    val id: String,
    val items: List<PsToolItem>
)

@Composable
fun PsToolbarRail(
    editorState: EditorState,
    modifier: Modifier = Modifier
) {
    // 7 Grupos de Herramientas Estilo Photoshop
    val toolGroups = remember {
        listOf(
            // 1. Mover / Transformar
            PsToolGroup(
                id = "move",
                items = listOf(
                    PsToolItem(Tool.MOVE, "Mover", "V", Icons.Default.OpenWith),
                    PsToolItem(Tool.TRANSFORM, "Transformación Libre", "Ctrl+T", Icons.Default.Transform)
                )
            ),
            // 2. Selección / Lazo / Varita
            PsToolGroup(
                id = "selection",
                items = listOf(
                    PsToolItem(Tool.SELECT, "Marco Rectangular", "M", Icons.Default.CropSquare),
                    PsToolItem(Tool.LASSO, "Lazo", "L", Icons.Default.Gesture),
                    PsToolItem(Tool.MAGIC_WAND, "Varita Mágica", "W", Icons.Default.AutoFixHigh)
                )
            ),
            // 3. Pincel / Lápiz / Borrador / Difuminar / Clonar
            PsToolGroup(
                id = "brush",
                items = listOf(
                    PsToolItem(Tool.BRUSH, "Pincel", "B", Icons.Default.Brush),
                    PsToolItem(Tool.PENCIL, "Lápiz", "", Icons.Default.Edit),
                    PsToolItem(Tool.ERASER, "Borrador", "E", Icons.Default.CropFree),
                    PsToolItem(Tool.SMUDGE, "Dedo Difuminador", "", Icons.Default.BlurOn),
                    PsToolItem(Tool.CLONE, "Tampón de Clonar", "S", Icons.Default.Texture)
                )
            ),
            // 4. Relleno / Degradado / Cuentagotas
            PsToolGroup(
                id = "fill",
                items = listOf(
                    PsToolItem(Tool.FILL, "Bote de Pintura", "G", Icons.Default.FormatColorFill),
                    PsToolItem(Tool.GRADIENT, "Degradado", "", Icons.Default.Gradient),
                    PsToolItem(Tool.COLOR_PICKER, "Cuentagotas", "I", Icons.Default.Colorize)
                )
            ),
            // 5. Texto / Formas / Perspectiva
            PsToolGroup(
                id = "vector",
                items = listOf(
                    PsToolItem(Tool.TEXT, "Texto Horizontal", "T", Icons.Default.Title),
                    PsToolItem(Tool.SHAPES, "Formas Geométricas", "U", Icons.Default.CropSquare),
                    PsToolItem(Tool.PERSPECTIVE, "Guías de Perspectiva", "", Icons.Default.Dashboard)
                )
            ),
            // 6. Manga & Cómic
            PsToolGroup(
                id = "manga",
                items = listOf(
                    PsToolItem(Tool.FRAME_BORDER, "Viñeta Cómic", "", Icons.Default.Dashboard),
                    PsToolItem(Tool.SPEECH_BALLOON, "Globo de Diálogo", "", Icons.Default.ChatBubbleOutline)
                )
            ),
            // 7. Navegación
            PsToolGroup(
                id = "nav",
                items = listOf(
                    PsToolItem(Tool.HAND, "Mano", "H", Icons.Default.PanTool),
                    PsToolItem(Tool.ZOOM, "Zoom", "Z", Icons.Default.ZoomIn)
                )
            )
        )
    }

    Surface(
        modifier = modifier
            .width(PsTheme.toolsBarWidth)
            .fillMaxHeight()
            .border(width = 1.dp, color = PsTheme.border),
        color = PsTheme.barBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Tools list (scrollable if screen is compact)
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                toolGroups.forEach { group ->
                    PsToolGroupButton(
                        group = group,
                        selectedTool = editorState.selectedTool,
                        onSelectTool = { editorState.selectTool(it) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Bottom: Photoshop Overlapping Foreground / Background Colors
            PhotoshopColorBoxes(editorState = editorState)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PsToolGroupButton(
    group: PsToolGroup,
    selectedTool: Tool,
    onSelectTool: (Tool) -> Unit
) {
    // Find active tool in this group, default to first item
    val activeItem = group.items.find { it.tool == selectedTool } ?: group.items.first()
    val isGroupActive = group.items.any { it.tool == selectedTool }
    var showFlyout by remember { mutableStateOf(false) }

    Box {
        Surface(
            modifier = Modifier
                .size(42.dp)
                .clip(PsTheme.shapeCornerSm)
                .combinedClickable(
                    onClick = { onSelectTool(activeItem.tool) },
                    onLongClick = { showFlyout = true }
                )
                .border(
                    width = 1.dp,
                    color = if (isGroupActive) PsTheme.accent else Color.Transparent,
                    shape = PsTheme.shapeCornerSm
                )
                .testTag("ps_tool_${activeItem.tool.name}"),
            color = if (isGroupActive) PsTheme.surfacePressed else Color.Transparent
        ) {
            Box(
                modifier = Modifier.size(42.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = activeItem.icon,
                    contentDescription = activeItem.name,
                    tint = if (isGroupActive) PsTheme.accent else PsTheme.text,
                    modifier = Modifier.size(PsTheme.iconSize)
                )

                // Tiny triangle marker on bottom-right corner if group has > 1 items
                if (group.items.size > 1) {
                    Canvas(
                        modifier = Modifier
                            .size(6.dp)
                            .align(Alignment.BottomEnd)
                            .offset(x = (-2).dp, y = (-2).dp)
                    ) {
                        val path = Path().apply {
                            moveTo(size.width, 0f)
                            lineTo(size.width, size.height)
                            lineTo(0f, size.height)
                            close()
                        }
                        drawPath(path, color = if (isGroupActive) PsTheme.accent else PsTheme.textSecondary)
                    }
                }
            }
        }

        // Flyout Menu with sub-tools
        DropdownMenu(
            expanded = showFlyout,
            onDismissRequest = { showFlyout = false },
            modifier = Modifier
                .background(PsTheme.panelBg)
                .border(1.dp, PsTheme.border)
        ) {
            group.items.forEach { item ->
                val isSel = item.tool == selectedTool
                DropdownMenuItem(
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = if (isSel) PsTheme.accent else PsTheme.text,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = item.name,
                                color = if (isSel) PsTheme.accent else PsTheme.text,
                                fontSize = PsTheme.fontRegular,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal
                            )
                            if (item.shortcut.isNotEmpty()) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "(${item.shortcut})",
                                    color = PsTheme.textSecondary,
                                    fontSize = PsTheme.fontCompact
                                )
                            }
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

/**
 * Cuadros de Color Frontal y de Fondo superpuestos con botones de conmutar (X) y colores por defecto (D).
 */
@Composable
private fun PhotoshopColorBoxes(editorState: EditorState) {
    Column(
        modifier = Modifier.padding(bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Mini row with Default Colors (D) and Swap Colors (X)
        Row(
            modifier = Modifier.width(38.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Default B/W colors button (D)
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .clickable { editorState.resetDefaultColors() }
                    .testTag("ps_color_default"),
                contentAlignment = Alignment.Center
            ) {
                // Mini overlapping black/white rects
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .offset(x = (-2).dp, y = (-2).dp)
                        .background(Color.Black)
                        .border(0.5.dp, Color.White)
                )
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .offset(x = 2.dp, y = 2.dp)
                        .background(Color.White)
                        .border(0.5.dp, Color.Black)
                )
            }

            // Swap colors button (X)
            Icon(
                imageVector = Icons.Default.SwapHoriz,
                contentDescription = "Conmutar colores (X)",
                tint = PsTheme.textSecondary,
                modifier = Modifier
                    .size(14.dp)
                    .clickable { editorState.toggleColors() }
                    .testTag("ps_color_swap")
            )
        }

        // Overlapping Foreground & Background Color Boxes
        Box(
            modifier = Modifier
                .size(38.dp)
                .clickable { editorState.panelManager.setPanelVisibility("color", true) }
                .testTag("ps_color_boxes")
        ) {
            // Background Color Box (bottom right)
            Surface(
                modifier = Modifier
                    .size(24.dp)
                    .align(Alignment.BottomEnd)
                    .border(1.dp, Color.White.copy(alpha = 0.5f), PsTheme.shapeCornerSm)
                    .border(1.5.dp, PsTheme.border, PsTheme.shapeCornerSm),
                color = editorState.secondaryColor,
                shape = PsTheme.shapeCornerSm
            ) {}

            // Foreground Color Box (top left)
            Surface(
                modifier = Modifier
                    .size(24.dp)
                    .align(Alignment.TopStart)
                    .border(1.dp, Color.White.copy(alpha = 0.5f), PsTheme.shapeCornerSm)
                    .border(1.5.dp, PsTheme.border, PsTheme.shapeCornerSm),
                color = editorState.currentColor,
                shape = PsTheme.shapeCornerSm
            ) {}
        }
    }
}
