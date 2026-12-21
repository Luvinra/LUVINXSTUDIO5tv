package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.AutoFixNormal
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.CropRotate
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Gradient
import androidx.compose.material.icons.filled.Grid4x4
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Texture
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.Transform
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.Tool
import com.example.state.EditorState
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkMuted
import com.example.ui.theme.ElegantDarkOnPrimary
import com.example.ui.theme.ElegantDarkPrimary
import com.example.ui.theme.ElegantDarkSurface

@Composable
fun ToolbarRail(editorState: EditorState) {
    val currentTool = editorState.selectedTool

    Surface(
        modifier = Modifier
            .width(56.dp)
            .fillMaxHeight()
            .border(1.dp, ElegantDarkBorder),
        color = ElegantDarkSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(vertical = 6.dp, horizontal = 4.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // 1. Settings Gear Wheel (Topmost - above Color Selector)
            val isSettingsOpen = editorState.showStudioSettingsDialog
            Surface(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        editorState.showStudioSettingsDialog = true
                    }
                    .testTag("rail_settings_gear_btn"),
                color = if (isSettingsOpen) ElegantDarkPrimary.copy(alpha = 0.25f) else Color.Transparent,
                shape = RoundedCornerShape(10.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Configuración",
                        tint = if (isSettingsOpen) ElegantDarkPrimary else ElegantDarkMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // 2. Quick Color Indicator (Rounded Rectangle with border)
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(editorState.currentColor)
                    .border(2.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                    .clickable {
                        editorState.panelManager.togglePanel("color")
                    }
                    .testTag("rail_quick_color")
            )

            // 3. Direct Layers Shortcut Button right below Color Selector
            val isLayersOpen = editorState.panelManager.getPanel("layers")?.isVisible == true
            Surface(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        editorState.panelManager.togglePanel("layers")
                    }
                    .testTag("rail_layers_shortcut"),
                color = if (isLayersOpen) ElegantDarkPrimary.copy(alpha = 0.25f) else Color.Transparent,
                shape = RoundedCornerShape(10.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Layers,
                        contentDescription = "Capas",
                        tint = if (isLayersOpen) ElegantDarkPrimary else ElegantDarkMuted,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Spacer(Modifier.height(1.dp))
            HorizontalDivider(color = ElegantDarkBorder, modifier = Modifier.width(32.dp))
            Spacer(Modifier.height(1.dp))

            // 4. Drawing & Painting Tools
            ToolButton(
                tool = Tool.BRUSH,
                icon = Icons.Default.Brush,
                label = "Pincel",
                isSelected = currentTool == Tool.BRUSH,
                onClick = {
                    editorState.selectTool(Tool.BRUSH)
                    editorState.panelManager.setPanelVisibility("brush", true)
                }
            )

            ToolButton(
                tool = Tool.PENCIL,
                icon = Icons.Default.Edit,
                label = "Lápiz",
                isSelected = currentTool == Tool.PENCIL,
                onClick = { editorState.selectTool(Tool.PENCIL) }
            )

            ToolButton(
                tool = Tool.ERASER,
                icon = Icons.Default.AutoFixNormal,
                label = "Borrador",
                isSelected = currentTool == Tool.ERASER,
                onClick = { editorState.selectTool(Tool.ERASER) }
            )

            ToolButton(
                tool = Tool.SMUDGE,
                icon = Icons.Default.BlurOn,
                label = "Difuminar",
                isSelected = currentTool == Tool.SMUDGE,
                onClick = { editorState.selectTool(Tool.SMUDGE) }
            )

            HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.5f), modifier = Modifier.width(28.dp))

            // 5. Selection Tools
            ToolButton(
                tool = Tool.LASSO,
                icon = Icons.Default.Gesture,
                label = "Lazo",
                isSelected = currentTool == Tool.LASSO,
                onClick = { editorState.selectTool(Tool.LASSO) }
            )

            ToolButton(
                tool = Tool.MAGIC_WAND,
                icon = Icons.Default.AutoFixHigh,
                label = "Varita Mágica",
                isSelected = currentTool == Tool.MAGIC_WAND,
                onClick = { editorState.selectTool(Tool.MAGIC_WAND) }
            )

            ToolButton(
                tool = Tool.SELECT,
                icon = Icons.Default.CropFree,
                label = "Selección Rect.",
                isSelected = currentTool == Tool.SELECT,
                onClick = { editorState.selectTool(Tool.SELECT) }
            )

            ToolButton(
                tool = Tool.MANGA_TONE,
                icon = Icons.Default.Texture,
                label = "Tramas Manga",
                isSelected = currentTool == Tool.MANGA_TONE,
                onClick = {
                    editorState.selectTool(Tool.MANGA_TONE)
                    editorState.panelManager.setPanelVisibility("manga_tones", true)
                }
            )

            ToolButton(
                tool = Tool.FRAME_BORDER,
                icon = Icons.Default.Dashboard,
                label = "Viñetas Cómic",
                isSelected = currentTool == Tool.FRAME_BORDER,
                onClick = {
                    editorState.selectTool(Tool.FRAME_BORDER)
                    editorState.panelManager.setPanelVisibility("manga_comic", true)
                }
            )

            ToolButton(
                tool = Tool.SPEECH_BALLOON,
                icon = Icons.Default.ChatBubble,
                label = "Globos Diálogo",
                isSelected = currentTool == Tool.SPEECH_BALLOON,
                onClick = {
                    editorState.selectTool(Tool.SPEECH_BALLOON)
                    editorState.panelManager.setPanelVisibility("manga_comic", true)
                }
            )

            HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.5f), modifier = Modifier.width(28.dp))

            // 6. Fill & Color Tools
            ToolButton(
                tool = Tool.FILL,
                icon = Icons.Default.FormatColorFill,
                label = "Relleno",
                isSelected = currentTool == Tool.FILL,
                onClick = { editorState.selectTool(Tool.FILL) }
            )

            ToolButton(
                tool = Tool.GRADIENT,
                icon = Icons.Default.Gradient,
                label = "Degradado",
                isSelected = currentTool == Tool.GRADIENT,
                onClick = { editorState.selectTool(Tool.GRADIENT) }
            )

            ToolButton(
                tool = Tool.COLOR_PICKER,
                icon = Icons.Default.Colorize,
                label = "Gotero",
                isSelected = currentTool == Tool.COLOR_PICKER,
                onClick = { editorState.selectTool(Tool.COLOR_PICKER) }
            )

            ToolButton(
                tool = Tool.SHAPES,
                icon = Icons.Default.Category,
                label = "Formas",
                isSelected = currentTool == Tool.SHAPES,
                onClick = {
                    editorState.selectTool(Tool.SHAPES)
                    editorState.panelManager.setPanelVisibility("shapes", true)
                }
            )

            HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.5f), modifier = Modifier.width(28.dp))

            // 7. Move & Transform Tools
            ToolButton(
                tool = Tool.MOVE,
                icon = Icons.Default.OpenWith,
                label = "Mover",
                isSelected = currentTool == Tool.MOVE,
                onClick = {
                    editorState.selectTool(Tool.MOVE)
                }
            )

            ToolButton(
                tool = Tool.FREE_TRANSFORM,
                icon = Icons.Default.Transform,
                label = "Transformar",
                isSelected = currentTool == Tool.FREE_TRANSFORM,
                onClick = {
                    editorState.selectTool(Tool.FREE_TRANSFORM)
                }
            )

            ToolButton(
                tool = Tool.PERSPECTIVE,
                icon = Icons.Default.Grid4x4,
                label = "Guías de Perspectiva",
                isSelected = editorState.perspectiveState.enabled,
                onClick = {
                    editorState.perspectiveState.enabled = !editorState.perspectiveState.enabled
                    if (editorState.perspectiveState.enabled) {
                        editorState.triggerGestureFeedback("📐 Perspectiva Activada")
                    } else {
                        editorState.triggerGestureFeedback("Perspectiva Ocultada")
                    }
                }
            )

            HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.5f), modifier = Modifier.width(28.dp))

            // 8. Text & Navigation
            ToolButton(
                tool = Tool.TEXT,
                icon = Icons.Default.Title,
                label = "Texto",
                isSelected = currentTool == Tool.TEXT,
                onClick = {
                    editorState.selectTool(Tool.TEXT)
                    editorState.showTextDialog = true
                }
            )

            ToolButton(
                tool = Tool.HAND,
                icon = Icons.Default.PanTool,
                label = "Mano",
                isSelected = currentTool == Tool.HAND,
                onClick = { editorState.selectTool(Tool.HAND) }
            )

            ToolButton(
                tool = Tool.ZOOM,
                icon = Icons.Default.ZoomIn,
                label = "Zoom",
                isSelected = currentTool == Tool.ZOOM,
                onClick = { editorState.selectTool(Tool.ZOOM) }
            )
        }
    }
}

@Composable
fun ToolButton(
    tool: Tool,
    icon: ImageVector,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(11.dp))
            .then(
                if (isSelected) Modifier.shadow(6.dp, RoundedCornerShape(11.dp))
                else Modifier
            )
            .clickable { onClick() }
            .testTag("tool_btn_${tool.name}"),
        color = if (isSelected) ElegantDarkPrimary else Color.Transparent,
        shape = RoundedCornerShape(11.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isSelected) ElegantDarkOnPrimary else ElegantDarkMuted,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}
