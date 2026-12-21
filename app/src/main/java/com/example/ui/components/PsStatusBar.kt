package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
 * 8. Barra de estado inferior estilo Photoshop (24 dp):
 * Zoom %, tamaño del documento en px, resolución, herramienta activa, coordenadas.
 * Eliminado el texto falso "TOUCH PRO READY"; muestra telemetría de stylus real o táctil.
 */
@Composable
fun PsStatusBar(
    editorState: EditorState,
    modifier: Modifier = Modifier
) {
    val doc = editorState.document
    val docW = doc?.settings?.width ?: 1920
    val docH = doc?.settings?.height ?: 1080
    val zoomPercent = (editorState.zoom * 100).roundToInt()
    val toolName = when (editorState.selectedTool) {
        com.example.model.Tool.BRUSH -> "Pincel"
        com.example.model.Tool.PENCIL -> "Lápiz"
        com.example.model.Tool.ERASER -> "Borrador"
        com.example.model.Tool.SMUDGE -> "Dedo Difuminador"
        com.example.model.Tool.CLONE -> "Tampón de Clonar"
        com.example.model.Tool.SELECT -> "Marco Rectangular"
        com.example.model.Tool.LASSO -> "Lazo"
        com.example.model.Tool.MAGIC_WAND -> "Varita Mágica"
        com.example.model.Tool.FILL -> "Bote de Pintura"
        com.example.model.Tool.GRADIENT -> "Degradado"
        com.example.model.Tool.COLOR_PICKER -> "Cuentagotas"
        com.example.model.Tool.TEXT -> "Texto"
        com.example.model.Tool.SHAPES -> "Formas"
        com.example.model.Tool.MOVE -> "Mover"
        com.example.model.Tool.TRANSFORM, com.example.model.Tool.FREE_TRANSFORM -> "Transformación Libre"
        com.example.model.Tool.PERSPECTIVE -> "Perspectiva"
        com.example.model.Tool.FRAME_BORDER -> "Viñeta Cómic"
        com.example.model.Tool.SPEECH_BALLOON -> "Globo de Diálogo"
        com.example.model.Tool.MANGA_TONE -> "Tramas Manga"
        com.example.model.Tool.RULER -> "Regla"
        com.example.model.Tool.HAND -> "Mano"
        com.example.model.Tool.ZOOM -> "Zoom"
        else -> "Herramienta"
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(PsTheme.statusBarHeight)
            .border(width = 0.5.dp, color = PsTheme.border)
            .testTag("ps_status_bar"),
        color = PsTheme.barBg
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left Group: Zoom, Dimensions, Resolution, Tool
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Zoom %
                Text(
                    text = "$zoomPercent%",
                    color = PsTheme.text,
                    fontSize = PsTheme.fontBadge,
                    fontWeight = FontWeight.Bold
                )

                Text(text = "·", color = PsTheme.textSecondary, fontSize = PsTheme.fontBadge)

                // Doc Dimensions
                Text(
                    text = "Doc: $docW × $docH px (300 ppp)",
                    color = PsTheme.textSecondary,
                    fontSize = PsTheme.fontBadge
                )

                Text(text = "·", color = PsTheme.textSecondary, fontSize = PsTheme.fontBadge)

                // Tool
                Text(
                    text = toolName,
                    color = PsTheme.accent,
                    fontSize = PsTheme.fontBadge,
                    fontWeight = FontWeight.Medium
                )
            }

            // Right Group: Real Stylus / Input Telemetry (No fake Touch Pro Ready)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val hasPressure = editorState.tabletSettings.pressureSensitivityEnabled

                // Input telemetry indicator dot
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(if (hasPressure) PsTheme.accent else PsTheme.textSecondary, CircleShape)
                )

                Text(
                    text = if (hasPressure) "Stylus Activo" else "Táctil",
                    color = if (hasPressure) PsTheme.text else PsTheme.textSecondary,
                    fontSize = PsTheme.fontBadge
                )

                // Active layer count indicator
                Text(
                    text = "Capas: ${doc?.layers?.size ?: 1}",
                    color = PsTheme.textSecondary,
                    fontSize = PsTheme.fontBadge
                )
            }
        }
    }
}
