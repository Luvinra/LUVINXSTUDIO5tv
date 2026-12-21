package com.example.ui.panels

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BrushCategory
import com.example.model.BrushFormat
import com.example.model.BrushPreset
import com.example.model.BrushSectionId
import com.example.model.BrushTipShape
import com.example.state.EditorState
import com.example.ui.theme.*

/**
 * 🖌️ PANEL DE PINCELES PROFESIONAL TOTALMENTE ADAPTABLE Y PERSONALIZABLE
 *
 * Permite reorganizar las secciones al gusto del usuario (Mover arriba / abajo),
 * colapsar/expandir, y ver todos los controles sin recortes tanto en modo flotante como en Modo Estudio.
 */
@Composable
fun BrushPanel(
    editorState: EditorState,
    modifier: Modifier = Modifier
) {
    val theme = editorState.appTheme
    val onPrimaryColor = if (theme.isLight) Color.White else Color(0xFF231B2A)
    var isEditLayoutMode by remember { mutableStateOf(false) }

    val imageTipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            editorState.importImageBrush(uri)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(theme.surface)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        // Top Toolbar: Customization / Reorder mode toggle & Quick Studio Launcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isEditLayoutMode) theme.primary.copy(alpha = 0.2f) else theme.surfaceContainer,
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (isEditLayoutMode) theme.primary else theme.border),
                    modifier = Modifier.clickable { isEditLayoutMode = !isEditLayoutMode }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isEditLayoutMode) Icons.Default.Check else Icons.Default.SwapVert,
                            contentDescription = "Personalizar Orden",
                            tint = if (isEditLayoutMode) theme.primary else theme.muted,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isEditLayoutMode) "Listo" else "Reorganizar",
                            color = if (isEditLayoutMode) theme.primary else theme.muted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (isEditLayoutMode) {
                    IconButton(
                        onClick = { editorState.resetBrushSectionOrder() },
                        modifier = Modifier.size(28.dp).testTag("reset_brush_order_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = "Restaurar Orden Predeterminado",
                            tint = Color(0xFFFF8A80),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Button(
                onClick = { editorState.showBrushEditorDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = theme.primary),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                modifier = Modifier.height(28.dp).testTag("open_brush_studio_btn")
            ) {
                Icon(Icons.Default.Tune, contentDescription = null, tint = onPrimaryColor, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(4.dp))
                Text("Estudio Pinceles", color = onPrimaryColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }

        HorizontalDivider(color = theme.border, modifier = Modifier.padding(bottom = 6.dp))

        // Scrollable container with dynamically arranged sections
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(editorState.brushSections, key = { _, item -> item.name }) { index, sectionId ->
                val isCollapsed = editorState.isSectionCollapsed("brush_${sectionId.name}")

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = theme.surfaceContainer,
                    border = androidx.compose.foundation.BorderStroke(1.dp, theme.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        // Section Header Bar (Reorder buttons & collapse)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { editorState.toggleSectionCollapsed("brush_${sectionId.name}") }
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = when (sectionId) {
                                        BrushSectionId.CATALOG -> Icons.Default.Brush
                                        BrushSectionId.DYNAMICS -> Icons.Default.Tune
                                        BrushSectionId.TIPS -> Icons.Default.Category
                                        BrushSectionId.STABILIZATION -> Icons.Default.Speed
                                        BrushSectionId.MANGA_PATTERNS -> Icons.Default.Texture
                                    },
                                    contentDescription = null,
                                    tint = theme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Column {
                                    Text(
                                        text = sectionId.title,
                                        color = theme.text,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = sectionId.subtitle,
                                        color = theme.muted,
                                        fontSize = 9.sp
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (isEditLayoutMode) {
                                    IconButton(
                                        onClick = { editorState.moveBrushSectionUp(index) },
                                        enabled = index > 0,
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.ArrowUpward,
                                            contentDescription = "Subir",
                                            tint = if (index > 0) theme.primary else theme.muted.copy(alpha = 0.3f),
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }

                                    IconButton(
                                        onClick = { editorState.moveBrushSectionDown(index) },
                                        enabled = index < editorState.brushSections.size - 1,
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.ArrowDownward,
                                            contentDescription = "Bajar",
                                            tint = if (index < editorState.brushSections.size - 1) theme.primary else theme.muted.copy(alpha = 0.3f),
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }

                                Icon(
                                    imageVector = if (isCollapsed) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                                    contentDescription = if (isCollapsed) "Expandir" else "Colapsar",
                                    tint = theme.muted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        // Section Content Body
                        AnimatedVisibility(visible = !isCollapsed) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                when (sectionId) {
                                    BrushSectionId.CATALOG -> BrushCatalogSection(editorState = editorState)
                                    BrushSectionId.DYNAMICS -> BrushDynamicsSection(editorState = editorState)
                                    BrushSectionId.TIPS -> BrushTipsSection(editorState = editorState, onImportTip = { imageTipLauncher.launch("image/*") })
                                    BrushSectionId.STABILIZATION -> BrushStabilizationSection(editorState = editorState)
                                    BrushSectionId.MANGA_PATTERNS -> BrushPatternsSection(editorState = editorState)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------
// SECCIÓN 1: CATÁLOGO DE PINCELES Y PRESETS (ABR & SUT 100%)
// -------------------------------------------------------------
@Composable
private fun BrushCatalogSection(editorState: EditorState) {
    val theme = editorState.appTheme
    var selectedEngineFilter by remember { mutableStateOf("ALL") } // ALL, ABR, SUT, FOLDER
    var selectedCategory by remember { mutableStateOf<BrushCategory?>(null) }
    var selectedCustomFolder by remember { mutableStateOf<String?>(null) }
    val activeBrush = editorState.activeBrush
    val customFolders = editorState.getCustomFolders()

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            editorState.importBrushFile(uri)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Hero Import Hub for Photoshop & Clip Studio
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = theme.surfaceContainer,
            border = androidx.compose.foundation.BorderStroke(1.dp, theme.primary.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Motor ABR & SUT al 100%",
                            color = theme.text,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Photoshop (.abr) y Clip Studio (.sut) con dinámica nativa",
                            color = theme.muted,
                            fontSize = 9.sp
                        )
                    }

                    Button(
                        onClick = { filePickerLauncher.launch("*/*") },
                        colors = ButtonDefaults.buttonColors(containerColor = theme.primary),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.height(32.dp).testTag("import_abr_button")
                    ) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = "Importar",
                            tint = if (theme.isLight) Color.White else Color(0xFF231B2A),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Importar ABR / SUT",
                            color = if (theme.isLight) Color.White else Color(0xFF231B2A),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Supported Formats Pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = Color(0xFF001E36)
                    ) {
                        Text(
                            text = "Ps .ABR 100%",
                            color = Color(0xFF38BDF8),
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = Color(0xFF1E1B4B)
                    ) {
                        Text(
                            text = "CSP .SUT 100%",
                            color = Color(0xFFA78BFA),
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = theme.surface
                    ) {
                        Text(
                            text = "Estabilización + Presión",
                            color = theme.muted,
                            fontSize = 8.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        // Engine & Category Filter Chips
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            // 1. All
            item {
                val isSelected = selectedEngineFilter == "ALL" && selectedCategory == null && selectedCustomFolder == null
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (isSelected) theme.primary else Color.Transparent),
                    color = if (isSelected) theme.primary.copy(alpha = 0.2f) else theme.surface,
                    modifier = Modifier.clickable {
                        selectedEngineFilter = "ALL"
                        selectedCategory = null
                        selectedCustomFolder = null
                    }
                ) {
                    Text(
                        text = "Todos (${editorState.allBrushes.size})",
                        color = if (isSelected) theme.primary else theme.muted,
                        fontSize = 10.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                    )
                }
            }

            // 2. Photoshop ABR filter
            item {
                val abrCount = editorState.allBrushes.count { it.importedFrom == BrushFormat.ABR }
                val isSelected = selectedEngineFilter == "ABR"
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (isSelected) Color(0xFF38BDF8) else Color(0xFF003366).copy(alpha = 0.5f)),
                    color = if (isSelected) Color(0xFF003366) else Color(0xFF001E36),
                    modifier = Modifier.clickable {
                        selectedEngineFilter = "ABR"
                        selectedCategory = null
                        selectedCustomFolder = null
                    }
                ) {
                    Text(
                        text = "Photoshop ($abrCount)",
                        color = if (isSelected) Color.White else Color(0xFF38BDF8),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                    )
                }
            }

            // 3. Clip Studio SUT filter
            item {
                val sutCount = editorState.allBrushes.count { it.importedFrom == BrushFormat.SUT }
                val isSelected = selectedEngineFilter == "SUT"
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (isSelected) Color(0xFFA78BFA) else Color(0xFF312E81).copy(alpha = 0.5f)),
                    color = if (isSelected) Color(0xFF312E81) else Color(0xFF1E1B4B),
                    modifier = Modifier.clickable {
                        selectedEngineFilter = "SUT"
                        selectedCategory = null
                        selectedCustomFolder = null
                    }
                ) {
                    Text(
                        text = "Clip Studio ($sutCount)",
                        color = if (isSelected) Color.White else Color(0xFFA78BFA),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                    )
                }
            }

            // 4. Custom Folders
            items(customFolders) { folder ->
                val isSelected = selectedCustomFolder == folder
                val count = editorState.allBrushes.count { it.customCategory == folder }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (isSelected) theme.primary else theme.border),
                    color = if (isSelected) theme.primary.copy(alpha = 0.25f) else theme.surfaceContainer,
                    modifier = Modifier.clickable {
                        selectedEngineFilter = "FOLDER"
                        selectedCustomFolder = folder
                        selectedCategory = null
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            Icons.Default.Folder,
                            contentDescription = null,
                            tint = if (isSelected) theme.primary else theme.muted,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = "$folder ($count)",
                            color = if (isSelected) theme.primary else theme.text,
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }

            // 5. Built-in categories
            items(BrushCategory.values()) { cat ->
                val isSelected = selectedCategory == cat && selectedEngineFilter == "CAT"
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (isSelected) theme.primary else Color.Transparent),
                    color = if (isSelected) theme.primary.copy(alpha = 0.2f) else theme.surface,
                    modifier = Modifier.clickable {
                        selectedEngineFilter = "CAT"
                        selectedCategory = cat
                        selectedCustomFolder = null
                    }
                ) {
                    Text(
                        text = cat.label,
                        color = if (isSelected) theme.primary else theme.muted,
                        fontSize = 10.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Folder actions banner if a folder is selected
        if (selectedCustomFolder != null) {
            val folderName = selectedCustomFolder!!
            val folderBrushes = editorState.getBrushesForCustomFolder(folderName)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(theme.surfaceContainer, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Carpeta: $folderName (${folderBrushes.size} pinceles)",
                    fontSize = 10.sp,
                    color = theme.muted
                )
                Text(
                    text = "Eliminar carpeta",
                    fontSize = 9.sp,
                    color = Color(0xFFFF8A80),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clickable {
                            editorState.deleteCustomFolder(folderName)
                            selectedCustomFolder = null
                            selectedEngineFilter = "ALL"
                        }
                        .padding(2.dp)
                )
            }
        }

        // Compute displayed list based on filter
        val displayList = when (selectedEngineFilter) {
            "ABR" -> editorState.allBrushes.filter { it.importedFrom == BrushFormat.ABR }
            "SUT" -> editorState.allBrushes.filter { it.importedFrom == BrushFormat.SUT }
            "FOLDER" -> selectedCustomFolder?.let { editorState.getBrushesForCustomFolder(it) } ?: emptyList()
            "CAT" -> selectedCategory?.let { editorState.getBrushesForCategory(it) } ?: emptyList()
            else -> editorState.allBrushes
        }

        // Brush Preset Cards List
        Column(
            verticalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (displayList.isEmpty()) {
                Surface(
                    color = theme.surfaceContainer,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "No hay pinceles con este filtro",
                            fontSize = 11.sp,
                            color = theme.muted
                        )
                        Text(
                            text = "Toca '+ Importar ABR / SUT' para cargar pinceles externos",
                            fontSize = 10.sp,
                            color = theme.primary
                        )
                    }
                }
            }

            displayList.forEach { preset ->
                key(preset.id) {
                    val isSelected = activeBrush.id == preset.id

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                1.dp,
                                if (isSelected) theme.primary else theme.border.copy(alpha = 0.5f),
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { editorState.selectBrush(preset) }
                            .testTag("brush_preset_${preset.id}"),
                        color = if (isSelected) theme.primary.copy(alpha = 0.14f) else theme.surface
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Tip Mask or Icon (memoized ImageBitmap)
                                val tipBmp = preset.customTipBitmap
                                if (tipBmp != null && !tipBmp.isRecycled) {
                                    val tipImg = remember(preset.id, tipBmp) { tipBmp.asImageBitmap() }
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color.Black.copy(alpha = 0.45f))
                                            .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(6.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        androidx.compose.foundation.Image(
                                            bitmap = tipImg,
                                            contentDescription = "Punta de Pincel",
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(theme.surfaceContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.Brush,
                                        contentDescription = null,
                                        tint = if (isSelected) theme.primary else theme.muted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            // Preset Title and Engine Badge
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = preset.name,
                                        color = if (isSelected) theme.text else theme.muted,
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )

                                    // Format Badge
                                    when (preset.importedFrom) {
                                        BrushFormat.ABR -> {
                                            Surface(
                                                shape = RoundedCornerShape(3.dp),
                                                color = Color(0xFF002244)
                                            ) {
                                                Text(
                                                    "Ps ABR",
                                                    color = Color(0xFF38BDF8),
                                                    fontSize = 7.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        BrushFormat.SUT -> {
                                            Surface(
                                                shape = RoundedCornerShape(3.dp),
                                                color = Color(0xFF281E4B)
                                            ) {
                                                Text(
                                                    "CSP SUT",
                                                    color = Color(0xFFA78BFA),
                                                    fontSize = 7.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        BrushFormat.VBR -> {
                                            Surface(
                                                shape = RoundedCornerShape(3.dp),
                                                color = Color(0xFF2D1B36)
                                            ) {
                                                Text(
                                                    "VBR",
                                                    color = Color(0xFFE879F9),
                                                    fontSize = 7.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        else -> {}
                                    }
                                }

                                // Specs Row
                                Text(
                                    text = "${preset.edgeMode.label} • Ø ${preset.size.toInt()}px • Flujo ${(preset.flow * 100).toInt()}% • Esp ${(preset.spacing * 100).toInt()}%",
                                    color = theme.muted.copy(alpha = 0.8f),
                                    fontSize = 8.sp,
                                    maxLines = 1
                                )
                                preset.importAnalysisSummary?.takeIf { it.isNotBlank() }?.let { summary ->
                                    Text(
                                        text = summary,
                                        color = theme.primary.copy(alpha = 0.88f),
                                        fontSize = 7.5.sp,
                                        maxLines = 2
                                    )
                                }
                            }

                            // Actions
                            if (preset.category == BrushCategory.CUSTOM || preset.customCategory != null) {
                                IconButton(
                                    onClick = { editorState.deleteBrushPreset(preset.id) },
                                    modifier = Modifier.size(22.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Eliminar",
                                        tint = Color(0xFFFF8A80).copy(alpha = 0.8f),
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }

                            IconButton(
                                onClick = {
                                    editorState.selectBrush(preset)
                                    editorState.showBrushEditorDialog = true
                                },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    Icons.Default.Tune,
                                    contentDescription = "Editar",
                                    tint = if (isSelected) theme.primary else theme.muted,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }

                        // If active, show quick inline sliders
                        if (isSelected) {
                            HorizontalDivider(color = theme.border.copy(alpha = 0.4f), modifier = Modifier.padding(vertical = 2.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Tamaño", fontSize = 8.sp, color = theme.muted)
                                        Text("${editorState.brushSize.toInt()}px", fontSize = 8.sp, color = theme.text, fontWeight = FontWeight.Bold)
                                    }
                                    Slider(
                                        value = editorState.brushSize,
                                        onValueChange = { editorState.setBrushSize(it) },
                                        valueRange = 1f..300f,
                                        colors = SliderDefaults.colors(thumbColor = theme.primary, activeTrackColor = theme.primary),
                                        modifier = Modifier.height(20.dp)
                                    )
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Estabilización", fontSize = 8.sp, color = theme.muted)
                                        Text("${(editorState.activeBrush.smoothing * 100).toInt()}%", fontSize = 8.sp, color = theme.text, fontWeight = FontWeight.Bold)
                                    }
                                    Slider(
                                        value = editorState.activeBrush.smoothing,
                                        onValueChange = { editorState.activeBrush = editorState.activeBrush.copy(smoothing = it) },
                                        valueRange = 0f..1f,
                                        colors = SliderDefaults.colors(thumbColor = theme.primary, activeTrackColor = theme.primary),
                                        modifier = Modifier.height(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                }
            }
        }
    }
}

// -------------------------------------------------------------
// SECCIÓN 2: DINÁMICAS Y SLIDERS RÁPIDOS
// -------------------------------------------------------------
@Composable
private fun BrushDynamicsSection(editorState: EditorState) {
    val theme = editorState.appTheme

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Selector de 4 estados de trazo (Dura / Regular / Suave / Difu)
        com.example.ui.components.BrushEdgeModeSelector(
            selectedMode = editorState.activeBrush.edgeMode,
            onSelectMode = { editorState.setBrushEdgeMode(it) },
            accentColor = theme.primary,
            containerColor = theme.surface,
            borderColor = theme.border,
            textColor = theme.text,
            mutedTextColor = theme.muted,
            showLabel = true,
            compact = true,
            modifier = Modifier.fillMaxWidth()
        )
        // Size Slider
        PanelSliderItem(
            label = "Tamaño del Pincel",
            displayValue = "${editorState.brushSize.toInt()} px",
            value = editorState.brushSize,
            valueRange = 1f..250f,
            theme = theme,
            onValueChange = { editorState.setBrushSize(it) }
        )

        // Opacity Slider
        PanelSliderItem(
            label = "Opacidad de Trazo",
            displayValue = "${(editorState.brushOpacity * 100).toInt()}%",
            value = editorState.brushOpacity,
            valueRange = 0.05f..1f,
            theme = theme,
            onValueChange = { editorState.setBrushOpacity(it) }
        )

        // Flow Slider
        PanelSliderItem(
            label = "Flujo de Tinta (Flow)",
            displayValue = "${(editorState.activeBrush.flow * 100).toInt()}%",
            value = editorState.activeBrush.flow,
            valueRange = 0.05f..1f,
            theme = theme,
            onValueChange = { editorState.activeBrush = editorState.activeBrush.copy(flow = it) }
        )

        // Hardness Slider
        PanelSliderItem(
            label = "Dureza de Borde (Hardness)",
            displayValue = "${(editorState.activeBrush.hardness * 100).toInt()}%",
            value = editorState.activeBrush.hardness,
            valueRange = 0.0f..1f,
            theme = theme,
            onValueChange = {
                editorState.activeBrush = editorState.activeBrush.copy(
                    hardness = it,
                    edgeMode = com.example.model.BrushEdgeMode.fromHardness(it, editorState.activeBrush.tipShape)
                )
            }
        )
    }
}

// -------------------------------------------------------------
// SECCIÓN 3: PUNTAS Y SELLOS DE PINCEL
// -------------------------------------------------------------
@Composable
private fun BrushTipsSection(editorState: EditorState, onImportTip: () -> Unit) {
    val theme = editorState.appTheme
    val activeBrush = editorState.activeBrush
    val onPrimaryColor = if (theme.isLight) Color.White else Color(0xFF231B2A)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Tip Shapes Grid
        BrushTipShape.values().forEach { shape ->
            val isSelected = activeBrush.tipShape == shape
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .border(1.dp, if (isSelected) theme.primary else theme.border.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                    .clickable { editorState.activeBrush = editorState.activeBrush.copy(tipShape = shape) }
                    .testTag("tip_shape_${shape.name}"),
                color = if (isSelected) theme.primary.copy(alpha = 0.15f) else theme.surface
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = shape.label,
                        color = if (isSelected) theme.text else theme.muted,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                    )
                    if (isSelected) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = theme.primary, modifier = Modifier.size(13.dp))
                    }
                }
            }
        }

        // Import custom stamp button
        Button(
            onClick = onImportTip,
            colors = ButtonDefaults.buttonColors(containerColor = theme.primary),
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier.fillMaxWidth().height(32.dp).testTag("btn_import_brush_tip")
        ) {
            Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, tint = onPrimaryColor, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text("Importar Sello desde Imagen", color = onPrimaryColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

// -------------------------------------------------------------
// SECCIÓN 4: ESTABILIZACIÓN Y PRESIÓN
// -------------------------------------------------------------
@Composable
private fun BrushStabilizationSection(editorState: EditorState) {
    val theme = editorState.appTheme
    val activeBrush = editorState.activeBrush

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        PanelSliderItem(
            label = "Estabilizador / Suavizado de Trazo",
            displayValue = "${(editorState.brushSmoothing * 100).toInt()}%",
            value = editorState.brushSmoothing,
            valueRange = 0f..0.95f,
            theme = theme,
            onValueChange = { editorState.setBrushSmoothing(it) }
        )

        PanelSliderItem(
            label = "Sensibilidad a la Presión Stylus",
            displayValue = "${(activeBrush.pressureSensitivity * 100).toInt()}%",
            value = activeBrush.pressureSensitivity,
            valueRange = 0f..2.5f,
            theme = theme,
            onValueChange = { editorState.activeBrush = editorState.activeBrush.copy(pressureSensitivity = it) }
        )

        PanelSliderItem(
            label = "Afinamiento de Punta (Tapering Manga CSP)",
            displayValue = "${((1f - activeBrush.minSizeRatio) * 100).toInt()}%",
            value = 1f - activeBrush.minSizeRatio,
            valueRange = 0f..0.98f,
            theme = theme,
            onValueChange = { editorState.activeBrush = editorState.activeBrush.copy(minSizeRatio = (1f - it).coerceIn(0.02f, 1f)) }
        )

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Seguir Dirección de Trazo (ABR/CSP)", color = theme.text, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                Text("Rotación automática continua por tangente", color = theme.muted, fontSize = 9.sp)
            }
            Switch(
                checked = activeBrush.followStroke || activeBrush.directionAngleEnabled,
                onCheckedChange = {
                    editorState.activeBrush = editorState.activeBrush.copy(
                        followStroke = it,
                        directionAngleEnabled = it
                    )
                },
                colors = SwitchDefaults.colors(checkedThumbColor = theme.primary)
            )
        }

        PanelSliderItem(
            label = "Dispersión / Salpicadura (Scatter)",
            displayValue = "${(activeBrush.scatter * 100).toInt()}%",
            value = activeBrush.scatter,
            valueRange = 0f..1f,
            theme = theme,
            onValueChange = { editorState.activeBrush = editorState.activeBrush.copy(scatter = it) }
        )

        // Follow stroke toggle
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Orientar Punta al Trazo", color = theme.muted, fontSize = 10.sp)
            Switch(
                checked = activeBrush.followStroke,
                onCheckedChange = { editorState.activeBrush = editorState.activeBrush.copy(followStroke = it) },
                colors = SwitchDefaults.colors(checkedThumbColor = theme.primary, checkedTrackColor = theme.primary.copy(alpha = 0.3f)),
                modifier = Modifier.height(24.dp)
            )
        }
    }
}

// -------------------------------------------------------------
// SECCIÓN 5: TEXTURAS Y MODOS DE FUSIÓN
// -------------------------------------------------------------
@Composable
private fun BrushPatternsSection(editorState: EditorState) {
    val theme = editorState.appTheme
    val activeBrush = editorState.activeBrush

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Grain Texture Controls (BrushEngineV2)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Textura de Grano (${activeBrush.grain.name})", color = theme.muted, fontSize = 10.sp)
            Switch(
                checked = activeBrush.grain != com.example.model.GrainType.NONE,
                onCheckedChange = { checked ->
                    editorState.activeBrush = editorState.activeBrush.copy(
                        grain = if (checked) com.example.model.GrainType.PAPER else com.example.model.GrainType.NONE
                    )
                },
                colors = SwitchDefaults.colors(checkedThumbColor = theme.primary, checkedTrackColor = theme.primary.copy(alpha = 0.3f)),
                modifier = Modifier.height(24.dp)
            )
        }

        if (activeBrush.grain != com.example.model.GrainType.NONE) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
            ) {
                items(com.example.model.GrainType.values()) { gType ->
                    val isSel = activeBrush.grain == gType
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .border(1.dp, if (isSel) theme.primary else theme.border.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                            .clickable { editorState.activeBrush = editorState.activeBrush.copy(grain = gType) },
                        color = if (isSel) theme.primary.copy(alpha = 0.15f) else theme.surface
                    ) {
                        Text(
                            text = gType.name,
                            color = if (isSel) theme.primary else theme.muted,
                            fontSize = 9.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            PanelSliderItem(
                label = "Profundidad de Grano",
                displayValue = "${(activeBrush.grainDepth * 100).toInt()}%",
                value = activeBrush.grainDepth,
                valueRange = 0.05f..1f,
                theme = theme,
                onValueChange = { editorState.activeBrush = editorState.activeBrush.copy(grainDepth = it) }
            )

            PanelSliderItem(
                label = "Escala de Grano",
                displayValue = "${activeBrush.grainScale}x",
                value = activeBrush.grainScale,
                valueRange = 0.25f..4f,
                theme = theme,
                onValueChange = { editorState.activeBrush = editorState.activeBrush.copy(grainScale = it) }
            )

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Grano Dinámico Móvil", color = theme.muted, fontSize = 10.sp)
                Switch(
                    checked = activeBrush.grainMoving,
                    onCheckedChange = { editorState.activeBrush = editorState.activeBrush.copy(grainMoving = it) },
                    colors = SwitchDefaults.colors(checkedThumbColor = theme.primary, checkedTrackColor = theme.primary.copy(alpha = 0.3f)),
                    modifier = Modifier.height(24.dp)
                )
            }
        }

        PanelSliderItem(
            label = "Opacidad por Presión",
            displayValue = "${(activeBrush.pressureOpacity * 100).toInt()}%",
            value = activeBrush.pressureOpacity,
            valueRange = 0f..1f,
            theme = theme,
            onValueChange = { editorState.activeBrush = editorState.activeBrush.copy(pressureOpacity = it) }
        )

        // Wet edges
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Bordes Acuarela (Wet Edges)", color = theme.muted, fontSize = 10.sp)
            Switch(
                checked = activeBrush.wetEdges,
                onCheckedChange = { editorState.activeBrush = editorState.activeBrush.copy(wetEdges = it) },
                colors = SwitchDefaults.colors(checkedThumbColor = theme.primary, checkedTrackColor = theme.primary.copy(alpha = 0.3f)),
                modifier = Modifier.height(24.dp)
            )
        }

        if (activeBrush.wetEdges) {
            PanelSliderItem(
                label = "Intensidad Borde Húmedo",
                displayValue = "${(activeBrush.wetEdgesIntensity * 100).toInt()}%",
                value = activeBrush.wetEdgesIntensity,
                valueRange = 0.05f..1f,
                theme = theme,
                onValueChange = { editorState.activeBrush = editorState.activeBrush.copy(wetEdgesIntensity = it) }
            )
        }

        Text("MODO DE FUSIÓN DEL PINCEL", color = theme.primary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(com.example.model.BlendMode.values()) { mode ->
                val isSelected = activeBrush.brushBlendMode == mode
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .border(1.dp, if (isSelected) theme.primary else theme.border.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                        .clickable { editorState.activeBrush = editorState.activeBrush.copy(brushBlendMode = mode) },
                    color = if (isSelected) theme.primary.copy(alpha = 0.2f) else Color.Transparent
                ) {
                    Text(
                        text = mode.label,
                        color = if (isSelected) theme.primary else theme.muted,
                        fontSize = 10.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

// -------------------------------------------------------------
// COMPONENTE HELPER PARA SLIDERS EN PANELES
// -------------------------------------------------------------
@Composable
private fun PanelSliderItem(
    label: String,
    displayValue: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    theme: com.example.model.AppThemeConfig,
    onValueChange: (Float) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(theme.surface, RoundedCornerShape(6.dp))
            .border(1.dp, theme.border.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = theme.muted, fontSize = 10.sp)
            Text(displayValue, color = theme.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = theme.primary,
                activeTrackColor = theme.primary,
                inactiveTrackColor = theme.border
            ),
            modifier = Modifier.height(18.dp)
        )
    }
}
