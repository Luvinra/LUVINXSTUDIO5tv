package com.example.ui.panels

import android.graphics.PointF
import android.graphics.RectF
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FormatAlignLeft
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import com.example.manga.BalloonShape
import com.example.manga.MangaFramePanel
import com.example.manga.SpeechBalloonItem
import com.example.manga.TextOrientation
import com.example.model.Tool
import com.example.state.EditorState
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkError
import com.example.ui.theme.ElegantDarkMuted
import com.example.ui.theme.ElegantDarkOnPrimary
import com.example.ui.theme.ElegantDarkPrimary
import com.example.ui.theme.ElegantDarkSurfaceContainer
import com.example.ui.theme.ElegantDarkText

@Composable
fun MangaComicPanel(editorState: EditorState) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0: Marcos de Viñetas, 1: Globos de Diálogo

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Tab Header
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
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Dashboard, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("Viñetas Cómic", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.ChatBubble, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("Globos Diálogo", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            )
        }

        HorizontalDivider(color = ElegantDarkBorder)

        when (selectedTab) {
            0 -> FrameBordersTab(editorState)
            1 -> SpeechBalloonsTab(editorState)
        }
    }
}

// ============================================================
// 🖼️ FRAME BORDERS TAB (CREACIÓN Y DIVISIÓN DE VIÑETAS)
// ============================================================

@Composable
fun FrameBordersTab(editorState: EditorState) {
    var borderWidth by remember { mutableFloatStateOf(4f) }
    var gutterH by remember { mutableFloatStateOf(24f) }
    var gutterV by remember { mutableFloatStateOf(32f) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Herramienta de Viñetas (Frame Border)",
                color = ElegantDarkText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Text(
            text = "Crea composiciones de página para cómic, manga o fanzine con división automática de paneles y máscaras de recorte.",
            color = ElegantDarkMuted,
            fontSize = 10.sp,
            lineHeight = 14.sp
        )

        // Preset Comic Layouts
        Text("Plantillas de Distribución Rápida:", color = ElegantDarkMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FramePresetButton("2x2 Cómic", Modifier.weight(1f)) {
                createGridPanels(editorState, 2, 2, gutterH, gutterV, borderWidth)
            }
            FramePresetButton("4-Koma Manga", Modifier.weight(1f)) {
                createGridPanels(editorState, 1, 4, gutterH, gutterV, borderWidth)
            }
            FramePresetButton("3x2 Shonen", Modifier.weight(1f)) {
                createGridPanels(editorState, 2, 3, gutterH, gutterV, borderWidth)
            }
        }

        HorizontalDivider(color = ElegantDarkBorder)

        // Border Thickness & Gutters
        AdjustmentSlider(
            label = "Grosor de Borde de Viñeta",
            value = borderWidth,
            range = 1f..12f,
            format = { "${it.toInt()} px" },
            onValueChange = { borderWidth = it }
        )

        AdjustmentSlider(
            label = "Separación Horizontal (Gutter X)",
            value = gutterH,
            range = 8f..64f,
            format = { "${it.toInt()} px" },
            onValueChange = { gutterH = it }
        )

        AdjustmentSlider(
            label = "Separación Vertical (Gutter Y)",
            value = gutterV,
            range = 8f..64f,
            format = { "${it.toInt()} px" },
            onValueChange = { gutterV = it }
        )

        // Frame Division Tools
        Text("Corte y División de Marcos:", color = ElegantDarkMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Button(
                onClick = {
                    editorState.selectTool(Tool.FRAME_BORDER)
                    editorState.divideActiveFrame(horizontal = true, gutter = gutterV)
                    editorState.toastMessage = "Corte horizontal aplicado con margen de $gutterV px"
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElegantDarkSurfaceContainer),
                modifier = Modifier.weight(1f).border(1.dp, ElegantDarkBorder, RoundedCornerShape(8.dp)),
                shape = RoundedCornerShape(8.dp)
            ) {
                Icon(Icons.Default.ContentCut, contentDescription = null, tint = ElegantDarkPrimary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Corte Horizontal", color = ElegantDarkText, fontSize = 10.sp)
            }

            Button(
                onClick = {
                    editorState.selectTool(Tool.FRAME_BORDER)
                    editorState.divideActiveFrame(horizontal = false, gutter = gutterH)
                    editorState.toastMessage = "Corte vertical aplicado con margen de $gutterH px"
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElegantDarkSurfaceContainer),
                modifier = Modifier.weight(1f).border(1.dp, ElegantDarkBorder, RoundedCornerShape(8.dp)),
                shape = RoundedCornerShape(8.dp)
            ) {
                Icon(Icons.Default.ContentCut, contentDescription = null, tint = ElegantDarkPrimary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Corte Vertical", color = ElegantDarkText, fontSize = 10.sp)
            }
        }

        Button(
            onClick = {
                editorState.createFullPageFrame(borderWidth = borderWidth)
                editorState.toastMessage = "Marco de página completa creado"
            },
            colors = ButtonDefaults.buttonColors(containerColor = ElegantDarkPrimary),
            modifier = Modifier.fillMaxWidth().height(36.dp),
            shape = CircleShape
        ) {
            Icon(Icons.Default.Add, contentDescription = null, tint = ElegantDarkOnPrimary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Crear Marco de Página Completa", color = ElegantDarkOnPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

// ============================================================
// 💬 SPEECH BALLOONS TAB (BOCADILLOS Y GLOBOS DE DIÁLOGO)
// ============================================================

@Composable
fun SpeechBalloonsTab(editorState: EditorState) {
    var balloonText by remember { mutableStateOf("¡Hola! ¿Estás listo?") }
    var selectedShape by remember { mutableStateOf(BalloonShape.OVAL) }
    var orientation by remember { mutableStateOf(TextOrientation.HORIZONTAL) }
    var fontSize by remember { mutableFloatStateOf(24f) }
    var isBold by remember { mutableStateOf(false) }
    var isItalic by remember { mutableStateOf(false) }
    var hasTail by remember { mutableStateOf(true) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Texto del Globo de Diálogo:", color = ElegantDarkMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)

        OutlinedTextField(
            value = balloonText,
            onValueChange = { balloonText = it },
            placeholder = { Text("Escribe el diálogo del personaje...", color = ElegantDarkMuted, fontSize = 12.sp) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ElegantDarkPrimary,
                unfocusedBorderColor = ElegantDarkBorder,
                focusedTextColor = ElegantDarkText,
                unfocusedTextColor = ElegantDarkText
            ),
            modifier = Modifier.fillMaxWidth().height(90.dp)
        )

        // Shape Selector
        Text("Forma del Globo:", color = ElegantDarkMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                Pair(BalloonShape.OVAL, "Óvalo"),
                Pair(BalloonShape.ROUNDED_RECT, "Rect."),
                Pair(BalloonShape.CLOUD_THOUGHT, "Nube"),
                Pair(BalloonShape.SCREAM_EXPLOSION, "Grito"),
                Pair(BalloonShape.SHOUT_ACTION, "Acción")
            ).forEach { (shape, name) ->
                val isSel = selectedShape == shape
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, if (isSel) ElegantDarkPrimary else ElegantDarkBorder, RoundedCornerShape(8.dp))
                        .clickable { selectedShape = shape },
                    color = if (isSel) ElegantDarkPrimary.copy(alpha = 0.2f) else ElegantDarkSurfaceContainer
                ) {
                    Text(
                        text = name,
                        color = if (isSel) ElegantDarkPrimary else ElegantDarkMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }
            }
        }

        // Orientation: Horizontal vs Manga Vertical
        Text("Orientación de Lectura:", color = ElegantDarkMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, if (orientation == TextOrientation.HORIZONTAL) ElegantDarkPrimary else ElegantDarkBorder, RoundedCornerShape(8.dp))
                    .clickable { orientation = TextOrientation.HORIZONTAL },
                color = if (orientation == TextOrientation.HORIZONTAL) ElegantDarkPrimary.copy(alpha = 0.15f) else ElegantDarkSurfaceContainer
            ) {
                Text(
                    text = "Horizontal (Occidental)",
                    color = if (orientation == TextOrientation.HORIZONTAL) ElegantDarkPrimary else ElegantDarkMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.padding(6.dp)
                )
            }

            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, if (orientation == TextOrientation.VERTICAL) ElegantDarkPrimary else ElegantDarkBorder, RoundedCornerShape(8.dp))
                    .clickable { orientation = TextOrientation.VERTICAL },
                color = if (orientation == TextOrientation.VERTICAL) ElegantDarkPrimary.copy(alpha = 0.15f) else ElegantDarkSurfaceContainer
            ) {
                Text(
                    text = "Vertical (Manga JP)",
                    color = if (orientation == TextOrientation.VERTICAL) ElegantDarkPrimary else ElegantDarkMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.padding(6.dp)
                )
            }
        }

        // Typography controls & Tail checkbox
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = hasTail,
                    onCheckedChange = { hasTail = it },
                    colors = CheckboxDefaults.colors(checkedColor = ElegantDarkPrimary)
                )
                Text("Rabillo orientable", color = ElegantDarkText, fontSize = 11.sp)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .border(1.dp, if (isBold) ElegantDarkPrimary else ElegantDarkBorder, RoundedCornerShape(6.dp))
                        .clickable { isBold = !isBold },
                    color = if (isBold) ElegantDarkPrimary.copy(alpha = 0.2f) else ElegantDarkSurfaceContainer
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.FormatBold, contentDescription = null, tint = if (isBold) ElegantDarkPrimary else ElegantDarkMuted, modifier = Modifier.size(16.dp))
                    }
                }

                Surface(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .border(1.dp, if (isItalic) ElegantDarkPrimary else ElegantDarkBorder, RoundedCornerShape(6.dp))
                        .clickable { isItalic = !isItalic },
                    color = if (isItalic) ElegantDarkPrimary.copy(alpha = 0.2f) else ElegantDarkSurfaceContainer
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.FormatItalic, contentDescription = null, tint = if (isItalic) ElegantDarkPrimary else ElegantDarkMuted, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        AdjustmentSlider(
            label = "Tamaño de Fuente",
            value = fontSize,
            range = 14f..64f,
            format = { "${it.toInt()} pt" },
            onValueChange = { fontSize = it }
        )

        // Insert Balloon Button
        Button(
            onClick = {
                val doc = editorState.document
                val cx = (doc?.settings?.width ?: 1080) / 2f
                val cy = (doc?.settings?.height ?: 1920) / 2f

                val newBalloon = SpeechBalloonItem(
                    text = balloonText,
                    x = cx,
                    y = cy,
                    width = if (orientation == TextOrientation.VERTICAL) 180f else 260f,
                    height = if (orientation == TextOrientation.VERTICAL) 260f else 160f,
                    shape = selectedShape,
                    hasTail = hasTail,
                    tailTipX = cx - 60f,
                    tailTipY = cy + 120f,
                    fontSize = fontSize,
                    isBold = isBold,
                    isItalic = isItalic,
                    orientation = orientation
                )
                editorState.addSpeechBalloon(newBalloon)
                editorState.toastMessage = "Globo de diálogo insertado"
            },
            colors = ButtonDefaults.buttonColors(containerColor = ElegantDarkPrimary),
            modifier = Modifier.fillMaxWidth().height(38.dp),
            shape = CircleShape
        ) {
            Icon(Icons.Default.ChatBubble, contentDescription = null, tint = ElegantDarkOnPrimary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Insertar Globo al Lienzo", color = ElegantDarkOnPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun FramePresetButton(title: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, ElegantDarkBorder, RoundedCornerShape(8.dp))
            .clickable { onClick() },
        color = ElegantDarkSurfaceContainer
    ) {
        Text(
            text = title,
            color = ElegantDarkText,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.padding(vertical = 8.dp)
        )
    }
}

private fun createGridPanels(
    editorState: EditorState,
    cols: Int,
    rows: Int,
    gutterH: Float,
    gutterV: Float,
    borderWidth: Float
) {
    val doc = editorState.document ?: return
    val w = doc.settings.width.toFloat()
    val h = doc.settings.height.toFloat()
    val margin = 50f

    val usableW = w - 2 * margin - (cols - 1) * gutterH
    val usableH = h - 2 * margin - (rows - 1) * gutterV
    val panelW = usableW / cols
    val panelH = usableH / rows

    val panels = mutableListOf<MangaFramePanel>()
    var count = 1
    for (r in 0 until rows) {
        for (c in 0 until cols) {
            val left = margin + c * (panelW + gutterH)
            val top = margin + r * (panelH + gutterV)
            val right = left + panelW
            val bottom = top + panelH

            panels.add(
                MangaFramePanel(
                    id = System.currentTimeMillis() + count,
                    name = "Viñeta $count",
                    bounds = RectF(left, top, right, bottom),
                    polygonPoints = listOf(
                        PointF(left, top),
                        PointF(right, top),
                        PointF(right, bottom),
                        PointF(left, bottom)
                    ),
                    borderWidth = borderWidth
                )
            )
            count++
        }
    }
    editorState.setMangaFrames(panels)
    editorState.toastMessage = "Plantilla de ${cols}x$rows viñetas creada"
}
