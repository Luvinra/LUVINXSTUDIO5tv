package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Grid4x4
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.perspective.PerspMode
import com.example.perspective.PerspUse
import com.example.perspective.PerspView
import com.example.perspective.PerspectiveUiState
import com.example.state.EditorState
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkMuted
import com.example.ui.theme.ElegantDarkOnPrimary
import com.example.ui.theme.ElegantDarkPrimary
import com.example.ui.theme.ElegantDarkSurface

/**
 * Panel de Control flotante para la Herramienta de Perspectiva.
 * Permite cambiar modos (1P, 2P, 3P), tipo de uso (Libre o Guiado), vistas (Pájaro, Ojo, Gusano),
 * alternar rayos/suelo/cubo/filas, ajustar deslizadores y reiniciar guías con persp.update { ... }.
 */
@Composable
fun BoxScope.PerspectiveControlBar(
    editorState: EditorState,
    modifier: Modifier = Modifier
) {
    val persp = editorState.perspectiveState
    if (!persp.enabled) return

    var isExpanded by remember { mutableStateOf(false) }

    AnimatedVisibility(
        visible = persp.enabled,
        enter = fadeIn() + slideInVertically(initialOffsetY = { -it / 2 }),
        exit = fadeOut() + slideOutVertically(targetOffsetY = { -it / 2 }),
        modifier = modifier
            .align(Alignment.TopCenter)
            .padding(top = 10.dp)
            .widthIn(max = 680.dp)
    ) {
        Surface(
            modifier = Modifier
                .shadow(16.dp, RoundedCornerShape(16.dp))
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, ElegantDarkBorder.copy(alpha = 0.85f), RoundedCornerShape(16.dp))
                .animateContentSize(),
            color = ElegantDarkSurface.copy(alpha = 0.94f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Fila Principal: Título, Modos (1P, 2P, 3P), Uso (Libre/Guiado), Expandir y Cerrar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Icono y Título
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Grid4x4,
                            contentDescription = "Perspectiva",
                            tint = ElegantDarkPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "PERSPECTIVA",
                            color = ElegantDarkPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    // Modos: 1P, 2P, 3P
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PerspModeButton(
                            label = "1 Punto",
                            isSelected = persp.tool.mode == PerspMode.ONE,
                            onClick = {
                                persp.update { changeMode(PerspMode.ONE) }
                                editorState.triggerGestureFeedback("Perspectiva: 1 Punto")
                            },
                            testTag = "persp_mode_1p"
                        )
                        PerspModeButton(
                            label = "2 Puntos",
                            isSelected = persp.tool.mode == PerspMode.TWO,
                            onClick = {
                                persp.update { changeMode(PerspMode.TWO) }
                                editorState.triggerGestureFeedback("Perspectiva: 2 Puntos")
                            },
                            testTag = "persp_mode_2p"
                        )
                        PerspModeButton(
                            label = "3 Puntos",
                            isSelected = persp.tool.mode == PerspMode.THREE,
                            onClick = {
                                persp.update { changeMode(PerspMode.THREE) }
                                editorState.triggerGestureFeedback("Perspectiva: 3 Puntos")
                            },
                            testTag = "persp_mode_3p"
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    // Uso: Libre / Guiado (Snap a reglas)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PerspModeButton(
                            label = "Libre",
                            isSelected = persp.tool.use == PerspUse.FREE,
                            onClick = {
                                persp.update { use = PerspUse.FREE }
                                editorState.triggerGestureFeedback("Uso: Libre (Sin Imán)")
                            },
                            testTag = "persp_use_free"
                        )
                        PerspModeButton(
                            label = "Guiado 🧲",
                            isSelected = persp.tool.use == PerspUse.GUIDED,
                            onClick = {
                                persp.update { use = PerspUse.GUIDED }
                                editorState.triggerGestureFeedback("Uso: Guiado (Imán a Reglas)")
                            },
                            testTag = "persp_use_guided"
                        )
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    // Botón Reiniciar Guías
                    IconButton(
                        onClick = {
                            val doc = editorState.document
                            val dw = doc?.settings?.width?.toFloat() ?: 1080f
                            val dh = doc?.settings?.height?.toFloat() ?: 1920f
                            persp.update {
                                resize(dw, dh)
                                changeView(PerspView.EYE)
                            }
                            editorState.triggerGestureFeedback("↺ Guías Reiniciadas")
                        },
                        modifier = Modifier
                            .size(28.dp)
                            .testTag("persp_reset_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Reiniciar Guías",
                            tint = ElegantDarkMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    // Botón Desplegar Opciones Avanzadas
                    IconButton(
                        onClick = { isExpanded = !isExpanded },
                        modifier = Modifier
                            .size(28.dp)
                            .testTag("persp_expand_btn")
                    ) {
                        Icon(
                            imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.Tune,
                            contentDescription = "Ajustes de Perspectiva",
                            tint = if (isExpanded) ElegantDarkPrimary else ElegantDarkMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    // Botón Cerrar Perspectiva
                    IconButton(
                        onClick = {
                            persp.enabled = false
                            editorState.triggerGestureFeedback("Perspectiva Ocultada")
                        },
                        modifier = Modifier
                            .size(28.dp)
                            .testTag("persp_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar",
                            tint = ElegantDarkMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // Panel Expandido con Opciones Avanzadas
                if (isExpanded) {
                    HorizontalDivider(color = ElegantDarkBorder.copy(alpha = 0.5f))

                    // Fila de Vistas Predefinidas: Pájaro, Ojo, Gusano
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "VISTA:",
                            color = ElegantDarkPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        PerspModeButton(
                            label = "Ojo de Pájaro (Cénit)",
                            isSelected = false,
                            onClick = {
                                persp.update { changeView(PerspView.BIRD) }
                                editorState.triggerGestureFeedback("Vista: Ojo de Pájaro")
                            },
                            testTag = "persp_view_bird"
                        )
                        PerspModeButton(
                            label = "Nivel del Ojo",
                            isSelected = false,
                            onClick = {
                                persp.update { changeView(PerspView.EYE) }
                                editorState.triggerGestureFeedback("Vista: Nivel del Ojo")
                            },
                            testTag = "persp_view_eye"
                        )
                        PerspModeButton(
                            label = "Ojo de Gusano (Bajo)",
                            isSelected = false,
                            onClick = {
                                persp.update { changeView(PerspView.WORM) }
                                editorState.triggerGestureFeedback("Vista: Ojo de Gusano")
                            },
                            testTag = "persp_view_worm"
                        )
                    }

                    // Fila de Interruptores: Rayos, Suelo, Cubo, Fila de Cubos
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "ELEMENTOS:",
                            color = ElegantDarkPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )

                        PerspToggleChip(
                            label = "Reglas / Rayos",
                            isChecked = persp.tool.showRays,
                            onToggle = { persp.update { showRays = !showRays } }
                        )

                        PerspToggleChip(
                            label = "Suelo",
                            isChecked = persp.tool.showFloor,
                            onToggle = { persp.update { showFloor = !showFloor } }
                        )

                        PerspToggleChip(
                            label = "Cubo Guía",
                            isChecked = persp.tool.showCube,
                            onToggle = { persp.update { showCube = !showCube } }
                        )

                        PerspToggleChip(
                            label = "Fila de Cubos",
                            isChecked = persp.tool.showRow,
                            onToggle = { persp.update { showRow = !showRow } }
                        )
                    }

                    // Fila de Deslizadores: Tamaño Cubo, Altura Ojo, Lente (solo 1 punto)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Tamaño Cubo
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Tamaño Cubo",
                                    color = ElegantDarkMuted,
                                    fontSize = 10.sp
                                )
                                Text(
                                    text = String.format("%.1fx", persp.tool.cubeSize),
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Slider(
                                value = persp.tool.cubeSize.toFloat(),
                                onValueChange = { newVal ->
                                    persp.update { cubeSize = newVal.toDouble() }
                                },
                                valueRange = 0.2f..3.0f,
                                colors = SliderDefaults.colors(
                                    thumbColor = ElegantDarkPrimary,
                                    activeTrackColor = ElegantDarkPrimary
                                ),
                                modifier = Modifier.height(28.dp)
                            )
                        }

                        // Altura Ojo
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Altura Ojo",
                                    color = ElegantDarkMuted,
                                    fontSize = 10.sp
                                )
                                Text(
                                    text = String.format("%.1f", persp.tool.eyeH),
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Slider(
                                value = persp.tool.eyeH.toFloat(),
                                onValueChange = { newVal ->
                                    persp.update { eyeH = newVal.toDouble() }
                                },
                                valueRange = 0.2f..5.0f,
                                colors = SliderDefaults.colors(
                                    thumbColor = ElegantDarkPrimary,
                                    activeTrackColor = ElegantDarkPrimary
                                ),
                                modifier = Modifier.height(28.dp)
                            )
                        }

                        // Lente (focal) - Solo visible en modo de 1 punto
                        if (persp.tool.mode == PerspMode.ONE) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Lente / Focal",
                                        color = ElegantDarkMuted,
                                        fontSize = 10.sp
                                    )
                                    Text(
                                        text = String.format("%.2f", persp.tool.focal),
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Slider(
                                    value = persp.tool.focal.toFloat(),
                                    onValueChange = { newVal ->
                                        persp.update { focal = newVal.toDouble() }
                                    },
                                    valueRange = 0.3f..2.5f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = ElegantDarkPrimary,
                                        activeTrackColor = ElegantDarkPrimary
                                    ),
                                    modifier = Modifier.height(28.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PerspModeButton(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (isSelected) ElegantDarkPrimary else ElegantDarkSurface,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (isSelected) ElegantDarkPrimary else ElegantDarkBorder
        ),
        modifier = Modifier
            .clickable { onClick() }
            .testTag(testTag)
    ) {
        Text(
            text = label,
            color = if (isSelected) ElegantDarkOnPrimary else Color.White,
            fontSize = 11.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun PerspToggleChip(
    label: String,
    isChecked: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (isChecked) ElegantDarkPrimary.copy(alpha = 0.2f) else Color.Transparent,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (isChecked) ElegantDarkPrimary else ElegantDarkBorder.copy(alpha = 0.5f)
        ),
        modifier = Modifier.clickable { onToggle() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (isChecked) ElegantDarkPrimary else ElegantDarkMuted)
            )
            Text(
                text = label,
                color = if (isChecked) Color.White else ElegantDarkMuted,
                fontSize = 11.sp,
                fontWeight = if (isChecked) FontWeight.SemiBold else FontWeight.Normal
            )
        }
    }
}
