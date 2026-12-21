package com.example.ui.panels.color

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ColorHarmonyGenerator
import com.example.model.ColorVariationGenerator
import com.example.model.HarmonyType
import com.example.model.HsvColor
import com.example.state.EditorState
import com.example.ui.theme.*

@Composable
fun ColorHarmoniesSection(
    editorState: EditorState,
    modifier: Modifier = Modifier
) {
    var selectedHarmonyType by remember { mutableStateOf(HarmonyType.COMPLEMENTARY) }
    val currentHsv = remember(editorState.currentColor) { HsvColor.fromColor(editorState.currentColor) }

    val harmonyColors = remember(currentHsv, selectedHarmonyType) {
        ColorHarmonyGenerator.generateHarmonies(currentHsv, selectedHarmonyType)
    }

    val tints = remember(editorState.currentColor) {
        ColorVariationGenerator.generateTints(editorState.currentColor, steps = 6)
    }
    val shades = remember(editorState.currentColor) {
        ColorVariationGenerator.generateShades(editorState.currentColor, steps = 6)
    }
    val tones = remember(editorState.currentColor) {
        ColorVariationGenerator.generateTones(editorState.currentColor, steps = 6)
    }
    val warmCool = remember(editorState.currentColor) {
        ColorVariationGenerator.generateWarmCoolShifts(editorState.currentColor)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Harmony Type Filter Chips Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            HarmonyType.values().forEach { type ->
                val isSelected = selectedHarmonyType == type
                FilterChip(
                    selected = isSelected,
                    onClick = { selectedHarmonyType = type },
                    label = { Text(type.label, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElegantDarkPrimary,
                        selectedLabelColor = Color.Black,
                        containerColor = ElegantDarkCard,
                        labelColor = ElegantDarkText
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        borderColor = if (isSelected) ElegantDarkPrimary else ElegantDarkBorder,
                        selectedBorderColor = ElegantDarkPrimary,
                        enabled = true,
                        selected = isSelected
                    )
                )
            }
        }

        // 2. Harmony Swatches Display Card
        Card(
            shape = RoundedCornerShape(10.dp),
            colors = CardDefaults.cardColors(containerColor = ElegantDarkCard),
            border = androidx.compose.foundation.BorderStroke(1.dp, ElegantDarkBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Acorde: ${selectedHarmonyType.label}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = ElegantDarkPrimary
                    )

                    TextButton(
                        onClick = {
                            for (c in harmonyColors) {
                                editorState.addColorToActivePalette(c)
                            }
                            editorState.triggerGestureFeedback("Acorde añadido a la paleta activa")
                        },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                        modifier = Modifier.height(26.dp)
                    ) {
                        Icon(Icons.Default.Add, null, modifier = Modifier.size(14.dp), tint = ElegantDarkPrimary)
                        Spacer(modifier = Modifier.width(2.dp))
                        Text("Añadir a Paleta", fontSize = 10.sp, color = ElegantDarkPrimary)
                    }
                }

                // Swatches Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    harmonyColors.forEach { color ->
                        val isSelected = color == editorState.currentColor
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(ElegantDarkSurface)
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) ElegantDarkPrimary else ElegantDarkBorder,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { editorState.selectColor(color) }
                                .padding(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(color)
                            )
                            val hex = HsvColor.fromColor(color).toHex()
                            Text(
                                text = hex.removePrefix("#"),
                                fontSize = 9.sp,
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                color = ElegantDarkMuted
                            )
                        }
                    }
                }
            }
        }

        // 3. Tonal Variations Card (Tints, Shades, Tones, Warm/Cool Shifts)
        Card(
            shape = RoundedCornerShape(10.dp),
            colors = CardDefaults.cardColors(containerColor = ElegantDarkCard),
            border = androidx.compose.foundation.BorderStroke(1.dp, ElegantDarkBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.AutoAwesome, null, tint = ElegantDarkPrimary, modifier = Modifier.size(14.dp))
                    Text(
                        text = "Escala Tonal & Variaciones de Luz",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = ElegantDarkPrimary
                    )
                }

                // Luces (Tints)
                VariationRow(
                    label = "Luces / Tints (+ Blanco)",
                    colors = tints,
                    onColorSelected = { editorState.selectColor(it) }
                )

                // Sombras (Shades)
                VariationRow(
                    label = "Sombras / Shades (+ Negro)",
                    colors = shades,
                    onColorSelected = { editorState.selectColor(it) }
                )

                // Tonos (Tones)
                VariationRow(
                    label = "Tonos / Tones (+ Gris)",
                    colors = tones,
                    onColorSelected = { editorState.selectColor(it) }
                )

                // Warm Highlight / Cool Shadow
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Luz Cálida ↔ Base ↔ Sombra Fría",
                        fontSize = 10.sp,
                        color = ElegantDarkMuted,
                        fontWeight = FontWeight.Medium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        warmCool.forEachIndexed { index, c ->
                            val role = when (index) {
                                0 -> "Luz Cálida"
                                1 -> "Base"
                                else -> "Sombra Fría"
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(ElegantDarkSurface)
                                    .border(1.dp, ElegantDarkBorder, RoundedCornerShape(6.dp))
                                    .clickable { editorState.selectColor(c) }
                                    .padding(4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(24.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(c)
                                )
                                Text(role, fontSize = 8.sp, color = ElegantDarkMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VariationRow(
    label: String,
    colors: List<Color>,
    onColorSelected: (Color) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = label,
            fontSize = 10.sp,
            color = ElegantDarkMuted,
            fontWeight = FontWeight.Medium
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            colors.forEach { c ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(22.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(c)
                        .border(0.5.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                        .clickable { onColorSelected(c) }
                )
            }
        }
    }
}
