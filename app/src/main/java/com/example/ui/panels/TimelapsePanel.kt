package com.example.ui.panels

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.TimelapseCaptureMode
import com.example.model.TimelapseExportDuration
import com.example.model.TimelapseResolution
import com.example.model.TimelapseSpeed
import com.example.model.WatermarkPosition
import com.example.state.EditorState
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkError
import com.example.ui.theme.ElegantDarkMuted
import com.example.ui.theme.ElegantDarkOnPrimary
import com.example.ui.theme.ElegantDarkPrimary
import com.example.ui.theme.ElegantDarkRecordBg
import com.example.ui.theme.ElegantDarkSurfaceContainer
import com.example.ui.theme.ElegantDarkText
import kotlinx.coroutines.launch

@Composable
fun TimelapsePanel(editorState: EditorState) {
    val timelapse = editorState.timelapseManager
    val config = timelapse.config
    val coroutineScope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    Icons.Default.Movie,
                    contentDescription = null,
                    tint = ElegantDarkPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Timelapse de Dibujo",
                    color = ElegantDarkText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            if (config.isRecording) {
                val badgeColor = if (config.isPaused) Color(0xFFE5A50A) else if (config.isEncoding) ElegantDarkPrimary else ElegantDarkRecordBg
                val badgeText = if (config.isPaused) "PAUSADO" else if (config.isEncoding) "EXPORTANDO" else "REC"
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(badgeColor)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(badgeText, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Live Status Banner
        Card(
            colors = CardDefaults.cardColors(
                containerColor = when {
                    config.isEncoding -> ElegantDarkPrimary.copy(alpha = 0.12f)
                    config.isPaused -> Color(0xFFE5A50A).copy(alpha = 0.12f)
                    config.isRecording -> ElegantDarkRecordBg.copy(alpha = 0.12f)
                    else -> ElegantDarkSurfaceContainer
                }
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.border(
                1.dp,
                when {
                    config.isEncoding -> ElegantDarkPrimary.copy(alpha = 0.35f)
                    config.isPaused -> Color(0xFFE5A50A).copy(alpha = 0.35f)
                    config.isRecording -> ElegantDarkRecordBg.copy(alpha = 0.35f)
                    else -> ElegantDarkBorder
                },
                RoundedCornerShape(16.dp)
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    config.isEncoding -> ElegantDarkPrimary
                                    config.isPaused -> Color(0xFFE5A50A)
                                    config.isRecording -> ElegantDarkRecordBg
                                    else -> ElegantDarkMuted
                                }
                            )
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                config.isEncoding -> "CODIFICANDO VIDEO MP4..."
                                config.isPaused -> "GRABACIÓN EN PAUSA"
                                config.isRecording -> "GRABANDO EN SEGUNDO PLANO..."
                                else -> "Listo para capturar proceso"
                            },
                            color = when {
                                config.isEncoding -> ElegantDarkPrimary
                                config.isPaused -> Color(0xFFE5A50A)
                                config.isRecording -> ElegantDarkRecordBg
                                else -> ElegantDarkText
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        )
                        Text(
                            text = "Fotogramas: ${config.recordedFrames} • Duración: ~${timelapse.getEstimatedDurationSeconds()}s @ ${config.fps}fps",
                            color = ElegantDarkMuted,
                            fontSize = 10.sp
                        )
                    }
                }

                // Progress Bar while encoding video
                AnimatedVisibility(visible = config.isEncoding) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        LinearProgressIndicator(
                            progress = { config.encodingProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = ElegantDarkPrimary,
                            trackColor = ElegantDarkBorder
                        )
                        Text(
                            text = "Procesando fotogramas: ${(config.encodingProgress * 100).toInt()}%",
                            color = ElegantDarkMuted,
                            fontSize = 9.sp
                        )
                    }
                }
            }
        }

        // Action Buttons
        if (!config.isRecording) {
            Button(
                onClick = {
                    timelapse.startRecording { editorState.compositeBitmap }
                    editorState.toastMessage = "🔴 Grabación de Timelapse iniciada en segundo plano"
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElegantDarkPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .testTag("start_timelapse_btn"),
                shape = CircleShape
            ) {
                Icon(
                    Icons.Default.FiberManualRecord,
                    contentDescription = null,
                    tint = ElegantDarkRecordBg,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("INICIAR GRABACIÓN TIMELAPSE", color = ElegantDarkOnPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Pause / Resume Button
                    Button(
                        onClick = { timelapse.togglePause() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (config.isPaused) Color(0xFF2E7D32) else Color(0xFFE65100)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp),
                        shape = CircleShape,
                        enabled = !config.isEncoding
                    ) {
                        Icon(
                            if (config.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            if (config.isPaused) "Reanudar" else "Pausar",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Stop & Export Button
                    Button(
                        onClick = {
                            timelapse.stopRecording { res ->
                                if (res.isSuccess) {
                                    editorState.toastMessage = "✅ Video Timelapse exportado con éxito"
                                    res.getOrNull()?.let { uri ->
                                        editorState.storageManager.shareExportedFile(uri, "video/mp4")
                                    }
                                } else {
                                    editorState.toastMessage = "Finalizado: ${res.exceptionOrNull()?.message ?: "OK"}"
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ElegantDarkError),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(38.dp)
                            .shadow(6.dp, CircleShape)
                            .testTag("stop_timelapse_btn"),
                        shape = CircleShape,
                        enabled = !config.isEncoding
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Detener y Exportar", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // Discard recording option
                Button(
                    onClick = {
                        timelapse.discardRecording()
                        editorState.toastMessage = "Grabación descartada"
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(32.dp),
                    shape = CircleShape,
                    enabled = !config.isEncoding
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = ElegantDarkMuted, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Descartar grabación actual", color = ElegantDarkMuted, fontSize = 10.sp)
                }
            }
        }

        // Export Result Card (if previously exported)
        config.lastExportedUri?.let { uriString ->
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1B281B)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color(0xFF4CAF50).copy(alpha = 0.4f), RoundedCornerShape(12.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF4CAF50), modifier = Modifier.size(18.dp))
                        Text("Video MP4 Listo", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            val uri = Uri.parse(uriString)
                            editorState.storageManager.shareExportedFile(uri, "video/mp4")
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                        shape = CircleShape,
                        modifier = Modifier.height(30.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Compartir", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        HorizontalDivider(color = ElegantDarkBorder)

        // 1. Capture Mode
        Text("Modo de Captura:", color = ElegantDarkMuted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            TimelapseCaptureMode.values().forEach { mode ->
                val isSelected = config.captureMode == mode
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .border(
                            1.dp,
                            if (isSelected) ElegantDarkPrimary.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.04f),
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { timelapse.updateCaptureMode(mode) },
                    color = if (isSelected) ElegantDarkBorder.copy(alpha = 0.3f) else Color.Transparent
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = { timelapse.updateCaptureMode(mode) },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = ElegantDarkPrimary,
                                unselectedColor = ElegantDarkMuted
                            )
                        )
                        Column {
                            Text(
                                mode.label,
                                color = if (isSelected) ElegantDarkText else ElegantDarkMuted,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                            Text(
                                mode.description,
                                color = ElegantDarkMuted.copy(alpha = 0.8f),
                                fontSize = 9.sp
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = ElegantDarkBorder)

        // 2. Interval / Speed Selector
        Text("Frecuencia de Captura (Intervalo):", color = ElegantDarkMuted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            TimelapseSpeed.values().forEach { speed ->
                val isSelected = config.speed == speed
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .border(
                            1.dp,
                            if (isSelected) ElegantDarkPrimary.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.04f),
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { timelapse.updateSpeed(speed) },
                    color = if (isSelected) ElegantDarkBorder.copy(alpha = 0.3f) else Color.Transparent
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = { timelapse.updateSpeed(speed) },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = ElegantDarkPrimary,
                                unselectedColor = ElegantDarkMuted
                            )
                        )
                        Text(
                            speed.label,
                            color = if (isSelected) ElegantDarkText else ElegantDarkMuted,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = ElegantDarkBorder)

        // 3. Resolution & Export Options
        Text("Resolución de Video MP4:", color = ElegantDarkMuted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            TimelapseResolution.values().forEach { res ->
                val isSelected = config.resolution == res
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .border(
                            1.dp,
                            if (isSelected) ElegantDarkPrimary.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.04f),
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { timelapse.updateResolution(res) },
                    color = if (isSelected) ElegantDarkBorder.copy(alpha = 0.3f) else Color.Transparent
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = { timelapse.updateResolution(res) },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = ElegantDarkPrimary,
                                unselectedColor = ElegantDarkMuted
                            )
                        )
                        Text(
                            res.label,
                            color = if (isSelected) ElegantDarkText else ElegantDarkMuted,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = ElegantDarkBorder)

        // 4. Target Duration Mode
        Text("Duración de Exportación (Escala de Tiempo):", color = ElegantDarkMuted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            TimelapseExportDuration.values().forEach { dur ->
                val isSelected = config.exportDurationMode == dur
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .border(
                            1.dp,
                            if (isSelected) ElegantDarkPrimary.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.04f),
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { timelapse.updateExportDuration(dur) },
                    color = if (isSelected) ElegantDarkBorder.copy(alpha = 0.3f) else Color.Transparent
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = { timelapse.updateExportDuration(dur) },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = ElegantDarkPrimary,
                                unselectedColor = ElegantDarkMuted
                            )
                        )
                        Text(
                            dur.label,
                            color = if (isSelected) ElegantDarkText else ElegantDarkMuted,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = ElegantDarkBorder)

        // 5. Watermark Config
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Marca de agua en Video", color = ElegantDarkText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Switch(
                checked = config.addWatermark,
                onCheckedChange = { timelapse.toggleWatermark(it) },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ElegantDarkOnPrimary,
                    checkedTrackColor = ElegantDarkPrimary,
                    uncheckedThumbColor = ElegantDarkMuted,
                    uncheckedTrackColor = ElegantDarkSurfaceContainer
                )
            )
        }

        if (config.addWatermark) {
            OutlinedTextField(
                value = config.watermarkText,
                onValueChange = { timelapse.updateWatermarkText(it) },
                label = { Text("Texto de Marca de Agua", fontSize = 10.sp) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElegantDarkPrimary,
                    unfocusedBorderColor = ElegantDarkBorder,
                    focusedTextColor = ElegantDarkText,
                    unfocusedTextColor = ElegantDarkText
                ),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Opacidad: ${(config.watermarkOpacity * 100).toInt()}%", color = ElegantDarkMuted, fontSize = 10.sp)
                Slider(
                    value = config.watermarkOpacity,
                    onValueChange = { timelapse.updateWatermarkOpacity(it) },
                    valueRange = 0.2f..1.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = ElegantDarkPrimary,
                        activeTrackColor = ElegantDarkPrimary
                    ),
                    modifier = Modifier.width(160.dp)
                )
            }

            Text("Posición del Sello:", color = ElegantDarkMuted, fontSize = 10.sp)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                WatermarkPosition.values().forEach { pos ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { timelapse.setWatermarkPosition(pos) }
                            .padding(vertical = 1.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = config.watermarkPosition == pos,
                            onClick = { timelapse.setWatermarkPosition(pos) },
                            colors = RadioButtonDefaults.colors(selectedColor = ElegantDarkPrimary)
                        )
                        Text(pos.label, color = ElegantDarkMuted, fontSize = 10.sp)
                    }
                }
            }
        }
    }
}
