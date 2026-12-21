package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tablet
import androidx.compose.material.icons.filled.Texture
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VerticalSplit
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.PanelPosition
import com.example.state.EditorState
import com.example.ui.animation.TimelinePanel
import com.example.ui.panels.AdjustmentsPanel
import com.example.ui.panels.BrushPanel
import com.example.ui.panels.ColorPanel
import com.example.ui.panels.HistoryPanel
import com.example.ui.panels.MangaComicPanel
import com.example.ui.panels.PsLayersPanel
import com.example.ui.panels.TabletPanel
import com.example.ui.panels.TimelapsePanel
import com.example.ui.theme.PsTheme

data class PsDockTab(
    val id: String,
    val title: String,
    val icon: ImageVector
)

/**
 * 5. Dock derecho estilo Photoshop (280-320 dp) con paneles apilables y colapsables:
 * Pestañas con icono: Capas, Color, Ajustes, Historial, Pinceles, Animación, Timelapse, Tableta, Manga.
 * Redimensionable con arrastre de borde, colapsable a tira de iconos de 46 dp,
 * y opción de desacoplar a ventana flotante.
 */
@Composable
fun PsDockRight(
    editorState: EditorState,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var isSplitMode by remember { mutableStateOf(false) }
    var secondaryTab by remember { mutableStateOf("color") }

    val tabs = remember {
        listOf(
            PsDockTab("layers", "Capas", Icons.Default.Layers),
            PsDockTab("color", "Color", Icons.Default.ColorLens),
            PsDockTab("adjustments", "Ajustes", Icons.Default.Tune),
            PsDockTab("history", "Historial", Icons.Default.History),
            PsDockTab("brushes", "Pinceles", Icons.Default.Brush),
            PsDockTab("animation", "Animación", Icons.Default.Movie),
            PsDockTab("timelapse", "Timelapse", Icons.Default.Videocam),
            PsDockTab("tablet", "Tableta", Icons.Default.Tablet),
            PsDockTab("manga", "Cómic", Icons.Default.Texture)
        )
    }

    val animatedWidth by animateDpAsState(
        targetValue = if (editorState.isDockCollapsed) PsTheme.dockCollapsedWidth else editorState.dockWidth,
        label = "dock_width"
    )

    Row(
        modifier = modifier
            .width(animatedWidth)
            .fillMaxHeight()
            .border(width = 1.dp, color = PsTheme.border)
            .background(PsTheme.panelBg)
    ) {
        // Drag Resize Handle on the left edge (when expanded)
        if (!editorState.isDockCollapsed) {
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .fillMaxHeight()
                    .background(PsTheme.border.copy(alpha = 0.5f))
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { _, dragAmount ->
                            // Dragging left increases dock width; dragging right decreases it
                            val deltaDp = with(density) { -dragAmount.toDp() }
                            editorState.dockWidth = (editorState.dockWidth + deltaDp).coerceIn(240.dp, 440.dp)
                        }
                    }
            )
        }

        // Icon Strip Bar (for switching tabs or expanding when collapsed)
        Surface(
            modifier = Modifier
                .width(44.dp)
                .fillMaxHeight()
                .border(width = 0.5.dp, color = PsTheme.border),
            color = PsTheme.barBg
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Collapse / Expand toggle button at top
                IconButton(
                    onClick = { editorState.isDockCollapsed = !editorState.isDockCollapsed },
                    modifier = Modifier.size(36.dp).testTag("ps_dock_toggle_collapse")
                ) {
                    Icon(
                        imageVector = if (editorState.isDockCollapsed) Icons.Default.ChevronLeft else Icons.Default.ChevronRight,
                        contentDescription = if (editorState.isDockCollapsed) "Expandir dock" else "Colapsar dock",
                        tint = PsTheme.text,
                        modifier = Modifier.size(18.dp)
                    )
                }

                HorizontalDivider(color = PsTheme.border, modifier = Modifier.padding(horizontal = 4.dp))

                // Panel Icons
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    tabs.forEach { tab ->
                        val isSelected = editorState.activeDockTab == tab.id && !editorState.isDockCollapsed
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(PsTheme.shapeCornerSm)
                                .clickable {
                                    if (editorState.isDockCollapsed) {
                                        editorState.isDockCollapsed = false
                                        editorState.activeDockTab = tab.id
                                    } else {
                                        if (editorState.activeDockTab == tab.id) {
                                            editorState.isDockCollapsed = true
                                        } else {
                                            editorState.activeDockTab = tab.id
                                        }
                                    }
                                }
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) PsTheme.accent else Color.Transparent,
                                    shape = PsTheme.shapeCornerSm
                                )
                                .testTag("ps_dock_tab_${tab.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.title,
                                tint = if (isSelected) PsTheme.accent else PsTheme.textSecondary,
                                modifier = Modifier.size(PsTheme.iconSize)
                            )
                        }
                    }
                }

                // Split Mode toggle icon at bottom
                IconButton(
                    onClick = { isSplitMode = !isSplitMode },
                    modifier = Modifier.size(36.dp).testTag("ps_dock_split_toggle")
                ) {
                    Icon(
                        imageVector = Icons.Default.VerticalSplit,
                        contentDescription = "Panel dividido",
                        tint = if (isSplitMode) PsTheme.accent else PsTheme.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Active Panel Body (visible only when NOT collapsed)
        if (!editorState.isDockCollapsed) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                // If Split mode is enabled, show primary panel on top and secondary on bottom
                if (isSplitMode) {
                    // Top Section
                    Box(modifier = Modifier.weight(0.5f).fillMaxWidth()) {
                        DockPanelContent(
                            tabId = secondaryTab,
                            editorState = editorState,
                            onDetach = { detachToFloating(secondaryTab, editorState) }
                        )
                    }
                    HorizontalDivider(color = PsTheme.border, thickness = 2.dp)
                    // Bottom Section
                    Box(modifier = Modifier.weight(0.5f).fillMaxWidth()) {
                        DockPanelContent(
                            tabId = editorState.activeDockTab,
                            editorState = editorState,
                            onDetach = { detachToFloating(editorState.activeDockTab, editorState) }
                        )
                    }
                } else {
                    // Single Panel Full Height
                    DockPanelContent(
                        tabId = editorState.activeDockTab,
                        editorState = editorState,
                        onDetach = { detachToFloating(editorState.activeDockTab, editorState) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DockPanelContent(
    tabId: String,
    editorState: EditorState,
    onDetach: () -> Unit
) {
    val panelTitle = when (tabId) {
        "layers" -> "Capas"
        "color" -> "Color y Muestras"
        "adjustments" -> "Ajustes de Imagen"
        "history" -> "Historial de Acciones"
        "brushes" -> "Biblioteca de Pinceles"
        "animation" -> "Animación y Línea de Tiempo"
        "timelapse" -> "Timelapse del Dibujo"
        "tablet" -> "Tableta y Stylus"
        "manga" -> "Viñetas y Globos Cómic"
        else -> "Panel"
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Sub-panel header
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .border(0.5.dp, PsTheme.border),
            color = PsTheme.barBg
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = panelTitle.uppercase(),
                    color = PsTheme.textSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )

                // Detach button (Desacoplar a ventana flotante)
                IconButton(
                    onClick = onDetach,
                    modifier = Modifier.size(22.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = "Desacoplar a ventana flotante",
                        tint = PsTheme.textSecondary,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }

        // Panel Body Content
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when (tabId) {
                "layers" -> PsLayersPanel(editorState = editorState)
                "color" -> ColorPanel(editorState = editorState)
                "adjustments" -> AdjustmentsPanel(editorState = editorState)
                "history" -> HistoryPanel(editorState = editorState)
                "brushes" -> BrushPanel(editorState = editorState)
                "animation" -> TimelinePanel(editorState = editorState)
                "timelapse" -> TimelapsePanel(editorState = editorState)
                "tablet" -> TabletPanel(editorState = editorState)
                "manga" -> MangaComicPanel(editorState = editorState)
                else -> PsLayersPanel(editorState = editorState)
            }
        }
    }
}

private fun detachToFloating(tabId: String, editorState: EditorState) {
    val panelId = when (tabId) {
        "layers" -> "layers"
        "color" -> "color"
        "adjustments" -> "adjustments"
        "history" -> "history"
        "brushes" -> "brush"
        "timelapse" -> "timelapse"
        "tablet" -> "tablet_settings"
        "manga" -> "manga_comic"
        else -> tabId
    }
    editorState.panelManager.setPosition(panelId, PanelPosition.FLOATING)
    editorState.panelManager.setPanelVisibility(panelId, true)
}
