package com.example.ui.panels.color

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ColorPalette
import com.example.model.HsvColor
import com.example.state.EditorState
import com.example.ui.theme.*

@Composable
fun ColorPalettesSection(
    editorState: EditorState,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showPaletteDropdown by remember { mutableStateOf(false) }
    var showNewPaletteDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }

    var paletteNameInput by remember { mutableStateOf("") }
    var importTextInput by remember { mutableStateOf("") }

    val activePalette = editorState.palettes.find { it.id == editorState.activePaletteId }
        ?: editorState.palettes.firstOrNull()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Palette Selector Dropdown Bar & Action Buttons
        Card(
            shape = RoundedCornerShape(10.dp),
            colors = CardDefaults.cardColors(containerColor = ElegantDarkCard),
            border = androidx.compose.foundation.BorderStroke(1.dp, ElegantDarkBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Palette Dropdown Trigger
                    Box(modifier = Modifier.weight(1f)) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = ElegantDarkSurface,
                            border = androidx.compose.foundation.BorderStroke(1.dp, ElegantDarkBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showPaletteDropdown = true }
                                .testTag("palette_selector_dropdown_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Palette,
                                        contentDescription = null,
                                        tint = ElegantDarkPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = activePalette?.name ?: "Seleccionar Paleta",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ElegantDarkText
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = null,
                                    tint = ElegantDarkMuted
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showPaletteDropdown,
                            onDismissRequest = { showPaletteDropdown = false },
                            modifier = Modifier.background(ElegantDarkSurface)
                        ) {
                            editorState.palettes.forEach { pal ->
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                pal.colors.take(4).forEach { c ->
                                                    Box(
                                                        modifier = Modifier
                                                            .size(10.dp)
                                                            .clip(CircleShape)
                                                            .background(c)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = pal.name,
                                                fontWeight = if (pal.id == activePalette?.id) FontWeight.Bold else FontWeight.Normal,
                                                color = if (pal.id == activePalette?.id) ElegantDarkPrimary else ElegantDarkText
                                            )
                                        }
                                    },
                                    onClick = {
                                        editorState.activePaletteId = pal.id
                                        showPaletteDropdown = false
                                    }
                                )
                            }
                        }
                    }

                    // Add color (+) button
                    IconButton(
                        onClick = {
                            editorState.addColorToActivePalette(editorState.currentColor)
                        },
                        modifier = Modifier.size(36.dp).testTag("add_current_color_to_palette_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddCircle,
                            contentDescription = "Añadir color actual a paleta",
                            tint = ElegantDarkPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Palette Management Toolbar (New, Duplicate, Rename, Delete, Import, Export)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // New Palette
                    IconButton(
                        onClick = {
                            paletteNameInput = "Paleta Personalizada ${editorState.palettes.count { !it.isBuiltIn } + 1}"
                            showNewPaletteDialog = true
                        },
                        modifier = Modifier.size(30.dp).testTag("new_palette_btn")
                    ) {
                        Icon(Icons.Default.Add, "Nueva Paleta", tint = ElegantDarkText, modifier = Modifier.size(16.dp))
                    }

                    // Duplicate Palette
                    IconButton(
                        onClick = {
                            if (activePalette != null) {
                                editorState.duplicatePalette(activePalette.id)
                            }
                        },
                        modifier = Modifier.size(30.dp).testTag("duplicate_palette_btn")
                    ) {
                        Icon(Icons.Default.ContentCopy, "Duplicar Paleta", tint = ElegantDarkText, modifier = Modifier.size(16.dp))
                    }

                    // Rename Palette
                    IconButton(
                        onClick = {
                            if (activePalette != null && !activePalette.isBuiltIn) {
                                paletteNameInput = activePalette.name
                                showRenameDialog = true
                            } else {
                                editorState.triggerGestureFeedback("Las paletas predeterminadas no se pueden renombrar")
                            }
                        },
                        enabled = activePalette?.isBuiltIn == false,
                        modifier = Modifier.size(30.dp).testTag("rename_palette_btn")
                    ) {
                        Icon(
                            Icons.Default.Edit,
                            "Renombrar Paleta",
                            tint = if (activePalette?.isBuiltIn == false) ElegantDarkText else ElegantDarkMuted.copy(alpha = 0.4f),
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    // Delete Palette
                    IconButton(
                        onClick = {
                            if (activePalette != null && !activePalette.isBuiltIn) {
                                showDeleteConfirmDialog = true
                            } else {
                                editorState.triggerGestureFeedback("Las paletas predeterminadas no se pueden eliminar")
                            }
                        },
                        enabled = activePalette?.isBuiltIn == false,
                        modifier = Modifier.size(30.dp).testTag("delete_palette_btn")
                    ) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            "Eliminar Paleta",
                            tint = if (activePalette?.isBuiltIn == false) Color(0xFFEF5350) else ElegantDarkMuted.copy(alpha = 0.4f),
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    // Import Palette
                    IconButton(
                        onClick = {
                            importTextInput = ""
                            paletteNameInput = "Paleta Importada"
                            showImportDialog = true
                        },
                        modifier = Modifier.size(30.dp).testTag("import_palette_btn")
                    ) {
                        Icon(Icons.Default.FileDownload, "Importar Paleta", tint = ElegantDarkPrimary, modifier = Modifier.size(16.dp))
                    }

                    // Export Palette
                    IconButton(
                        onClick = {
                            if (activePalette != null) {
                                showExportDialog = true
                            }
                        },
                        modifier = Modifier.size(30.dp).testTag("export_palette_btn")
                    ) {
                        Icon(Icons.Default.FileUpload, "Exportar Paleta", tint = ElegantDarkPrimary, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // 2. Swatches Grid of the Active Palette
        Card(
            shape = RoundedCornerShape(10.dp),
            colors = CardDefaults.cardColors(containerColor = ElegantDarkCard),
            border = androidx.compose.foundation.BorderStroke(1.dp, ElegantDarkBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val colors = activePalette?.colors ?: emptyList()

                if (colors.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Esta paleta está vacía. Toca '+' para añadir el color actual.",
                            fontSize = 11.sp,
                            color = ElegantDarkMuted
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 34.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp)
                    ) {
                        itemsIndexed(colors) { index, color ->
                            val isSelected = color == editorState.currentColor
                            Box(
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(color)
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) ElegantDarkPrimary else Color.White.copy(alpha = 0.25f),
                                        shape = RoundedCornerShape(6.dp)
                                    )
                                    .clickable { editorState.selectColor(color) }
                            )
                        }
                    }
                }
            }
        }
    }

    // ============================================================
    // DIALOGS: New, Rename, Delete, Import, Export
    // ============================================================

    // 1. New Palette Dialog
    if (showNewPaletteDialog) {
        AlertDialog(
            onDismissRequest = { showNewPaletteDialog = false },
            title = { Text("Nueva Paleta", color = ElegantDarkText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Nombre de la paleta:", fontSize = 12.sp, color = ElegantDarkMuted)
                    OutlinedTextField(
                        value = paletteNameInput,
                        onValueChange = { paletteNameInput = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        editorState.createPalette(paletteNameInput, listOf(editorState.currentColor))
                        showNewPaletteDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElegantDarkPrimary)
                ) {
                    Text("Crear", color = Color.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewPaletteDialog = false }) {
                    Text("Cancelar", color = ElegantDarkMuted)
                }
            },
            containerColor = ElegantDarkSurface
        )
    }

    // 2. Rename Dialog
    if (showRenameDialog && activePalette != null) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Renombrar Paleta", color = ElegantDarkText) },
            text = {
                OutlinedTextField(
                    value = paletteNameInput,
                    onValueChange = { paletteNameInput = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        editorState.renamePalette(activePalette.id, paletteNameInput)
                        showRenameDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElegantDarkPrimary)
                ) {
                    Text("Guardar", color = Color.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text("Cancelar", color = ElegantDarkMuted)
                }
            },
            containerColor = ElegantDarkSurface
        )
    }

    // 3. Delete Confirmation Dialog
    if (showDeleteConfirmDialog && activePalette != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = { Text("Eliminar Paleta", color = Color(0xFFEF5350)) },
            text = { Text("¿Deseas eliminar la paleta '${activePalette.name}'?", color = ElegantDarkText) },
            confirmButton = {
                Button(
                    onClick = {
                        editorState.deletePalette(activePalette.id)
                        showDeleteConfirmDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF5350))
                ) {
                    Text("Eliminar", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text("Cancelar", color = ElegantDarkMuted)
                }
            },
            containerColor = ElegantDarkSurface
        )
    }

    // 4. Import Palette Dialog
    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Importar Paleta", color = ElegantDarkText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Pega un JSON de paleta o una lista de códigos HEX (ej: #FF0000, #00FF00, #0000FF):",
                        fontSize = 11.sp,
                        color = ElegantDarkMuted
                    )
                    OutlinedTextField(
                        value = importTextInput,
                        onValueChange = { importTextInput = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp),
                        textStyle = LocalTextStyle.current.copy(
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            fontSize = 11.sp
                        ),
                        placeholder = { Text("JSON o #HEX...", fontSize = 11.sp, color = ElegantDarkMuted) }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val text = importTextInput.trim()
                        if (text.startsWith("{")) {
                            val success = editorState.importPaletteFromJson(text)
                            if (!success) {
                                editorState.importPaletteFromHexText("Paleta Hex", text)
                            }
                        } else {
                            editorState.importPaletteFromHexText("Paleta Hex", text)
                        }
                        showImportDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElegantDarkPrimary)
                ) {
                    Text("Importar", color = Color.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) {
                    Text("Cancelar", color = ElegantDarkMuted)
                }
            },
            containerColor = ElegantDarkSurface
        )
    }

    // 5. Export Palette Dialog
    if (showExportDialog && activePalette != null) {
        val jsonExport = remember(activePalette) { editorState.exportPaletteToJson(activePalette) }

        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text("Exportar '${activePalette.name}'", color = ElegantDarkText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Formato JSON portable:", fontSize = 11.sp, color = ElegantDarkMuted)
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = ElegantDarkCard,
                        border = androidx.compose.foundation.BorderStroke(1.dp, ElegantDarkBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp)
                    ) {
                        Text(
                            text = jsonExport,
                            fontSize = 10.sp,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            color = ElegantDarkText,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val clip = ClipData.newPlainText("Paleta JSON", jsonExport)
                        clipboard?.setPrimaryClip(clip)
                        editorState.triggerGestureFeedback("JSON de paleta copiado al portapapeles")
                        showExportDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElegantDarkPrimary)
                ) {
                    Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(16.dp), tint = Color.Black)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Copiar al Portapapeles", color = Color.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { showExportDialog = false }) {
                    Text("Cerrar", color = ElegantDarkMuted)
                }
            },
            containerColor = ElegantDarkSurface
        )
    }
}
