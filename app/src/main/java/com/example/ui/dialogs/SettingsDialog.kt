package com.example.ui.dialogs

import android.graphics.Path
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Palette
import com.example.model.AppThemeConfig
import com.example.model.WorkspaceMode
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tablet
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.ButtonComboShortcut
import com.example.model.ControllerType
import com.example.model.ExportFormat
import com.example.model.StudioAction
import com.example.state.EditorState
import com.example.ui.theme.ElegantDarkBg
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkMuted
import com.example.ui.theme.ElegantDarkOnPrimary
import com.example.ui.theme.ElegantDarkPrimary
import com.example.ui.theme.ElegantDarkSurface
import com.example.ui.theme.ElegantDarkSurfaceContainer
import com.example.ui.theme.ElegantDarkText
import kotlin.math.pow
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsDialog(
    editorState: EditorState,
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabTitles = listOf("Espacio & Interfaz", "Tema & Colores", "Lienzo & PPP", "Importar & Exportar", "Curva de Presión", "Mandos & Atajos")

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = ElegantDarkSurface),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.88f)
                .border(1.dp, ElegantDarkBorder, RoundedCornerShape(24.dp))
                .testTag("settings_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                // Dialog Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(ElegantDarkPrimary.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = null, tint = ElegantDarkPrimary, modifier = Modifier.size(20.dp))
                        }
                        Column {
                            Text("Configuración de Estudio", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = ElegantDarkText)
                            Text("Ajustes de espacio de trabajo, lienzo, stylus y mandos", fontSize = 11.sp, color = ElegantDarkMuted)
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(32.dp).testTag("close_settings_btn")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = ElegantDarkMuted)
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Navigation Tabs
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = ElegantDarkSurfaceContainer,
                    contentColor = ElegantDarkPrimary,
                    indicator = { tabPositions ->
                        TabRowDefaults.SecondaryIndicator(
                            Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                            color = ElegantDarkPrimary
                        )
                    },
                    modifier = Modifier.clip(RoundedCornerShape(12.dp))
                ) {
                    tabTitles.forEachIndexed { index, title ->
                        Tab(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            text = {
                                Text(
                                    text = title,
                                    fontSize = 11.sp,
                                    fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selectedTab == index) ElegantDarkPrimary else ElegantDarkMuted
                                )
                            },
                            modifier = Modifier.testTag("settings_tab_$index")
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Tab Content
                Box(modifier = Modifier.weight(1f)) {
                    when (selectedTab) {
                        0 -> WorkspaceSettingsTab(editorState = editorState)
                        1 -> ThemeSettingsTab(editorState = editorState)
                        2 -> CanvasSettingsTab(editorState = editorState, onApplied = onDismiss)
                        3 -> ImportExportTab(editorState = editorState, onDismiss = onDismiss)
                        4 -> PressureCurveTab(editorState = editorState)
                        5 -> ControllerShortcutsTab(editorState = editorState)
                    }
                }
            }
        }
    }
}

// ============================================================
// 🎨 TAB 0: ESPACIO DE TRABAJO & INTERFAZ
// ============================================================
@Composable
fun WorkspaceSettingsTab(editorState: EditorState) {
    val currentMode = editorState.workspaceMode

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Seleccionar Espacio de Trabajo",
            color = ElegantDarkText,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )
        Text(
            text = "Personaliza la disposición visual de herramientas, capas y ventanas según tu flujo de dibujo preferido.",
            color = ElegantDarkMuted,
            fontSize = 11.sp
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Option 1: Diseño Clásico (Photoshop)
            val isClassicSelected = currentMode == WorkspaceMode.SIMPLE || currentMode == WorkspaceMode.STUDIO_LANDSCAPE
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isClassicSelected) ElegantDarkPrimary.copy(alpha = 0.12f) else ElegantDarkSurfaceContainer
                ),
                modifier = Modifier
                    .weight(1f)
                    .border(
                        width = if (isClassicSelected) 2.dp else 1.dp,
                        color = if (isClassicSelected) ElegantDarkPrimary else ElegantDarkBorder,
                        shape = RoundedCornerShape(16.dp)
                    )
                    .clickable {
                        editorState.switchWorkspaceMode(WorkspaceMode.SIMPLE)
                    }
                    .testTag("select_workspace_simple_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isClassicSelected) ElegantDarkPrimary else ElegantDarkBorder),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Dashboard,
                                contentDescription = null,
                                tint = if (isClassicSelected) ElegantDarkOnPrimary else ElegantDarkText,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        if (isClassicSelected) {
                            Surface(
                                shape = CircleShape,
                                color = ElegantDarkPrimary
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = ElegantDarkOnPrimary, modifier = Modifier.size(12.dp))
                                    Text("Activo", color = ElegantDarkOnPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    Text(
                        text = "Diseño Clásico (Photoshop)",
                        color = if (isClassicSelected) ElegantDarkPrimary else ElegantDarkText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )

                    Text(
                        text = "Barra de menús superior estilo escritorio, pestañas de documento, riel de herramientas lateral y dock derecho acoplable.",
                        color = ElegantDarkMuted,
                        fontSize = 10.sp,
                        lineHeight = 14.sp
                    )
                }
            }

            // Option 2: Modo Studio 1.0 (Nuevo diseño horizontal para tabletas)
            val isStudio10Selected = currentMode == WorkspaceMode.STUDIO_1_0
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isStudio10Selected) ElegantDarkPrimary.copy(alpha = 0.12f) else ElegantDarkSurfaceContainer
                ),
                modifier = Modifier
                    .weight(1f)
                    .border(
                        width = if (isStudio10Selected) 2.dp else 1.dp,
                        color = if (isStudio10Selected) ElegantDarkPrimary else ElegantDarkBorder,
                        shape = RoundedCornerShape(16.dp)
                    )
                    .clickable {
                        editorState.switchWorkspaceMode(WorkspaceMode.STUDIO_1_0)
                    }
                    .testTag("select_workspace_studio_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isStudio10Selected) ElegantDarkPrimary else ElegantDarkBorder),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.GridView,
                                contentDescription = null,
                                tint = if (isStudio10Selected) ElegantDarkOnPrimary else ElegantDarkText,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        if (isStudio10Selected) {
                            Surface(
                                shape = CircleShape,
                                color = ElegantDarkPrimary
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = ElegantDarkOnPrimary, modifier = Modifier.size(12.dp))
                                    Text("Activo", color = ElegantDarkOnPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    Text(
                        text = "Modo Studio 1.0 (Tableta)",
                        color = if (isStudio10Selected) ElegantDarkPrimary else ElegantDarkText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )

                    Text(
                        text = "Nuevo diseño para tabletas en horizontal: barra flotante en 3 islas, deslizadores táctiles verticales, tarjetas de capas y línea de tiempo panorámica para animación.",
                        color = ElegantDarkMuted,
                        fontSize = 10.sp,
                        lineHeight = 14.sp
                    )
                }
            }
        }

        HorizontalDivider(color = ElegantDarkBorder)

        // Quick Brush Bar Information Card
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = ElegantDarkSurfaceContainer),
            modifier = Modifier.fillMaxWidth().border(1.dp, ElegantDarkBorder, RoundedCornerShape(14.dp))
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(ElegantDarkPrimary.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = null,
                        tint = ElegantDarkPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Barra Rápida de Tamaño y Opacidad",
                        color = ElegantDarkText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    Text(
                        text = "Disponible en ambos modos (Sencillo y Estudio). Desliza con el pulgar para ajustar diámetro (1px - 500px) y opacidad (1% - 100%) sin interrumpir tu trazo.",
                        color = ElegantDarkMuted,
                        fontSize = 10.sp
                    )
                }
            }
        }
    }
}

// ============================================================
// 🎨 TAB 1: TEMA & PERSONALIZACIÓN DE COLORES DE INTERFAZ
// ============================================================
@Composable
fun ThemeSettingsTab(editorState: EditorState) {
    val theme = editorState.appTheme
    var activeColorTarget by remember { mutableStateOf("primary") } // "primary", "surface", "galleryBg", "canvasBg"

    val curatedSwatches = listOf(
        // Vibrant primaries
        Color(0xFF8B5CF6), Color(0xFF00E5FF), Color(0xFF10B981), Color(0xFFF59E0B),
        Color(0xFFEF4444), Color(0xFFEC4899), Color(0xFF3B82F6), Color(0xFF14B8A6),
        Color(0xFF6366F1), Color(0xFFD946EF), Color(0xFF84CC16), Color(0xFFF97316),
        // Dark & Neutral tones for surfaces & gallery background
        Color(0xFF121216), Color(0xFF181820), Color(0xFF1F1F2C), Color(0xFF252536),
        Color(0xFF0D1117), Color(0xFF161B22), Color(0xFF0F172A), Color(0xFF1E293B),
        Color(0xFF1A1A1A), Color(0xFF262626), Color(0xFF2E243D), Color(0xFF1D2628),
        // Light tones
        Color(0xFFF8FAFC), Color(0xFFF1F5F9), Color(0xFFFFFFFF), Color(0xFFE2E8F0)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Section 1: Presets
        Text(
            text = "Paletas de Color Predefinidas",
            color = theme.text,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp
        )
        Text(
            text = "Elige una combinación de colores completa diseñada para Modo Sencillo, Modo Estudio y la Galería.",
            color = theme.muted,
            fontSize = 11.sp
        )

        // Grid of Presets (2 columns)
        val presets = AppThemeConfig.PRESETS
        for (i in presets.indices step 2) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                for (j in 0 until 2) {
                    val index = i + j
                    if (index < presets.size) {
                        val preset = presets[index]
                        val isCurrent = theme.presetName == preset.presetName

                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isCurrent) preset.primary.copy(alpha = 0.16f) else theme.surfaceContainer
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .border(
                                    width = if (isCurrent) 2.dp else 1.dp,
                                    color = if (isCurrent) preset.primary else theme.border,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    editorState.setThemePreset(preset)
                                }
                                .testTag("theme_preset_${preset.presetName}")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                // Mini Palette preview dots
                                Row(horizontalArrangement = Arrangement.spacedBy((-4).dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(preset.primary)
                                            .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(preset.surface)
                                            .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(preset.galleryBg)
                                            .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                                    )
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = preset.presetName,
                                        color = if (isCurrent) preset.primary else theme.text,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = if (preset.isLight) "Tema Claro" else "Tema Oscuro",
                                        color = theme.muted,
                                        fontSize = 9.sp
                                    )
                                }

                                if (isCurrent) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = "Activo",
                                        tint = preset.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        HorizontalDivider(color = theme.border)

        // Section 2: Custom Color Mixer
        Text(
            text = "Personalización Manual de Colores",
            color = theme.text,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp
        )
        Text(
            text = "Toca un elemento de la interfaz para personalizar su color individualmente. Los cambios se guardan automáticamente y afectan la Galería y el Estudio.",
            color = theme.muted,
            fontSize = 11.sp
        )

        // 4 Color Target Selector Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val targets = listOf(
                Triple("primary", "Color Acento", theme.primary),
                Triple("surface", "Paneles & UI", theme.surface),
                Triple("galleryBg", "Fondo Galería", theme.galleryBg),
                Triple("canvasBg", "Fondo Espacio", theme.canvasBg)
            )

            targets.forEach { (targetId, label, currentColor) ->
                val isSelected = activeColorTarget == targetId
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) theme.primary.copy(alpha = 0.16f) else theme.surfaceContainer
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .border(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) theme.primary else theme.border,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { activeColorTarget = targetId }
                        .testTag("color_target_$targetId")
                ) {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(currentColor)
                                .border(1.5.dp, if (isSelected) theme.primary else theme.border, CircleShape)
                        )
                        Text(
                            text = label,
                            color = if (isSelected) theme.primary else theme.text,
                            fontSize = 9.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            maxLines = 2
                        )
                    }
                }
            }
        }

        // Swatches Palette for Selected Color Target
        Text(
            text = "Muestras de Color Rápidas",
            color = theme.muted,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )

        // 2 Rows of Swatches
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val rows = curatedSwatches.chunked(12)
            rows.forEach { rowSwatches ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    rowSwatches.forEach { swatchColor ->
                        val isCurrentColor = when (activeColorTarget) {
                            "primary" -> theme.primary == swatchColor
                            "surface" -> theme.surface == swatchColor
                            "galleryBg" -> theme.galleryBg == swatchColor
                            else -> theme.canvasBg == swatchColor
                        }

                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .border(
                                    width = if (isCurrentColor) 2.dp else 1.dp,
                                    color = if (isCurrentColor) Color.White else theme.border,
                                    shape = CircleShape
                                )
                                .clickable {
                                    when (activeColorTarget) {
                                        "primary" -> editorState.updateThemePrimary(swatchColor)
                                        "surface" -> editorState.updateThemeSurface(swatchColor)
                                        "galleryBg" -> editorState.updateThemeGalleryBg(swatchColor)
                                        "canvasBg" -> editorState.updateThemeCanvasBg(swatchColor)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isCurrentColor) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    tint = if (swatchColor.red * 0.299 + swatchColor.green * 0.587 + swatchColor.blue * 0.114 > 0.5) Color.Black else Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section 3: Live Theme Mockup Preview
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = theme.surfaceContainer),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, theme.border, RoundedCornerShape(14.dp))
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Vista Previa en Vivo de la Interfaz & Galería",
                    color = theme.text,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )

                // Simulated Gallery Card
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(theme.galleryBg)
                        .border(1.dp, theme.border, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        com.example.ui.components.LivinxLogoIcon(
                            size = 28.dp,
                            cornerRadius = 6.dp,
                            elevation = 1.dp
                        )
                        Column {
                            Text("Fondo de Galería", color = theme.text, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text("Color dinámico aplicado", color = theme.muted, fontSize = 9.sp)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = theme.primary
                    ) {
                        Text(
                            text = "Botón Acento",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Reset to Default Button
        Button(
            onClick = {
                editorState.setThemePreset(com.example.model.AppThemeConfig.PRESETS[0])
            },
            colors = ButtonDefaults.buttonColors(containerColor = theme.surfaceContainer),
            modifier = Modifier.fillMaxWidth().border(1.dp, theme.border, RoundedCornerShape(12.dp))
        ) {
            Text("Restablecer a Tema Violeta Obsidiana", color = theme.text, fontSize = 11.sp)
        }
    }
}

// ============================================================
// 📐 TAB 2: LIENZO & PPP (CANVAS & DPI SETTINGS)
// ============================================================
@Composable
fun CanvasSettingsTab(editorState: EditorState, onApplied: () -> Unit) {
    val currentDoc = editorState.document
    val currentW = currentDoc?.settings?.width ?: 1920
    val currentH = currentDoc?.settings?.height ?: 1080
    val currentDpi = currentDoc?.settings?.dpi ?: 300

    var widthStr by remember { mutableStateOf(currentW.toString()) }
    var heightStr by remember { mutableStateOf(currentH.toString()) }
    var dpiStr by remember { mutableStateOf(currentDpi.toString()) }
    var resampleContent by remember { mutableStateOf(true) }

    val presets = listOf(
        // Papel & Impresión
        CanvasPresetItem("A4 (300 PPP)", 2480, 3508, 300, "Impresión Estándar"),
        CanvasPresetItem("A3 (300 PPP)", 3508, 4960, 300, "Gran Formato"),
        CanvasPresetItem("A5 (300 PPP)", 1748, 2480, 300, "Cuaderno de Bocetos"),
        CanvasPresetItem("B5 Manga (600 PPP)", 2067, 2929, 600, "Cómic / Manga"),
        CanvasPresetItem("Carta / Letter", 2550, 3300, 300, "Documento USA"),
        // Digital & Redes
        CanvasPresetItem("4K UHD Ultra", 3840, 2160, 300, "Pantalla 4K"),
        CanvasPresetItem("Full HD (1080p)", 1920, 1080, 150, "Digital Estándar"),
        CanvasPresetItem("Cuadrado HD 1:1", 2048, 2048, 300, "Ilustración"),
        CanvasPresetItem("Instagram Story", 1080, 1920, 72, "Vertical 9:16"),
        CanvasPresetItem("Webtoon Episodio", 800, 2560, 150, "Cómic Web Vertical")
    )

    val dpiValues = listOf(72, 150, 300, 600)

    val safeW = widthStr.toIntOrNull() ?: 1920
    val safeH = heightStr.toIntOrNull() ?: 1080
    val safeDpi = dpiStr.toIntOrNull() ?: 300

    // Physical dimensions calculation (cm)
    val widthCm = (safeW / safeDpi.toFloat()) * 2.54f
    val heightCm = (safeH / safeDpi.toFloat()) * 2.54f
    val widthIn = safeW / safeDpi.toFloat()
    val heightIn = safeH / safeDpi.toFloat()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Current Resolution Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = ElegantDarkSurfaceContainer,
            shape = RoundedCornerShape(12.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, ElegantDarkBorder)
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Dimensiones Físicas Calculadas:", fontSize = 11.sp, color = ElegantDarkMuted)
                    Text(
                        String.format("%.1f × %.1f cm (%.2f × %.2f in)", widthCm, heightCm, widthIn, heightIn),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = ElegantDarkPrimary
                    )
                }

                Surface(
                    color = ElegantDarkPrimary.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "$safeDpi PPP",
                        color = ElegantDarkPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Quick Presets Grid
        Text("Plantillas de Lienzo & Formatos:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ElegantDarkText)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // First 5
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                presets.take(5).forEach { preset ->
                    PresetButton(preset = preset) {
                        widthStr = preset.width.toString()
                        heightStr = preset.height.toString()
                        dpiStr = preset.dpi.toString()
                    }
                }
            }
            // Next 5
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                presets.drop(5).forEach { preset ->
                    PresetButton(preset = preset) {
                        widthStr = preset.width.toString()
                        heightStr = preset.height.toString()
                        dpiStr = preset.dpi.toString()
                    }
                }
            }
        }

        // Custom Inputs
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = widthStr,
                onValueChange = { widthStr = it.filter { c -> c.isDigit() } },
                label = { Text("Ancho (px)", fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("settings_canvas_width"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElegantDarkPrimary,
                    unfocusedBorderColor = ElegantDarkBorder,
                    focusedTextColor = ElegantDarkText,
                    unfocusedTextColor = ElegantDarkMuted
                )
            )

            OutlinedTextField(
                value = heightStr,
                onValueChange = { heightStr = it.filter { c -> c.isDigit() } },
                label = { Text("Alto (px)", fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("settings_canvas_height"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElegantDarkPrimary,
                    unfocusedBorderColor = ElegantDarkBorder,
                    focusedTextColor = ElegantDarkText,
                    unfocusedTextColor = ElegantDarkMuted
                )
            )
        }

        // DPI / PPP Selector
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Densidad de Píxeles (Calidad PPP / DPI):", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ElegantDarkText)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                dpiValues.forEach { dpi ->
                    val isSelected = dpiStr == dpi.toString()
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { dpiStr = dpi.toString() }
                            .testTag("settings_dpi_$dpi"),
                        color = if (isSelected) ElegantDarkPrimary else ElegantDarkSurfaceContainer,
                        border = androidx.compose.foundation.BorderStroke(1.dp, if (isSelected) ElegantDarkPrimary else ElegantDarkBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "$dpi PPP",
                                color = if (isSelected) ElegantDarkOnPrimary else ElegantDarkText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = when (dpi) {
                                    72 -> "Web/Pantalla"
                                    150 -> "Borrador"
                                    300 -> "Impresión"
                                    else -> "Manga HD"
                                },
                                color = if (isSelected) ElegantDarkOnPrimary.copy(alpha = 0.8f) else ElegantDarkMuted,
                                fontSize = 9.sp
                            )
                        }
                    }
                }
            }
        }

        // Resample Checkbox
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Checkbox(
                checked = resampleContent,
                onCheckedChange = { resampleContent = it },
                colors = CheckboxDefaults.colors(checkedColor = ElegantDarkPrimary)
            )
            Column {
                Text("Reescalar contenido existente (Bilineal HD)", fontSize = 12.sp, color = ElegantDarkText, fontWeight = FontWeight.Medium)
                Text("Ajusta las capas de dibujo proporcionalmente al nuevo tamaño", fontSize = 10.sp, color = ElegantDarkMuted)
            }
        }

        Spacer(Modifier.height(4.dp))

        Button(
            onClick = {
                editorState.resizeDocument(safeW, safeH, safeDpi, resampleContent)
                onApplied()
            },
            modifier = Modifier.fillMaxWidth().height(46.dp).testTag("apply_canvas_resize_btn"),
            colors = ButtonDefaults.buttonColors(containerColor = ElegantDarkPrimary),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("Aplicar Nuevo Tamaño y Calidad", color = ElegantDarkOnPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
}

data class CanvasPresetItem(val name: String, val width: Int, val height: Int, val dpi: Int, val desc: String)

@Composable
fun PresetButton(preset: CanvasPresetItem, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() },
        color = ElegantDarkSurfaceContainer,
        border = androidx.compose.foundation.BorderStroke(1.dp, ElegantDarkBorder.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(preset.name, color = ElegantDarkText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Text("${preset.width}×${preset.height} px", color = ElegantDarkMuted, fontSize = 9.sp)
            }
            Text(preset.desc, color = ElegantDarkPrimary, fontSize = 9.sp, fontWeight = FontWeight.Medium)
        }
    }
}

// ============================================================
// ✍️ TAB 2: CURVA DE PRESIÓN & STYLUS
// ============================================================
@Composable
fun PressureCurveTab(editorState: EditorState) {
    var curveValue by remember { mutableFloatStateOf(editorState.tabletSettings.pressureCurve) }
    var palmRejection by remember { mutableStateOf(editorState.tabletSettings.palmRejection) }
    var tiltSensitivity by remember { mutableStateOf(editorState.tabletSettings.tiltSensitivityEnabled) }

    // Test scratchpad strokes
    val scratchpadStrokes = remember { mutableStateListOf<List<Pair<Offset, Float>>>() }
    var currentStroke by remember { mutableStateOf<List<Pair<Offset, Float>>?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Curve description and visual slider
        val sensitivityLabel = when {
            curveValue < 0.6f -> "Extremadamente Sensible (Suave / Toque Ligero)"
            curveValue < 0.9f -> "Sensible (Trazos Rápidos)"
            curveValue in 0.9f..1.1f -> "Lineal / Estándar"
            curveValue in 1.1f..1.8f -> "Dura (Mayor Control en Trazos Gruesos)"
            else -> "Muy Dura / Firme (Requiere Presión Fuerte)"
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = ElegantDarkSurfaceContainer,
            shape = RoundedCornerShape(12.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, ElegantDarkBorder)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Respuesta de Presión:", fontSize = 12.sp, color = ElegantDarkMuted)
                    Text(
                        sensitivityLabel,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = ElegantDarkPrimary
                    )
                }

                Slider(
                    value = curveValue,
                    onValueChange = {
                        curveValue = it
                        editorState.updatePressureCurve(it)
                    },
                    valueRange = 0.3f..2.5f,
                    colors = SliderDefaults.colors(
                        thumbColor = ElegantDarkPrimary,
                        activeTrackColor = ElegantDarkPrimary,
                        inactiveTrackColor = ElegantDarkBorder
                    ),
                    modifier = Modifier.testTag("pressure_curve_slider")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Suave (0.3x)", fontSize = 10.sp, color = ElegantDarkMuted)
                    Text("Lineal (1.0x)", fontSize = 10.sp, color = ElegantDarkMuted)
                    Text("Dura (2.5x)", fontSize = 10.sp, color = ElegantDarkMuted)
                }

                // Quick Curve Presets
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Muy Suave" to 0.4f, "Lineal" to 1.0f, "Dura" to 1.6f, "Firme" to 2.2f).forEach { (label, value) ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    curveValue = value
                                    editorState.updatePressureCurve(value)
                                },
                            color = if (kotlin.math.abs(curveValue - value) < 0.1f) ElegantDarkPrimary.copy(alpha = 0.25f) else ElegantDarkBg,
                            border = androidx.compose.foundation.BorderStroke(1.dp, ElegantDarkBorder)
                        ) {
                            Text(
                                text = label,
                                color = if (kotlin.math.abs(curveValue - value) < 0.1f) ElegantDarkPrimary else ElegantDarkMuted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(vertical = 6.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        // Visual Curve Graph & Live Scratchpad side by side
        Row(
            modifier = Modifier.fillMaxWidth().height(160.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Pressure Curve Graph
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ElegantDarkSurfaceContainer)
                    .border(1.dp, ElegantDarkBorder, RoundedCornerShape(12.dp))
                    .padding(8.dp)
            ) {
                Text("Gráfico de Curva f(p) = p^γ", fontSize = 10.sp, color = ElegantDarkMuted, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height

                    // Grid lines
                    drawLine(Color.White.copy(alpha = 0.08f), Offset(0f, h / 2f), Offset(w, h / 2f))
                    drawLine(Color.White.copy(alpha = 0.08f), Offset(w / 2f, 0f), Offset(w / 2f, h))

                    // Linear baseline (dashed)
                    drawLine(Color.White.copy(alpha = 0.2f), Offset(0f, h), Offset(w, 0f), strokeWidth = 1.5f)

                    // Actual response curve
                    val path = androidx.compose.ui.graphics.Path()
                    val steps = 40
                    for (i in 0..steps) {
                        val input = i / steps.toFloat()
                        val output = input.toDouble().pow(curveValue.toDouble()).toFloat()
                        val x = input * w
                        val y = (1f - output) * h
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }

                    drawPath(path, color = ElegantDarkPrimary, style = Stroke(width = 3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }

            // Live Test Scratchpad Area
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ElegantDarkBg)
                    .border(1.dp, ElegantDarkPrimary.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .padding(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Área de Prueba (Dibuja aquí)", fontSize = 10.sp, color = ElegantDarkPrimary, fontWeight = FontWeight.Bold)
                    IconButton(
                        onClick = { scratchpadStrokes.clear() },
                        modifier = Modifier.size(20.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Limpiar", tint = ElegantDarkMuted, modifier = Modifier.size(14.dp))
                    }
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(curveValue) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    currentStroke = listOf(offset to 0.5f)
                                },
                                onDrag = { change, _ ->
                                    val current = currentStroke ?: emptyList()
                                    val simulatedPressure = (change.position.y / size.height).coerceIn(0.1f, 1.5f)
                                    val adjusted = simulatedPressure.toDouble().pow(curveValue.toDouble()).toFloat()
                                    currentStroke = current + (change.position to adjusted)
                                },
                                onDragEnd = {
                                    currentStroke?.let { scratchpadStrokes.add(it) }
                                    currentStroke = null
                                }
                            )
                        }
                ) {
                    // Draw saved strokes
                    scratchpadStrokes.forEach { stroke ->
                        if (stroke.size >= 2) {
                            for (i in 0 until stroke.size - 1) {
                                val p1 = stroke[i]
                                val p2 = stroke[i + 1]
                                drawLine(
                                    color = ElegantDarkText,
                                    start = p1.first,
                                    end = p2.first,
                                    strokeWidth = (p2.second * 16f).coerceIn(2f, 24f),
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                    }

                    // Draw current stroke
                    currentStroke?.let { stroke ->
                        if (stroke.size >= 2) {
                            for (i in 0 until stroke.size - 1) {
                                val p1 = stroke[i]
                                val p2 = stroke[i + 1]
                                drawLine(
                                    color = ElegantDarkPrimary,
                                    start = p1.first,
                                    end = p2.first,
                                    strokeWidth = (p2.second * 16f).coerceIn(2f, 24f),
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                    }
                }
            }
        }

        // Palm Rejection & Tilt Sensitivity Toggles
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = ElegantDarkSurfaceContainer,
            shape = RoundedCornerShape(12.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, ElegantDarkBorder)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Rechazo de Palma (Palm Rejection Pro)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ElegantDarkText)
                        Text("Descarta apoyos accidentales de mano cuando usas stylus", fontSize = 10.sp, color = ElegantDarkMuted)
                    }
                    Switch(
                        checked = palmRejection,
                        onCheckedChange = {
                            palmRejection = it
                            editorState.tabletSettings = editorState.tabletSettings.copy(palmRejection = it)
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = ElegantDarkPrimary)
                    )
                }

                HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.5f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Sensibilidad a la Inclinación (Tilt)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ElegantDarkText)
                        Text("Varía el ancho del trazo con el ángulo del lápiz óptico", fontSize = 10.sp, color = ElegantDarkMuted)
                    }
                    Switch(
                        checked = tiltSensitivity,
                        onCheckedChange = {
                            tiltSensitivity = it
                            editorState.tabletSettings = editorState.tabletSettings.copy(tiltSensitivityEnabled = it)
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = ElegantDarkPrimary)
                    )
                }
            }
        }
    }
}

// ============================================================
// 🎮 TAB 3: MANDOS & ATAJOS (TABLETAS, XBOX, PS4/PS5 & CHORDS)
// ============================================================
@Composable
fun ControllerShortcutsTab(editorState: EditorState) {
    var selectedController by remember { mutableStateOf(ControllerType.XBOX) }
    var showAddComboDialog by remember { mutableStateOf(false) }

    val combos = editorState.tabletSettings.customCombos.filter { it.controllerType == selectedController }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Controller Type Switcher
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                ControllerType.XBOX to "Xbox Controller",
                ControllerType.PLAYSTATION to "PlayStation PS4/PS5",
                ControllerType.GRAPHIC_TABLET to "Tableta Gráfica"
            ).forEach { (type, label) ->
                val isSelected = selectedController == type
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { selectedController = type }
                        .testTag("controller_tab_${type.name}"),
                    color = if (isSelected) ElegantDarkPrimary else ElegantDarkSurfaceContainer,
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (isSelected) ElegantDarkPrimary else ElegantDarkBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (type == ControllerType.GRAPHIC_TABLET) Icons.Default.Tablet else Icons.Default.Gamepad,
                            contentDescription = null,
                            tint = if (isSelected) ElegantDarkOnPrimary else ElegantDarkMuted,
                            modifier = Modifier.size(16.dp).padding(end = 4.dp)
                        )
                        Text(
                            text = label,
                            color = if (isSelected) ElegantDarkOnPrimary else ElegantDarkText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Info Banner
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = ElegantDarkSurfaceContainer,
            shape = RoundedCornerShape(10.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, ElegantDarkBorder)
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Speed, contentDescription = null, tint = ElegantDarkPrimary, modifier = Modifier.size(18.dp))
                Column {
                    Text(
                        text = "Atajos y Combinaciones con ${selectedController.name.replace('_', ' ')}",
                        color = ElegantDarkText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Combina botones (ej: LB + A, L1 + R1, Stylus 1 + 2) para activar herramientas al instante mientras dibujas",
                        color = ElegantDarkMuted,
                        fontSize = 9.sp
                    )
                }
            }
        }

        // Add Shortcut Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Atajos Registrados (${combos.size}):", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ElegantDarkText)
            Button(
                onClick = { showAddComboDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = ElegantDarkPrimary.copy(alpha = 0.2f)),
                shape = CircleShape,
                modifier = Modifier.height(32.dp).testTag("add_combo_shortcut_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = ElegantDarkPrimary, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("Añadir Atajo", color = ElegantDarkPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Combos List
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            combos.forEach { combo ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = ElegantDarkSurfaceContainer,
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ElegantDarkBorder.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Combo Key Badge
                            Surface(
                                color = ElegantDarkPrimary.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(6.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, ElegantDarkPrimary.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = combo.getFormattedComboText(),
                                    color = ElegantDarkPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }

                            Column {
                                Text(combo.name, color = ElegantDarkText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Text("Acción: ${combo.action.label}", color = ElegantDarkMuted, fontSize = 9.sp)
                            }
                        }

                        IconButton(
                            onClick = { editorState.removeCustomCombo(combo.id) },
                            modifier = Modifier.size(28.dp).testTag("delete_combo_${combo.id}")
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Eliminar", tint = ElegantDarkMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }

    // Add Combo Modal
    if (showAddComboDialog) {
        AddShortcutModal(
            controllerType = selectedController,
            onDismiss = { showAddComboDialog = false },
            onAdd = { combo ->
                editorState.addOrUpdateCustomCombo(combo)
                showAddComboDialog = false
            }
        )
    }
}

@Composable
fun AddShortcutModal(
    controllerType: ControllerType,
    onDismiss: () -> Unit,
    onAdd: (ButtonComboShortcut) -> Unit
) {
    val availableButtons = when (controllerType) {
        ControllerType.XBOX -> listOf("A", "B", "X", "Y", "LB", "RB", "LT", "RT", "DPAD_UP", "DPAD_DOWN", "DPAD_LEFT", "DPAD_RIGHT", "LS_CLICK", "RS_CLICK", "START", "BACK")
        ControllerType.PLAYSTATION -> listOf("Cross", "Circle", "Square", "Triangle", "L1", "R1", "L2", "R2", "DPAD_UP", "DPAD_DOWN", "DPAD_LEFT", "DPAD_RIGHT", "L3", "R3", "OPTIONS", "SHARE")
        ControllerType.GRAPHIC_TABLET -> listOf("STYLUS_BTN_1", "STYLUS_BTN_2", "EXPRESS_KEY_1", "EXPRESS_KEY_2", "EXPRESS_KEY_3", "EXPRESS_KEY_4")
        ControllerType.GENERIC -> listOf("BUTTON_A", "BUTTON_B", "BUTTON_X", "BUTTON_Y", "BUTTON_L1", "BUTTON_R1", "SPACE", "SHIFT", "CTRL")
    }

    var shortcutName by remember { mutableStateOf("") }
    var primaryKey by remember { mutableStateOf(availableButtons.first()) }
    var modifierKey by remember { mutableStateOf<String?>("Ninguno") }
    var selectedAction by remember { mutableStateOf(StudioAction.SELECT_BRUSH) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = ElegantDarkSurface),
            modifier = Modifier.padding(12.dp).border(1.dp, ElegantDarkBorder, RoundedCornerShape(20.dp))
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Nuevo Atajo / Combinación", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = ElegantDarkText)
                HorizontalDivider(color = ElegantDarkBorder)

                OutlinedTextField(
                    value = shortcutName,
                    onValueChange = { shortcutName = it },
                    label = { Text("Nombre del Atajo (ej. 'Pincel Rápido')") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElegantDarkPrimary,
                        unfocusedBorderColor = ElegantDarkBorder,
                        focusedTextColor = ElegantDarkText,
                        unfocusedTextColor = ElegantDarkMuted
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                // Modifier Key & Primary Key Selectors
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Modifier Key
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Botón Modificador:", fontSize = 10.sp, color = ElegantDarkMuted)
                        var expandedMod by remember { mutableStateOf(false) }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { expandedMod = true },
                            color = ElegantDarkSurfaceContainer,
                            border = androidx.compose.foundation.BorderStroke(1.dp, ElegantDarkBorder)
                        ) {
                            Text(modifierKey ?: "Ninguno", color = ElegantDarkText, fontSize = 11.sp, modifier = Modifier.padding(10.dp))
                        }
                        DropdownMenu(expanded = expandedMod, onDismissRequest = { expandedMod = false }) {
                            DropdownMenuItem(text = { Text("Ninguno") }, onClick = { modifierKey = null; expandedMod = false })
                            availableButtons.forEach { btn ->
                                DropdownMenuItem(text = { Text(btn) }, onClick = { modifierKey = btn; expandedMod = false })
                            }
                        }
                    }

                    // Primary Key
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Botón Principal:", fontSize = 10.sp, color = ElegantDarkMuted)
                        var expandedPri by remember { mutableStateOf(false) }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { expandedPri = true },
                            color = ElegantDarkSurfaceContainer,
                            border = androidx.compose.foundation.BorderStroke(1.dp, ElegantDarkBorder)
                        ) {
                            Text(primaryKey, color = ElegantDarkPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(10.dp))
                        }
                        DropdownMenu(expanded = expandedPri, onDismissRequest = { expandedPri = false }) {
                            availableButtons.forEach { btn ->
                                DropdownMenuItem(text = { Text(btn) }, onClick = { primaryKey = btn; expandedPri = false })
                            }
                        }
                    }
                }

                // Action Selector
                Column {
                    Text("Acción que Ejecutará:", fontSize = 10.sp, color = ElegantDarkMuted)
                    var expandedAct by remember { mutableStateOf(false) }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { expandedAct = true },
                        color = ElegantDarkSurfaceContainer,
                        border = androidx.compose.foundation.BorderStroke(1.dp, ElegantDarkBorder)
                    ) {
                        Text(selectedAction.label, color = ElegantDarkPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(10.dp))
                    }
                    DropdownMenu(expanded = expandedAct, onDismissRequest = { expandedAct = false }) {
                        StudioAction.values().forEach { action ->
                            DropdownMenuItem(text = { Text(action.label) }, onClick = { selectedAction = action; expandedAct = false })
                        }
                    }
                }

                HorizontalDivider(color = ElegantDarkBorder)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    OutlinedButton(onClick = onDismiss, shape = CircleShape) {
                        Text("Cancelar", color = ElegantDarkMuted)
                    }

                    Button(
                        onClick = {
                            val cleanName = if (shortcutName.isNotBlank()) shortcutName else "${selectedAction.label} (${primaryKey})"
                            val mod = if (modifierKey == "Ninguno") null else modifierKey
                            val combo = ButtonComboShortcut(
                                id = "custom_${System.currentTimeMillis()}",
                                name = cleanName,
                                controllerType = controllerType,
                                primaryButton = primaryKey,
                                modifierButton = mod,
                                action = selectedAction
                            )
                            onAdd(combo)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ElegantDarkPrimary),
                        shape = CircleShape
                    ) {
                        Text("Guardar Atajo", color = ElegantDarkOnPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// ============================================================
// 📥 TAB: IMPORTAR & EXPORTAR (IMPORT IMAGES & EXPORT PROJECT)
// ============================================================
@Composable
fun ImportExportTab(
    editorState: EditorState,
    onDismiss: () -> Unit
) {
    val scrollState = rememberScrollState()
    var selectedExportFormat by remember { mutableStateOf(ExportFormat.PNG) }
    var exportQuality by remember { mutableFloatStateOf(1.0f) }

    // Launcher for picking images from gallery / device storage
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            editorState.importImageFromUri(uri)
            onDismiss()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // --- 1. IMPORTAR IMÁGENES ---
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ElegantDarkSurfaceContainer, RoundedCornerShape(16.dp))
                .border(1.dp, ElegantDarkBorder, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.FileUpload, contentDescription = null, tint = ElegantDarkPrimary)
                Text(
                    text = "Importar Imagen al Lienzo",
                    color = ElegantDarkText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = "Inserta referencias anatómicas, texturas, fondos o bocetos como una nueva capa editable.",
                color = ElegantDarkMuted,
                fontSize = 11.sp
            )

            // Primary Image Picker Button
            Button(
                onClick = { imagePickerLauncher.launch("image/*") },
                colors = ButtonDefaults.buttonColors(containerColor = ElegantDarkPrimary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pick_image_from_storage_btn")
            ) {
                Icon(Icons.Default.Image, contentDescription = null, tint = ElegantDarkOnPrimary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Seleccionar de Galería / Archivos",
                    color = ElegantDarkOnPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }

            HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.5f))

            Text(
                text = "O generar capa de referencia rápida:",
                color = ElegantDarkMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            )

            // Quick Reference Presets
            val referencePresets = listOf(
                "Guía de Proporciones y Anatomía" to android.graphics.Color.argb(40, 208, 188, 255),
                "Cuadrícula de Perspectiva 2 Puntos" to android.graphics.Color.argb(35, 100, 181, 246),
                "Textura Grano de Papel Fino" to android.graphics.Color.argb(30, 255, 238, 88)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                referencePresets.forEach { (name, tintColor) ->
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, ElegantDarkBorder, RoundedCornerShape(8.dp))
                            .clickable {
                                val doc = editorState.document
                                if (doc != null) {
                                    val bmp = android.graphics.Bitmap.createBitmap(
                                        doc.settings.width,
                                        doc.settings.height,
                                        android.graphics.Bitmap.Config.ARGB_8888
                                    )
                                    val c = android.graphics.Canvas(bmp)
                                    val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                                        color = tintColor
                                        strokeWidth = 3f
                                        style = android.graphics.Paint.Style.STROKE
                                    }
                                    // Draw helpful reference guides
                                    c.drawRect(40f, 40f, doc.settings.width - 40f, doc.settings.height - 40f, p)
                                    c.drawLine(doc.settings.width / 2f, 0f, doc.settings.width / 2f, doc.settings.height.toFloat(), p)
                                    c.drawLine(0f, doc.settings.height / 2f, doc.settings.width.toFloat(), doc.settings.height / 2f, p)
                                    editorState.importImageAsLayer(bmp, name)
                                    onDismiss()
                                }
                            },
                        color = ElegantDarkSurface
                    ) {
                        Text(
                            text = name,
                            color = ElegantDarkText,
                            fontSize = 9.sp,
                            modifier = Modifier.padding(6.dp),
                            maxLines = 2
                        )
                    }
                }
            }
        }

        // --- 2. EXPORTAR PROYECTO & OBRA ---
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ElegantDarkSurfaceContainer, RoundedCornerShape(16.dp))
                .border(1.dp, ElegantDarkBorder, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.FileDownload, contentDescription = null, tint = ElegantDarkPrimary)
                Text(
                    text = "Exportar Proyecto & Obra",
                    color = ElegantDarkText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = "Guarda la ilustración terminada o el proyecto completo con capas para continuar después.",
                color = ElegantDarkMuted,
                fontSize = 11.sp
            )

            // Format Selection Chips
            Text(
                text = "Formato de Salida:",
                color = ElegantDarkMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ExportFormat.values().forEach { format ->
                    val isSelected = selectedExportFormat == format
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .border(
                                1.dp,
                                if (isSelected) ElegantDarkPrimary else ElegantDarkBorder,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { selectedExportFormat = format }
                            .testTag("export_format_${format.name}"),
                        color = if (isSelected) ElegantDarkPrimary.copy(alpha = 0.2f) else ElegantDarkSurface
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = format.name,
                                color = if (isSelected) ElegantDarkPrimary else ElegantDarkText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = format.extension,
                                color = ElegantDarkMuted,
                                fontSize = 9.sp
                            )
                        }
                    }
                }
            }

            // Quality Slider for JPG / WEBP
            if (selectedExportFormat == ExportFormat.JPG || selectedExportFormat == ExportFormat.WEBP) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Calidad de Compresión:", fontSize = 10.sp, color = ElegantDarkMuted)
                        Text("${(exportQuality * 100).toInt()}%", fontSize = 10.sp, color = ElegantDarkPrimary, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = exportQuality,
                        onValueChange = { exportQuality = it },
                        valueRange = 0.5f..1.0f,
                        colors = SliderDefaults.colors(thumbColor = ElegantDarkPrimary, activeTrackColor = ElegantDarkPrimary),
                        modifier = Modifier.height(24.dp)
                    )
                }
            }

            // Export Actions Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Save Native Project (.luvinx)
                OutlinedButton(
                    onClick = {
                        editorState.saveCurrentProject()
                        onDismiss()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_project_native_btn")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, tint = ElegantDarkPrimary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Guardar (.luvinx)", color = ElegantDarkPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                // Export Artwork Image
                Button(
                    onClick = {
                        val qualityInt = (exportQuality * 100).toInt()
                        editorState.exportArtwork(selectedExportFormat, qualityInt)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElegantDarkPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_artwork_btn")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, tint = ElegantDarkOnPrimary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Exportar Obra", color = ElegantDarkOnPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
