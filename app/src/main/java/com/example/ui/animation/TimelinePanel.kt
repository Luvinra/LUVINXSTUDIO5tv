package com.example.ui.animation

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AnimationTrackFolder
import com.example.model.TimelineHeightMode
import com.example.state.EditorState

/**
 * 🎬 Professional Adjustable Animation Timeline Panel
 * Designed for mobile and studio tablet workspaces (Clip Studio Paint & Toon Boom style).
 * Supports:
 * - Adjustable Height Modes: COMPACT (48dp), MEDIUM (108dp), EXPANDED (168dp)
 * - Frame-by-frame synchronized playback
 * - Cel management (Add, Duplicate, Delete, Clear)
 * - Onion skinning toggle and color feedback
 * - Scrollable multi-track matrix with active playhead indicator
 */
@Composable
fun TimelinePanel(
    editorState: EditorState,
    modifier: Modifier = Modifier
) {
    val doc = editorState.document ?: return
    if (doc.projectType != com.example.model.ProjectType.ANIMATION) return

    val animSettings = doc.animationSettings
    val currentFrame = doc.currentFrameIndex
    val totalFrames = animSettings.totalFrames
    val isPlaying = editorState.animationEngine.isPlaying
    val onionSkin = animSettings.onionSkin
    val heightMode = editorState.timelineHeightMode

    val horizontalScrollState = rememberScrollState()

    // Auto-scroll timeline to current playhead during playback
    LaunchedEffect(currentFrame) {
        if (isPlaying && totalFrames > 0) {
            val targetScroll = (currentFrame * 38 - 120).coerceAtLeast(0)
            horizontalScrollState.scrollTo(targetScroll)
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize()
            .testTag("animation_timeline_panel"),
        color = Color(0xFF11141D),
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF1E2536))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            // -------------------------------------------------------------
            // TOP MINI RESIZE HANDLE & QUICK TOGGLE STRIP
            // -------------------------------------------------------------
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clickable { editorState.toggleTimelineHeight() }
                    .testTag("timeline_resize_handle"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0xFF334155))
                )
            }

            // -------------------------------------------------------------
            // MODE 1: COMPACT SLIM STRIP (~44-48dp)
            // -------------------------------------------------------------
            if (heightMode == TimelineHeightMode.COMPACT) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Left Transport Controls
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = { editorState.goToFirstAnimationFrame() },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                Icons.Default.SkipPrevious,
                                contentDescription = "Inicio",
                                tint = Color(0xFF90CAF9),
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        IconButton(
                            onClick = { editorState.stepAnimationBackward() },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                Icons.Default.NavigateBefore,
                                contentDescription = "Anterior",
                                tint = Color(0xFFE0E0E0),
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        FilledIconButton(
                            onClick = { editorState.togglePlayAnimation() },
                            modifier = Modifier.size(30.dp).testTag("timeline_play_pause_button"),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = if (isPlaying) Color(0xFFFF5252) else Color(0xFF2979FF)
                            )
                        ) {
                            Icon(
                                if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "Pausar" else "Reproducir",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        IconButton(
                            onClick = { editorState.stepAnimationForward() },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                Icons.Default.NavigateNext,
                                contentDescription = "Siguiente",
                                tint = Color(0xFFE0E0E0),
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = { editorState.goToLastAnimationFrame() },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                Icons.Default.SkipNext,
                                contentDescription = "Fin",
                                tint = Color(0xFF90CAF9),
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(4.dp))

                        // Frame Badge
                        Surface(
                            color = Color(0xFF1E2536),
                            shape = RoundedCornerShape(4.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF334155))
                        ) {
                            Text(
                                text = "${currentFrame + 1}/${totalFrames}",
                                color = Color(0xFF00E5FF),
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    // Middle Quick Frame Scrubber Strip
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp)
                            .horizontalScroll(horizontalScrollState)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            for (f in 0 until totalFrames) {
                                val isCurrent = f == currentFrame
                                Box(
                                    modifier = Modifier
                                        .size(width = 24.dp, height = 24.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(
                                            if (isCurrent) Color(0xFF2979FF)
                                            else if (f % 5 == 0) Color(0xFF1E293B)
                                            else Color(0xFF0F172A)
                                        )
                                        .border(
                                            width = if (isCurrent) 1.dp else 0.5.dp,
                                            color = if (isCurrent) Color(0xFF00E5FF) else Color(0xFF232A3B),
                                            shape = RoundedCornerShape(3.dp)
                                        )
                                        .clickable { editorState.scrubToAnimationFrame(f) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${f + 1}",
                                        color = if (isCurrent) Color.White else Color(0xFF94A3B8),
                                        fontSize = 9.sp,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }

                    // Right Quick Tools
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        // Import Media (GIF, WebP, Video)
                        IconButton(
                            onClick = { editorState.showImportAnimationMediaDialog = true },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                Icons.Default.CloudDownload,
                                contentDescription = "Importar GIF/Video",
                                tint = Color(0xFFFFB74D),
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        // Quick Onion Skin Toggle
                        IconButton(
                            onClick = { editorState.setOnionSkinEnabled(!onionSkin.enabled) },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                Icons.Default.Layers,
                                contentDescription = "Papel Cebolla",
                                tint = if (onionSkin.enabled) Color(0xFF448AFF) else Color(0xFF64748B),
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        // Add Cel Quick Button
                        IconButton(
                            onClick = { editorState.addBlankCelToCurrentFrame() },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                Icons.Default.AddBox,
                                contentDescription = "Nuevo Cel",
                                tint = Color(0xFF00E5FF),
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        // Height Mode Toggle Button
                        HeightToggleChip(
                            currentMode = heightMode,
                            onClick = { editorState.toggleTimelineHeight() }
                        )

                        // Export Movie
                        IconButton(
                            onClick = { editorState.showAnimationExportDialog = true },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                Icons.Default.Movie,
                                contentDescription = "Exportar",
                                tint = Color(0xFF00E676),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            } else {
                // -------------------------------------------------------------
                // MODE 2 & 3: MEDIUM (~108dp) & EXPANDED (~168dp)
                // -------------------------------------------------------------

                // Top Bar with Controls
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // LEFT: Transport Controls & Frame Counter
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = { editorState.goToFirstAnimationFrame() },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                Icons.Default.SkipPrevious,
                                contentDescription = "Primer Fotograma",
                                tint = Color(0xFF90CAF9),
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        IconButton(
                            onClick = { editorState.stepAnimationBackward() },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                Icons.Default.NavigateBefore,
                                contentDescription = "Fotograma Anterior",
                                tint = Color(0xFFE0E0E0),
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        FilledIconButton(
                            onClick = { editorState.togglePlayAnimation() },
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("timeline_play_pause_button"),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = if (isPlaying) Color(0xFFFF5252) else Color(0xFF2979FF)
                            )
                        ) {
                            Icon(
                                if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "Pausar" else "Reproducir",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = { editorState.stepAnimationForward() },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                Icons.Default.NavigateNext,
                                contentDescription = "Fotograma Siguiente",
                                tint = Color(0xFFE0E0E0),
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = { editorState.goToLastAnimationFrame() },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                Icons.Default.SkipNext,
                                contentDescription = "Último Fotograma",
                                tint = Color(0xFF90CAF9),
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(4.dp))

                        // Frame Counter Badge
                        Surface(
                            color = Color(0xFF1E2536),
                            shape = RoundedCornerShape(4.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF334155))
                        ) {
                            Text(
                                text = "F ${String.format("%02d", currentFrame + 1)} / ${String.format("%02d", totalFrames)}",
                                color = Color(0xFF00E5FF),
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    // CENTER: FPS Speed Options (12, 15, 24)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "FPS:",
                            color = Color(0xFF94A3B8),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )

                        listOf(12, 15, 24).forEach { fps ->
                            val isSelected = animSettings.fps == fps
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(3.dp))
                                    .clickable { editorState.setAnimationFps(fps) },
                                color = if (isSelected) Color(0xFF2979FF) else Color(0xFF1E293B),
                                shape = RoundedCornerShape(3.dp)
                            ) {
                                Text(
                                    text = "$fps",
                                    color = if (isSelected) Color.White else Color(0xFF94A3B8),
                                    fontSize = 10.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    // RIGHT: Onion Skin, Cel Actions, Height Mode & Export
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        // 🧅 Onion Skin Toggle
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable { editorState.setOnionSkinEnabled(!onionSkin.enabled) }
                                .testTag("timeline_onion_skin_toggle"),
                            color = if (onionSkin.enabled) Color(0xFF0D47A1) else Color(0xFF1E293B),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (onionSkin.enabled) Color(0xFF448AFF) else Color(0xFF334155)
                            ),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (onionSkin.enabled) Color(0xFFFF3366) else Color.Gray)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "Cebolla",
                                    color = if (onionSkin.enabled) Color.White else Color(0xFF94A3B8),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        // Onion Skin Config Dialog Button
                        IconButton(
                            onClick = { editorState.showOnionSkinDialog = true },
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                Icons.Default.Tune,
                                contentDescription = "Ajustes Cebolla",
                                tint = Color(0xFF94A3B8),
                                modifier = Modifier.size(15.dp)
                            )
                        }

                        VerticalDivider(
                            modifier = Modifier.height(14.dp),
                            color = Color(0xFF334155)
                        )

                        // Cel Management Quick Buttons
                        Button(
                            onClick = { editorState.addBlankCelToCurrentFrame() },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 1.dp),
                            modifier = Modifier.height(26.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF2979FF),
                                contentColor = Color.White
                            )
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("Cel", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }

                        IconButton(
                            onClick = { editorState.duplicateCurrentCel() },
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                Icons.Default.ContentCopy,
                                contentDescription = "Duplicar Cel",
                                tint = Color(0xFF90CAF9),
                                modifier = Modifier.size(15.dp)
                            )
                        }

                        IconButton(
                            onClick = { editorState.clearActiveLayer() },
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                Icons.Default.CleaningServices,
                                contentDescription = "Limpiar Cel",
                                tint = Color(0xFFFFB74D),
                                modifier = Modifier.size(15.dp)
                            )
                        }

                        IconButton(
                            onClick = { editorState.deleteCurrentCel() },
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = "Borrar Cel",
                                tint = Color(0xFFFF5252),
                                modifier = Modifier.size(15.dp)
                            )
                        }

                        // Height Mode Toggle Button
                        HeightToggleChip(
                            currentMode = heightMode,
                            onClick = { editorState.toggleTimelineHeight() }
                        )

                        // Import Media (Video / GIF / WebP)
                        Button(
                            onClick = { editorState.showImportAnimationMediaDialog = true },
                            contentPadding = PaddingValues(horizontal = 7.dp, vertical = 1.dp),
                            modifier = Modifier.height(26.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFE65100),
                                contentColor = Color.White
                            )
                        ) {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Importar", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }

                        // Export Video/GIF
                        Button(
                            onClick = { editorState.showAnimationExportDialog = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 1.dp),
                            modifier = Modifier.height(26.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF00C853),
                                contentColor = Color.White
                            )
                        ) {
                            Icon(Icons.Default.Movie, contentDescription = null, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Exportar", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                HorizontalDivider(color = Color(0xFF1E2536), thickness = 1.dp)

                // -------------------------------------------------------------
                // TIMELINE TRACKS & CELS MATRIX
                // -------------------------------------------------------------
                val matrixHeight = if (heightMode == TimelineHeightMode.EXPANDED) 120.dp else 60.dp
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(matrixHeight)
                        .padding(top = 2.dp)
                ) {
                    // LEFT COLUMN: Track Headers
                    Column(
                        modifier = Modifier
                            .width(135.dp)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        // Header label with Add Track and Import buttons
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(18.dp)
                                .background(Color(0xFF0F172A), RoundedCornerShape(3.dp))
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "PISTAS",
                                color = Color(0xFF64748B),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            )

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { editorState.showImportAnimationMediaDialog = true },
                                    modifier = Modifier.size(16.dp)
                                ) {
                                    Icon(
                                        Icons.Default.CloudDownload,
                                        contentDescription = "Importar GIF/Video",
                                        tint = Color(0xFFFFB74D),
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(2.dp))
                                IconButton(
                                    onClick = { editorState.addAnimationFolder() },
                                    modifier = Modifier.size(16.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Add,
                                        contentDescription = "Nueva Pista",
                                        tint = Color(0xFF2979FF),
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }

                        // List of animation folders
                        doc.animationFolders.forEach { folder ->
                            val isActive = folder.id == doc.activeAnimationFolderId
                            CompactTrackHeader(
                                folder = folder,
                                isActive = isActive,
                                isExpanded = heightMode == TimelineHeightMode.EXPANDED,
                                onSelect = {
                                    editorState.document = doc.copy(activeAnimationFolderId = folder.id)
                                },
                                onToggleVisibility = {
                                    editorState.setAnimationFolderVisibility(folder.id, !folder.visible)
                                },
                                onOpacityChange = { newOpacity ->
                                    editorState.setAnimationFolderOpacity(folder.id, newOpacity)
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    // RIGHT COLUMN: Frame Ruler & Cel Strips (Horizontally scrollable)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(Color(0xFF0A0D14), RoundedCornerShape(4.dp))
                            .border(1.dp, Color(0xFF1E2536), RoundedCornerShape(4.dp))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .horizontalScroll(horizontalScrollState)
                                .padding(2.dp)
                        ) {
                            // 1. Frame Numbers Ruler
                            FrameRuler(
                                totalFrames = totalFrames,
                                currentFrame = currentFrame,
                                onScrub = { frame ->
                                    editorState.scrubToAnimationFrame(frame)
                                }
                            )

                            Spacer(modifier = Modifier.height(2.dp))

                            // 2. Cels Rows per Animation Folder
                            doc.animationFolders.forEach { folder ->
                                val isActive = folder.id == doc.activeAnimationFolderId
                                CelTrackRow(
                                    folder = folder,
                                    totalFrames = totalFrames,
                                    currentFrame = currentFrame,
                                    isActiveFolder = isActive,
                                    onSelectCel = { frame ->
                                        editorState.scrubToAnimationFrame(frame)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Height Mode Toggle Chip (Compact | Normal | Max)
 */
@Composable
private fun HeightToggleChip(
    currentMode: TimelineHeightMode,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .clickable { onClick() }
            .testTag("timeline_height_toggle_chip"),
        color = Color(0xFF1E293B),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF334155)),
        shape = RoundedCornerShape(4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 3.dp)
        ) {
            Icon(
                Icons.Default.UnfoldMore,
                contentDescription = "Ajustar Altura",
                tint = Color(0xFF00E5FF),
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = when (currentMode) {
                    TimelineHeightMode.COMPACT -> "Mini"
                    TimelineHeightMode.MEDIUM -> "Normal"
                    TimelineHeightMode.EXPANDED -> "Max"
                },
                color = Color(0xFF00E5FF),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/**
 * Compact Track Header for Left Column
 */
@Composable
private fun CompactTrackHeader(
    folder: AnimationTrackFolder,
    isActive: Boolean,
    isExpanded: Boolean,
    onSelect: () -> Unit,
    onToggleVisibility: () -> Unit,
    onOpacityChange: (Float) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (isExpanded) 44.dp else 36.dp)
            .clip(RoundedCornerShape(3.dp))
            .clickable { onSelect() },
        color = if (isActive) Color(0xFF1E293B) else Color(0xFF0E131F),
        border = androidx.compose.foundation.BorderStroke(
            width = if (isActive) 1.dp else 0.5.dp,
            color = if (isActive) Color(0xFF2979FF) else Color(0xFF1E2536)
        ),
        shape = RoundedCornerShape(3.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(folder.colorTag)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = folder.name,
                        color = if (isActive) Color.White else Color(0xFF94A3B8),
                        fontSize = 10.sp,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Quick Opacity Cycling for Tracing ("Calcar")
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .clickable {
                                val nextOpacity = when {
                                    folder.opacity > 0.8f -> 0.6f
                                    folder.opacity > 0.45f -> 0.3f
                                    folder.opacity > 0.15f -> 1.0f
                                    else -> 1.0f
                                }
                                onOpacityChange(nextOpacity)
                            },
                        color = if (folder.opacity < 0.95f) Color(0xFF1E3A8A) else Color(0xFF1E293B),
                        shape = RoundedCornerShape(3.dp)
                    ) {
                        Text(
                            text = "${(folder.opacity * 100).toInt()}%",
                            color = if (folder.opacity < 0.95f) Color(0xFF93C5FD) else Color(0xFF64748B),
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(2.dp))

                    IconButton(
                        onClick = onToggleVisibility,
                        modifier = Modifier.size(20.dp)
                    ) {
                        Icon(
                            if (folder.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                            contentDescription = "Visibilidad",
                            tint = if (folder.visible) Color(0xFF94A3B8) else Color(0xFF475569),
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }

            if (isExpanded) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${(folder.opacity * 100).toInt()}%",
                        color = Color(0xFF64748B),
                        fontSize = 8.sp,
                        modifier = Modifier.width(24.dp)
                    )
                    Slider(
                        value = folder.opacity,
                        onValueChange = onOpacityChange,
                        modifier = Modifier
                            .weight(1f)
                            .height(12.dp),
                        colors = SliderDefaults.colors(
                            thumbColor = Color(0xFF2979FF),
                            activeTrackColor = Color(0xFF2979FF)
                        )
                    )
                }
            }
        }
    }
}

/**
 * Synchronized Frame Numbers Ruler
 */
@Composable
private fun FrameRuler(
    totalFrames: Int,
    currentFrame: Int,
    onScrub: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(18.dp)
            .background(Color(0xFF0F172A), RoundedCornerShape(3.dp)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (f in 0 until totalFrames) {
            val isCurrent = f == currentFrame
            Box(
                modifier = Modifier
                    .width(36.dp)
                    .fillMaxHeight()
                    .background(
                        if (isCurrent) Color(0xFF2979FF)
                        else if (f % 5 == 0) Color(0xFF1E293B)
                        else Color.Transparent
                    )
                    .clickable { onScrub(f) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${f + 1}",
                    color = if (isCurrent) Color.White else if (f % 5 == 0) Color(0xFF94A3B8) else Color(0xFF475569),
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = if (isCurrent || f % 5 == 0) FontWeight.Bold else FontWeight.Normal
                )
            }
        }
    }
}

/**
 * A horizontal row of animation cel blocks belonging to a specific track folder.
 */
@Composable
private fun CelTrackRow(
    folder: AnimationTrackFolder,
    totalFrames: Int,
    currentFrame: Int,
    isActiveFolder: Boolean,
    onSelectCel: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp)
            .padding(vertical = 1.dp)
            .background(Color(0xFF0B111E), RoundedCornerShape(3.dp)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (f in 0 until totalFrames) {
            val cel = folder.cels.find { f >= it.frameIndex && f < (it.frameIndex + it.durationFrames) }
            val isCelStart = cel?.frameIndex == f
            val isCurrentPlayhead = f == currentFrame

            val celBgColor = when {
                cel != null && isCurrentPlayhead -> Color(0xFF2979FF)
                cel != null -> folder.colorTag.copy(alpha = 0.35f)
                isCurrentPlayhead -> Color(0xFF1E3A8A).copy(alpha = 0.5f)
                else -> Color.Transparent
            }

            Box(
                modifier = Modifier
                    .width(36.dp)
                    .fillMaxHeight()
                    .padding(horizontal = 1.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(celBgColor)
                    .border(
                        width = if (isCurrentPlayhead) 1.5.dp else 0.5.dp,
                        color = if (isCurrentPlayhead) Color(0xFF00E5FF) else Color(0xFF1E293B),
                        shape = RoundedCornerShape(3.dp)
                    )
                    .clickable { onSelectCel(f) },
                contentAlignment = Alignment.Center
            ) {
                if (cel != null && isCelStart) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(folder.colorTag)
                        )
                        Text(
                            text = cel.name.takeLast(3),
                            color = Color.White,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else if (cel != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.6f)
                            .height(2.dp)
                            .background(Color.White.copy(alpha = 0.4f))
                    )
                }
            }
        }
    }
}
