package com.example.ui.panels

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Gradient
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.adjustments.AdvancedFilterEngine
import com.example.adjustments.ChromaticAberrationConfig
import com.example.adjustments.ColorBalanceData
import com.example.adjustments.ColorBalanceToneRange
import com.example.adjustments.CurveControlPoint
import com.example.adjustments.GradientMapData
import com.example.adjustments.GradientMapStop
import com.example.adjustments.MotionBlurConfig
import com.example.adjustments.RadialBlurConfig
import com.example.adjustments.RadialBlurMode
import com.example.adjustments.ToneCurveData
import com.example.model.AdjustmentType
import com.example.state.EditorState
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkError
import com.example.ui.theme.ElegantDarkMuted
import com.example.ui.theme.ElegantDarkOnPrimary
import com.example.ui.theme.ElegantDarkPrimary
import com.example.ui.theme.ElegantDarkSurface
import com.example.ui.theme.ElegantDarkSurfaceContainer
import com.example.ui.theme.ElegantDarkText

@Composable
fun AdjustmentsPanel(editorState: EditorState) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabTitles = listOf("Curvas", "Color Balance", "Degradado", "Filtros FX", "Básicos")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Top Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Corrección & Filtros Avanzados",
                color = ElegantDarkText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Restablecer",
                color = ElegantDarkPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clickable { editorState.resetAdjustments() }
                    .testTag("reset_adjustments_btn")
            )
        }

        // Subtabs
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = ElegantDarkSurfaceContainer,
            contentColor = ElegantDarkPrimary,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                    color = ElegantDarkPrimary
                )
            }
        ) {
            tabTitles.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = {
                        Text(
                            text = title,
                            fontSize = 10.sp,
                            maxLines = 1,
                            fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal,
                            color = if (selectedTab == index) ElegantDarkPrimary else ElegantDarkMuted
                        )
                    }
                )
            }
        }

        HorizontalDivider(color = ElegantDarkBorder)

        when (selectedTab) {
            0 -> ToneCurvesSection(editorState)
            1 -> ColorBalanceSection(editorState)
            2 -> GradientMapSection(editorState)
            3 -> SpecializedFiltersSection(editorState)
            4 -> BasicAdjustmentsSection(editorState)
        }
    }
}

// ============================================================
// 📈 TONE CURVES SECTION
// ============================================================

@Composable
fun ToneCurvesSection(editorState: EditorState) {
    var activeChannel by remember { mutableIntStateOf(0) } // 0: Master, 1: Red, 2: Green, 3: Blue
    val channelColors = listOf(Color.White, Color(0xFFFF5252), Color(0xFF4CAF50), Color(0xFF2196F3))
    val channelNames = listOf("RGB", "Rojo", "Verde", "Azul")

    var masterPoints by remember { mutableStateOf(listOf(CurveControlPoint(0f, 0f), CurveControlPoint(0.5f, 0.5f), CurveControlPoint(1f, 1f))) }
    var redPoints by remember { mutableStateOf(listOf(CurveControlPoint(0f, 0f), CurveControlPoint(1f, 1f))) }
    var greenPoints by remember { mutableStateOf(listOf(CurveControlPoint(0f, 0f), CurveControlPoint(1f, 1f))) }
    var bluePoints by remember { mutableStateOf(listOf(CurveControlPoint(0f, 0f), CurveControlPoint(1f, 1f))) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Channel Selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            channelNames.forEachIndexed { index, name ->
                val isSelected = activeChannel == index
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, if (isSelected) channelColors[index] else ElegantDarkBorder, RoundedCornerShape(8.dp))
                        .clickable { activeChannel = index },
                    color = if (isSelected) channelColors[index].copy(alpha = 0.2f) else ElegantDarkSurfaceContainer
                ) {
                    Text(
                        text = name,
                        color = if (isSelected) channelColors[index] else ElegantDarkMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
            }
        }

        // Interactive Curve Visualizer Box
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF141416))
                .border(1.dp, ElegantDarkBorder, RoundedCornerShape(12.dp))
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(activeChannel) {
                        detectDragGestures { change, _ ->
                            val normX = (change.position.x / size.width).coerceIn(0f, 1f)
                            val normY = (1f - change.position.y / size.height).coerceIn(0f, 1f)

                            val currentPoints = when (activeChannel) {
                                1 -> redPoints
                                2 -> greenPoints
                                3 -> bluePoints
                                else -> masterPoints
                            }

                            // Modify closest middle point
                            val updated = currentPoints.toMutableList()
                            if (updated.size >= 3) {
                                updated[1] = CurveControlPoint(normX, normY)
                            } else {
                                updated.add(1, CurveControlPoint(normX, normY))
                            }

                            when (activeChannel) {
                                1 -> redPoints = updated
                                2 -> greenPoints = updated
                                3 -> bluePoints = updated
                                else -> masterPoints = updated
                            }
                        }
                    }
            ) {
                val w = size.width
                val h = size.height

                // Draw Grid Lines
                val gridColor = Color.White.copy(alpha = 0.12f)
                for (i in 1..3) {
                    drawLine(gridColor, Offset(w * i / 4f, 0f), Offset(w * i / 4f, h), strokeWidth = 1f)
                    drawLine(gridColor, Offset(0f, h * i / 4f), Offset(w, h * i / 4f), strokeWidth = 1f)
                }
                drawLine(Color.White.copy(alpha = 0.2f), Offset(0f, h), Offset(w, 0f), strokeWidth = 1f)

                // Draw Curve
                val activeList = when (activeChannel) {
                    1 -> redPoints
                    2 -> greenPoints
                    3 -> bluePoints
                    else -> masterPoints
                }

                val curvePath = Path()
                val sorted = activeList.sortedBy { it.x }
                for (step in 0..100) {
                    val nx = step / 100f
                    val ny = interpolateHermite(sorted, nx)
                    val px = nx * w
                    val py = (1f - ny) * h
                    if (step == 0) curvePath.moveTo(px, py) else curvePath.lineTo(px, py)
                }

                drawPath(curvePath, color = channelColors[activeChannel], style = Stroke(width = 3f))

                // Draw Control Points
                for (pt in sorted) {
                    val px = pt.x * w
                    val py = (1f - pt.y) * h
                    drawCircle(Color.White, radius = 6f, center = Offset(px, py))
                    drawCircle(channelColors[activeChannel], radius = 4f, center = Offset(px, py))
                }
            }
        }

        Text(
            text = "Toca o arrastra en la gráfica para modular la curva RGB.",
            color = ElegantDarkMuted,
            fontSize = 9.sp
        )

        // Apply Curve Button
        Button(
            onClick = {
                val curveData = ToneCurveData(
                    masterPoints = masterPoints,
                    redPoints = redPoints,
                    greenPoints = greenPoints,
                    bluePoints = bluePoints
                )
                val activeLayer = editorState.document?.layers?.find { it.id == editorState.document?.activeLayerId }
                val bmp = activeLayer?.bitmap
                if (bmp != null && !bmp.isRecycled) {
                    AdvancedFilterEngine.applyToneCurve(bmp, curveData)
                    editorState.saveStateToHistory()
                    editorState.invalidateComposite()
                    editorState.toastMessage = "Curvas tonales aplicadas a la capa"
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = ElegantDarkPrimary),
            modifier = Modifier.fillMaxWidth().height(36.dp),
            shape = CircleShape
        ) {
            Text("Aplicar Curvas a la Capa", color = ElegantDarkOnPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

// ============================================================
// 🎨 COLOR BALANCE SECTION
// ============================================================

@Composable
fun ColorBalanceSection(editorState: EditorState) {
    var rangeIndex by remember { mutableIntStateOf(1) } // 0: Sombras, 1: Medios tonos, 2: Luces
    var preserveLum by remember { mutableStateOf(true) }

    var shadowsRange by remember { mutableStateOf(ColorBalanceToneRange()) }
    var midtonesRange by remember { mutableStateOf(ColorBalanceToneRange()) }
    var highlightsRange by remember { mutableStateOf(ColorBalanceToneRange()) }

    val currentRange = when (rangeIndex) {
        0 -> shadowsRange
        2 -> highlightsRange
        else -> midtonesRange
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Range selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("Sombras", "Medios Tonos", "Iluminaciones").forEachIndexed { idx, name ->
                val isSelected = rangeIndex == idx
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, if (isSelected) ElegantDarkPrimary else ElegantDarkBorder, RoundedCornerShape(8.dp))
                        .clickable { rangeIndex = idx },
                    color = if (isSelected) ElegantDarkPrimary.copy(alpha = 0.2f) else ElegantDarkSurfaceContainer
                ) {
                    Text(
                        text = name,
                        color = if (isSelected) ElegantDarkPrimary else ElegantDarkMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.padding(vertical = 5.dp)
                    )
                }
            }
        }

        // Sliders for Cyan-Red, Magenta-Green, Yellow-Blue
        ColorBalanceSlider(
            leftLabel = "Cian",
            rightLabel = "Rojo",
            value = currentRange.cyanRed,
            leftColor = Color(0xFF00E5FF),
            rightColor = Color(0xFFFF5252),
            onValueChange = { newVal ->
                val updated = currentRange.copy(cyanRed = newVal)
                when (rangeIndex) {
                    0 -> shadowsRange = updated
                    2 -> highlightsRange = updated
                    else -> midtonesRange = updated
                }
            }
        )

        ColorBalanceSlider(
            leftLabel = "Magenta",
            rightLabel = "Verde",
            value = currentRange.magentaGreen,
            leftColor = Color(0xFFFF4081),
            rightColor = Color(0xFF00E676),
            onValueChange = { newVal ->
                val updated = currentRange.copy(magentaGreen = newVal)
                when (rangeIndex) {
                    0 -> shadowsRange = updated
                    2 -> highlightsRange = updated
                    else -> midtonesRange = updated
                }
            }
        )

        ColorBalanceSlider(
            leftLabel = "Amarillo",
            rightLabel = "Azul",
            value = currentRange.yellowBlue,
            leftColor = Color(0xFFFFEA00),
            rightColor = Color(0xFF2979FF),
            onValueChange = { newVal ->
                val updated = currentRange.copy(yellowBlue = newVal)
                when (rangeIndex) {
                    0 -> shadowsRange = updated
                    2 -> highlightsRange = updated
                    else -> midtonesRange = updated
                }
            }
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clickable { preserveLum = !preserveLum }
        ) {
            Checkbox(
                checked = preserveLum,
                onCheckedChange = { preserveLum = it },
                colors = CheckboxDefaults.colors(checkedColor = ElegantDarkPrimary)
            )
            Text("Preservar Luminosidad", color = ElegantDarkText, fontSize = 11.sp)
        }

        Button(
            onClick = {
                val balanceData = ColorBalanceData(
                    shadows = shadowsRange,
                    midtones = midtonesRange,
                    highlights = highlightsRange,
                    preserveLuminosity = preserveLum
                )
                val activeLayer = editorState.document?.layers?.find { it.id == editorState.document?.activeLayerId }
                val bmp = activeLayer?.bitmap
                if (bmp != null && !bmp.isRecycled) {
                    AdvancedFilterEngine.applyColorBalance(bmp, balanceData)
                    editorState.saveStateToHistory()
                    editorState.invalidateComposite()
                    editorState.toastMessage = "Balance de color aplicado a la capa"
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = ElegantDarkPrimary),
            modifier = Modifier.fillMaxWidth().height(36.dp),
            shape = CircleShape
        ) {
            Text("Aplicar Balance a la Capa", color = ElegantDarkOnPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

// ============================================================
// 🌈 GRADIENT MAP SECTION
// ============================================================

@Composable
fun GradientMapSection(editorState: EditorState) {
    val presets = listOf(
        GradientMapData(
            "Manga Sepia",
            listOf(GradientMapStop(0f, Color(0xFF160E08)), GradientMapStop(0.5f, Color(0xFF7E4F28)), GradientMapStop(1f, Color(0xFFFFF7EB)))
        ),
        GradientMapData(
            "Cyberpunk Neon",
            listOf(GradientMapStop(0f, Color(0xFF0F051D)), GradientMapStop(0.4f, Color(0xFFFF007F)), GradientMapStop(0.8f, Color(0xFF00F0FF)), GradientMapStop(1f, Color(0xFFFFFFFF)))
        ),
        GradientMapData(
            "Manga Noir (B&N)",
            listOf(GradientMapStop(0f, Color(0xFF000000)), GradientMapStop(0.45f, Color(0xFF4A4A4A)), GradientMapStop(1f, Color(0xFFFFFFFF)))
        ),
        GradientMapData(
            "Atardecer Dorado",
            listOf(GradientMapStop(0f, Color(0xFF2D0C30)), GradientMapStop(0.5f, Color(0xFFD64527)), GradientMapStop(1f, Color(0xFFFFD166)))
        ),
        GradientMapData(
            "Mapa Térmico",
            listOf(GradientMapStop(0f, Color(0xFF0000FF)), GradientMapStop(0.35f, Color(0xFF00FF00)), GradientMapStop(0.7f, Color(0xFFFFFF00)), GradientMapStop(1f, Color(0xFFFF0000)))
        )
    )

    var selectedPreset by remember { mutableStateOf(presets[0]) }
    var isReversed by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Mapas de Degradado Preestablecidos:", color = ElegantDarkMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            presets.forEach { preset ->
                val isSelected = selectedPreset.name == preset.name
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, if (isSelected) ElegantDarkPrimary else ElegantDarkBorder, RoundedCornerShape(10.dp))
                        .clickable { selectedPreset = preset },
                    color = if (isSelected) ElegantDarkPrimary.copy(alpha = 0.15f) else ElegantDarkSurfaceContainer
                ) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(preset.name, color = if (isSelected) ElegantDarkPrimary else ElegantDarkText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            if (isSelected) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = ElegantDarkPrimary, modifier = Modifier.size(16.dp))
                            }
                        }
                        // Gradient preview bar
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(14.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        preset.stops.map { it.color }
                                    )
                                )
                        )
                    }
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clickable { isReversed = !isReversed }
        ) {
            Checkbox(
                checked = isReversed,
                onCheckedChange = { isReversed = it },
                colors = CheckboxDefaults.colors(checkedColor = ElegantDarkPrimary)
            )
            Text("Invertir Degradado", color = ElegantDarkText, fontSize = 11.sp)
        }

        Button(
            onClick = {
                val mapData = selectedPreset.copy(reverse = isReversed)
                val activeLayer = editorState.document?.layers?.find { it.id == editorState.document?.activeLayerId }
                val bmp = activeLayer?.bitmap
                if (bmp != null && !bmp.isRecycled) {
                    AdvancedFilterEngine.applyGradientMap(bmp, mapData)
                    editorState.saveStateToHistory()
                    editorState.invalidateComposite()
                    editorState.toastMessage = "Mapa de degradado aplicado a la capa"
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = ElegantDarkPrimary),
            modifier = Modifier.fillMaxWidth().height(36.dp),
            shape = CircleShape
        ) {
            Text("Aplicar Mapa a la Capa", color = ElegantDarkOnPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

// ============================================================
// 🔮 SPECIALIZED FX FILTERS SECTION
// ============================================================

@Composable
fun SpecializedFiltersSection(editorState: EditorState) {
    var filterType by remember { mutableIntStateOf(0) } // 0: Radial Blur, 1: Motion Blur, 2: Chromatic Aberration, 3: Posterize

    // Radial Blur State
    var radialAmount by remember { mutableFloatStateOf(16f) }
    var radialMode by remember { mutableStateOf(RadialBlurMode.ZOOM) }

    // Motion Blur State
    var motionDistance by remember { mutableFloatStateOf(24f) }
    var motionAngle by remember { mutableFloatStateOf(0f) }

    // Chromatic Aberration State
    var chromaAmount by remember { mutableFloatStateOf(10f) }
    var chromaAngle by remember { mutableFloatStateOf(45f) }

    // Posterize State
    var posterizeLevels by remember { mutableIntStateOf(4) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf("Radial", "Movimiento", "Aberración", "Posterizar").forEachIndexed { idx, name ->
                val isSel = filterType == idx
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, if (isSel) ElegantDarkPrimary else ElegantDarkBorder, RoundedCornerShape(8.dp))
                        .clickable { filterType = idx },
                    color = if (isSel) ElegantDarkPrimary.copy(alpha = 0.2f) else ElegantDarkSurfaceContainer
                ) {
                    Text(
                        text = name,
                        color = if (isSel) ElegantDarkPrimary else ElegantDarkMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.padding(vertical = 5.dp)
                    )
                }
            }
        }

        when (filterType) {
            0 -> {
                // Radial Blur
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, if (radialMode == RadialBlurMode.ZOOM) ElegantDarkPrimary else ElegantDarkBorder, RoundedCornerShape(8.dp))
                            .clickable { radialMode = RadialBlurMode.ZOOM },
                        color = if (radialMode == RadialBlurMode.ZOOM) ElegantDarkPrimary.copy(alpha = 0.15f) else ElegantDarkSurfaceContainer
                    ) {
                        Text("Zoom (Líneas Acción)", color = ElegantDarkText, fontSize = 11.sp, modifier = Modifier.padding(6.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, if (radialMode == RadialBlurMode.SPIN) ElegantDarkPrimary else ElegantDarkBorder, RoundedCornerShape(8.dp))
                            .clickable { radialMode = RadialBlurMode.SPIN },
                        color = if (radialMode == RadialBlurMode.SPIN) ElegantDarkPrimary.copy(alpha = 0.15f) else ElegantDarkSurfaceContainer
                    ) {
                        Text("Giro (Rotación)", color = ElegantDarkText, fontSize = 11.sp, modifier = Modifier.padding(6.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }

                AdjustmentSlider(
                    label = "Fuerza de Desenfoque",
                    value = radialAmount,
                    range = 1f..60f,
                    format = { "${it.toInt()} px" },
                    onValueChange = { radialAmount = it }
                )
            }

            1 -> {
                // Motion Blur
                AdjustmentSlider(
                    label = "Distancia de Desplazamiento",
                    value = motionDistance,
                    range = 2f..80f,
                    format = { "${it.toInt()} px" },
                    onValueChange = { motionDistance = it }
                )
                AdjustmentSlider(
                    label = "Ángulo de Trayectoria",
                    value = motionAngle,
                    range = 0f..360f,
                    format = { "${it.toInt()}°" },
                    onValueChange = { motionAngle = it }
                )
            }

            2 -> {
                // Chromatic Aberration
                AdjustmentSlider(
                    label = "Dispersión Prismática RGB",
                    value = chromaAmount,
                    range = 1f..35f,
                    format = { "${it.toInt()} px" },
                    onValueChange = { chromaAmount = it }
                )
                AdjustmentSlider(
                    label = "Ángulo de Desfase Óptico",
                    value = chromaAngle,
                    range = 0f..360f,
                    format = { "${it.toInt()}°" },
                    onValueChange = { chromaAngle = it }
                )
            }

            3 -> {
                // Posterize
                AdjustmentSlider(
                    label = "Niveles Tonales (Pasos)",
                    value = posterizeLevels.toFloat(),
                    range = 2f..16f,
                    format = { "${it.toInt()} niveles" },
                    onValueChange = { posterizeLevels = it.toInt() }
                )
            }
        }

        Button(
            onClick = {
                val activeLayer = editorState.document?.layers?.find { it.id == editorState.document?.activeLayerId }
                val bmp = activeLayer?.bitmap
                if (bmp != null && !bmp.isRecycled) {
                    when (filterType) {
                        0 -> AdvancedFilterEngine.applyRadialBlur(bmp, RadialBlurConfig(mode = radialMode, amount = radialAmount))
                        1 -> AdvancedFilterEngine.applyMotionBlur(bmp, MotionBlurConfig(angleDegrees = motionAngle, distance = motionDistance))
                        2 -> AdvancedFilterEngine.applyChromaticAberration(bmp, ChromaticAberrationConfig(amount = chromaAmount, angleDegrees = chromaAngle))
                        3 -> AdvancedFilterEngine.applyPosterize(bmp, posterizeLevels)
                    }
                    editorState.saveStateToHistory()
                    editorState.invalidateComposite()
                    editorState.toastMessage = "Filtro especializado aplicado a la capa"
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = ElegantDarkPrimary),
            modifier = Modifier.fillMaxWidth().height(36.dp),
            shape = CircleShape
        ) {
            Text("Aplicar Filtro a la Capa", color = ElegantDarkOnPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

// ============================================================
// ☀️ BASIC ADJUSTMENTS SECTION
// ============================================================

@Composable
fun BasicAdjustmentsSection(editorState: EditorState) {
    val adjMap = editorState.adjustments

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Quick Presets
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PresetFilterChip(
                label = "Original",
                isSelected = (adjMap[AdjustmentType.GRAYSCALE] ?: 0f) == 0f && (adjMap[AdjustmentType.SEPIA] ?: 0f) == 0f,
                onClick = { editorState.resetAdjustments() }
            )
            PresetFilterChip(
                label = "B&N",
                isSelected = (adjMap[AdjustmentType.GRAYSCALE] ?: 0f) == 1f,
                onClick = {
                    editorState.setAdjustment(AdjustmentType.GRAYSCALE, 1f)
                    editorState.setAdjustment(AdjustmentType.SEPIA, 0f)
                }
            )
            PresetFilterChip(
                label = "Sepia",
                isSelected = (adjMap[AdjustmentType.SEPIA] ?: 0f) == 1f,
                onClick = {
                    editorState.setAdjustment(AdjustmentType.SEPIA, 1f)
                    editorState.setAdjustment(AdjustmentType.GRAYSCALE, 0f)
                }
            )
            PresetFilterChip(
                label = "Invertir",
                isSelected = (adjMap[AdjustmentType.INVERT] ?: 0f) == 1f,
                onClick = {
                    val cur = adjMap[AdjustmentType.INVERT] ?: 0f
                    editorState.setAdjustment(AdjustmentType.INVERT, if (cur == 1f) 0f else 1f)
                }
            )
        }

        AdjustmentSlider(
            label = "Brillo",
            value = adjMap[AdjustmentType.BRIGHTNESS] ?: 0f,
            range = -100f..100f,
            format = { "${it.toInt()}" },
            onValueChange = { editorState.setAdjustment(AdjustmentType.BRIGHTNESS, it) }
        )

        AdjustmentSlider(
            label = "Contraste",
            value = adjMap[AdjustmentType.CONTRAST] ?: 1f,
            range = 0.2f..2.5f,
            format = { "${(it * 100).toInt()}%" },
            onValueChange = { editorState.setAdjustment(AdjustmentType.CONTRAST, it) }
        )

        AdjustmentSlider(
            label = "Saturación",
            value = adjMap[AdjustmentType.SATURATION] ?: 1f,
            range = 0f..2.5f,
            format = { "${(it * 100).toInt()}%" },
            onValueChange = { editorState.setAdjustment(AdjustmentType.SATURATION, it) }
        )

        AdjustmentSlider(
            label = "Tono (Hue Shift)",
            value = adjMap[AdjustmentType.HUE] ?: 0f,
            range = -180f..180f,
            format = { "${it.toInt()}°" },
            onValueChange = { editorState.setAdjustment(AdjustmentType.HUE, it) }
        )

        Button(
            onClick = {
                editorState.applyAdjustmentsToActiveLayer()
                editorState.toastMessage = "Ajustes aplicados a la capa"
            },
            colors = ButtonDefaults.buttonColors(containerColor = ElegantDarkPrimary),
            modifier = Modifier.fillMaxWidth().height(36.dp).testTag("commit_adjustments_btn"),
            shape = CircleShape
        ) {
            Text("Aplicar Ajustes Básicos", color = ElegantDarkOnPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

// ============================================================
// 🧩 SUB-COMPONENTS
// ============================================================

@Composable
fun ColorBalanceSlider(
    leftLabel: String,
    rightLabel: String,
    value: Float,
    leftColor: Color,
    rightColor: Color,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(leftLabel, color = leftColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text("${value.toInt()}", color = ElegantDarkText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(rightLabel, color = rightColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = -100f..100f,
            colors = SliderDefaults.colors(
                thumbColor = if (value < 0) leftColor else if (value > 0) rightColor else Color.White,
                activeTrackColor = if (value >= 0) rightColor else leftColor,
                inactiveTrackColor = ElegantDarkBorder
            ),
            modifier = Modifier.height(20.dp)
        )
    }
}

@Composable
fun PresetFilterChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, if (isSelected) ElegantDarkPrimary else ElegantDarkBorder, RoundedCornerShape(8.dp))
            .clickable { onClick() },
        color = if (isSelected) ElegantDarkPrimary.copy(alpha = 0.2f) else ElegantDarkSurfaceContainer
    ) {
        Text(
            text = label,
            color = if (isSelected) ElegantDarkPrimary else ElegantDarkMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun AdjustmentSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    format: (Float) -> String,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = ElegantDarkMuted, fontSize = 11.sp)
            Text(format(value), color = ElegantDarkPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = ElegantDarkPrimary,
                activeTrackColor = ElegantDarkPrimary,
                inactiveTrackColor = ElegantDarkBorder
            ),
            modifier = Modifier.height(22.dp)
        )
    }
}

private fun interpolateHermite(points: List<CurveControlPoint>, x: Float): Float {
    if (points.isEmpty()) return x
    if (x <= points.first().x) return points.first().y.coerceIn(0f, 1f)
    if (x >= points.last().x) return points.last().y.coerceIn(0f, 1f)

    for (i in 0 until points.size - 1) {
        val p0 = points[i]
        val p1 = points[i + 1]
        if (x >= p0.x && x <= p1.x) {
            val span = (p1.x - p0.x).coerceAtLeast(0.0001f)
            val t = (x - p0.x) / span
            val smoothT = t * t * (3f - 2f * t)
            return (p0.y + smoothT * (p1.y - p0.y)).coerceIn(0f, 1f)
        }
    }
    return points.last().y.coerceIn(0f, 1f)
}
