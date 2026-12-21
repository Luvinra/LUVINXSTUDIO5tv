package com.example.ui.animation

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.animation.AnimationExportFormat
import com.example.animation.AnimationExportSettings
import com.example.state.EditorState

/**
 * 🎬 Professional Animation Export Dialog
 * Supports MP4, GIF, WebP, and PNG Sequence ZIP with advanced quality, resolution, and FPS controls.
 */
@Composable
fun AnimationExportDialog(
    editorState: EditorState,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val doc = editorState.document ?: return

    var selectedFormat by remember { mutableStateOf(AnimationExportFormat.MP4) }
    var selectedFps by remember { mutableIntStateOf(doc.animationSettings.fps) }
    var resolutionScale by remember { mutableFloatStateOf(1.0f) }
    var quality by remember { mutableFloatStateOf(90f) }

    var isExporting by remember { mutableStateOf(false) }
    var exportProgress by remember { mutableFloatStateOf(0f) }
    var progressStatus by remember { mutableStateOf("") }
    var exportedUri by remember { mutableStateOf<Uri?>(null) }

    Dialog(onDismissRequest = { if (!isExporting) onDismiss() }) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF181C26),
            tonalElevation = 8.dp,
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2E384D)),
            modifier = Modifier.fillMaxWidth().padding(8.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Movie,
                        contentDescription = null,
                        tint = Color(0xFF00E676),
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Exportar Animación",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${doc.name} • ${doc.animationSettings.totalFrames} frames",
                            color = Color(0xFF94A3B8),
                            fontSize = 12.sp
                        )
                    }
                }

                Divider(color = Color(0xFF2E384D))

                if (exportedUri != null) {
                    // Export Complete Screen
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xFF1B5E20),
                            modifier = Modifier.size(56.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = Color(0xFF69F0AE),
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }

                        Text(
                            text = "¡Animación Exportada con Éxito!",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Guardado en tu Galería / Descargas",
                            color = Color(0xFF94A3B8),
                            fontSize = 13.sp
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onDismiss,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Cerrar", color = Color(0xFFCBD5E1))
                            }

                            Button(
                                onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = selectedFormat.mimeType
                                        putExtra(Intent.EXTRA_STREAM, exportedUri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Compartir Animación"))
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E676)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Compartir", color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else if (isExporting) {
                    // Progress Screen
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        LinearProgressIndicator(
                            progress = { exportProgress },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                            color = Color(0xFF00E676),
                            trackColor = Color(0xFF1E293B)
                        )
                        Text(
                            text = progressStatus,
                            color = Color(0xFFCBD5E1),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "${(exportProgress * 100).toInt()}%",
                            color = Color(0xFF00E676),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    // Export Configuration Form

                    // 1. FORMAT SELECTOR
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Formato de Salida", color = Color(0xFFCBD5E1), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            AnimationExportFormat.values().forEach { fmt ->
                                val isSel = selectedFormat == fmt
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { selectedFormat = fmt },
                                    color = if (isSel) Color(0xFF0D47A1) else Color(0xFF1E293B),
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        if (isSel) Color(0xFF448AFF) else Color(0xFF334155)
                                    ),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = fmt.extension.uppercase(),
                                            color = if (isSel) Color.White else Color(0xFF94A3B8),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 2. FPS SELECTOR
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Velocidad de Fotogramas (FPS)", color = Color(0xFFCBD5E1), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            listOf(12, 15, 24, 30).forEach { fps ->
                                val isSel = selectedFps == fps
                                FilterChip(
                                    selected = isSel,
                                    onClick = { selectedFps = fps },
                                    label = { Text("$fps FPS", fontSize = 12.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color(0xFF2979FF),
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                        }
                    }

                    // 3. RESOLUTION SCALE
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val calcW = (doc.settings.width * resolutionScale).toInt()
                        val calcH = (doc.settings.height * resolutionScale).toInt()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Resolución", color = Color(0xFFCBD5E1), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text("${calcW}x${calcH} px", color = Color(0xFF00E5FF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            listOf(
                                1.0f to "100% (Original)",
                                0.75f to "75%",
                                0.5f to "50%"
                            ).forEach { (scale, label) ->
                                val isSel = resolutionScale == scale
                                FilterChip(
                                    selected = isSel,
                                    onClick = { resolutionScale = scale },
                                    label = { Text(label, fontSize = 11.sp) }
                                )
                            }
                        }
                    }

                    // 4. ACTION BUTTONS
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text("Cancelar", color = Color(0xFF94A3B8))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                isExporting = true
                                exportProgress = 0f
                                progressStatus = "Iniciando renderizado..."
                                val settings = AnimationExportSettings(
                                    format = selectedFormat,
                                    resolutionScale = resolutionScale,
                                    customFps = selectedFps,
                                    qualityPercent = quality.toInt()
                                )
                                editorState.exportAnimationProject(
                                    settings = settings,
                                    onProgress = { p, status ->
                                        exportProgress = p
                                        progressStatus = status
                                    },
                                    onComplete = { uri ->
                                        isExporting = false
                                        exportedUri = uri
                                    }
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E676))
                        ) {
                            Text("Comenzar Exportación", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
