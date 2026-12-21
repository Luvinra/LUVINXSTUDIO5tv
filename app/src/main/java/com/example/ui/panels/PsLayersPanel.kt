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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddToPhotos
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.SubdirectoryArrowRight
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.BlendMode
import com.example.model.Layer
import com.example.model.LayerFolder
import com.example.state.EditorState
import com.example.ui.theme.PsTheme
import kotlin.math.roundToInt

/**
 * 6. Panel de Capas estilo Photoshop:
 * Cabecera con selector de modo de fusión, Opacidad y Relleno.
 * Barra de bloqueos rápidos (Bloquear alfa, Bloquear capa).
 * Lista con miniatura transparente, ojo de visibilidad, candado, carpetas, nombre editable.
 * Barra inferior: Nueva capa, Nueva carpeta, Máscara, Duplicar, Eliminar.
 */
@Composable
fun PsLayersPanel(
    editorState: EditorState,
    modifier: Modifier = Modifier
) {
    val doc = editorState.document ?: return
    val activeLayer = doc.layers.find { it.id == doc.activeLayerId }
    var showBlendMenu by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PsTheme.panelBg)
    ) {
        // Top Header: Blend Mode & Opacity & Fill
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Mode & Opacity Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Blend Mode Dropdown
                Box {
                    Surface(
                        modifier = Modifier
                            .clip(PsTheme.shapeCornerSm)
                            .border(1.dp, PsTheme.border, PsTheme.shapeCornerSm)
                            .clickable { showBlendMenu = true }
                            .testTag("ps_layers_blend_mode"),
                        color = PsTheme.inputBg
                    ) {
                        Text(
                            text = activeLayer?.blendMode?.label ?: "Normal",
                            color = PsTheme.text,
                            fontSize = PsTheme.fontCompact,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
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
                                    activeLayer?.let { editorState.setLayerBlendMode(it.id, mode) }
                                    showBlendMenu = false
                                }
                            )
                        }
                    }
                }

                // Opacity %
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Opacidad:",
                        color = PsTheme.textSecondary,
                        fontSize = PsTheme.fontCompact
                    )
                    Slider(
                        value = activeLayer?.opacity ?: 1f,
                        onValueChange = { newOp ->
                            activeLayer?.let { editorState.setLayerOpacity(it.id, newOp) }
                        },
                        modifier = Modifier.width(75.dp).height(20.dp),
                        colors = SliderDefaults.colors(
                            thumbColor = PsTheme.accent,
                            activeTrackColor = PsTheme.accent,
                            inactiveTrackColor = PsTheme.inputBg
                        )
                    )
                    Text(
                        text = "${((activeLayer?.opacity ?: 1f) * 100).roundToInt()}%",
                        color = PsTheme.text,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Lock Filter Bar (Bloquear Alfa, Bloquear Capa)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Bloquear:",
                        color = PsTheme.textSecondary,
                        fontSize = 10.sp
                    )
                    // Lock Alpha (Transparent pixels)
                    Surface(
                        modifier = Modifier
                            .clip(PsTheme.shapeCornerSm)
                            .clickable {
                                activeLayer?.let { editorState.toggleAlphaLock(it.id) }
                            }
                            .border(
                                1.dp,
                                if (activeLayer?.alphaLocked == true) PsTheme.accent else PsTheme.border,
                                PsTheme.shapeCornerSm
                            ),
                        color = if (activeLayer?.alphaLocked == true) PsTheme.accent.copy(alpha = 0.2f) else PsTheme.inputBg
                    ) {
                        Text(
                            text = "Alfa",
                            color = if (activeLayer?.alphaLocked == true) PsTheme.accent else PsTheme.textSecondary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }

                    // Lock Layer
                    Surface(
                        modifier = Modifier
                            .clip(PsTheme.shapeCornerSm)
                            .clickable {
                                activeLayer?.let { editorState.toggleLayerLock(it.id) }
                            }
                            .border(
                                1.dp,
                                if (activeLayer?.locked == true) PsTheme.accent else PsTheme.border,
                                PsTheme.shapeCornerSm
                            ),
                        color = if (activeLayer?.locked == true) PsTheme.accent.copy(alpha = 0.2f) else PsTheme.inputBg
                    ) {
                        Icon(
                            imageVector = if (activeLayer?.locked == true) Icons.Default.Lock else Icons.Default.LockOpen,
                            contentDescription = "Bloquear",
                            tint = if (activeLayer?.locked == true) PsTheme.accent else PsTheme.textSecondary,
                            modifier = Modifier.size(12.dp).padding(1.dp)
                        )
                    }
                }

                // Fill %
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Relleno:",
                        color = PsTheme.textSecondary,
                        fontSize = PsTheme.fontCompact
                    )
                    Text(
                        text = "100%",
                        color = PsTheme.textSecondary,
                        fontSize = 10.sp
                    )
                }
            }
        }

        HorizontalDivider(color = PsTheme.border)

        // Layers Stack List (Top layer drawn at top, like Photoshop)
        val reversedLayers = remember(doc.layers) { doc.layers.reversed() }
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            reverseLayout = false
        ) {
            // Folders
            items(doc.folders, key = { "folder_${it.id}" }) { folder ->
                PsFolderRow(
                    folder = folder,
                    editorState = editorState
                )
            }

            // Normal layers (in reverse order so topmost layer is displayed first)
            items(reversedLayers, key = { "layer_${it.id}" }) { layer ->
                PsLayerItemRow(
                    layer = layer,
                    isActive = layer.id == doc.activeLayerId,
                    editorState = editorState
                )
            }
        }

        HorizontalDivider(color = PsTheme.border)

        // Bottom Action Bar: New Layer, New Folder, Mask, Duplicate, Delete
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            // New Layer
            IconButton(
                onClick = { editorState.addLayer() },
                modifier = Modifier.size(32.dp).testTag("ps_layer_btn_add")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Nueva capa", tint = PsTheme.text, modifier = Modifier.size(18.dp))
            }

            // New Folder
            IconButton(
                onClick = { editorState.createFolder() },
                modifier = Modifier.size(32.dp).testTag("ps_layer_btn_folder")
            ) {
                Icon(Icons.Default.CreateNewFolder, contentDescription = "Nuevo grupo", tint = PsTheme.text, modifier = Modifier.size(18.dp))
            }

            // Add Mask
            IconButton(
                onClick = { activeLayer?.let { editorState.addLayerMask(it.id) } },
                modifier = Modifier.size(32.dp).testTag("ps_layer_btn_mask")
            ) {
                Icon(Icons.Default.AddToPhotos, contentDescription = "Máscara de capa", tint = PsTheme.text, modifier = Modifier.size(16.dp))
            }

            // Duplicate
            IconButton(
                onClick = { activeLayer?.let { editorState.duplicateLayer(it.id) } },
                modifier = Modifier.size(32.dp).testTag("ps_layer_btn_dup")
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = "Duplicar capa", tint = PsTheme.text, modifier = Modifier.size(16.dp))
            }

            // Delete
            IconButton(
                onClick = { activeLayer?.let { editorState.deleteLayer(it.id) } },
                modifier = Modifier.size(32.dp).testTag("ps_layer_btn_del")
            ) {
                Icon(Icons.Default.Delete, contentDescription = "Eliminar capa", tint = PsTheme.error, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun PsLayerItemRow(
    layer: Layer,
    isActive: Boolean,
    editorState: EditorState
) {
    var isRenaming by remember { mutableStateOf(false) }
    var renameText by remember(layer.name) { mutableStateOf(layer.name) }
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
            .clickable {
                editorState.document?.let { editorState.document = it.copy(activeLayerId = layer.id) }
            }
            .border(
                width = if (isActive) 1.5.dp else 0.5.dp,
                color = if (isActive) PsTheme.accent else PsTheme.border
            )
            .testTag("ps_layer_item_${layer.id}"),
        color = if (isActive) PsTheme.selectionBg else PsTheme.panelBg
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Visibility Eye Toggle
            Icon(
                imageVector = if (layer.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                contentDescription = "Visibilidad",
                tint = if (layer.visible) PsTheme.text else PsTheme.disabled,
                modifier = Modifier
                    .size(18.dp)
                    .clickable { editorState.toggleLayerVisibility(layer.id) }
            )

            // Clipping Mask Indicator
            if (layer.isClippingMask) {
                Icon(
                    imageVector = Icons.Default.SubdirectoryArrowRight,
                    contentDescription = "Máscara de recorte",
                    tint = PsTheme.accent,
                    modifier = Modifier.size(14.dp)
                )
            }

            // Layer Thumbnail with Transparency Checkers
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(PsTheme.shapeCornerSm)
                    .border(1.dp, PsTheme.border, PsTheme.shapeCornerSm)
            ) {
                // Checkered background
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val checkSize = 6.dp.toPx()
                    val cols = (size.width / checkSize).toInt() + 1
                    val rows = (size.height / checkSize).toInt() + 1
                    for (c in 0 until cols) {
                        for (r in 0 until rows) {
                            val color = if ((c + r) % 2 == 0) Color(0xFF444444) else Color(0xFF666666)
                            drawRect(
                                color = color,
                                topLeft = Offset(c * checkSize, r * checkSize),
                                size = Size(checkSize, checkSize)
                            )
                        }
                    }
                }

                // Cached Layer Thumbnail preview
                thumbnailBmp?.takeIf { !it.isRecycled }?.let { bmp ->
                    val imgBitmap = remember(bmp) { bmp.asImageBitmap() }
                    Image(
                        bitmap = imgBitmap,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Optional Layer Mask Thumbnail
            if (layer.maskBitmap != null) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(PsTheme.shapeCornerSm)
                        .background(Color.Black)
                        .border(
                            1.dp,
                            if (isActive && layer.isMaskActive) PsTheme.accent else PsTheme.border,
                            PsTheme.shapeCornerSm
                        )
                        .clickable {
                            editorState.document?.let { editorState.document = it.copy(activeLayerId = layer.id) }
                            editorState.setMaskEditingActive(layer.id, !layer.isMaskActive)
                        }
                ) {
                    maskThumbnailBmp?.takeIf { !it.isRecycled }?.let { mBmp ->
                        val maskImg = remember(mBmp) { mBmp.asImageBitmap() }
                        Image(
                            bitmap = maskImg,
                            contentDescription = "Máscara de capa",
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            // Layer Name & Edit
            if (isRenaming) {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    modifier = Modifier.weight(1f).height(32.dp),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = PsTheme.text,
                        unfocusedTextColor = PsTheme.text,
                        focusedBorderColor = PsTheme.accent,
                        unfocusedBorderColor = PsTheme.border
                    )
                )
                IconButton(
                    onClick = {
                        editorState.document?.let { currentDoc ->
                            val updatedLayers = currentDoc.layers.map {
                                if (it.id == layer.id) it.copy(name = renameText.trim()) else it
                            }
                            editorState.document = currentDoc.copy(layers = updatedLayers)
                        }
                        isRenaming = false
                    },
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(Icons.Default.Check, contentDescription = "Guardar", tint = PsTheme.accent, modifier = Modifier.size(16.dp))
                }
            } else {
                Text(
                    text = layer.name,
                    color = if (isActive) Color.White else PsTheme.text,
                    fontSize = PsTheme.fontRegular,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { isRenaming = true }
                )
            }

            // Lock icon indicator
            if (layer.locked) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Bloqueada",
                    tint = PsTheme.accent,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun PsFolderRow(
    folder: LayerFolder,
    editorState: EditorState
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(0.5.dp, PsTheme.border),
        color = PsTheme.surfaceHighlight
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = if (folder.isExpanded) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowRight,
                contentDescription = null,
                tint = PsTheme.textSecondary,
                modifier = Modifier
                    .size(16.dp)
                    .clickable { editorState.toggleFolderExpanded(folder.id) }
            )

            Icon(
                imageVector = if (folder.isExpanded) Icons.Default.FolderOpen else Icons.Default.Folder,
                contentDescription = null,
                tint = PsTheme.accent,
                modifier = Modifier.size(18.dp)
            )

            Text(
                text = folder.name,
                color = PsTheme.text,
                fontSize = PsTheme.fontRegular,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )

            Icon(
                imageVector = if (folder.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                contentDescription = null,
                tint = PsTheme.textSecondary,
                modifier = Modifier
                    .size(16.dp)
                    .clickable { editorState.toggleFolderVisibility(folder.id) }
            )
        }
    }
}
