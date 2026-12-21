package com.example.ui.studio10

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddToPhotos
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SubdirectoryArrowRight
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerticalSplit
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BlendMode
import com.example.model.Layer
import com.example.model.LayerFolder
import com.example.model.PanelPosition
import com.example.model.ProjectType
import com.example.state.EditorState
import com.example.ui.panels.AdjustmentsPanel
import com.example.ui.panels.BrushPanel
import com.example.ui.panels.ColorPanel
import com.example.ui.panels.HistoryPanel
import com.example.ui.panels.MangaComicPanel
import com.example.ui.panels.MangaTonePanel
import com.example.ui.panels.TabletPanel
import com.example.ui.panels.TimelapsePanel
import com.example.ui.theme.Studio10Theme
import kotlin.math.roundToInt

private data class Studio10TabItem(
    val id: String,
    val title: String,
    val icon: ImageVector
)

/**
 * STUDIO 1.0 — Inspector Derecho Flotante para Tableta Horizontal.
 * Pestañas redondeadas con vista dividida opcional (Color + Capas),
 * colapsable a una píldora vertical compacta de 52 dp, y paneles táctiles.
 */
@Composable
fun Studio10InspectorDock(
    editorState: EditorState,
    modifier: Modifier = Modifier
) {
    val isAnimation = editorState.document?.projectType == ProjectType.ANIMATION
    val accent = if (isAnimation) Studio10Theme.animAccent else Studio10Theme.drawAccent

    val tabs = remember {
        listOf(
            Studio10TabItem("layers", "Capas", Icons.Rounded.Layers),
            Studio10TabItem("color", "Color", Icons.Rounded.Palette),
            Studio10TabItem("brushes", "Pinceles", Icons.Rounded.Brush),
            Studio10TabItem("adjustments", "Ajustes", Icons.Rounded.Tune),
            Studio10TabItem("history", "Historial", Icons.Rounded.History),
            Studio10TabItem("more", "Estudio", Icons.Rounded.Widgets)
        )
    }

    val targetWidth = if (editorState.studio10InspectorCollapsed) {
        Studio10Theme.inspectorCollapsedWidth
    } else {
        Studio10Theme.inspectorDefaultWidth
    }
    val animatedWidth by animateDpAsState(targetValue = targetWidth, label = "studio10_inspector_w")

    Surface(
        modifier = modifier
            .width(animatedWidth)
            .fillMaxHeight()
            .padding(end = 10.dp, bottom = 10.dp)
            .border(1.dp, Studio10Theme.border, Studio10Theme.deckCorner),
        shape = Studio10Theme.deckCorner,
        color = Studio10Theme.deckSurface
    ) {
        if (editorState.studio10InspectorCollapsed) {
            // Collapsed Slim Icon Pill Strip
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = { editorState.studio10InspectorCollapsed = false },
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("studio10_inspector_toggle")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronLeft,
                        contentDescription = "Expandir Inspector",
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tabs.forEach { tab ->
                        val isActive = editorState.studio10InspectorTab == tab.id
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(Studio10Theme.toolCorner)
                                .background(if (isActive) accent.copy(alpha = 0.2f) else Studio10Theme.cardSurface)
                                .clickable {
                                    editorState.studio10InspectorTab = tab.id
                                    editorState.studio10InspectorCollapsed = false
                                }
                                .testTag("studio10_tab_${tab.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.title,
                                tint = if (isActive) accent else Studio10Theme.textSecondary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
            }
        } else {
            // Expanded Floating Studio 1.0 Inspector
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Header Bar: Tab Pills + Collapse + Split + Detach
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        tabs.forEach { tab ->
                            val isActive = editorState.studio10InspectorTab == tab.id
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(Studio10Theme.toolCorner)
                                    .background(if (isActive) accent else Studio10Theme.cardSurface)
                                    .clickable { editorState.studio10InspectorTab = tab.id }
                                    .testTag("studio10_tab_${tab.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.title,
                                    tint = if (isActive) Color.White else Studio10Theme.textSecondary,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Split View (Color + Capas)
                        IconButton(
                            onClick = { editorState.studio10SplitMode = !editorState.studio10SplitMode },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerticalSplit,
                                contentDescription = "Vista dividida",
                                tint = if (editorState.studio10SplitMode) accent else Studio10Theme.textMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        // Detach active panel
                        IconButton(
                            onClick = { detachStudio10Panel(editorState.studio10InspectorTab, editorState) },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = "Desacoplar panel",
                                tint = Studio10Theme.textMuted,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        // Collapse inspector
                        IconButton(
                            onClick = { editorState.studio10InspectorCollapsed = true },
                            modifier = Modifier
                                .size(28.dp)
                                .testTag("studio10_inspector_toggle")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = "Colapsar Inspector",
                                tint = Studio10Theme.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(color = Studio10Theme.border)

                // Body Content (Split Mode or Full Height Single Tab)
                if (editorState.studio10SplitMode) {
                    Box(modifier = Modifier.weight(0.46f).fillMaxWidth()) {
                        ColorPanel(editorState = editorState)
                    }
                    HorizontalDivider(color = accent.copy(alpha = 0.4f), thickness = 1.5.dp)
                    Box(modifier = Modifier.weight(0.54f).fillMaxWidth()) {
                        Studio10LayersContent(editorState = editorState, accent = accent)
                    }
                } else {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when (editorState.studio10InspectorTab) {
                            "layers" -> Studio10LayersContent(editorState = editorState, accent = accent)
                            "color" -> ColorPanel(editorState = editorState)
                            "brushes" -> BrushPanel(editorState = editorState)
                            "adjustments" -> AdjustmentsPanel(editorState = editorState)
                            "history" -> HistoryPanel(editorState = editorState)
                            "more" -> Studio10MoreModulesPanel(editorState = editorState, accent = accent)
                            else -> Studio10LayersContent(editorState = editorState, accent = accent)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Studio10MoreModulesPanel(
    editorState: EditorState,
    accent: Color
) {
    var subModule by remember { mutableStateOf("timelapse") }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                "timelapse" to "Timelapse",
                "tablet" to "Tableta",
                "comic" to "Cómic",
                "tones" to "Tramas"
            ).forEach { (id, label) ->
                val active = subModule == id
                Surface(
                    modifier = Modifier
                        .clip(Studio10Theme.pillCorner)
                        .clickable { subModule = id },
                    color = if (active) accent else Studio10Theme.cardSurface
                ) {
                    Text(
                        text = label,
                        color = if (active) Color.White else Studio10Theme.textSecondary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
        HorizontalDivider(color = Studio10Theme.border)
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (subModule) {
                "timelapse" -> TimelapsePanel(editorState = editorState)
                "tablet" -> TabletPanel(editorState = editorState)
                "comic" -> MangaComicPanel(editorState = editorState)
                "tones" -> MangaTonePanel(editorState = editorState)
            }
        }
    }
}

/**
 * Panel de Capas táctil estilo Studio 1.0 con tarjetas redondeadas y controles grandes.
 */
@Composable
fun Studio10LayersContent(
    editorState: EditorState,
    accent: Color
) {
    val doc = editorState.document ?: return
    val activeLayer = doc.layers.find { it.id == doc.activeLayerId }
    var showBlendMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Header Card: Blend Mode + Opacity + Quick Locks
        Surface(
            shape = Studio10Theme.cardCorner,
            color = Studio10Theme.cardSurface,
            border = androidx.compose.foundation.BorderStroke(1.dp, Studio10Theme.border)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Blend Mode Pill
                    Box {
                        Surface(
                            modifier = Modifier
                                .clip(Studio10Theme.pillCorner)
                                .clickable { showBlendMenu = true }
                                .border(1.dp, Studio10Theme.border, Studio10Theme.pillCorner),
                            color = Studio10Theme.pillSurface
                        ) {
                            Text(
                                text = activeLayer?.blendMode?.label ?: "Normal",
                                color = Studio10Theme.textPrimary,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = showBlendMenu,
                            onDismissRequest = { showBlendMenu = false },
                            modifier = Modifier.background(Studio10Theme.cardSurface)
                        ) {
                            BlendMode.entries.forEach { mode ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = mode.label,
                                            color = if (activeLayer?.blendMode == mode) accent else Studio10Theme.textPrimary,
                                            fontSize = 11.5.sp
                                        )
                                    },
                                    onClick = {
                                        activeLayer?.let { editorState.setLayerBlendMode(it.id, mode) }
                                        showBlendMenu = false
                                    }
                                )
                            }
                        }
                    }

                    // Alpha Lock & Layer Lock Pills
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Surface(
                            modifier = Modifier
                                .clip(Studio10Theme.pillCorner)
                                .clickable { activeLayer?.let { editorState.toggleAlphaLock(it.id) } },
                            color = if (activeLayer?.alphaLocked == true) accent.copy(alpha = 0.25f) else Studio10Theme.pillSurface
                        ) {
                            Text(
                                text = "Alfa",
                                color = if (activeLayer?.alphaLocked == true) accent else Studio10Theme.textSecondary,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Surface(
                            modifier = Modifier
                                .clip(Studio10Theme.pillCorner)
                                .clickable { activeLayer?.let { editorState.toggleLayerLock(it.id) } },
                            color = if (activeLayer?.locked == true) accent.copy(alpha = 0.25f) else Studio10Theme.pillSurface
                        ) {
                            Icon(
                                imageVector = if (activeLayer?.locked == true) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                contentDescription = "Bloquear capa",
                                tint = if (activeLayer?.locked == true) accent else Studio10Theme.textSecondary,
                                modifier = Modifier
                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                                    .size(13.dp)
                            )
                        }
                    }
                }

                // Layer Opacity Slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Opac.",
                        color = Studio10Theme.textMuted,
                        fontSize = 10.sp
                    )
                    Slider(
                        value = activeLayer?.opacity ?: 1f,
                        onValueChange = { op -> activeLayer?.let { editorState.setLayerOpacity(it.id, op) } },
                        modifier = Modifier
                            .weight(1f)
                            .height(22.dp),
                        colors = SliderDefaults.colors(
                            thumbColor = accent,
                            activeTrackColor = accent,
                            inactiveTrackColor = Studio10Theme.stageBg
                        )
                    )
                    Text(
                        text = "${((activeLayer?.opacity ?: 1f) * 100).roundToInt()}%",
                        color = accent,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(34.dp)
                    )
                }
            }
        }

        // Layer Cards List
        val reversedLayers = remember(doc.layers) { doc.layers.reversed() }
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            items(doc.folders, key = { "s10_folder_${it.id}" }) { folder ->
                Studio10FolderCard(folder = folder, editorState = editorState, accent = accent)
            }
            items(reversedLayers, key = { "s10_layer_${it.id}" }) { layer ->
                Studio10LayerCard(
                    layer = layer,
                    isActive = layer.id == doc.activeLayerId,
                    accent = accent,
                    editorState = editorState
                )
            }
        }

        // Bottom Floating Layer Actions Capsule
        Surface(
            shape = Studio10Theme.pillCorner,
            color = Studio10Theme.cardSurface,
            border = androidx.compose.foundation.BorderStroke(1.dp, Studio10Theme.border)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                IconButton(onClick = { editorState.addLayer() }, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Add, contentDescription = "Nueva capa", tint = accent, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = { editorState.createFolder() }, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.CreateNewFolder, contentDescription = "Nuevo grupo", tint = Studio10Theme.textPrimary, modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = { activeLayer?.let { editorState.addLayerMask(it.id) } },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(Icons.Rounded.AddToPhotos, contentDescription = "Máscara", tint = Studio10Theme.textPrimary, modifier = Modifier.size(17.dp))
                }
                IconButton(
                    onClick = { activeLayer?.let { editorState.duplicateLayer(it.id) } },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicar", tint = Studio10Theme.textPrimary, modifier = Modifier.size(17.dp))
                }
                IconButton(
                    onClick = { activeLayer?.let { editorState.deleteLayer(it.id) } },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Eliminar", tint = Studio10Theme.dangerAccent, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun Studio10LayerCard(
    layer: Layer,
    isActive: Boolean,
    accent: Color,
    editorState: EditorState
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(Studio10Theme.cardCorner)
            .clickable {
                editorState.document?.let { editorState.document = it.copy(activeLayerId = layer.id) }
            }
            .border(
                width = if (isActive) 1.5.dp else 1.dp,
                color = if (isActive) accent else Studio10Theme.borderSubtle,
                shape = Studio10Theme.cardCorner
            )
            .testTag("studio10_layer_card_${layer.id}"),
        color = if (isActive) accent.copy(alpha = 0.14f) else Studio10Theme.cardSurface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (layer.isClippingMask) {
                Icon(
                    imageVector = Icons.Rounded.SubdirectoryArrowRight,
                    contentDescription = "Recorte",
                    tint = accent,
                    modifier = Modifier.size(14.dp)
                )
            }

            // Rounded Checkerboard Thumbnail
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(Studio10Theme.toolCorner)
                    .border(1.dp, Studio10Theme.border, Studio10Theme.toolCorner)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val step = 6.dp.toPx()
                    val cols = (size.width / step).toInt() + 1
                    val rows = (size.height / step).toInt() + 1
                    for (c in 0 until cols) {
                        for (r in 0 until rows) {
                            val checker = if ((c + r) % 2 == 0) Color(0xFF2B3242) else Color(0xFF3E475C)
                            drawRect(checker, Offset(c * step, r * step), Size(step, step))
                        }
                    }
                }
                val thumbRevision = editorState.thumbnailManager.thumbnailRevision
                val thumbnailBmp = remember(layer.id, thumbRevision) {
                    editorState.thumbnailManager.getThumbnail(layer)
                }
                thumbnailBmp?.takeIf { !it.isRecycled }?.let { bmp ->
                    val imgBitmap = remember(bmp) { bmp.asImageBitmap() }
                    Image(
                        bitmap = imgBitmap,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = layer.name,
                    color = if (isActive) Color.White else Studio10Theme.textPrimary,
                    fontSize = 11.5.sp,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${layer.blendMode.label} · ${(layer.opacity * 100).roundToInt()}%",
                    color = Studio10Theme.textMuted,
                    fontSize = 9.5.sp,
                    maxLines = 1
                )
            }

            if (layer.locked) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "Bloqueada",
                    tint = accent,
                    modifier = Modifier.size(14.dp)
                )
            }

            IconButton(
                onClick = { editorState.toggleLayerVisibility(layer.id) },
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = if (layer.visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                    contentDescription = "Visibilidad",
                    tint = if (layer.visible) Studio10Theme.textPrimary else Studio10Theme.textMuted,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}

@Composable
private fun Studio10FolderCard(
    folder: LayerFolder,
    editorState: EditorState,
    accent: Color
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(Studio10Theme.cardCorner)
            .border(1.dp, Studio10Theme.border, Studio10Theme.cardCorner),
        color = Studio10Theme.pillSurface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = if (folder.isExpanded) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = Studio10Theme.textSecondary,
                modifier = Modifier
                    .size(18.dp)
                    .clickable { editorState.toggleFolderExpanded(folder.id) }
            )
            Icon(
                imageVector = if (folder.isExpanded) Icons.Rounded.FolderOpen else Icons.Rounded.Folder,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = folder.name,
                color = Studio10Theme.textPrimary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { editorState.toggleFolderVisibility(folder.id) },
                modifier = Modifier.size(26.dp)
            ) {
                Icon(
                    imageVector = if (folder.visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                    contentDescription = "Visibilidad carpeta",
                    tint = if (folder.visible) Studio10Theme.textPrimary else Studio10Theme.textMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

private fun detachStudio10Panel(tabId: String, editorState: EditorState) {
    val panelId = when (tabId) {
        "layers" -> "layers"
        "color" -> "color"
        "brushes" -> "brush"
        "adjustments" -> "adjustments"
        "history" -> "history"
        else -> "timelapse"
    }
    editorState.panelManager.setPosition(panelId, PanelPosition.FLOATING)
    editorState.panelManager.setPanelVisibility(panelId, true)
}
