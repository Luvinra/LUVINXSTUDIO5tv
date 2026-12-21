package com.example.ui.studio10

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ProjectType
import com.example.state.EditorState
import com.example.ui.components.CanvasViewport
import com.example.ui.theme.Studio10Theme
import kotlin.math.roundToInt

/**
 * LUVINX STUDIO 1.0 — Espacio de Trabajo Profesional para Tabletas Horizontales.
 * Combina Modo Dibujo (lienzo maximizado con riel táctil + deslizadores verticales + inspector flotante)
 * y Modo Animación (consola panorámica inferior multipista + papel cebolla + reproducción en vivo).
 */
@Composable
fun Studio10Workspace(
    editorState: EditorState,
    modifier: Modifier = Modifier
) {
    val doc = editorState.document
    val isAnimation = doc?.projectType == ProjectType.ANIMATION
    val accent = if (isAnimation) Studio10Theme.animAccent else Studio10Theme.drawAccent

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Studio10Theme.stageBg)
            .testTag("studio10_workspace_root")
    ) {
        val isCompactWidth = maxWidth < 760.dp
        LaunchedEffect(isCompactWidth) {
            if (isCompactWidth) {
                editorState.studio10InspectorCollapsed = true
            }
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Barra de Comandos Flotante Superior
            AnimatedVisibility(
                visible = !editorState.isFocusMode,
                enter = slideInVertically() + fadeIn(),
                exit = slideOutVertically() + fadeOut()
            ) {
                Studio10TopDeck(editorState = editorState)
            }

            // 2. Cuerpo Principal: Riel Izquierdo + (Lienzo + Consola Animación) + Inspector Derecho
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                // Consola Izquierda (Herramientas + Deslizadores Táctiles)
                AnimatedVisibility(
                    visible = !editorState.isFocusMode,
                    enter = slideInHorizontally() + fadeIn(),
                    exit = slideOutHorizontally() + fadeOut()
                ) {
                    Studio10ToolDock(editorState = editorState)
                }

                // Centro: Lienzo + Consola Panorámica de Animación (si está en Modo Animación)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    // Viewport del Lienzo con HUD flotante minimalista
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(Studio10Theme.deckCorner)
                            .background(Studio10Theme.stageBg)
                            .border(1.dp, Studio10Theme.borderSubtle, Studio10Theme.deckCorner)
                    ) {
                        CanvasViewport(
                            editorState = editorState,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Floating Minimal Canvas Telemetry HUD (Bottom-Right of canvas)
                        if (!editorState.isFocusMode) {
                            Studio10CanvasHudPill(
                                editorState = editorState,
                                accent = accent,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(10.dp)
                            )
                        }

                        // Floating Focus Mode Exit Pill
                        if (editorState.isFocusMode) {
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(14.dp)
                                    .clip(Studio10Theme.pillCorner)
                                    .clickable { editorState.isFocusMode = false }
                                    .border(1.dp, accent, Studio10Theme.pillCorner)
                                    .testTag("studio10_exit_focus_btn"),
                                color = Studio10Theme.deckSurface
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FullscreenExit,
                                        contentDescription = "Mostrar Estudio 1.0",
                                        tint = accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Mostrar Estudio 1.0 (Tab)",
                                        color = Studio10Theme.textPrimary,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    // Consola Panorámica Horizontal de Animación (solo en Modo Animación)
                    AnimatedVisibility(
                        visible = !editorState.isFocusMode && isAnimation,
                        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
                    ) {
                        Studio10AnimationDeck(
                            editorState = editorState,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                }

                // Inspector Derecho Flotante (Capas, Color, Pinceles, Ajustes, Historial, Estudio)
                AnimatedVisibility(
                    visible = !editorState.isFocusMode,
                    enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
                    exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut()
                ) {
                    Studio10InspectorDock(editorState = editorState)
                }
            }
        }
    }
}

@Composable
private fun Studio10CanvasHudPill(
    editorState: EditorState,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val doc = editorState.document
    val zoomPct = (editorState.zoom * 100).roundToInt()
    val rotDeg = editorState.canvasRotation.roundToInt()
    val activeLayerName = doc?.layers?.find { it.id == doc.activeLayerId }?.name ?: "Capa"
    val hasPressure = editorState.tabletSettings.pressureSensitivityEnabled

    Surface(
        modifier = modifier
            .border(1.dp, Studio10Theme.border, Studio10Theme.pillCorner)
            .testTag("studio10_canvas_hud"),
        shape = Studio10Theme.pillCorner,
        color = Studio10Theme.deckSurface.copy(alpha = 0.88f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Stylus / Touch indicator dot
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (hasPressure) accent else Studio10Theme.textMuted)
            )

            Text(
                text = activeLayerName,
                color = Studio10Theme.textPrimary,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold
            )

            Text("·", color = Studio10Theme.textMuted, fontSize = 10.5.sp)

            Text(
                text = "$zoomPct%",
                color = accent,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { editorState.resetView() }
            )

            if (rotDeg != 0) {
                Text("·", color = Studio10Theme.textMuted, fontSize = 10.5.sp)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.clickable { editorState.canvasRotation = 0f }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Restablecer rotación",
                        tint = Studio10Theme.textSecondary,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "${rotDeg}°",
                        color = Studio10Theme.textSecondary,
                        fontSize = 10.sp
                    )
                }
            }
        }
    }
}
