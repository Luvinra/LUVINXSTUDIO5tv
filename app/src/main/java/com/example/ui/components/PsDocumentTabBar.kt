package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.state.EditorState
import com.example.ui.theme.PsTheme
import kotlin.math.roundToInt

/**
 * 2. Pestañas de documentos estilo Photoshop (32 dp):
 * Una pestaña por proyecto abierto, con nombre, botón cerrar e indicador de cambios sin guardar.
 * Botón "+" para nuevo lienzo y zoom % del documento.
 */
@Composable
fun PsDocumentTabBar(
    editorState: EditorState,
    modifier: Modifier = Modifier
) {
    val doc = editorState.document
    val docTitle = doc?.name ?: "Sin título-1.psd"
    val zoomPercent = (editorState.zoom * 100).roundToInt()
    val isDirty = editorState.canUndo

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(PsTheme.docTabBarHeight)
            .border(width = 1.dp, color = PsTheme.border),
        color = PsTheme.barBg
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Active Document Tab
                Surface(
                    modifier = Modifier
                        .fillMaxHeight()
                        .clip(PsTheme.shapeCornerSm)
                        .border(
                            width = 1.dp,
                            color = PsTheme.border,
                            shape = PsTheme.shapeCornerSm
                        )
                        .testTag("ps_doc_tab_active"),
                    color = PsTheme.panelBg
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Unsaved changes indicator dot (Asterisk/Circle)
                        if (isDirty) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(PsTheme.accent, CircleShape)
                            )
                        }

                        // Document Name & Zoom %
                        Text(
                            text = "$docTitle @ $zoomPercent% (RGB/8#)",
                            color = PsTheme.text,
                            fontSize = PsTheme.fontCompact,
                            fontWeight = FontWeight.Medium
                        )

                        // Close Tab Icon
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .clickable { editorState.showProjectsGallery = true }
                                .padding(2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cerrar documento",
                                tint = PsTheme.textSecondary,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }

                // New Canvas "+" Button
                IconButton(
                    onClick = { editorState.showNewCanvasDialog = true },
                    modifier = Modifier
                        .size(26.dp)
                        .testTag("ps_doc_tab_new")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Nuevo lienzo",
                        tint = PsTheme.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Quick Canvas Mode Info
            doc?.settings?.let { s ->
                Text(
                    text = "${s.width} × ${s.height} px | 300 ppp",
                    color = PsTheme.textSecondary,
                    fontSize = 10.sp
                )
            }
        }
    }
}
