package com.example.ui.dialogs

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatAlignLeft
import androidx.compose.material.icons.filled.FormatAlignRight
import androidx.compose.material.icons.filled.Title
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.model.CustomTextAlign
import com.example.model.TextLayerItem
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkMuted
import com.example.ui.theme.ElegantDarkOnPrimary
import com.example.ui.theme.ElegantDarkPrimary
import com.example.ui.theme.ElegantDarkSurface
import com.example.ui.theme.ElegantDarkText

@Composable
fun TextLayerDialog(
    initialColor: Color,
    onDismiss: () -> Unit,
    onAddText: (TextLayerItem) -> Unit
) {
    var text by remember { mutableStateOf("Texto Artístico") }
    var fontSize by remember { mutableFloatStateOf(48f) }
    var align by remember { mutableStateOf(CustomTextAlign.CENTER) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = ElegantDarkSurface),
            modifier = Modifier
                .padding(8.dp)
                .border(1.dp, ElegantDarkBorder, RoundedCornerShape(24.dp))
                .testTag("text_layer_dialog")
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Title, contentDescription = null, tint = ElegantDarkPrimary)
                    Text("Añadir Capa de Texto", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = ElegantDarkText)
                }

                HorizontalDivider(color = ElegantDarkBorder)

                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Contenido de Texto", fontSize = 11.sp) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElegantDarkPrimary,
                        unfocusedBorderColor = ElegantDarkBorder,
                        focusedTextColor = ElegantDarkText,
                        unfocusedTextColor = ElegantDarkMuted
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("text_content_input")
                )

                Column {
                    Text("Tamaño de Fuente: ${fontSize.toInt()} px", color = ElegantDarkMuted, fontSize = 11.sp)
                    Slider(
                        value = fontSize,
                        onValueChange = { fontSize = it },
                        valueRange = 16f..120f,
                        colors = SliderDefaults.colors(thumbColor = ElegantDarkPrimary, activeTrackColor = ElegantDarkPrimary, inactiveTrackColor = ElegantDarkBorder),
                        modifier = Modifier.height(24.dp)
                    )
                }

                // Alignment Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Alineación:", color = ElegantDarkMuted, fontSize = 11.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(onClick = { align = CustomTextAlign.LEFT }) {
                            Icon(Icons.Default.FormatAlignLeft, contentDescription = "Izquierda", tint = if (align == CustomTextAlign.LEFT) ElegantDarkPrimary else ElegantDarkMuted)
                        }
                        IconButton(onClick = { align = CustomTextAlign.CENTER }) {
                            Icon(Icons.Default.FormatAlignCenter, contentDescription = "Centro", tint = if (align == CustomTextAlign.CENTER) ElegantDarkPrimary else ElegantDarkMuted)
                        }
                        IconButton(onClick = { align = CustomTextAlign.RIGHT }) {
                            Icon(Icons.Default.FormatAlignRight, contentDescription = "Derecha", tint = if (align == CustomTextAlign.RIGHT) ElegantDarkPrimary else ElegantDarkMuted)
                        }
                    }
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
                            if (text.isNotBlank()) {
                                onAddText(
                                    TextLayerItem(
                                        id = System.currentTimeMillis(),
                                        text = text,
                                        fontSize = fontSize,
                                        color = initialColor,
                                        alignment = align
                                    )
                                )
                                onDismiss()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ElegantDarkPrimary),
                        shape = CircleShape,
                        modifier = Modifier.testTag("confirm_add_text_btn")
                    ) {
                        Text("Insertar Texto", color = ElegantDarkOnPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
