package com.example.ui.dialogs

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.export.PdfEpubExporter.PdfPageSize
import com.example.model.ExportFormat
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkMuted
import com.example.ui.theme.ElegantDarkOnPrimary
import com.example.ui.theme.ElegantDarkPrimary
import com.example.ui.theme.ElegantDarkSurface
import com.example.ui.theme.ElegantDarkSurfaceContainer
import com.example.ui.theme.ElegantDarkText

@Composable
fun ExportDialog(
    onDismiss: () -> Unit,
    onExport: (format: ExportFormat, quality: Int, pdfSize: PdfPageSize, isMangaRtl: Boolean) -> Unit
) {
    var selectedFormat by remember { mutableStateOf(ExportFormat.PNG) }
    var quality by remember { mutableFloatStateOf(95f) }
    var pdfPageSize by remember { mutableStateOf(PdfPageSize.CANVAS_MATCH) }
    var isMangaRtl by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = ElegantDarkSurface),
            modifier = Modifier
                .padding(6.dp)
                .fillMaxWidth()
                .border(1.dp, ElegantDarkBorder, RoundedCornerShape(24.dp))
                .testTag("export_dialog")
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.FileDownload, contentDescription = null, tint = ElegantDarkPrimary)
                    Text("Exportar Obra & Proyecto", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = ElegantDarkText)
                }

                HorizontalDivider(color = ElegantDarkBorder)

                Text("Formato de Salida Profesional:", color = ElegantDarkMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        ExportFormatItem(ExportFormat.PNG, "PNG Imagen", "Sin pérdida con canal alfa transparente", Icons.Default.Image),
                        ExportFormatItem(ExportFormat.PSD, "Adobe Photoshop (.PSD)", "Multicapa completo: Capas, modos de fusión y opacidad", Icons.Default.Layers),
                        ExportFormatItem(ExportFormat.PDF, "Documento PDF / Fanzine", "Listo para imprenta, cómic o libro de ilustraciones", Icons.Default.PictureAsPdf),
                        ExportFormatItem(ExportFormat.EPUB, "Libro EPUB / Manga", "Lectura digital con soporte Manga RTL (Japón)", Icons.Default.Book),
                        ExportFormatItem(ExportFormat.JPG, "JPG Imagen", "Compresión estándar para web y redes", Icons.Default.Image),
                        ExportFormatItem(ExportFormat.WEBP, "WebP Alta Eficiencia", "Máxima compresión ligera moderna", Icons.Default.AutoAwesome)
                    ).forEach { item ->
                        val isSelected = selectedFormat == item.format
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .border(
                                    1.dp,
                                    if (isSelected) ElegantDarkPrimary else ElegantDarkBorder.copy(alpha = 0.4f),
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable { selectedFormat = item.format }
                                .testTag("export_format_${item.format.name}"),
                            color = if (isSelected) ElegantDarkPrimary.copy(alpha = 0.15f) else ElegantDarkSurfaceContainer
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { selectedFormat = item.format },
                                    colors = RadioButtonDefaults.colors(selectedColor = ElegantDarkPrimary)
                                )
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = if (isSelected) ElegantDarkPrimary else ElegantDarkMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        item.format.label,
                                        color = if (isSelected) ElegantDarkText else ElegantDarkMuted,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        item.description,
                                        color = ElegantDarkMuted.copy(alpha = 0.7f),
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                }

                // Format specific options
                when (selectedFormat) {
                    ExportFormat.JPG, ExportFormat.WEBP -> {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Calidad de Compresión:", color = ElegantDarkMuted, fontSize = 11.sp)
                                Text("${quality.toInt()}%", color = ElegantDarkPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Slider(
                                value = quality,
                                onValueChange = { quality = it },
                                valueRange = 50f..100f,
                                colors = SliderDefaults.colors(
                                    thumbColor = ElegantDarkPrimary,
                                    activeTrackColor = ElegantDarkPrimary,
                                    inactiveTrackColor = ElegantDarkBorder
                                ),
                                modifier = Modifier.height(24.dp).testTag("export_quality_slider")
                            )
                        }
                    }

                    ExportFormat.PSD -> {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ElegantDarkPrimary.copy(alpha = 0.1f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, ElegantDarkPrimary.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        ) {
                            Text(
                                text = "✓ El archivo .PSD incluirá todas las capas visibles y ocultas con sus respectivos modos de fusión (Multiplicar, Trama, Superponer, etc.), opacidades individuales, máscaras y nombres originales listos para abrir en Photoshop o Clip Studio Paint.",
                                color = ElegantDarkText,
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    ExportFormat.PDF -> {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Formato de Página Impresión:", color = ElegantDarkMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            PdfPageSize.values().forEach { size ->
                                val isChosen = pdfPageSize == size
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { pdfPageSize = size }
                                ) {
                                    RadioButton(
                                        selected = isChosen,
                                        onClick = { pdfPageSize = size },
                                        colors = RadioButtonDefaults.colors(selectedColor = ElegantDarkPrimary)
                                    )
                                    Text(size.label, color = if (isChosen) ElegantDarkText else ElegantDarkMuted, fontSize = 11.sp)
                                }
                            }
                        }
                    }

                    ExportFormat.EPUB -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isMangaRtl = !isMangaRtl }
                        ) {
                            Checkbox(
                                checked = isMangaRtl,
                                onCheckedChange = { isMangaRtl = it },
                                colors = CheckboxDefaults.colors(checkedColor = ElegantDarkPrimary)
                            )
                            Column {
                                Text("Lectura Derecha a Izquierda (Manga RTL)", color = ElegantDarkText, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                Text("Paginación tradicional para cómic y manga japonés", color = ElegantDarkMuted, fontSize = 9.sp)
                            }
                        }
                    }
                    else -> {}
                }

                HorizontalDivider(color = ElegantDarkBorder)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = CircleShape
                    ) {
                        Text("Cancelar", color = ElegantDarkMuted, fontSize = 12.sp)
                    }

                    Button(
                        onClick = {
                            onExport(selectedFormat, quality.toInt(), pdfPageSize, isMangaRtl)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ElegantDarkPrimary),
                        shape = CircleShape,
                        modifier = Modifier.testTag("confirm_export_btn")
                    ) {
                        Text("Exportar y Compartir", color = ElegantDarkOnPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private data class ExportFormatItem(
    val format: ExportFormat,
    val title: String,
    val description: String,
    val icon: ImageVector
)
