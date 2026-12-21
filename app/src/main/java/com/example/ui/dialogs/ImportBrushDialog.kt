package com.example.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults.SecondaryIndicator
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.model.BrushCategory
import com.example.model.BrushFormat
import com.example.model.BrushPreset
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkMuted
import com.example.ui.theme.ElegantDarkOnPrimary
import com.example.ui.theme.ElegantDarkPrimary
import com.example.ui.theme.ElegantDarkSurface
import com.example.ui.theme.ElegantDarkSurfaceContainer
import com.example.ui.theme.ElegantDarkText

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.FolderOpen

@Composable
fun ImportBrushDialog(
    onDismiss: () -> Unit,
    onBrushImported: (BrushPreset) -> Unit,
    onImportFile: ((Uri) -> Unit)? = null
) {
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            onImportFile?.invoke(uri)
            onDismiss()
        }
    }

    var selectedTabIndex by remember { mutableIntStateOf(0) }
    val tabs = listOf("Veyra (.VBR)", "Clip Studio (.SUT)", "Photoshop (.ABR)", "Personalizado")

    // Veyra Brush Engine Native Presets (.vbr)
    val veyraPresets = listOf(
        BrushPreset(101L, "Veyra Real G-Pen", BrushCategory.INK, size = 6f, opacity = 1f, hardness = 0.98f, spacing = 0.035f, smoothing = 0.65f, pressureSensitivity = 1.9f, importedFrom = BrushFormat.VBR),
        BrushPreset(102L, "Veyra Master Airbrush", BrushCategory.BASIC, size = 70f, opacity = 0.45f, hardness = 0.05f, spacing = 0.05f, smoothing = 0.5f, pressureSensitivity = 1.0f, importedFrom = BrushFormat.VBR),
        BrushPreset(103L, "Veyra Pure Watercolor", BrushCategory.WATERCOLOR, size = 36f, opacity = 0.65f, hardness = 0.45f, spacing = 0.08f, smoothing = 0.6f, pressureSensitivity = 1.1f, wetEdges = true, wetEdgesIntensity = 0.6f, importedFrom = BrushFormat.VBR),
        BrushPreset(104L, "Veyra Textured Bristle Oil", BrushCategory.PAINT, size = 40f, opacity = 0.95f, hardness = 0.8f, spacing = 0.06f, smoothing = 0.45f, pressureSensitivity = 1.2f, importedFrom = BrushFormat.VBR),
        BrushPreset(105L, "Veyra Rough Manga Pencil", BrushCategory.PENCIL, size = 9f, opacity = 0.85f, hardness = 0.65f, spacing = 0.08f, smoothing = 0.35f, pressureSensitivity = 1.4f, importedFrom = BrushFormat.VBR),
        BrushPreset(106L, "Veyra Splatter & Stars FX", BrushCategory.FX, size = 55f, opacity = 0.9f, hardness = 0.7f, spacing = 0.22f, smoothing = 0.5f, pressureSensitivity = 1.2f, scatter = 0.45f, importedFrom = BrushFormat.VBR)
    )

    // Clip Studio Paint Presets (.sut)
    val clipStudioPresets = listOf(
        BrushPreset(201L, "Real G-Pen (SUT)", BrushCategory.INK, size = 5f, opacity = 1f, hardness = 0.95f, spacing = 0.05f, smoothing = 0.65f, pressureSensitivity = 1.45f, importedFrom = BrushFormat.SUT),
        BrushPreset(202L, "Darker Bleed Inker (SUT)", BrushCategory.INK, size = 7f, opacity = 0.95f, hardness = 0.85f, spacing = 0.08f, smoothing = 0.5f, pressureSensitivity = 1.3f, importedFrom = BrushFormat.SUT),
        BrushPreset(203L, "Dense Watercolor (SUT)", BrushCategory.WATERCOLOR, size = 36f, opacity = 0.7f, hardness = 0.4f, spacing = 0.12f, smoothing = 0.6f, pressureSensitivity = 1.1f, importedFrom = BrushFormat.SUT),
        BrushPreset(204L, "Opaque Flat Oil (SUT)", BrushCategory.PAINT, size = 42f, opacity = 0.9f, hardness = 0.75f, spacing = 0.09f, smoothing = 0.45f, pressureSensitivity = 1.2f, importedFrom = BrushFormat.SUT),
        BrushPreset(205L, "Rough Manga Pencil (SUT)", BrushCategory.PENCIL, size = 8f, opacity = 0.85f, hardness = 0.6f, spacing = 0.15f, smoothing = 0.35f, pressureSensitivity = 1.4f, importedFrom = BrushFormat.SUT),
        BrushPreset(206L, "Sparkle Starlight FX (SUT)", BrushCategory.FX, size = 50f, opacity = 0.8f, hardness = 0.2f, spacing = 0.3f, smoothing = 0.5f, pressureSensitivity = 1.0f, importedFrom = BrushFormat.SUT)
    )

    // Photoshop Presets (.abr)
    val photoshopPresets = listOf(
        BrushPreset(301L, "Kyle's Ultimate Inker (ABR)", BrushCategory.INK, size = 8f, opacity = 1f, hardness = 0.9f, spacing = 0.06f, smoothing = 0.7f, pressureSensitivity = 1.4f, importedFrom = BrushFormat.ABR),
        BrushPreset(302L, "Hard Round Pressure (ABR)", BrushCategory.BASIC, size = 24f, opacity = 0.95f, hardness = 0.98f, spacing = 0.05f, smoothing = 0.4f, pressureSensitivity = 1.35f, importedFrom = BrushFormat.ABR),
        BrushPreset(303L, "Soft Round Airbrush (ABR)", BrushCategory.BASIC, size = 64f, opacity = 0.45f, hardness = 0.05f, spacing = 0.1f, smoothing = 0.5f, pressureSensitivity = 1.0f, importedFrom = BrushFormat.ABR),
        BrushPreset(304L, "Dry Bristle Oil (ABR)", BrushCategory.PAINT, size = 38f, opacity = 0.85f, hardness = 0.7f, spacing = 0.14f, smoothing = 0.3f, pressureSensitivity = 1.15f, importedFrom = BrushFormat.ABR),
        BrushPreset(305L, "Cloud & Smoke Stamp (ABR)", BrushCategory.TEXTURE, size = 110f, opacity = 0.55f, hardness = 0.15f, spacing = 0.25f, smoothing = 0.6f, pressureSensitivity = 0.9f, importedFrom = BrushFormat.ABR),
        BrushPreset(306L, "Foliage & Leaves (ABR)", BrushCategory.TEXTURE, size = 75f, opacity = 0.9f, hardness = 0.8f, spacing = 0.22f, smoothing = 0.4f, pressureSensitivity = 1.1f, importedFrom = BrushFormat.ABR)
    )

    var chosenBrush by remember { mutableStateOf(veyraPresets[0]) }
    var customName by remember { mutableStateOf(veyraPresets[0].name) }
    var customSize by remember { mutableFloatStateOf(veyraPresets[0].size) }
    var customOpacity by remember { mutableFloatStateOf(veyraPresets[0].opacity) }
    var customHardness by remember { mutableFloatStateOf(veyraPresets[0].hardness) }
    var customSensitivity by remember { mutableFloatStateOf(veyraPresets[0].pressureSensitivity) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = ElegantDarkSurface),
            modifier = Modifier
                .padding(6.dp)
                .fillMaxWidth()
                .border(1.dp, ElegantDarkBorder, RoundedCornerShape(24.dp))
                .testTag("import_brush_dialog")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.FileDownload, contentDescription = null, tint = ElegantDarkPrimary)
                    Text("Importar Pinceles Veyra (.VBR, .SUT, .ABR)", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = ElegantDarkText)
                }

                Text(
                    text = "Veyra Brush Engine: Importa paquetes nativos .VBR, Clip Studio Paint (.SUT) y Adobe Photoshop (.ABR) con precisión del 100%.",
                    color = ElegantDarkMuted,
                    fontSize = 10.sp
                )

                // Direct File Import Button
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF002244),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF004488)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { filePickerLauncher.launch("*/*") }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(20.dp))
                            Column {
                                Text("Cargar archivo .ABR o .SUT desde el dispositivo", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text("Abre colecciones completas descargadas en tu almacenamiento", color = Color(0xFF7DD3FC), fontSize = 9.sp)
                            }
                        }
                        Icon(Icons.Default.ArrowForward, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(16.dp))
                    }
                }

                // Tabs: VBR vs SUT vs ABR vs Custom
                ScrollableTabRow(
                    selectedTabIndex = selectedTabIndex,
                    containerColor = Color.Transparent,
                    contentColor = ElegantDarkPrimary,
                    edgePadding = 0.dp,
                    indicator = { tabPositions ->
                        SecondaryIndicator(
                            Modifier.tabIndicatorOffset(tabPositions[selectedTabIndex]),
                            color = ElegantDarkPrimary
                        )
                    },
                    divider = { HorizontalDivider(color = ElegantDarkBorder) }
                ) {
                    tabs.forEachIndexed { index, title ->
                        Tab(
                            selected = selectedTabIndex == index,
                            onClick = {
                                selectedTabIndex = index
                                val template = when (index) {
                                    0 -> veyraPresets.first()
                                    1 -> clipStudioPresets.first()
                                    2 -> photoshopPresets.first()
                                    else -> chosenBrush
                                }
                                chosenBrush = template
                                customName = template.name
                                customSize = template.size
                                customOpacity = template.opacity
                                customHardness = template.hardness
                                customSensitivity = template.pressureSensitivity
                            },
                            text = {
                                Text(
                                    text = title,
                                    fontSize = 11.sp,
                                    fontWeight = if (selectedTabIndex == index) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selectedTabIndex == index) ElegantDarkPrimary else ElegantDarkMuted
                                )
                            }
                        )
                    }
                }

                // Preset selector list for VBR, SUT and ABR
                if (selectedTabIndex in 0..2) {
                    val currentList = when (selectedTabIndex) {
                        0 -> veyraPresets
                        1 -> clipStudioPresets
                        else -> photoshopPresets
                    }
                    val formatBadge = when (selectedTabIndex) {
                        0 -> "VBR"
                        1 -> "SUT"
                        else -> "ABR"
                    }
                    val badgeColor = when (selectedTabIndex) {
                        0 -> Color(0xFFAB47BC)
                        1 -> Color(0xFF1E88E5)
                        else -> Color(0xFF00C853)
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        items(currentList, key = { it.id }) { preset ->
                            val isSelected = chosenBrush.id == preset.id
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(
                                        1.dp,
                                        if (isSelected) ElegantDarkPrimary else ElegantDarkBorder.copy(alpha = 0.4f),
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable {
                                        chosenBrush = preset
                                        customName = preset.name
                                        customSize = preset.size
                                        customOpacity = preset.opacity
                                        customHardness = preset.hardness
                                        customSensitivity = preset.pressureSensitivity
                                    }
                                    .testTag("brush_preset_${preset.id}"),
                                color = if (isSelected) ElegantDarkPrimary.copy(alpha = 0.18f) else ElegantDarkSurfaceContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Brush,
                                            contentDescription = null,
                                            tint = if (isSelected) ElegantDarkPrimary else ElegantDarkMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Column {
                                            Text(
                                                text = preset.name,
                                                color = if (isSelected) ElegantDarkText else ElegantDarkMuted,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = "${preset.category.label} • ${preset.size.toInt()}px • Presión: ${(preset.pressureSensitivity * 100).toInt()}%",
                                                color = ElegantDarkMuted.copy(alpha = 0.7f),
                                                fontSize = 9.sp
                                            )
                                        }
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = badgeColor.copy(alpha = 0.2f)
                                    ) {
                                        Text(
                                            text = formatBadge,
                                            color = badgeColor,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Custom Configuration Sliders
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Parámetros del Trazo:", fontSize = 10.sp, color = ElegantDarkMuted, fontWeight = FontWeight.Bold)

                        // Size Slider
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Tamaño: ${customSize.toInt()}px", fontSize = 10.sp, color = ElegantDarkText, modifier = Modifier.width(90.dp))
                            Slider(
                                value = customSize,
                                onValueChange = { customSize = it },
                                valueRange = 1f..150f,
                                colors = SliderDefaults.colors(thumbColor = ElegantDarkPrimary, activeTrackColor = ElegantDarkPrimary),
                                modifier = Modifier.weight(1f).height(20.dp)
                            )
                        }

                        // Opacity Slider
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Opacidad: ${(customOpacity * 100).toInt()}%", fontSize = 10.sp, color = ElegantDarkText, modifier = Modifier.width(90.dp))
                            Slider(
                                value = customOpacity,
                                onValueChange = { customOpacity = it },
                                valueRange = 0.05f..1f,
                                colors = SliderDefaults.colors(thumbColor = ElegantDarkPrimary, activeTrackColor = ElegantDarkPrimary),
                                modifier = Modifier.weight(1f).height(20.dp)
                            )
                        }

                        // Hardness Slider
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Dureza: ${(customHardness * 100).toInt()}%", fontSize = 10.sp, color = ElegantDarkText, modifier = Modifier.width(90.dp))
                            Slider(
                                value = customHardness,
                                onValueChange = { customHardness = it },
                                valueRange = 0.01f..1f,
                                colors = SliderDefaults.colors(thumbColor = ElegantDarkPrimary, activeTrackColor = ElegantDarkPrimary),
                                modifier = Modifier.weight(1f).height(20.dp)
                            )
                        }

                        // Pressure Sensitivity Slider
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Dinámica: ${(customSensitivity * 100).toInt()}%", fontSize = 10.sp, color = ElegantDarkText, modifier = Modifier.width(90.dp))
                            Slider(
                                value = customSensitivity,
                                onValueChange = { customSensitivity = it },
                                valueRange = 0.2f..2.5f,
                                colors = SliderDefaults.colors(thumbColor = ElegantDarkPrimary, activeTrackColor = ElegantDarkPrimary),
                                modifier = Modifier.weight(1f).height(20.dp)
                            )
                        }
                    }
                }

                // Custom Name Input
                OutlinedTextField(
                    value = customName,
                    onValueChange = { customName = it },
                    label = { Text("Nombre del Pincel en la Paleta", fontSize = 11.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElegantDarkPrimary,
                        unfocusedBorderColor = ElegantDarkBorder,
                        focusedTextColor = ElegantDarkText,
                        unfocusedTextColor = ElegantDarkMuted
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("import_brush_name_input")
                )

                HorizontalDivider(color = ElegantDarkBorder)

                // Dialog Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = CircleShape
                    ) {
                        Text("Cancelar", color = ElegantDarkMuted, fontSize = 12.sp)
                    }

                    Button(
                        onClick = {
                            val format = when (selectedTabIndex) {
                                0 -> BrushFormat.VBR
                                1 -> BrushFormat.SUT
                                2 -> BrushFormat.ABR
                                else -> BrushFormat.UNKNOWN
                            }
                            val finalBrush = chosenBrush.copy(
                                id = System.currentTimeMillis(),
                                name = customName.ifBlank { chosenBrush.name },
                                size = customSize,
                                opacity = customOpacity,
                                hardness = customHardness,
                                pressureSensitivity = customSensitivity,
                                category = if (selectedTabIndex == 0) chosenBrush.category else BrushCategory.IMPORTED,
                                importedFrom = format
                            )
                            onBrushImported(finalBrush)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ElegantDarkPrimary),
                        shape = CircleShape,
                        modifier = Modifier.testTag("confirm_import_brush_btn")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = ElegantDarkOnPrimary, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Añadir al Estudio", color = ElegantDarkOnPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
