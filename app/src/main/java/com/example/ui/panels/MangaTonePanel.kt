package com.example.ui.panels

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChangeCircle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Texture
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.MangaToneConfig
import com.example.model.MangaToneDotShape
import com.example.model.MangaToneType
import com.example.state.EditorState
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkMuted
import com.example.ui.theme.ElegantDarkOnPrimary
import com.example.ui.theme.ElegantDarkPrimary
import com.example.ui.theme.ElegantDarkSurface
import com.example.ui.theme.ElegantDarkSurfaceContainer
import com.example.ui.theme.ElegantDarkText

data class MangaTonePresetItem(
    val name: String,
    val description: String,
    val config: MangaToneConfig
)

val MANGA_PRESETS = listOf(
    MangaTonePresetItem(
        "Trama 10%",
        "Sombra suave / Piel",
        MangaToneConfig(type = MangaToneType.DOT_HALFTONE, frequencyLpi = 50f, density = 0.10f, angle = 45f)
    ),
    MangaTonePresetItem(
        "Trama 20%",
        "Tonos medios claros",
        MangaToneConfig(type = MangaToneType.DOT_HALFTONE, frequencyLpi = 50f, density = 0.20f, angle = 45f)
    ),
    MangaTonePresetItem(
        "Trama 30%",
        "Sombra estándar manga",
        MangaToneConfig(type = MangaToneType.DOT_HALFTONE, frequencyLpi = 45f, density = 0.30f, angle = 45f)
    ),
    MangaTonePresetItem(
        "Trama 50%",
        "Sombra oscura / Ropa",
        MangaToneConfig(type = MangaToneType.DOT_HALFTONE, frequencyLpi = 45f, density = 0.50f, angle = 45f)
    ),
    MangaTonePresetItem(
        "Trama 70%",
        "Sombra profunda / Noche",
        MangaToneConfig(type = MangaToneType.DOT_HALFTONE, frequencyLpi = 40f, density = 0.70f, angle = 45f)
    ),
    MangaTonePresetItem(
        "Degradado Cielo",
        "Degradado manga suave",
        MangaToneConfig(type = MangaToneType.GRADIENT_TONE, frequencyLpi = 50f, angle = 45f)
    ),
    MangaTonePresetItem(
        "Arena / Textura",
        "Ruido estocástico tela",
        MangaToneConfig(type = MangaToneType.SAND_NOISE, density = 0.40f)
    ),
    MangaTonePresetItem(
        "Rayado 45°",
        "Líneas paralelas",
        MangaToneConfig(type = MangaToneType.LINE_HATCH, frequencyLpi = 35f, density = 0.35f, angle = 45f)
    ),
    MangaTonePresetItem(
        "Trama Cruzada",
        "Doble rayado cruzado",
        MangaToneConfig(type = MangaToneType.CROSS_HATCH, frequencyLpi = 35f, density = 0.35f, angle = 45f)
    ),
    MangaTonePresetItem(
        "Líneas Impacto",
        "Concentración radial",
        MangaToneConfig(type = MangaToneType.SPEED_LINES_RADIAL, speedLinesDensity = 0.6f, speedLinesLength = 0.8f)
    ),
    MangaTonePresetItem(
        "Líneas Velocidad",
        "Movimiento horizontal",
        MangaToneConfig(type = MangaToneType.SPEED_LINES_LINEAR, speedLinesDensity = 0.6f, speedLinesLength = 0.8f, angle = 0f)
    )
)

@Composable
fun MangaTonePanel(editorState: EditorState) {
    var config by remember { mutableStateOf(editorState.mangaToneConfig) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    imageVector = Icons.Default.Texture,
                    contentDescription = "Tramas Manga",
                    tint = ElegantDarkPrimary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "TRAMAS MANGA",
                    color = ElegantDarkText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
            }
            Text(
                text = "Clip Studio FX",
                color = ElegantDarkPrimary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium
            )
        }

        HorizontalDivider(color = ElegantDarkBorder)

        // 1. PRESETS CAROUSEL
        Text(
            text = "PRESETS CLÁSICOS MANGA",
            color = ElegantDarkMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(MANGA_PRESETS) { preset ->
                val isSelected = config.type == preset.config.type &&
                        config.density == preset.config.density &&
                        config.frequencyLpi == preset.config.frequencyLpi

                Surface(
                    modifier = Modifier
                        .width(110.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .border(
                            1.dp,
                            if (isSelected) ElegantDarkPrimary else ElegantDarkBorder,
                            RoundedCornerShape(8.dp)
                        )
                        .clickable {
                            config = preset.config
                            editorState.mangaToneConfig = config
                        }
                        .testTag("preset_${preset.name}"),
                    color = if (isSelected) ElegantDarkPrimary.copy(alpha = 0.15f) else ElegantDarkSurfaceContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Text(
                            text = preset.name,
                            color = if (isSelected) ElegantDarkPrimary else ElegantDarkText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = preset.description,
                            color = ElegantDarkMuted,
                            fontSize = 9.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = ElegantDarkBorder)

        // 2. TONE TYPE SELECTOR
        Text(
            text = "TIPO DE TRAMA",
            color = ElegantDarkMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            MangaToneType.values().take(4).forEach { type ->
                val isSel = config.type == type
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                            config = config.copy(type = type)
                            editorState.mangaToneConfig = config
                        },
                    color = if (isSel) ElegantDarkPrimary else ElegantDarkSurfaceContainer,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when (type) {
                                MangaToneType.DOT_HALFTONE -> "Puntos"
                                MangaToneType.GRADIENT_TONE -> "Degradado"
                                MangaToneType.LINE_HATCH -> "Líneas"
                                MangaToneType.CROSS_HATCH -> "Cruzada"
                                else -> type.label
                            },
                            color = if (isSel) ElegantDarkOnPrimary else ElegantDarkText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            MangaToneType.values().drop(4).forEach { type ->
                val isSel = config.type == type
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                            config = config.copy(type = type)
                            editorState.mangaToneConfig = config
                        },
                    color = if (isSel) ElegantDarkPrimary else ElegantDarkSurfaceContainer,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when (type) {
                                MangaToneType.SAND_NOISE -> "Arena"
                                MangaToneType.SPEED_LINES_RADIAL -> "Impacto"
                                MangaToneType.SPEED_LINES_LINEAR -> "Velocidad"
                                else -> type.label
                            },
                            color = if (isSel) ElegantDarkOnPrimary else ElegantDarkText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // 3. DOT SHAPE SELECTOR (If dot or gradient halftone)
        if (config.type == MangaToneType.DOT_HALFTONE || config.type == MangaToneType.GRADIENT_TONE) {
            Text(
                text = "FORMA DEL PUNTO",
                color = ElegantDarkMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                MangaToneDotShape.values().forEach { shape ->
                    val isSel = config.dotShape == shape
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                config = config.copy(dotShape = shape)
                                editorState.mangaToneConfig = config
                            },
                        color = if (isSel) ElegantDarkPrimary else ElegantDarkSurfaceContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when (shape) {
                                    MangaToneDotShape.CIRCLE -> "●"
                                    MangaToneDotShape.SQUARE -> "■"
                                    MangaToneDotShape.DIAMOND -> "◆"
                                    MangaToneDotShape.LINE -> "—"
                                    MangaToneDotShape.CROSS -> "✚"
                                    MangaToneDotShape.STAR -> "★"
                                },
                                color = if (isSel) ElegantDarkOnPrimary else ElegantDarkText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // 4. SLIDERS: DENSITY & FREQUENCY
        if (config.type != MangaToneType.SPEED_LINES_RADIAL && config.type != MangaToneType.SPEED_LINES_LINEAR) {
            // Density Slider
            if (config.type != MangaToneType.GRADIENT_TONE) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("DENSIDAD / PORCENTAJE", color = ElegantDarkMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text("${(config.density * 100).toInt()}%", color = ElegantDarkPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = config.density,
                    onValueChange = {
                        config = config.copy(density = it)
                        editorState.mangaToneConfig = config
                    },
                    valueRange = 0.05f..0.95f,
                    colors = SliderDefaults.colors(
                        thumbColor = ElegantDarkPrimary,
                        activeTrackColor = ElegantDarkPrimary,
                        inactiveTrackColor = ElegantDarkSurfaceContainer
                    ),
                    modifier = Modifier.testTag("manga_density_slider")
                )
            }

            // Frequency (LPI) Slider
            if (config.type != MangaToneType.SAND_NOISE) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("FRECUENCIA DE LÍNEAS (LPI)", color = ElegantDarkMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text("${config.frequencyLpi.toInt()} LPI", color = ElegantDarkPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = config.frequencyLpi,
                    onValueChange = {
                        config = config.copy(frequencyLpi = it)
                        editorState.mangaToneConfig = config
                    },
                    valueRange = 15f..85f,
                    colors = SliderDefaults.colors(
                        thumbColor = ElegantDarkPrimary,
                        activeTrackColor = ElegantDarkPrimary,
                        inactiveTrackColor = ElegantDarkSurfaceContainer
                    ),
                    modifier = Modifier.testTag("manga_frequency_slider")
                )
            }

            // Angle Slider
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("ÁNGULO DE RETÍCULA", color = ElegantDarkMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text("${config.angle.toInt()}°", color = ElegantDarkPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Slider(
                value = config.angle,
                onValueChange = {
                    config = config.copy(angle = it)
                    editorState.mangaToneConfig = config
                },
                valueRange = 0f..90f,
                colors = SliderDefaults.colors(
                    thumbColor = ElegantDarkPrimary,
                    activeTrackColor = ElegantDarkPrimary,
                    inactiveTrackColor = ElegantDarkSurfaceContainer
                ),
                modifier = Modifier.testTag("manga_angle_slider")
            )
        } else {
            // Speed Lines Density & Length
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("DENSIDAD DE LÍNEAS DE ACCIÓN", color = ElegantDarkMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text("${(config.speedLinesDensity * 100).toInt()}%", color = ElegantDarkPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Slider(
                value = config.speedLinesDensity,
                onValueChange = {
                    config = config.copy(speedLinesDensity = it)
                    editorState.mangaToneConfig = config
                },
                valueRange = 0.2f..1.5f,
                colors = SliderDefaults.colors(
                    thumbColor = ElegantDarkPrimary,
                    activeTrackColor = ElegantDarkPrimary
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("LONGITUD DE RAYOS", color = ElegantDarkMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text("${(config.speedLinesLength * 100).toInt()}%", color = ElegantDarkPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Slider(
                value = config.speedLinesLength,
                onValueChange = {
                    config = config.copy(speedLinesLength = it)
                    editorState.mangaToneConfig = config
                },
                valueRange = 0.3f..0.95f,
                colors = SliderDefaults.colors(
                    thumbColor = ElegantDarkPrimary,
                    activeTrackColor = ElegantDarkPrimary
                )
            )
        }

        // 5. SELECTION ONLY CHECKBOX
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    config = config.copy(applyToSelectionOnly = !config.applyToSelectionOnly)
                    editorState.mangaToneConfig = config
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = config.applyToSelectionOnly,
                onCheckedChange = {
                    config = config.copy(applyToSelectionOnly = it)
                    editorState.mangaToneConfig = config
                },
                colors = CheckboxDefaults.colors(
                    checkedColor = ElegantDarkPrimary,
                    uncheckedColor = ElegantDarkMuted
                )
            )
            Spacer(Modifier.width(6.dp))
            Column {
                Text("Aplicar sólo a la Selección Activa", color = ElegantDarkText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Text(
                    text = if (editorState.isSelectionActive) "Selección activa detectada" else "Sin selección activa (se aplicará a toda la capa)",
                    color = if (editorState.isSelectionActive) ElegantDarkPrimary else ElegantDarkMuted,
                    fontSize = 10.sp
                )
            }
        }

        HorizontalDivider(color = ElegantDarkBorder)

        // 6. ACTION BUTTONS
        Button(
            onClick = {
                editorState.mangaToneConfig = config
                editorState.applyMangaTone(config)
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .testTag("apply_manga_tone_btn"),
            colors = ButtonDefaults.buttonColors(
                containerColor = ElegantDarkPrimary,
                contentColor = ElegantDarkOnPrimary
            ),
            shape = RoundedCornerShape(10.dp)
        ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Aplicar Trama Manga", fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }

        OutlinedButton(
            onClick = {
                editorState.convertActiveLayerToHalftone(
                    frequencyLpi = config.frequencyLpi,
                    angle = config.angle,
                    dotShape = config.dotShape
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .testTag("convert_layer_halftone_btn"),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = ElegantDarkText
            ),
            shape = RoundedCornerShape(10.dp)
        ) {
            Icon(Icons.Default.ChangeCircle, contentDescription = null, tint = ElegantDarkPrimary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Convertir Capa a Trama (Clip Studio)", fontSize = 12.sp)
        }
    }
}
