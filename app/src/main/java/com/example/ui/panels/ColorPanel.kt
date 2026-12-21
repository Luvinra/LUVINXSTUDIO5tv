package com.example.ui.panels

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ColorPickerType
import com.example.model.ColorSectionId
import com.example.model.HsvColor
import com.example.state.EditorState
import com.example.ui.panels.color.*
import com.example.ui.theme.*

/**
 * 🎨 PANEL DE COLOR PROFESIONAL TOTALMENTE ADAPTABLE Y PERSONALIZABLE
 *
 * Permite al usuario mover y acomodar todas las secciones internas a su gusto:
 * - Cabecera y muestras rápidas
 * - Selector principal (Rueda, Cuadrado, Escala de grises, SV Box, Sliders HSV, HEX)
 * - Paletas y muestrarios organizados
 * - Armonías cromáticas (Complementarios, tríadas, análogos)
 * - Mezclador de pintura y gradiente en vivo
 */
@Composable
fun ColorPanel(
    editorState: EditorState,
    modifier: Modifier = Modifier
) {
    val theme = editorState.appTheme
    var isEditLayoutMode by remember { mutableStateOf(false) }

    val hsvColor = remember(editorState.currentColor) {
        HsvColor.fromColor(editorState.currentColor)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(theme.surface)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        // Top Toolbar: Customization / Reorder mode toggle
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
                        onClick = { editorState.resetColorSectionOrder() },
                        modifier = Modifier.size(28.dp).testTag("reset_color_order_btn")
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

            Text(
                text = "COLOR ESTUDIO",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = theme.primary
            )
        }

        HorizontalDivider(color = theme.border, modifier = Modifier.padding(bottom = 6.dp))

        // Dynamic scrollable container for reordered sections
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(editorState.colorSections, key = { _, item -> item.name }) { index, sectionId ->
                val isCollapsed = editorState.isSectionCollapsed("color_${sectionId.name}")

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = theme.surfaceContainer,
                    border = androidx.compose.foundation.BorderStroke(1.dp, theme.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        // Section Header Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { editorState.toggleSectionCollapsed("color_${sectionId.name}") }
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
                                        ColorSectionId.HEADER_BAR -> Icons.Default.ColorLens
                                        ColorSectionId.MAIN_PICKER -> Icons.Default.ChangeHistory
                                        ColorSectionId.PALETTES -> Icons.Default.Palette
                                        ColorSectionId.HARMONIES -> Icons.Default.AutoAwesome
                                        ColorSectionId.TONES -> Icons.Default.Tune
                                        ColorSectionId.MIXER -> Icons.Default.Brush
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
                                        onClick = { editorState.moveColorSectionUp(index) },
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
                                        onClick = { editorState.moveColorSectionDown(index) },
                                        enabled = index < editorState.colorSections.size - 1,
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.ArrowDownward,
                                            contentDescription = "Bajar",
                                            tint = if (index < editorState.colorSections.size - 1) theme.primary else theme.muted.copy(alpha = 0.3f),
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
                                    ColorSectionId.HEADER_BAR -> {
                                        ColorHeaderBar(editorState = editorState)
                                    }
                                    ColorSectionId.MAIN_PICKER -> {
                                        MainColorPickerSection(editorState = editorState, hsvColor = hsvColor)
                                    }
                                    ColorSectionId.PALETTES -> {
                                        ColorPalettesSection(editorState = editorState)
                                    }
                                    ColorSectionId.HARMONIES -> {
                                        ColorHarmoniesSection(editorState = editorState)
                                    }
                                    ColorSectionId.TONES -> {
                                        ColorSlidersPicker(
                                            hsvColor = hsvColor,
                                            onColorChanged = { newHsv ->
                                                editorState.selectColor(newHsv.toColor())
                                            }
                                        )
                                    }
                                    ColorSectionId.MIXER -> {
                                        ColorMixerSection(editorState = editorState)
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

/**
 * 🎛️ Selector principal con pestañas horizontales compactas para alternar tipos de rueda o selector
 */
@Composable
private fun MainColorPickerSection(
    editorState: EditorState,
    hsvColor: HsvColor
) {
    val theme = editorState.appTheme
    val onPrimaryColor = if (theme.isLight) Color.White else Color(0xFF231B2A)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Mode Selector Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ColorPickerType.values().forEach { mode ->
                val isSelected = editorState.colorPickerType == mode
                val icon = getModeIcon(mode)

                FilterChip(
                    selected = isSelected,
                    onClick = { editorState.colorPickerType = mode },
                    label = {
                        Text(
                            text = mode.label,
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = if (isSelected) onPrimaryColor else theme.primary
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = theme.primary,
                        selectedLabelColor = onPrimaryColor,
                        selectedLeadingIconColor = onPrimaryColor,
                        containerColor = theme.surface,
                        labelColor = theme.text,
                        iconColor = theme.primary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        borderColor = if (isSelected) theme.primary else theme.border,
                        selectedBorderColor = theme.primary,
                        enabled = true,
                        selected = isSelected
                    ),
                    modifier = Modifier.testTag("color_mode_chip_${mode.name.lowercase()}")
                )
            }
        }

        // Active Mode Content
        AnimatedContent(
            targetState = editorState.colorPickerType,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "ColorPickerModeTransition"
        ) { targetMode ->
            when (targetMode) {
                ColorPickerType.WHEEL_TRIANGLE -> {
                    val activePalette = editorState.palettes.find { it.id == editorState.activePaletteId }
                    val sideSwatches = (activePalette?.colors ?: editorState.recentColors)
                    ColorWheelTrianglePicker(
                        hsvColor = hsvColor,
                        onColorChanged = { newHsv ->
                            editorState.selectColor(newHsv.toColor())
                        },
                        sideSwatches = sideSwatches,
                        onSwatchSelected = { swatchColor ->
                            editorState.selectColor(swatchColor)
                        },
                        onSwapColors = { editorState.swapPrimarySecondaryColors() },
                        onResetColors = { editorState.resetToDefaultColors() }
                    )
                }
                ColorPickerType.WHEEL_SQUARE -> {
                    val activePalette = editorState.palettes.find { it.id == editorState.activePaletteId }
                    val sideSwatches = (activePalette?.colors ?: editorState.recentColors)
                    ColorWheelSquarePicker(
                        hsvColor = hsvColor,
                        onColorChanged = { newHsv ->
                            editorState.selectColor(newHsv.toColor())
                        },
                        sideSwatches = sideSwatches,
                        onSwatchSelected = { swatchColor ->
                            editorState.selectColor(swatchColor)
                        },
                        onSwapColors = { editorState.swapPrimarySecondaryColors() },
                        onResetColors = { editorState.resetToDefaultColors() }
                    )
                }
                ColorPickerType.GRAYSCALE_WHEEL -> {
                    val mangaPalette = editorState.palettes.find { it.id == "manga_grays" }
                    val sideSwatches = (mangaPalette?.colors ?: editorState.recentColors)
                    ColorGrayscaleWheelPicker(
                        hsvColor = hsvColor,
                        onColorChanged = { newHsv ->
                            editorState.selectColor(newHsv.toColor())
                        },
                        sideSwatches = sideSwatches,
                        onSwatchSelected = { swatchColor ->
                            editorState.selectColor(swatchColor)
                        },
                        onSwapColors = { editorState.swapPrimarySecondaryColors() },
                        onResetColors = { editorState.resetToDefaultColors() }
                    )
                }
                ColorPickerType.SV_BOX -> {
                    ColorSvBoxPicker(
                        hsvColor = hsvColor,
                        onColorChanged = { newHsv ->
                            editorState.selectColor(newHsv.toColor())
                        }
                    )
                }
                ColorPickerType.SLIDERS_HSV -> {
                    ColorSlidersPicker(
                        hsvColor = hsvColor,
                        onColorChanged = { newHsv ->
                            editorState.selectColor(newHsv.toColor())
                        }
                    )
                }
                ColorPickerType.NUMERIC_RGB -> {
                    ColorNumericHexPicker(
                        hsvColor = hsvColor,
                        onColorChanged = { newHsv ->
                            editorState.selectColor(newHsv.toColor())
                        }
                    )
                }
                ColorPickerType.HARMONIES -> {
                    ColorHarmoniesSection(editorState = editorState)
                }
                ColorPickerType.MIXER -> {
                    ColorMixerSection(editorState = editorState)
                }
                ColorPickerType.PALETTES -> {
                    ColorPalettesSection(editorState = editorState)
                }
            }
        }
    }
}

private fun getModeIcon(mode: ColorPickerType): ImageVector {
    return when (mode) {
        ColorPickerType.WHEEL_TRIANGLE -> Icons.Default.ChangeHistory
        ColorPickerType.WHEEL_SQUARE -> Icons.Default.CropSquare
        ColorPickerType.GRAYSCALE_WHEEL -> Icons.Default.Contrast
        ColorPickerType.SV_BOX -> Icons.Default.GridOn
        ColorPickerType.SLIDERS_HSV -> Icons.Default.Tune
        ColorPickerType.NUMERIC_RGB -> Icons.Default.Numbers
        ColorPickerType.HARMONIES -> Icons.Default.AutoAwesome
        ColorPickerType.MIXER -> Icons.Default.Brush
        ColorPickerType.PALETTES -> Icons.Default.Palette
    }
}
