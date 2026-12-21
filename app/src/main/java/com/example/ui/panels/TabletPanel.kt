package com.example.ui.panels

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.TabletButtonAction
import com.example.state.EditorState
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkMuted
import com.example.ui.theme.ElegantDarkOnPrimary
import com.example.ui.theme.ElegantDarkPrimary
import com.example.ui.theme.ElegantDarkSurface
import com.example.ui.theme.ElegantDarkSurfaceContainer
import com.example.ui.theme.ElegantDarkText
import kotlin.math.pow

@Composable
fun TabletPanel(editorState: EditorState) {
    var pressureGamma by remember { mutableFloatStateOf(1.0f) }
    var enablePressure by remember { mutableStateOf(true) }
    var enableTilt by remember { mutableStateOf(true) }

    var penBtn1 by remember { mutableStateOf(TabletButtonAction.UNDO) }
    var penBtn2 by remember { mutableStateOf(TabletButtonAction.ERASER) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Configuración de Stylus y Tableta", color = ElegantDarkText, fontSize = 13.sp, fontWeight = FontWeight.Bold)

        // Pen Switches
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Sensibilidad a la Presión", color = ElegantDarkMuted, fontSize = 11.sp)
            Switch(
                checked = enablePressure,
                onCheckedChange = { enablePressure = it },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ElegantDarkOnPrimary,
                    checkedTrackColor = ElegantDarkPrimary,
                    uncheckedThumbColor = ElegantDarkMuted,
                    uncheckedTrackColor = ElegantDarkSurfaceContainer
                )
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Inclinación (Tilt)", color = ElegantDarkMuted, fontSize = 11.sp)
            Switch(
                checked = enableTilt,
                onCheckedChange = { enableTilt = it },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ElegantDarkOnPrimary,
                    checkedTrackColor = ElegantDarkPrimary,
                    uncheckedThumbColor = ElegantDarkMuted,
                    uncheckedTrackColor = ElegantDarkSurfaceContainer
                )
            )
        }

        HorizontalDivider(color = ElegantDarkBorder)

        // Pressure Curve Visualizer
        Text("Curva de Respuesta de Presión", color = ElegantDarkMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f)
                .clip(RoundedCornerShape(8.dp))
                .background(ElegantDarkSurfaceContainer)
                .border(1.dp, ElegantDarkBorder, RoundedCornerShape(8.dp))
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                val path = Path()
                val steps = 40
                for (i in 0..steps) {
                    val normX = i.toFloat() / steps
                    val normY = normX.pow(pressureGamma)
                    val px = normX * size.width
                    val py = (1f - normY) * size.height
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                drawPath(path, color = ElegantDarkPrimary, style = Stroke(width = 3f))
                drawLine(ElegantDarkBorder, Offset(0f, size.height), Offset(size.width, 0f), strokeWidth = 1f)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Suave", color = ElegantDarkMuted, fontSize = 10.sp)
            Text("Gamma: ${String.format("%.2f", pressureGamma)}", color = ElegantDarkPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text("Fuerte", color = ElegantDarkMuted, fontSize = 10.sp)
        }

        Slider(
            value = pressureGamma,
            onValueChange = { pressureGamma = it },
            valueRange = 0.3f..3.0f,
            colors = SliderDefaults.colors(thumbColor = ElegantDarkPrimary, activeTrackColor = ElegantDarkPrimary, inactiveTrackColor = ElegantDarkBorder),
            modifier = Modifier.height(20.dp).testTag("pressure_gamma_slider")
        )

        HorizontalDivider(color = ElegantDarkBorder)

        // Button Mapping
        Text("Botones Laterales del Stylus", color = ElegantDarkMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)

        TabletButtonSelector(label = "Botón Principal (Inferior):", currentAction = penBtn1) { penBtn1 = it }
        TabletButtonSelector(label = "Botón Secundario (Superior):", currentAction = penBtn2) { penBtn2 = it }
    }
}

@Composable
fun TabletButtonSelector(
    label: String,
    currentAction: TabletButtonAction,
    onActionSelected: (TabletButtonAction) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(label, color = ElegantDarkMuted, fontSize = 10.sp)
        Spacer(Modifier.height(2.dp))
        Box {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .border(1.dp, ElegantDarkBorder, RoundedCornerShape(6.dp))
                    .clickable { expanded = true },
                color = ElegantDarkSurfaceContainer
            ) {
                Text(
                    text = currentAction.label,
                    color = ElegantDarkText,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                TabletButtonAction.values().forEach { action ->
                    DropdownMenuItem(
                        text = { Text(action.label, fontSize = 11.sp) },
                        onClick = {
                            onActionSelected(action)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}
