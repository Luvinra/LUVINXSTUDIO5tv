package com.example.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.model.AnimationProjectSettings
import com.example.model.DocumentSettings
import com.example.model.ProjectType
import com.example.ui.theme.*

@Composable
fun NewCanvasDialog(
    onDismiss: () -> Unit,
    onCreateDocument: (DocumentSettings, String) -> Unit,
    onCreateAnimationDocument: ((DocumentSettings, String, AnimationProjectSettings) -> Unit)? = null
) {
    var projectType by remember { mutableStateOf(ProjectType.ILLUSTRATION) }
    var title by remember { mutableStateOf("Nueva Ilustración") }
    var widthStr by remember { mutableStateOf("1920") }
    var heightStr by remember { mutableStateOf("1080") }
    var dpiStr by remember { mutableStateOf("300") }

    // Animation specific settings
    var animFps by remember { mutableIntStateOf(24) }
    var animTotalFrames by remember { mutableIntStateOf(24) }

    LaunchedEffect(projectType) {
        if (projectType == ProjectType.ANIMATION) {
            if (title == "Nueva Ilustración" || title.isBlank()) title = "Nueva Animación"
            widthStr = "1920"
            heightStr = "1080"
            dpiStr = "150"
        } else {
            if (title == "Nueva Animación" || title.isBlank()) title = "Nueva Ilustración"
        }
    }

    val illustrationPresets = listOf(
        "FHD (16:9)" to Triple(1920, 1080, 150),
        "4K UHD" to Triple(3840, 2160, 300),
        "A4 Papel" to Triple(2480, 3508, 300),
        "Manga B5" to Triple(2067, 2929, 600),
        "1:1 Cuadro" to Triple(2048, 2048, 300),
        "9:16 Reel" to Triple(1080, 1920, 72)
    )

    val animationPresets = listOf(
        "1080p FHD (16:9)" to Triple(1920, 1080, 150),
        "4K Cine (16:9)" to Triple(3840, 2160, 300),
        "720p HD Rápido" to Triple(1280, 720, 72),
        "1:1 Post Social" to Triple(1080, 1080, 150),
        "21:9 Panorámico" to Triple(2560, 1080, 150),
        "9:16 Shorts/TikTok" to Triple(1080, 1920, 72)
    )

    val presets = if (projectType == ProjectType.ANIMATION) animationPresets else illustrationPresets

    val safeW = widthStr.toIntOrNull() ?: 1920
    val safeH = heightStr.toIntOrNull() ?: 1080
    val safeDpi = dpiStr.toIntOrNull() ?: 300
    val widthCm = (safeW / safeDpi.toFloat()) * 2.54f
    val heightCm = (safeH / safeDpi.toFloat()) * 2.54f

    val animActiveColor = Color(0xFF00E676)
    val illustActiveColor = Color(0xFF6C63FF)

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = ElegantDarkSurface),
            modifier = Modifier
                .padding(4.dp)
                .fillMaxWidth(0.96f)
                .heightIn(max = 620.dp)
                .border(1.dp, ElegantDarkBorder, RoundedCornerShape(20.dp))
                .testTag("new_canvas_dialog")
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Crear Nuevo Proyecto",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = ElegantDarkText
                    )
                    Surface(
                        color = if (projectType == ProjectType.ANIMATION) animActiveColor.copy(alpha = 0.15f) else illustActiveColor.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(6.dp),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (projectType == ProjectType.ANIMATION) animActiveColor.copy(alpha = 0.4f) else illustActiveColor.copy(alpha = 0.4f)
                        )
                    ) {
                        Text(
                            text = if (projectType == ProjectType.ANIMATION) "MODO ANIMACIÓN" else "MODO ILUSTRACIÓN",
                            color = if (projectType == ProjectType.ANIMATION) animActiveColor else illustActiveColor,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                // -------------------------------------------------------------
                // 1. CLEAR & COMPACT PROJECT TYPE SELECTOR (Cards with High Contrast)
                // -------------------------------------------------------------
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Illustration Mode Card
                    val isIllust = projectType == ProjectType.ILLUSTRATION
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { projectType = ProjectType.ILLUSTRATION }
                            .border(
                                width = if (isIllust) 2.dp else 1.dp,
                                color = if (isIllust) illustActiveColor else ElegantDarkBorder,
                                shape = RoundedCornerShape(12.dp)
                            ),
                        color = if (isIllust) illustActiveColor.copy(alpha = 0.12f) else ElegantDarkSurfaceContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isIllust) illustActiveColor else Color(0xFF242A38)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Brush,
                                    contentDescription = "Ilustración",
                                    tint = if (isIllust) Color.White else ElegantDarkMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Ilustración",
                                        color = if (isIllust) Color.White else ElegantDarkText,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (isIllust) {
                                        Icon(
                                            Icons.Default.Check,
                                            contentDescription = null,
                                            tint = illustActiveColor,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "Dibujo, capas y arte estático",
                                    color = if (isIllust) illustActiveColor.copy(alpha = 0.9f) else ElegantDarkMuted,
                                    fontSize = 9.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Animation Mode Card
                    val isAnim = projectType == ProjectType.ANIMATION
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { projectType = ProjectType.ANIMATION }
                            .border(
                                width = if (isAnim) 2.dp else 1.dp,
                                color = if (isAnim) animActiveColor else ElegantDarkBorder,
                                shape = RoundedCornerShape(12.dp)
                            ),
                        color = if (isAnim) animActiveColor.copy(alpha = 0.12f) else ElegantDarkSurfaceContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isAnim) animActiveColor else Color(0xFF242A38)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Movie,
                                    contentDescription = "Animación",
                                    tint = if (isAnim) Color.Black else ElegantDarkMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Animación 2D",
                                        color = if (isAnim) Color.White else ElegantDarkText,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (isAnim) {
                                        Icon(
                                            Icons.Default.Check,
                                            contentDescription = null,
                                            tint = animActiveColor,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "Timeline, cels y cebolla",
                                    color = if (isAnim) animActiveColor else ElegantDarkMuted,
                                    fontSize = 9.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Title Input Field
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nombre del Proyecto", fontSize = 10.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = if (projectType == ProjectType.ANIMATION) animActiveColor else illustActiveColor,
                        unfocusedBorderColor = ElegantDarkBorder,
                        focusedTextColor = ElegantDarkText,
                        unfocusedTextColor = ElegantDarkMuted,
                        focusedContainerColor = ElegantDarkSurfaceContainer.copy(alpha = 0.5f),
                        unfocusedContainerColor = ElegantDarkSurfaceContainer.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("canvas_title_input")
                )

                // -------------------------------------------------------------
                // 2. ANIMATION SETTINGS (FPS & DURATION) - Compact & Clear
                // -------------------------------------------------------------
                if (projectType == ProjectType.ANIMATION) {
                    val durationSec = String.format(java.util.Locale.US, "%.1fs", animTotalFrames.toFloat() / animFps)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF0C1420),
                        border = androidx.compose.foundation.BorderStroke(1.dp, animActiveColor.copy(alpha = 0.35f)),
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.Speed, contentDescription = null, tint = animActiveColor, modifier = Modifier.size(14.dp))
                                    Text("Velocidad de Animación:", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                                Text("${animTotalFrames} fotogramas = $durationSec", color = animActiveColor, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                            }

                            // FPS Pills
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    12 to "12 FPS (Anime/2s)",
                                    15 to "15 FPS (Estándar)",
                                    24 to "24 FPS (Cine/Fluido)"
                                ).forEach { (fps, label) ->
                                    val isSel = animFps == fps
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { animFps = fps }
                                            .border(
                                                1.dp,
                                                if (isSel) animActiveColor else Color(0xFF1E293B),
                                                RoundedCornerShape(6.dp)
                                            ),
                                        color = if (isSel) animActiveColor else Color(0xFF161F2E)
                                    ) {
                                        Text(
                                            text = label,
                                            color = if (isSel) Color.Black else Color(0xFF94A3B8),
                                            fontSize = 9.sp,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                            modifier = Modifier.padding(vertical = 5.dp),
                                            textAlign = TextAlign.Center,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            // Initial Frames Pills
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Duración Inicial:", color = Color(0xFF94A3B8), fontSize = 10.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    listOf(12, 24, 48, 96).forEach { count ->
                                        val isSel = animTotalFrames == count
                                        Surface(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(5.dp))
                                                .clickable { animTotalFrames = count }
                                                .border(
                                                    1.dp,
                                                    if (isSel) Color(0xFF2979FF) else Color(0xFF1E293B),
                                                    RoundedCornerShape(5.dp)
                                                ),
                                            color = if (isSel) Color(0xFF2979FF) else Color(0xFF161F2E)
                                        ) {
                                            Text(
                                                text = "${count}F",
                                                color = Color.White,
                                                fontSize = 9.sp,
                                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // -------------------------------------------------------------
                // 3. PRESETS - Compact Pill Grid
                // -------------------------------------------------------------
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (projectType == ProjectType.ANIMATION) "Plantillas de Animación:" else "Plantillas de Lienzo:",
                        color = ElegantDarkMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Toca para aplicar",
                        color = ElegantDarkMuted.copy(alpha = 0.7f),
                        fontSize = 9.sp
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        presets.take(3).forEach { (name, data) ->
                            val isCurrent = widthStr == data.first.toString() && heightStr == data.second.toString()
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .border(
                                        1.dp,
                                        if (isCurrent) (if (projectType == ProjectType.ANIMATION) animActiveColor else illustActiveColor) else ElegantDarkBorder.copy(alpha = 0.5f),
                                        RoundedCornerShape(6.dp)
                                    )
                                    .clickable {
                                        widthStr = data.first.toString()
                                        heightStr = data.second.toString()
                                        dpiStr = data.third.toString()
                                    },
                                color = if (isCurrent) ElegantDarkSurfaceContainer.copy(alpha = 0.9f) else ElegantDarkSurfaceContainer.copy(alpha = 0.5f)
                            ) {
                                Text(
                                    text = name,
                                    color = if (isCurrent) Color.White else ElegantDarkText,
                                    fontSize = 9.sp,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.padding(vertical = 5.dp, horizontal = 2.dp),
                                    textAlign = TextAlign.Center,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        presets.drop(3).take(3).forEach { (name, data) ->
                            val isCurrent = widthStr == data.first.toString() && heightStr == data.second.toString()
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .border(
                                        1.dp,
                                        if (isCurrent) (if (projectType == ProjectType.ANIMATION) animActiveColor else illustActiveColor) else ElegantDarkBorder.copy(alpha = 0.5f),
                                        RoundedCornerShape(6.dp)
                                    )
                                    .clickable {
                                        widthStr = data.first.toString()
                                        heightStr = data.second.toString()
                                        dpiStr = data.third.toString()
                                    },
                                color = if (isCurrent) ElegantDarkSurfaceContainer.copy(alpha = 0.9f) else ElegantDarkSurfaceContainer.copy(alpha = 0.5f)
                            ) {
                                Text(
                                    text = name,
                                    color = if (isCurrent) Color.White else ElegantDarkText,
                                    fontSize = 9.sp,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.padding(vertical = 5.dp, horizontal = 2.dp),
                                    textAlign = TextAlign.Center,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // -------------------------------------------------------------
                // 4. DIMENSIONS & DPI - Compact Row
                // -------------------------------------------------------------
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = widthStr,
                        onValueChange = { widthStr = it.filter { c -> c.isDigit() } },
                        label = { Text("Ancho (px)", fontSize = 9.sp) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("canvas_width_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = if (projectType == ProjectType.ANIMATION) animActiveColor else illustActiveColor,
                            unfocusedBorderColor = ElegantDarkBorder,
                            focusedTextColor = ElegantDarkText,
                            unfocusedTextColor = ElegantDarkMuted
                        )
                    )

                    IconButton(
                        onClick = {
                            val temp = widthStr
                            widthStr = heightStr
                            heightStr = temp
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SwapHoriz,
                            contentDescription = "Invertir Orientación",
                            tint = ElegantDarkMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    OutlinedTextField(
                        value = heightStr,
                        onValueChange = { heightStr = it.filter { c -> c.isDigit() } },
                        label = { Text("Alto (px)", fontSize = 9.sp) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("canvas_height_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = if (projectType == ProjectType.ANIMATION) animActiveColor else illustActiveColor,
                            unfocusedBorderColor = ElegantDarkBorder,
                            focusedTextColor = ElegantDarkText,
                            unfocusedTextColor = ElegantDarkMuted
                        )
                    )
                }

                // DPI Selector & Physical size readout
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(72, 150, 300, 600).forEach { dpi ->
                            val isSelected = dpiStr == dpi.toString()
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { dpiStr = dpi.toString() }
                                    .border(
                                        1.dp,
                                        if (isSelected) (if (projectType == ProjectType.ANIMATION) animActiveColor else illustActiveColor) else ElegantDarkBorder,
                                        RoundedCornerShape(6.dp)
                                    ),
                                color = if (isSelected) (if (projectType == ProjectType.ANIMATION) animActiveColor.copy(alpha = 0.2f) else illustActiveColor.copy(alpha = 0.2f)) else ElegantDarkSurfaceContainer
                            ) {
                                Text(
                                    text = "$dpi DPI",
                                    color = if (isSelected) Color.White else ElegantDarkMuted,
                                    fontSize = 9.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = "${safeW}×${safeH}px (${String.format(java.util.Locale.US, "%.1f×%.1f cm", widthCm, heightCm)})",
                        color = if (projectType == ProjectType.ANIMATION) animActiveColor else illustActiveColor,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                HorizontalDivider(color = ElegantDarkBorder, modifier = Modifier.padding(vertical = 2.dp))

                // Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = CircleShape,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ElegantDarkMuted),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text("Cancelar", fontSize = 11.sp)
                    }

                    Button(
                        onClick = {
                            val w = widthStr.toIntOrNull()?.coerceIn(100, 8192) ?: 1920
                            val h = heightStr.toIntOrNull()?.coerceIn(100, 8192) ?: 1080
                            val dpi = dpiStr.toIntOrNull()?.coerceIn(72, 1200) ?: 300
                            val docSettings = DocumentSettings(width = w, height = h, dpi = dpi, backgroundColor = Color.White)

                            if (projectType == ProjectType.ANIMATION && onCreateAnimationDocument != null) {
                                val animSettings = AnimationProjectSettings(
                                    fps = animFps,
                                    totalFrames = animTotalFrames,
                                    playbackEndFrame = animTotalFrames - 1
                                )
                                onCreateAnimationDocument(
                                    docSettings,
                                    if (title.isNotBlank()) title else "Animación Sin Título",
                                    animSettings
                                )
                            } else {
                                onCreateDocument(
                                    docSettings,
                                    if (title.isNotBlank()) title else "Ilustración Sin Título"
                                )
                            }
                            onDismiss()
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (projectType == ProjectType.ANIMATION) animActiveColor else illustActiveColor
                        ),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("confirm_create_canvas_btn")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (projectType == ProjectType.ANIMATION) Icons.Default.Movie else Icons.Default.Brush,
                                contentDescription = null,
                                tint = if (projectType == ProjectType.ANIMATION) Color.Black else Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (projectType == ProjectType.ANIMATION) "Crear Proyecto de Animación" else "Crear Lienzo de Ilustración",
                                color = if (projectType == ProjectType.ANIMATION) Color.Black else Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
