package com.example.ui.dialogs

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults.SecondaryIndicator
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.Image
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.brushengine.dynamics.CurveTransferFunction
import com.example.brushengine.wetmedia.WetMediaMode
import com.example.model.BlendMode
import com.example.model.BrushCategory
import com.example.model.BrushPreset
import com.example.model.BrushTipShape
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkMuted
import com.example.ui.theme.ElegantDarkOnPrimary
import com.example.ui.theme.ElegantDarkPrimary
import com.example.ui.theme.ElegantDarkSurface
import com.example.ui.theme.ElegantDarkSurfaceContainer
import com.example.ui.theme.ElegantDarkText

/**
 * 6.1: Editor de Pinceles Completo (Brush Studio / Brush Engine Editor)
 * Integración de todas las etapas con 6 pestañas de edición:
 * 1. Punta de Pincel (Tip Shape, Size, Hardness, Roundness, Angle, Spacing)
 * 2. Dinámicas de Presión y Stylus con Curvas Visuales
 * 3. Texturas de Pincel y Grano de Papel
 * 4. Dispersión, Cantidad & Jitter
 * 5. Variación de Color y Tono
 * 6. Medios Húmedos (Wet Media: Wet Brush, Blender, Smudge, Oil, Watercolor, Acrylic)
 */
@Composable
fun BrushEditorDialog(
    preset: BrushPreset,
    onDismiss: () -> Unit,
    onSavePreset: (BrushPreset) -> Unit,
    onDuplicatePreset: (BrushPreset) -> Unit,
    onExportVbr: ((BrushPreset) -> Unit)? = null,
    onExportAbr: ((BrushPreset) -> Unit)? = null,
    onExportSut: ((BrushPreset) -> Unit)? = null
) {
    var editedPreset by remember { mutableStateOf(preset.copy()) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var pressureCurve by remember { mutableStateOf(CurveTransferFunction.SOFT_PRESSURE) }

    val tabs = listOf(
        "Punta (Tip)",
        "Dinámicas",
        "Texturas",
        "Dispersión",
        "Color",
        "Medios Húmedos"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = ElegantDarkSurface),
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.92f)
                .border(1.dp, ElegantDarkBorder, RoundedCornerShape(20.dp))
                .testTag("brush_editor_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = null, tint = ElegantDarkPrimary, modifier = Modifier.size(20.dp))
                        Column {
                            Text("ESTUDIO DE PINCELES PROFESIONAL", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = ElegantDarkText)
                            Text("Calibración precisa del motor de trazo y medios artísticos", fontSize = 10.sp, color = ElegantDarkMuted)
                        }
                    }

                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = ElegantDarkMuted)
                    }
                }

                // Preset Name & Category Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = editedPreset.name,
                        onValueChange = { editedPreset = editedPreset.copy(name = it) },
                        label = { Text("Nombre del Pincel", fontSize = 10.sp) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElegantDarkPrimary,
                            unfocusedBorderColor = ElegantDarkBorder,
                            focusedTextColor = ElegantDarkText,
                            unfocusedTextColor = ElegantDarkMuted
                        ),
                        modifier = Modifier.weight(1f)
                    )

                    // Category Selector
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Categoría:", color = ElegantDarkMuted, fontSize = 9.sp)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(BrushCategory.values()) { cat ->
                                val isSelected = editedPreset.category == cat
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .border(1.dp, if (isSelected) ElegantDarkPrimary else ElegantDarkBorder.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                                        .clickable { editedPreset = editedPreset.copy(category = cat) },
                                    color = if (isSelected) ElegantDarkPrimary.copy(alpha = 0.2f) else Color.Transparent
                                ) {
                                    Text(
                                        text = cat.label,
                                        color = if (isSelected) ElegantDarkPrimary else ElegantDarkMuted,
                                        fontSize = 10.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                editedPreset.importAnalysisSummary?.takeIf { it.isNotBlank() }?.let { summary ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ElegantDarkPrimary.copy(alpha = 0.12f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ElegantDarkPrimary.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = ElegantDarkPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Análisis original: $summary",
                                color = ElegantDarkText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                // 6.3: Live Scratchpad
                LiveBrushScratchpad(brushPreset = editedPreset)

                // Tabs Navigation
                ScrollableTabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = Color.Transparent,
                    contentColor = ElegantDarkPrimary,
                    edgePadding = 0.dp,
                    indicator = { tabPositions ->
                        SecondaryIndicator(
                            Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                            color = ElegantDarkPrimary
                        )
                    },
                    divider = { HorizontalDivider(color = ElegantDarkBorder) }
                ) {
                    tabs.forEachIndexed { index, title ->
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
                            }
                        )
                    }
                }

                // Tab Content (Scrollable)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        when (selectedTab) {
                            0 -> TabBrushTip(editedPreset) { editedPreset = it }
                            1 -> TabDynamics(editedPreset, pressureCurve, onCurveChanged = { pressureCurve = it }) { editedPreset = it }
                            2 -> TabTextures(editedPreset) { editedPreset = it }
                            3 -> TabScatter(editedPreset) { editedPreset = it }
                            4 -> TabColor(editedPreset) { editedPreset = it }
                            5 -> TabWetMedia(editedPreset) { editedPreset = it }
                        }
                    }
                }

                HorizontalDivider(color = ElegantDarkBorder)

                // Bottom Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (onExportAbr != null) {
                            OutlinedButton(
                                onClick = { onExportAbr(editedPreset) },
                                shape = CircleShape,
                                modifier = Modifier.testTag("export_brush_abr_btn")
                            ) {
                                Icon(Icons.Default.FileUpload, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(".ABR", color = Color(0xFF38BDF8), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        if (onExportSut != null) {
                            OutlinedButton(
                                onClick = { onExportSut(editedPreset) },
                                shape = CircleShape,
                                modifier = Modifier.testTag("export_brush_sut_btn")
                            ) {
                                Icon(Icons.Default.FileUpload, contentDescription = null, tint = Color(0xFFA78BFA), modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(".SUT", color = Color(0xFFA78BFA), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        if (onExportVbr != null) {
                            OutlinedButton(
                                onClick = { onExportVbr(editedPreset) },
                                shape = CircleShape,
                                modifier = Modifier.testTag("export_brush_vbr_btn")
                            ) {
                                Icon(Icons.Default.FileUpload, contentDescription = null, tint = ElegantDarkPrimary, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(".VBR", color = ElegantDarkPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        OutlinedButton(
                            onClick = { onDuplicatePreset(editedPreset) },
                            shape = CircleShape
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, tint = ElegantDarkMuted, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Duplicar", color = ElegantDarkMuted, fontSize = 11.sp)
                        }

                        OutlinedButton(
                            onClick = { editedPreset = preset.copy() },
                            shape = CircleShape
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, tint = ElegantDarkMuted, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Restaurar", color = ElegantDarkMuted, fontSize = 11.sp)
                        }
                    }

                    Button(
                        onClick = {
                            onSavePreset(editedPreset.copy(modifiedTimestamp = System.currentTimeMillis()))
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ElegantDarkPrimary),
                        shape = CircleShape,
                        modifier = Modifier.testTag("save_brush_preset_btn")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, tint = ElegantDarkOnPrimary, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Guardar Cambios", color = ElegantDarkOnPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// =================================================================
// TAB 1: BRUSH TIP
// =================================================================
@Composable
private fun TabBrushTip(preset: BrushPreset, onUpdate: (BrushPreset) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("FORMA DE LA PUNTA", color = ElegantDarkPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(BrushTipShape.values()) { shape ->
                val isSelected = preset.tipShape == shape
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, if (isSelected) ElegantDarkPrimary else ElegantDarkBorder.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                        .clickable { onUpdate(preset.copy(tipShape = shape)) },
                    color = if (isSelected) ElegantDarkPrimary.copy(alpha = 0.2f) else Color.Transparent
                ) {
                    Text(
                        text = shape.label,
                        color = if (isSelected) ElegantDarkPrimary else ElegantDarkMuted,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            }
        }

        Text("ESTADO DEL TRAZO", color = ElegantDarkPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        com.example.ui.components.BrushEdgeModeSelector(
            selectedMode = preset.edgeMode,
            onSelectMode = { mode -> onUpdate(preset.withEdgeMode(mode)) },
            accentColor = ElegantDarkPrimary,
            containerColor = ElegantDarkSurfaceContainer,
            borderColor = ElegantDarkBorder,
            textColor = ElegantDarkText,
            mutedTextColor = ElegantDarkMuted,
            showLabel = false,
            compact = false
        )

        EditorSlider("Tamaño Base", preset.size, 1f..300f, "${preset.size.toInt()}px") { onUpdate(preset.copy(size = it)) }
        EditorSlider("Dureza del Borde", preset.hardness, 0.0f..1.0f, "${(preset.hardness * 100).toInt()}%") {
            onUpdate(preset.copy(hardness = it, edgeMode = com.example.model.BrushEdgeMode.fromHardness(it, preset.tipShape)))
        }
        EditorSlider("Redondez (Aspect Ratio)", preset.roundness, 0.05f..1.0f, "${(preset.roundness * 100).toInt()}%") { onUpdate(preset.copy(roundness = it)) }
        EditorSlider("Ángulo de la Punta", preset.angle, 0f..360f, "${preset.angle.toInt()}°") { onUpdate(preset.copy(angle = it)) }
        EditorSlider("Espaciado Continuo (Spacing)", preset.spacing, 0.01f..1.5f, "${(preset.spacing * 100).toInt()}%") { onUpdate(preset.copy(spacing = it)) }
        EditorSlider("Opacidad Base", preset.opacity, 0.05f..1.0f, "${(preset.opacity * 100).toInt()}%") { onUpdate(preset.copy(opacity = it)) }
        EditorSlider("Flujo de Tinta", preset.flow, 0.05f..1.0f, "${(preset.flow * 100).toInt()}%") { onUpdate(preset.copy(flow = it)) }
    }
}

// =================================================================
// TAB 2: DYNAMICS & CURVES
// =================================================================
@Composable
private fun TabDynamics(
    preset: BrushPreset,
    curve: CurveTransferFunction,
    onCurveChanged: (CurveTransferFunction) -> Unit,
    onUpdate: (BrushPreset) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        VisualCurveEditor(currentCurve = curve, onCurveChanged = onCurveChanged)

        Text("CONECTORES DINÁMICOS DE ENTRADA", color = ElegantDarkPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)

        SwitchRow("Presión → Tamaño", preset.dynamicsSizeEnabled) { onUpdate(preset.copy(dynamicsSizeEnabled = it)) }
        if (preset.dynamicsSizeEnabled) {
            EditorSlider("Sensibilidad de Presión", preset.pressureSensitivity, 0.1f..2.5f, "${(preset.pressureSensitivity * 100).toInt()}%") { onUpdate(preset.copy(pressureSensitivity = it)) }
            EditorSlider("Ratio de Tamaño Mínimo", preset.minSizeRatio, 0.01f..0.8f, "${(preset.minSizeRatio * 100).toInt()}%") { onUpdate(preset.copy(minSizeRatio = it)) }
        }

        SwitchRow("Presión → Opacidad", preset.dynamicsOpacityEnabled) { onUpdate(preset.copy(dynamicsOpacityEnabled = it)) }
        SwitchRow("Presión → Flujo", preset.dynamicsFlowEnabled) { onUpdate(preset.copy(dynamicsFlowEnabled = it)) }
        SwitchRow("Orientar Ángulo a la Dirección del Trazo", preset.followStroke) { onUpdate(preset.copy(followStroke = it)) }

        EditorSlider("Estabilizador / Suavizado de Trazo", preset.smoothing, 0.0f..1.0f, "${(preset.smoothing * 100).toInt()}%") { onUpdate(preset.copy(smoothing = it)) }
        EditorSlider(
            label = "Exponente de Curva de Presión",
            value = preset.pressureCurveExponent,
            valueRange = 0.35f..2.5f,
            displayValue = String.format(java.util.Locale.US, "%.2f", preset.pressureCurveExponent)
        ) { onUpdate(preset.copy(pressureCurveExponent = it)) }
        EditorSlider("Inclinación del Stylus (Tilt) → Tamaño", preset.tiltSensitivity, 0.0f..1.0f, "${(preset.tiltSensitivity * 100).toInt()}%") { onUpdate(preset.copy(tiltSensitivity = it)) }
        EditorSlider("Velocidad → Variación de Tamaño", preset.velocitySizeSensitivity, 0.0f..1.0f, "${(preset.velocitySizeSensitivity * 100).toInt()}%") { onUpdate(preset.copy(velocitySizeSensitivity = it)) }
    }
}

// =================================================================
// TAB 3: TEXTURES
// =================================================================
@Composable
private fun TabTextures(preset: BrushPreset, onUpdate: (BrushPreset) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("TEXTURA DE GRANO (GRAIN)", color = ElegantDarkPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(com.example.model.GrainType.values()) { gType ->
                val isSelected = preset.grain == gType
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, if (isSelected) ElegantDarkPrimary else ElegantDarkBorder.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                        .clickable { onUpdate(preset.copy(grain = gType)) },
                    color = if (isSelected) ElegantDarkPrimary.copy(alpha = 0.2f) else ElegantDarkSurface
                ) {
                    Text(
                        text = gType.name,
                        color = if (isSelected) ElegantDarkPrimary else ElegantDarkMuted,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        val customGrain = preset.customGrainBitmap?.takeIf { !it.isRecycled }
        if (customGrain != null) {
            val grainPreview = remember(customGrain) { customGrain.asImageBitmap() }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = ElegantDarkSurfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ElegantDarkPrimary.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
            ) {
                Row(
                    modifier = Modifier.padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        bitmap = grainPreview,
                        contentDescription = "Textura real incrustada",
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF1A1A1A))
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Textura real incrustada activa",
                            color = ElegantDarkText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${customGrain.width}×${customGrain.height}px · Grano ${preset.grain.name}",
                            color = ElegantDarkMuted,
                            fontSize = 9.sp
                        )
                    }
                    OutlinedButton(
                        onClick = { onUpdate(preset.copy(customGrainBitmap = null)) },
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text("Quitar", color = ElegantDarkMuted, fontSize = 10.sp)
                    }
                }
            }
        }

        if (preset.grain != com.example.model.GrainType.NONE || customGrain != null) {
            EditorSlider("Profundidad de Grano", preset.grainDepth, 0.05f..1.0f, "${(preset.grainDepth * 100).toInt()}%") { onUpdate(preset.copy(grainDepth = it)) }
            EditorSlider("Escala de Grano", preset.grainScale, 0.25f..4.0f, "${preset.grainScale}x") { onUpdate(preset.copy(grainScale = it)) }
            SwitchRow("Grano Móvil con el Pincel", preset.grainMoving) { onUpdate(preset.copy(grainMoving = it)) }
        }

        HorizontalDivider(color = ElegantDarkBorder)

        Text("DINÁMICAS DE PRESIÓN", color = ElegantDarkPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        EditorSlider("Opacidad por Presión", preset.pressureOpacity, 0.0f..1.0f, "${(preset.pressureOpacity * 100).toInt()}%") { onUpdate(preset.copy(pressureOpacity = it)) }
    }
}

// =================================================================
// TAB 4: SCATTER & JITTER
// =================================================================
@Composable
private fun TabScatter(preset: BrushPreset, onUpdate: (BrushPreset) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("DISPERSIÓN Y JITTER", color = ElegantDarkPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        EditorSlider("Dispersión (Scatter)", preset.scatter, 0.0f..1.5f, "${(preset.scatter * 100).toInt()}%") { onUpdate(preset.copy(scatter = it)) }
        EditorSlider("Jitter de Tamaño", preset.jitterSize, 0.0f..1.0f, "${(preset.jitterSize * 100).toInt()}%") { onUpdate(preset.copy(jitterSize = it)) }
        EditorSlider("Jitter de Ángulo", preset.jitterAngle, 0.0f..1.0f, "${(preset.jitterAngle * 100).toInt()}%") { onUpdate(preset.copy(jitterAngle = it)) }
        EditorSlider("Cantidad de Dabs por Punto", preset.scatterCount.toFloat(), 1f..10f, "${preset.scatterCount}") { onUpdate(preset.copy(scatterCount = it.toInt())) }
    }
}

// =================================================================
// TAB 5: COLOR DYNAMICS
// =================================================================
@Composable
private fun TabColor(preset: BrushPreset, onUpdate: (BrushPreset) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("DINÁMICAS Y VARIACIÓN CROMÁTICA", color = ElegantDarkPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        EditorSlider("Jitter de Tono (Hue Jitter)", preset.hueJitter, 0.0f..1.0f, "${(preset.hueJitter * 100).toInt()}%") { onUpdate(preset.copy(hueJitter = it)) }
        EditorSlider("Jitter de Saturación", preset.saturationJitter, 0.0f..1.0f, "${(preset.saturationJitter * 100).toInt()}%") { onUpdate(preset.copy(saturationJitter = it)) }
        EditorSlider("Jitter de Brillo", preset.brightnessJitter, 0.0f..1.0f, "${(preset.brightnessJitter * 100).toInt()}%") { onUpdate(preset.copy(brightnessJitter = it)) }
        EditorSlider("Variación de Color por Trazo", preset.colorVariation, 0.0f..1.0f, "${(preset.colorVariation * 100).toInt()}%") { onUpdate(preset.copy(colorVariation = it)) }
    }
}

// =================================================================
// TAB 6: WET MEDIA & RENDERING (ETAPA 5)
// =================================================================
@Composable
private fun TabWetMedia(preset: BrushPreset, onUpdate: (BrushPreset) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("MODO DE MEDIO HÚMEDO (WET MEDIA ENGINE)", color = ElegantDarkPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(WetMediaMode.values()) { mode ->
                val isSelected = preset.wetMode == mode
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, if (isSelected) ElegantDarkPrimary else ElegantDarkBorder.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                        .clickable {
                            val updated = when (mode) {
                                WetMediaMode.NONE -> preset.copy(wetMode = mode, pickup = 0f, smudge = 0f, wetEdges = false)
                                WetMediaMode.WET_BRUSH -> preset.copy(wetMode = mode, pickup = 0.35f, deposit = 0.85f, wetness = 0.6f)
                                WetMediaMode.COLOR_BLENDER -> preset.copy(wetMode = mode, pickup = 0.7f, deposit = 0.2f, smudge = 0.8f, wetness = 0.8f)
                                WetMediaMode.SMUDGE -> preset.copy(wetMode = mode, pickup = 0.9f, deposit = 0.0f, smudge = 0.95f, dilution = 0.1f)
                                WetMediaMode.OIL_PAINT -> preset.copy(wetMode = mode, pickup = 0.45f, deposit = 0.95f, persistence = 0.7f, oilBristleDensity = 0.8f)
                                WetMediaMode.WATERCOLOR -> preset.copy(wetMode = mode, pickup = 0.5f, dilution = 0.4f, wetEdges = true, wetEdgesIntensity = 0.7f, watercolorPaperGrain = true)
                                WetMediaMode.ACRYLIC -> preset.copy(wetMode = mode, pickup = 0.25f, deposit = 0.9f, persistence = 0.4f)
                                WetMediaMode.GOUACHE -> preset.copy(wetMode = mode, pickup = 0.3f, deposit = 1.0f, opacity = 0.95f)
                            }
                            onUpdate(updated)
                        },
                    color = if (isSelected) ElegantDarkPrimary.copy(alpha = 0.2f) else Color.Transparent
                ) {
                    Text(
                        text = mode.label,
                        color = if (isSelected) ElegantDarkPrimary else ElegantDarkMuted,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Wet Media Sliders
        EditorSlider("Recogida de Color del Lienzo (Pickup)", preset.pickup, 0.0f..1.0f, "${(preset.pickup * 100).toInt()}%") { onUpdate(preset.copy(pickup = it)) }
        EditorSlider("Depósito de Pintura (Deposit)", preset.deposit, 0.0f..1.0f, "${(preset.deposit * 100).toInt()}%") { onUpdate(preset.copy(deposit = it)) }
        EditorSlider("Fuerza de Difuminado (Smudge)", preset.smudge, 0.0f..1.0f, "${(preset.smudge * 100).toInt()}%") { onUpdate(preset.copy(smudge = it)) }
        EditorSlider("Dilución con Agua / Solvente", preset.dilution, 0.0f..1.0f, "${(preset.dilution * 100).toInt()}%") { onUpdate(preset.copy(dilution = it)) }
        EditorSlider("Persistencia de Pintura en Pincel", preset.persistence, 0.0f..1.0f, "${(preset.persistence * 100).toInt()}%") { onUpdate(preset.copy(persistence = it)) }
        EditorSlider("Humedad General (Wetness)", preset.wetness, 0.0f..1.0f, "${(preset.wetness * 100).toInt()}%") { onUpdate(preset.copy(wetness = it)) }

        SwitchRow("Bordes Húmedos (Wet Edges)", preset.wetEdges) { onUpdate(preset.copy(wetEdges = it)) }
        if (preset.wetEdges) {
            EditorSlider("Intensidad Bordes Húmedos", preset.wetEdgesIntensity, 0.0f..1.0f, "${(preset.wetEdgesIntensity * 100).toInt()}%") { onUpdate(preset.copy(wetEdgesIntensity = it)) }
        }

        HorizontalDivider(color = ElegantDarkBorder)

        Text("MODO DE FUSIÓN DE CAPA / PINCEL", color = ElegantDarkPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            items(BlendMode.values()) { mode ->
                val isSelected = preset.brushBlendMode == mode
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .border(1.dp, if (isSelected) ElegantDarkPrimary else ElegantDarkBorder.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                        .clickable { onUpdate(preset.copy(brushBlendMode = mode)) },
                    color = if (isSelected) ElegantDarkPrimary.copy(alpha = 0.2f) else Color.Transparent
                ) {
                    Text(
                        text = mode.label,
                        color = if (isSelected) ElegantDarkPrimary else ElegantDarkMuted,
                        fontSize = 10.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = ElegantDarkMuted, fontSize = 11.sp)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ElegantDarkPrimary,
                checkedTrackColor = ElegantDarkPrimary.copy(alpha = 0.3f)
            )
        )
    }
}

@Composable
private fun EditorSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    displayValue: String,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, color = ElegantDarkMuted, fontSize = 10.sp)
            Text(displayValue, color = ElegantDarkText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = ElegantDarkPrimary,
                activeTrackColor = ElegantDarkPrimary,
                inactiveTrackColor = Color.White.copy(alpha = 0.1f)
            ),
            modifier = Modifier.height(22.dp)
        )
    }
}
