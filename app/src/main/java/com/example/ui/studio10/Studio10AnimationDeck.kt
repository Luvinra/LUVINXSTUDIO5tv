package com.example.ui.studio10

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.NavigateBefore
import androidx.compose.material.icons.rounded.NavigateNext
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AnimationTrackFolder
import com.example.model.ProjectType
import com.example.model.TimelineHeightMode
import com.example.state.EditorState
import com.example.ui.theme.Studio10Theme

/**
 * STUDIO 1.0 — Consola Panorámica Horizontal de Animación (Modo Animación Tableta).
 * Ubicada en la parte inferior del lienzo con todo el ancho disponible para
 * fotogramas, papel cebolla, pistas multipista y reproducción fluida.
 */
@Composable
fun Studio10AnimationDeck(
    editorState: EditorState,
    modifier: Modifier = Modifier
) {
    val doc = editorState.document ?: return
    if (doc.projectType != ProjectType.ANIMATION) return

    val animSettings = doc.animationSettings
    val currentFrame = doc.currentFrameIndex
    val totalFrames = animSettings.totalFrames
    val isPlaying = editorState.animationEngine.isPlaying
    val onionSkin = animSettings.onionSkin
    val heightMode = editorState.timelineHeightMode
    val scrollState = rememberScrollState()

    LaunchedEffect(currentFrame) {
        if (isPlaying && totalFrames > 0) {
            val target = (currentFrame * 40 - 140).coerceAtLeast(0)
            scrollState.scrollTo(target)
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .animateContentSize()
            .border(1.dp, Studio10Theme.border, Studio10Theme.deckCorner)
            .testTag("studio10_animation_deck"),
        shape = Studio10Theme.deckCorner,
        color = Studio10Theme.deckSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // ============================================================
            // FILA SUPERIOR: TRANSPORTE, FPS, CEBOLLA, CELS Y EXPORTAR
            // ============================================================
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // 1. Play & Frame Transport
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AnimIconBtn(Icons.Rounded.SkipPrevious, "Primer fotograma") { editorState.goToFirstAnimationFrame() }
                    AnimIconBtn(Icons.Rounded.NavigateBefore, "Anterior") { editorState.stepAnimationBackward() }

                    Surface(
                        modifier = Modifier
                            .clip(Studio10Theme.pillCorner)
                            .clickable { editorState.togglePlayAnimation() }
                            .testTag("studio10_anim_play_btn"),
                        color = if (isPlaying) Studio10Theme.dangerAccent else Studio10Theme.animAccent
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pausar" else "Reproducir",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isPlaying) "Pausa" else "Play",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    AnimIconBtn(Icons.Rounded.NavigateNext, "Siguiente") { editorState.stepAnimationForward() }
                    AnimIconBtn(Icons.Rounded.SkipNext, "Último fotograma") { editorState.goToLastAnimationFrame() }

                    // Frame Indicator Capsule
                    Surface(
                        shape = Studio10Theme.pillCorner,
                        color = Studio10Theme.cardSurface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, Studio10Theme.border)
                    ) {
                        Text(
                            text = "F ${String.format("%02d", currentFrame + 1)} / ${String.format("%02d", totalFrames)}",
                            color = Studio10Theme.animPlayhead,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }

                    // FPS Segmented Pills
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.padding(start = 6.dp)
                    ) {
                        Text("FPS", color = Studio10Theme.textMuted, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                        listOf(12, 15, 24).forEach { fps ->
                            val selected = animSettings.fps == fps
                            Surface(
                                modifier = Modifier
                                    .clip(Studio10Theme.pillCorner)
                                    .clickable { editorState.setAnimationFps(fps) },
                                color = if (selected) Studio10Theme.animAccent else Studio10Theme.cardSurface
                            ) {
                                Text(
                                    text = "$fps",
                                    color = if (selected) Color.White else Studio10Theme.textSecondary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                // 2. Onion Skin & Cel Tools
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    // Onion Skin Pill
                    Surface(
                        modifier = Modifier
                            .clip(Studio10Theme.pillCorner)
                            .clickable { editorState.setOnionSkinEnabled(!onionSkin.enabled) }
                            .border(
                                1.dp,
                                if (onionSkin.enabled) Studio10Theme.animPlayhead else Studio10Theme.border,
                                Studio10Theme.pillCorner
                            )
                            .testTag("studio10_onion_skin_btn"),
                        color = if (onionSkin.enabled) Studio10Theme.animPlayhead.copy(alpha = 0.16f) else Studio10Theme.cardSurface
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Layers,
                                contentDescription = null,
                                tint = if (onionSkin.enabled) Studio10Theme.animPlayhead else Studio10Theme.textSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(R.string.studio10_onion_skin),
                                color = if (onionSkin.enabled) Studio10Theme.animPlayhead else Studio10Theme.textSecondary,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    AnimIconBtn(Icons.Rounded.Tune, "Configurar Papel Cebolla") {
                        editorState.showOnionSkinDialog = true
                    }

                    // + Cel Button
                    Button(
                        onClick = { editorState.addBlankCelToCurrentFrame() },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(30.dp),
                        shape = Studio10Theme.pillCorner,
                        colors = ButtonDefaults.buttonColors(containerColor = Studio10Theme.drawAccent)
                    ) {
                        Icon(Icons.Rounded.AddBox, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.studio10_new_cel), color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    }

                    AnimIconBtn(Icons.Rounded.ContentCopy, "Duplicar Cel") { editorState.duplicateCurrentCel() }
                    AnimIconBtn(Icons.Rounded.CleaningServices, "Limpiar Cel") { editorState.clearActiveLayer() }
                    AnimIconBtn(Icons.Rounded.DeleteOutline, "Borrar Cel", tint = Studio10Theme.dangerAccent) {
                        editorState.deleteCurrentCel()
                    }

                    // Height Toggle Chip
                    Surface(
                        modifier = Modifier
                            .clip(Studio10Theme.pillCorner)
                            .clickable { editorState.toggleTimelineHeight() }
                            .border(1.dp, Studio10Theme.border, Studio10Theme.pillCorner),
                        color = Studio10Theme.cardSurface
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Rounded.UnfoldMore, contentDescription = null, tint = Studio10Theme.animPlayhead, modifier = Modifier.size(13.dp))
                            Text(
                                text = when (heightMode) {
                                    TimelineHeightMode.COMPACT -> "Mini"
                                    TimelineHeightMode.MEDIUM -> "Estudio"
                                    TimelineHeightMode.EXPANDED -> "Max"
                                },
                                color = Studio10Theme.textPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Import Video / GIF
                    Surface(
                        modifier = Modifier
                            .clip(Studio10Theme.pillCorner)
                            .clickable { editorState.showImportAnimationMediaDialog = true },
                        color = Studio10Theme.warningAccent.copy(alpha = 0.2f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = Studio10Theme.warningAccent, modifier = Modifier.size(14.dp))
                            Text(stringResource(R.string.studio10_import_media), color = Studio10Theme.warningAccent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Export Movie / GIF
                    Surface(
                        modifier = Modifier
                            .clip(Studio10Theme.pillCorner)
                            .clickable { editorState.showAnimationExportDialog = true },
                        color = Studio10Theme.successAccent
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.Movie, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Text(stringResource(R.string.studio10_export_anim), color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // ============================================================
            // FILA INFERIOR: MATRIZ HORIZONTAL DE PISTAS Y CELS (MEDIUM/EXPANDED)
            // ============================================================
            if (heightMode != TimelineHeightMode.COMPACT) {
                HorizontalDivider(color = Studio10Theme.border)
                val matrixH = if (heightMode == TimelineHeightMode.EXPANDED) 142.dp else 78.dp

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(matrixH),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Left Pinned Tracks Column
                    Column(
                        modifier = Modifier
                            .width(146.dp)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(22.dp)
                                .clip(Studio10Theme.toolCorner)
                                .background(Studio10Theme.cardSurface)
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "PISTAS",
                                color = Studio10Theme.textSecondary,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp
                            )
                            Surface(
                                modifier = Modifier
                                    .clip(Studio10Theme.pillCorner)
                                    .clickable { editorState.addAnimationFolder() },
                                color = Studio10Theme.animAccent.copy(alpha = 0.2f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Nueva Pista", tint = Studio10Theme.animAccent, modifier = Modifier.size(12.dp))
                                    Text("Pista", color = Studio10Theme.animAccent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        doc.animationFolders.forEach { folder ->
                            val isActive = folder.id == doc.activeAnimationFolderId
                            Studio10TrackHeaderCard(
                                folder = folder,
                                isActive = isActive,
                                onSelect = { editorState.document = doc.copy(activeAnimationFolderId = folder.id) },
                                onToggleVis = { editorState.setAnimationFolderVisibility(folder.id, !folder.visible) },
                                onCycleOpacity = {
                                    val nextOp = when {
                                        folder.opacity > 0.8f -> 0.55f
                                        folder.opacity > 0.35f -> 0.25f
                                        else -> 1f
                                    }
                                    editorState.setAnimationFolderOpacity(folder.id, nextOp)
                                }
                            )
                        }
                    }

                    // Right Scrollable Frame Matrix
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        shape = Studio10Theme.cardCorner,
                        color = Studio10Theme.stageBg,
                        border = androidx.compose.foundation.BorderStroke(1.dp, Studio10Theme.border)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .horizontalScroll(scrollState)
                                .padding(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            // Frame Ruler
                            Row(
                                modifier = Modifier.height(22.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                for (f in 0 until totalFrames) {
                                    val isCurrent = f == currentFrame
                                    Box(
                                        modifier = Modifier
                                            .width(38.dp)
                                            .fillMaxHeight()
                                            .clip(Studio10Theme.toolCorner)
                                            .background(
                                                if (isCurrent) Studio10Theme.animAccent
                                                else if (f % 5 == 0) Studio10Theme.pillSurface
                                                else Studio10Theme.cardSurface
                                            )
                                            .clickable { editorState.scrubToAnimationFrame(f) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${f + 1}",
                                            color = if (isCurrent) Color.White else Studio10Theme.textSecondary,
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            // Track Cels Rows
                            doc.animationFolders.forEach { folder ->
                                Studio10CelRow(
                                    folder = folder,
                                    totalFrames = totalFrames,
                                    currentFrame = currentFrame,
                                    onScrub = { editorState.scrubToAnimationFrame(it) }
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
private fun AnimIconBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    tint: Color = Studio10Theme.textPrimary,
    onClick: () -> Unit
) {
    IconButton(onClick = onClick, modifier = Modifier.size(30.dp)) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun Studio10TrackHeaderCard(
    folder: AnimationTrackFolder,
    isActive: Boolean,
    onSelect: () -> Unit,
    onToggleVis: () -> Unit,
    onCycleOpacity: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(Studio10Theme.toolCorner)
            .clickable(onClick = onSelect)
            .border(
                width = 1.dp,
                color = if (isActive) Studio10Theme.animAccent else Studio10Theme.borderSubtle,
                shape = Studio10Theme.toolCorner
            ),
        color = if (isActive) Studio10Theme.animAccent.copy(alpha = 0.16f) else Studio10Theme.cardSurface
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(folder.colorTag)
            )
            Text(
                text = folder.name,
                color = if (isActive) Color.White else Studio10Theme.textPrimary,
                fontSize = 10.sp,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Surface(
                modifier = Modifier
                    .clip(Studio10Theme.pillCorner)
                    .clickable(onClick = onCycleOpacity),
                color = Studio10Theme.pillSurface
            ) {
                Text(
                    text = "${(folder.opacity * 100).toInt()}%",
                    color = Studio10Theme.textSecondary,
                    fontSize = 8.5.sp,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
            Icon(
                imageVector = if (folder.visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                contentDescription = "Visibilidad pista",
                tint = if (folder.visible) Studio10Theme.textPrimary else Studio10Theme.textMuted,
                modifier = Modifier
                    .size(14.dp)
                    .clickable(onClick = onToggleVis)
            )
        }
    }
}

@Composable
private fun Studio10CelRow(
    folder: AnimationTrackFolder,
    totalFrames: Int,
    currentFrame: Int,
    onScrub: (Int) -> Unit
) {
    Row(
        modifier = Modifier.height(38.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        for (f in 0 until totalFrames) {
            val cel = folder.cels.find { f >= it.frameIndex && f < (it.frameIndex + it.durationFrames) }
            val isStart = cel?.frameIndex == f
            val isPlayhead = f == currentFrame

            val bg = when {
                cel != null && isPlayhead -> Studio10Theme.animAccent
                cel != null -> folder.colorTag.copy(alpha = 0.28f)
                isPlayhead -> Studio10Theme.animPlayhead.copy(alpha = 0.14f)
                else -> Studio10Theme.cardSurface.copy(alpha = 0.65f)
            }

            Box(
                modifier = Modifier
                    .width(38.dp)
                    .fillMaxHeight()
                    .clip(Studio10Theme.toolCorner)
                    .background(bg)
                    .border(
                        width = if (isPlayhead) 1.5.dp else 0.5.dp,
                        color = if (isPlayhead) Studio10Theme.animPlayhead else Studio10Theme.borderSubtle,
                        shape = Studio10Theme.toolCorner
                    )
                    .clickable { onScrub(f) },
                contentAlignment = Alignment.Center
            ) {
                if (cel != null && isStart) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isPlayhead) Color.White else folder.colorTag)
                    )
                } else if (cel != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.55f)
                            .height(2.5.dp)
                            .clip(Studio10Theme.pillCorner)
                            .background(Color.White.copy(alpha = 0.5f))
                    )
                }
            }
        }
    }
}
