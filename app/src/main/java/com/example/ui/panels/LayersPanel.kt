package com.example.ui.panels

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.InvertColors
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Masks
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.SubdirectoryArrowRight
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.model.BlendMode
import com.example.model.Layer
import com.example.model.LayerFolder
import com.example.state.EditorState

@Composable
fun LayersPanel(editorState: EditorState) {
    val doc = editorState.document ?: return
    val theme = editorState.appTheme
    val activeLayer = doc.layers.find { it.id == doc.activeLayerId }

    var showRenameDialogForLayer by remember { mutableStateOf<Layer?>(null) }
    var showMoreMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 4.dp, vertical = 2.dp)
    ) {
        // ============================================================
        // 🌟 HEADER TOOLBAR
        // ============================================================
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp, start = 2.dp, end = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = theme.primary.copy(alpha = 0.18f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Layers,
                            contentDescription = null,
                            tint = theme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "CAPAS (${doc.layers.size})",
                            color = theme.primary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        )
                    }
                }
            }

            // Action Buttons
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Add Layer
                IconButton(
                    onClick = { editorState.addLayer() },
                    modifier = Modifier
                        .size(28.dp)
                        .testTag("add_layer_btn")
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = "Nueva Capa",
                        tint = theme.primary,
                        modifier = Modifier.size(19.dp)
                    )
                }

                // Add Folder
                IconButton(
                    onClick = { editorState.createFolder() },
                    modifier = Modifier
                        .size(28.dp)
                        .testTag("add_folder_btn")
                ) {
                    Icon(
                        Icons.Default.CreateNewFolder,
                        contentDescription = "Nueva Carpeta",
                        tint = theme.muted,
                        modifier = Modifier.size(17.dp)
                    )
                }

                // Duplicate Layer
                IconButton(
                    onClick = { activeLayer?.let { editorState.duplicateLayer(it.id) } },
                    enabled = activeLayer != null,
                    modifier = Modifier
                        .size(28.dp)
                        .testTag("duplicate_layer_btn")
                ) {
                    Icon(
                        Icons.Default.ContentCopy,
                        contentDescription = "Duplicar Capa",
                        tint = if (activeLayer != null) theme.muted else theme.muted.copy(alpha = 0.3f),
                        modifier = Modifier.size(15.dp)
                    )
                }

                // Merge Down
                IconButton(
                    onClick = { activeLayer?.let { editorState.mergeDownLayer(it.id) } },
                    enabled = activeLayer != null && doc.layers.indexOf(activeLayer) > 0,
                    modifier = Modifier
                        .size(28.dp)
                        .testTag("merge_layer_btn")
                ) {
                    Icon(
                        Icons.Default.MergeType,
                        contentDescription = "Combinar Abajo",
                        tint = if (activeLayer != null && doc.layers.indexOf(activeLayer) > 0) theme.muted else theme.muted.copy(alpha = 0.3f),
                        modifier = Modifier.size(15.dp)
                    )
                }

                // More Menu
                Box {
                    IconButton(
                        onClick = { showMoreMenu = true },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            Icons.Default.MoreVert,
                            contentDescription = "Más opciones",
                            tint = theme.muted,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = showMoreMenu,
                        onDismissRequest = { showMoreMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Renombrar capa activa", fontSize = 12.sp) },
                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            onClick = {
                                showRenameDialogForLayer = activeLayer
                                showMoreMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Aplanar todas las capas", fontSize = 12.sp) },
                            leadingIcon = { Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            onClick = {
                                editorState.flattenLayers()
                                showMoreMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Invertir colores de capa", fontSize = 12.sp) },
                            leadingIcon = { Icon(Icons.Default.InvertColors, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            onClick = {
                                editorState.invertActiveLayerColors()
                                showMoreMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Eliminar capa activa", fontSize = 12.sp, color = Color(0xFFEF5350)) },
                            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFFEF5350), modifier = Modifier.size(16.dp)) },
                            enabled = doc.layers.size > 1,
                            onClick = {
                                activeLayer?.let { editorState.deleteLayer(it.id) }
                                showMoreMenu = false
                            }
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = theme.border.copy(alpha = 0.5f), thickness = 0.8.dp)

        // ============================================================
        // 🎛️ ACTIVE LAYER INSPECTOR & CONTROLS
        // ============================================================
        if (activeLayer != null) {
            val layerIndex = doc.layers.indexOf(activeLayer)
            val canClip = layerIndex > 0

            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = theme.surfaceContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .border(1.dp, theme.primary.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    // Row 1: Opacity Label + Percentage Chip & Blend Mode Selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Opacidad",
                                color = theme.muted,
                                fontSize = 11.sp
                            )
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = theme.surface
                            ) {
                                Text(
                                    text = "${(activeLayer.opacity * 100).toInt()}%",
                                    color = theme.primary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }

                        // Blend Mode Selector Button
                        var blendMenuExpanded by remember { mutableStateOf(false) }
                        Box {
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { blendMenuExpanded = true }
                                    .border(1.dp, theme.border, RoundedCornerShape(6.dp)),
                                color = theme.surface
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = activeLayer.blendMode.label,
                                        color = theme.primary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Icon(
                                        Icons.Default.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = theme.primary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = blendMenuExpanded,
                                onDismissRequest = { blendMenuExpanded = false }
                            ) {
                                BlendMode.values().forEach { mode ->
                                    val isCurrent = activeLayer.blendMode == mode
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = mode.label,
                                                fontSize = 12.sp,
                                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isCurrent) theme.primary else theme.text
                                            )
                                        },
                                        trailingIcon = {
                                            if (isCurrent) {
                                                Icon(Icons.Default.Check, contentDescription = null, tint = theme.primary, modifier = Modifier.size(14.dp))
                                            }
                                        },
                                        onClick = {
                                            editorState.setLayerBlendMode(activeLayer.id, mode)
                                            blendMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Opacity Slider
                    Slider(
                        value = activeLayer.opacity,
                        onValueChange = { editorState.setLayerOpacity(activeLayer.id, it) },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = theme.primary,
                            activeTrackColor = theme.primary,
                            inactiveTrackColor = theme.border.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(26.dp)
                            .testTag("layer_opacity_slider")
                    )

                    Spacer(Modifier.height(4.dp))

                    // Row 2: Clipping Mask & Alpha Lock Quick Badges
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Clipping Mask Toggle
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .border(
                                    1.dp,
                                    if (activeLayer.clipToBelow) theme.primary else theme.border,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable(enabled = canClip) {
                                    editorState.toggleClippingMask(activeLayer.id)
                                }
                                .testTag("toggle_clipping_mask_btn"),
                            color = if (activeLayer.clipToBelow) theme.primary.copy(alpha = 0.22f) else theme.surface
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SubdirectoryArrowRight,
                                    contentDescription = "Máscara de Recorte",
                                    tint = if (activeLayer.clipToBelow) theme.primary else if (canClip) theme.muted else theme.muted.copy(alpha = 0.3f),
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (activeLayer.clipToBelow) "Recortada ✓" else "Recortar Abajo",
                                    color = if (activeLayer.clipToBelow) theme.primary else if (canClip) theme.text else theme.muted.copy(alpha = 0.4f),
                                    fontSize = 10.sp,
                                    fontWeight = if (activeLayer.clipToBelow) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }

                        // Alpha Lock Toggle
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .border(
                                    1.dp,
                                    if (activeLayer.alphaLocked) theme.primary else theme.border,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable {
                                    editorState.toggleAlphaLock(activeLayer.id)
                                },
                            color = if (activeLayer.alphaLocked) theme.primary.copy(alpha = 0.22f) else theme.surface
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (activeLayer.alphaLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                    contentDescription = "Bloqueo Alfa",
                                    tint = if (activeLayer.alphaLocked) theme.primary else theme.muted,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (activeLayer.alphaLocked) "Alfa Bloq ✓" else "Bloqueo Alfa",
                                    color = if (activeLayer.alphaLocked) theme.primary else theme.text,
                                    fontSize = 10.sp,
                                    fontWeight = if (activeLayer.alphaLocked) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }

                    // Row 3: Folder Assignment & Clear Layer
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Folder Selector
                        var folderMenuExpanded by remember { mutableStateOf(false) }
                        val currentFolderName = doc.folders.find { it.id == activeLayer.parentFolderId }?.name ?: "Sin Carpeta"
                        Box(modifier = Modifier.weight(1f)) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                                    .clickable { folderMenuExpanded = true }
                                    .testTag("select_folder_dropdown"),
                                color = theme.surface
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Folder,
                                        contentDescription = "Carpeta",
                                        tint = theme.primary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = currentFolderName,
                                        color = theme.text,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = folderMenuExpanded,
                                onDismissRequest = { folderMenuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Sin Carpeta (Raíz)", fontSize = 11.sp) },
                                    onClick = {
                                        editorState.moveLayerToFolder(activeLayer.id, null)
                                        folderMenuExpanded = false
                                    }
                                )
                                doc.folders.forEach { folder ->
                                    DropdownMenuItem(
                                        text = { Text("📁 ${folder.name}", fontSize = 11.sp) },
                                        onClick = {
                                            editorState.moveLayerToFolder(activeLayer.id, folder.id)
                                            folderMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        // Clear Button
                        Surface(
                            modifier = Modifier
                                .weight(0.7f)
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.dp, Color(0xFFEF5350).copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                .clickable { editorState.clearActiveLayer() },
                            color = theme.surface
                        ) {
                            Text(
                                text = "Limpiar",
                                color = Color(0xFFEF5350),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(vertical = 4.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }

                    // Row 4: Layer Mask Controls (if mask exists or add mask button)
                    Spacer(Modifier.height(6.dp))
                    if (activeLayer.maskBitmap == null) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.dp, theme.border.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                .clickable { editorState.addLayerMask(activeLayer.id) }
                                .testTag("add_layer_mask_btn"),
                            color = theme.surface
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Masks,
                                    contentDescription = "Añadir Máscara",
                                    tint = theme.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "＋ Añadir Máscara de Capa",
                                    color = theme.primary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(theme.surface, RoundedCornerShape(8.dp))
                                .border(1.dp, theme.primary.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                .padding(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.Masks, contentDescription = null, tint = theme.primary, modifier = Modifier.size(12.dp))
                                    Text("Máscara de Capa", color = theme.text, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                                Text(
                                    text = if (activeLayer.maskEnabled) "Activa ✓" else "Desactivada",
                                    color = if (activeLayer.maskEnabled) theme.primary else theme.muted,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.clickable { editorState.toggleLayerMask(activeLayer.id) }
                                )
                            }

                            Spacer(Modifier.height(4.dp))

                            // Switch Drawing Target: Layer Pixels vs Mask Pixels
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(6.dp))
                                        .border(1.dp, if (!activeLayer.isMaskActive) theme.primary else theme.border, RoundedCornerShape(6.dp))
                                        .clickable { editorState.setMaskEditingActive(activeLayer.id, false) },
                                    color = if (!activeLayer.isMaskActive) theme.primary.copy(alpha = 0.22f) else theme.surfaceContainer
                                ) {
                                    Text(
                                        text = "🎨 Dibujar Capa",
                                        color = if (!activeLayer.isMaskActive) theme.primary else theme.muted,
                                        fontSize = 9.sp,
                                        fontWeight = if (!activeLayer.isMaskActive) FontWeight.Bold else FontWeight.Normal,
                                        modifier = Modifier.padding(vertical = 4.dp, horizontal = 4.dp),
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                }

                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(6.dp))
                                        .border(1.dp, if (activeLayer.isMaskActive) theme.primary else theme.border, RoundedCornerShape(6.dp))
                                        .clickable { editorState.setMaskEditingActive(activeLayer.id, true) },
                                    color = if (activeLayer.isMaskActive) theme.primary.copy(alpha = 0.22f) else theme.surfaceContainer
                                ) {
                                    Text(
                                        text = "🎭 Dibujar Máscara",
                                        color = if (activeLayer.isMaskActive) theme.primary else theme.muted,
                                        fontSize = 9.sp,
                                        fontWeight = if (activeLayer.isMaskActive) FontWeight.Bold else FontWeight.Normal,
                                        modifier = Modifier.padding(vertical = 4.dp, horizontal = 4.dp),
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                }
                            }

                            Spacer(Modifier.height(3.dp))

                            // Mask Action Buttons
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                TextButton(
                                    onClick = { editorState.invertLayerMask(activeLayer.id) },
                                    modifier = Modifier.weight(1f).height(22.dp)
                                ) {
                                    Text("Invertir", fontSize = 9.sp, color = theme.muted)
                                }
                                TextButton(
                                    onClick = { editorState.applyLayerMask(activeLayer.id) },
                                    modifier = Modifier.weight(1f).height(22.dp)
                                ) {
                                    Text("Aplicar", fontSize = 9.sp, color = theme.primary)
                                }
                                TextButton(
                                    onClick = { editorState.deleteLayerMask(activeLayer.id) },
                                    modifier = Modifier.weight(1f).height(22.dp)
                                ) {
                                    Text("Eliminar", fontSize = 9.sp, color = Color(0xFFEF5350))
                                }
                            }
                        }
                    }
                }
            }
        }

        // ============================================================
        // 📋 LAYERS & FOLDERS LIST
        // ============================================================
        val layersByFolder = remember(doc.layers) { doc.layers.groupBy { it.parentFolderId } }
        val folderLayersReversed = remember(layersByFolder, doc.folders) {
            doc.folders.associate { folder ->
                folder.id to layersByFolder[folder.id].orEmpty().reversed()
            }
        }
        val rootLayersReversed = remember(layersByFolder) {
            layersByFolder[null].orEmpty().reversed()
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Folders section
            doc.folders.forEach { folder ->
                val folderLayers = folderLayersReversed[folder.id].orEmpty()
                item(key = "folder_${folder.id}") {
                    FolderHeaderRow(
                        folder = folder,
                        layerCount = folderLayers.size,
                        theme = theme,
                        onToggleExpand = { editorState.toggleFolderExpanded(folder.id) },
                        onToggleVisibility = { editorState.toggleFolderVisibility(folder.id) },
                        onToggleLock = { editorState.toggleFolderLock(folder.id) },
                        onDelete = { editorState.deleteFolder(folder.id) }
                    )
                }

                if (folder.isExpanded) {
                    items(folderLayers, key = { "fl_${it.id}" }) { layer ->
                        val isSelected = layer.id == doc.activeLayerId
                        LayerItemCard(
                            layer = layer,
                            isSelected = isSelected,
                            isInFolder = true,
                            editorState = editorState,
                            onSelect = {
                                editorState.document = doc.copy(activeLayerId = layer.id)
                            },
                            onRename = { showRenameDialogForLayer = layer },
                            onToggleVisibility = { editorState.toggleLayerVisibility(layer.id) },
                            onToggleLock = { editorState.toggleLayerLock(layer.id) },
                            onToggleClipping = { editorState.toggleClippingMask(layer.id) },
                            onMoveUp = { editorState.moveLayerUp(layer.id) },
                            onMoveDown = { editorState.moveLayerDown(layer.id) }
                        )
                    }
                }
            }

            // Root layers
            if (doc.folders.isNotEmpty() && rootLayersReversed.isNotEmpty()) {
                item {
                    Text(
                        text = "CAPAS PRINCIPALES",
                        color = theme.muted.copy(alpha = 0.7f),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                        modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                    )
                }
            }

            items(rootLayersReversed, key = { "rl_${it.id}" }) { layer ->
                val isSelected = layer.id == doc.activeLayerId
                LayerItemCard(
                    layer = layer,
                    isSelected = isSelected,
                    isInFolder = false,
                    editorState = editorState,
                    onSelect = {
                        editorState.document = doc.copy(activeLayerId = layer.id)
                    },
                    onRename = { showRenameDialogForLayer = layer },
                    onToggleVisibility = { editorState.toggleLayerVisibility(layer.id) },
                    onToggleLock = { editorState.toggleLayerLock(layer.id) },
                    onToggleClipping = { editorState.toggleClippingMask(layer.id) },
                    onMoveUp = { editorState.moveLayerUp(layer.id) },
                    onMoveDown = { editorState.moveLayerDown(layer.id) }
                )
            }
        }
    }

    // Rename Layer Dialog
    showRenameDialogForLayer?.let { layer ->
        var renameText by remember { mutableStateOf(layer.name) }
        Dialog(onDismissRequest = { showRenameDialogForLayer = null }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = theme.surface,
                border = androidx.compose.foundation.BorderStroke(1.dp, theme.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("Renombrar Capa", color = theme.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)

                    OutlinedTextField(
                        value = renameText,
                        onValueChange = { renameText = it },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = theme.primary,
                            unfocusedBorderColor = theme.border,
                            focusedTextColor = theme.text,
                            unfocusedTextColor = theme.text
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { showRenameDialogForLayer = null }) {
                            Text("Cancelar", color = theme.muted)
                        }
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = theme.primary,
                            modifier = Modifier.clickable {
                                if (renameText.isNotBlank()) {
                                    val currentDoc = editorState.document
                                    if (currentDoc != null) {
                                        val updatedLayers = currentDoc.layers.map {
                                            if (it.id == layer.id) it.copy(name = renameText.trim()) else it
                                        }
                                        editorState.document = currentDoc.copy(layers = updatedLayers)
                                    }
                                }
                                showRenameDialogForLayer = null
                            }
                        ) {
                            Text(
                                text = "Guardar",
                                color = if (theme.isLight) Color.White else Color(0xFF1E1E1E),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

// ============================================================
// 📁 FOLDER HEADER COMPONENT
// ============================================================
@Composable
private fun FolderHeaderRow(
    folder: LayerFolder,
    layerCount: Int,
    theme: com.example.model.AppThemeConfig,
    onToggleExpand: () -> Unit,
    onToggleVisibility: () -> Unit,
    onToggleLock: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, theme.border.copy(alpha = 0.6f), RoundedCornerShape(10.dp)),
        color = theme.surfaceContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onToggleExpand,
                modifier = Modifier.size(24.dp)
            ) {
                Icon(
                    imageVector = if (folder.isExpanded) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowRight,
                    contentDescription = null,
                    tint = theme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onToggleExpand() },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (folder.isExpanded) Icons.Default.FolderOpen else Icons.Default.Folder,
                    contentDescription = null,
                    tint = theme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "${folder.name} ($layerCount)",
                    color = theme.text,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Visibility
            IconButton(
                onClick = onToggleVisibility,
                modifier = Modifier.size(24.dp)
            ) {
                Icon(
                    imageVector = if (folder.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                    contentDescription = "Visibilidad Carpeta",
                    tint = if (folder.visible) theme.text else theme.muted.copy(alpha = 0.4f),
                    modifier = Modifier.size(14.dp)
                )
            }

            // Lock
            IconButton(
                onClick = onToggleLock,
                modifier = Modifier.size(24.dp)
            ) {
                Icon(
                    imageVector = if (folder.locked) Icons.Default.Lock else Icons.Default.LockOpen,
                    contentDescription = "Bloqueo Carpeta",
                    tint = if (folder.locked) theme.primary else theme.muted.copy(alpha = 0.4f),
                    modifier = Modifier.size(13.dp)
                )
            }

            // Delete
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(24.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Eliminar Carpeta",
                    tint = Color(0xFFEF5350).copy(alpha = 0.8f),
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

// ============================================================
// 🎨 LAYER ITEM CARD COMPONENT
// ============================================================
@Composable
private fun LayerItemCard(
    layer: Layer,
    isSelected: Boolean,
    isInFolder: Boolean,
    editorState: EditorState,
    onSelect: () -> Unit,
    onRename: () -> Unit,
    onToggleVisibility: () -> Unit,
    onToggleLock: () -> Unit,
    onToggleClipping: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit
) {
    val theme = editorState.appTheme
    val isClipped = layer.clipToBelow
    val thumbRevision = editorState.thumbnailManager.thumbnailRevision
    val thumbnailBmp = remember(layer.id, thumbRevision) {
        editorState.thumbnailManager.getThumbnail(layer)
    }
    val maskThumbnailBmp = remember(layer.id, layer.maskBitmap, thumbRevision) {
        editorState.thumbnailManager.getMaskThumbnail(layer)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = if (isInFolder || isClipped) 10.dp else 0.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(
                width = if (isSelected) 1.5.dp else 0.8.dp,
                color = if (isSelected) theme.primary else theme.border.copy(alpha = 0.45f),
                shape = RoundedCornerShape(12.dp)
            )
            .clickable { onSelect() }
            .testTag("layer_item_${layer.id}"),
        color = if (isSelected) theme.primary.copy(alpha = 0.14f) else theme.surfaceContainer.copy(alpha = 0.5f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Clipping mask arrow badge if clipped
            if (isClipped) {
                Icon(
                    imageVector = Icons.Default.SubdirectoryArrowRight,
                    contentDescription = "Máscara de Recorte",
                    tint = theme.primary,
                    modifier = Modifier
                        .size(15.dp)
                        .padding(end = 2.dp)
                )
            }

            // Visibility Toggle
            IconButton(
                onClick = onToggleVisibility,
                modifier = Modifier.size(24.dp)
            ) {
                Icon(
                    imageVector = if (layer.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                    contentDescription = "Visibilidad",
                    tint = if (layer.visible) theme.text else theme.muted.copy(alpha = 0.35f),
                    modifier = Modifier.size(16.dp)
                )
            }

            // High-fidelity Thumbnails Container (Layer preview + Mask preview)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                // Layer Content Thumbnail with Micro-Checkerboard Transparency Pattern
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .border(
                            1.dp,
                            if (isSelected && !layer.isMaskActive) theme.primary else theme.border.copy(alpha = 0.7f),
                            RoundedCornerShape(6.dp)
                        )
                        .clickable {
                            onSelect()
                            editorState.setMaskEditingActive(layer.id, false)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    // Draw micro-checkerboard background for transparency
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val checkSize = 4.dp.toPx()
                        var x = 0f
                        while (x < size.width) {
                            var y = 0f
                            while (y < size.height) {
                                val isLightCell = ((x / checkSize).toInt() + (y / checkSize).toInt()) % 2 == 0
                                drawRect(
                                    color = if (isLightCell) Color(0xFFE0E0E0) else Color(0xFFB0B0B0),
                                    topLeft = Offset(x, y),
                                    size = Size(checkSize, checkSize)
                                )
                                y += checkSize
                            }
                            x += checkSize
                        }
                    }

                    val activeThumb = thumbnailBmp?.takeIf { !it.isRecycled }
                    if (activeThumb != null) {
                        val imgBitmap = remember(activeThumb) { activeThumb.asImageBitmap() }
                        Image(
                            bitmap = imgBitmap,
                            contentDescription = "Miniatura Capa",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit
                        )
                    } else {
                        Icon(
                            Icons.Default.Layers,
                            contentDescription = null,
                            tint = if (isSelected) theme.primary else theme.muted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // Mask Thumbnail (if present)
                if (layer.maskBitmap != null) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black)
                            .border(
                                1.dp,
                                if (isSelected && layer.isMaskActive) theme.primary else theme.border.copy(alpha = 0.7f),
                                RoundedCornerShape(6.dp)
                            )
                            .clickable {
                                onSelect()
                                editorState.setMaskEditingActive(layer.id, true)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        val activeMaskThumb = maskThumbnailBmp?.takeIf { !it.isRecycled }
                        if (activeMaskThumb != null) {
                            val maskImgBitmap = remember(activeMaskThumb) { activeMaskThumb.asImageBitmap() }
                            Image(
                                bitmap = maskImgBitmap,
                                contentDescription = "Miniatura Máscara",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit
                            )
                        } else {
                            Icon(
                                Icons.Default.Masks,
                                contentDescription = null,
                                tint = theme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.width(6.dp))

            // Layer Name, Blend Mode & Opacity & Badges
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onRename() }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = layer.name,
                        color = if (isSelected) theme.text else theme.muted,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    if (isClipped) {
                        Surface(
                            shape = RoundedCornerShape(3.dp),
                            color = theme.primary.copy(alpha = 0.2f)
                        ) {
                            Text(
                                "↳ Recorte",
                                color = theme.primary,
                                fontSize = 7.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
                            )
                        }
                    }

                    if (layer.alphaLocked) {
                        Surface(
                            shape = RoundedCornerShape(3.dp),
                            color = theme.primary.copy(alpha = 0.18f)
                        ) {
                            Text(
                                "α-Lock",
                                color = theme.primary,
                                fontSize = 7.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
                            )
                        }
                    }

                    if (layer.maskBitmap != null) {
                        Surface(
                            shape = RoundedCornerShape(3.dp),
                            color = theme.primary.copy(alpha = 0.18f)
                        ) {
                            Text(
                                if (layer.isMaskActive) "Máscara ✍" else "Máscara",
                                color = theme.primary,
                                fontSize = 7.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "${layer.blendMode.label} • ${(layer.opacity * 100).toInt()}%",
                        color = theme.muted.copy(alpha = 0.7f),
                        fontSize = 9.sp
                    )
                }
            }

            // Actions: Lock & Move Up / Down
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                IconButton(
                    onClick = onToggleLock,
                    modifier = Modifier.size(22.dp)
                ) {
                    Icon(
                        imageVector = if (layer.locked) Icons.Default.Lock else Icons.Default.LockOpen,
                        contentDescription = "Bloqueo",
                        tint = if (layer.locked) theme.primary else theme.muted.copy(alpha = 0.35f),
                        modifier = Modifier.size(13.dp)
                    )
                }

                IconButton(
                    onClick = onMoveUp,
                    modifier = Modifier.size(20.dp)
                ) {
                    Icon(
                        Icons.Default.ArrowUpward,
                        contentDescription = "Subir capa",
                        tint = theme.muted,
                        modifier = Modifier.size(12.dp)
                    )
                }

                IconButton(
                    onClick = onMoveDown,
                    modifier = Modifier.size(20.dp)
                ) {
                    Icon(
                        Icons.Default.ArrowDownward,
                        contentDescription = "Bajar capa",
                        tint = theme.muted,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}
