package com.example.ui.dialogs

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.brushengine.dynamics.CurveTransferFunction
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkMuted
import com.example.ui.theme.ElegantDarkPrimary
import com.example.ui.theme.ElegantDarkSurfaceContainer
import com.example.ui.theme.ElegantDarkText
import kotlin.math.hypot

data class CurveControlPoint(
    var x: Float,
    var y: Float
)

/**
 * 6.2: Editor gráfico de curvas visuales interactivo estilo Clip Studio / Photoshop / Krita.
 * Permite agregar, mover y eliminar puntos de control limitados entre 0.0 y 1.0,
 * con interpolación suave en tiempo real y presets rápidos.
 */
@Composable
fun VisualCurveEditor(
    currentCurve: CurveTransferFunction,
    onCurveChanged: (CurveTransferFunction) -> Unit,
    modifier: Modifier = Modifier
) {
    val points = remember {
        mutableStateListOf(
            CurveControlPoint(0.0f, 0.0f),
            CurveControlPoint(currentCurve.x1, currentCurve.y1),
            CurveControlPoint(currentCurve.x2, currentCurve.y2),
            CurveControlPoint(1.0f, 1.0f)
        )
    }

    var selectedPointIndex by remember { mutableIntStateOf(1) }

    fun notifyCurveUpdated() {
        if (points.size >= 4) {
            val p1 = points[1]
            val p2 = points[2]
            onCurveChanged(CurveTransferFunction(p1.x, p1.y, p2.x, p2.y))
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(ElegantDarkSurfaceContainer, RoundedCornerShape(12.dp))
            .border(1.dp, ElegantDarkBorder, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "CURVA DE RESPUESTA DINÁMICA",
                color = ElegantDarkPrimary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                // Reset to linear
                IconButton(
                    onClick = {
                        points.clear()
                        points.addAll(
                            listOf(
                                CurveControlPoint(0.0f, 0.0f),
                                CurveControlPoint(0.25f, 0.25f),
                                CurveControlPoint(0.75f, 0.75f),
                                CurveControlPoint(1.0f, 1.0f)
                            )
                        )
                        selectedPointIndex = 1
                        notifyCurveUpdated()
                    },
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Restaurar", tint = ElegantDarkMuted, modifier = Modifier.size(16.dp))
                }
            }
        }

        // Curve Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF141417))
                .border(1.dp, ElegantDarkBorder.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures { tapOffset ->
                            val normX = (tapOffset.x / size.width).coerceIn(0f, 1f)
                            val normY = 1f - (tapOffset.y / size.height).coerceIn(0f, 1f)

                            // Buscar punto cercano
                            var closestIdx = -1
                            var closestDist = Float.MAX_VALUE

                            points.forEachIndexed { idx, pt ->
                                val ptPxX = pt.x * size.width
                                val ptPxY = (1f - pt.y) * size.height
                                val dist = hypot((tapOffset.x - ptPxX).toDouble(), (tapOffset.y - ptPxY).toDouble()).toFloat()
                                if (dist < 40f && dist < closestDist) {
                                    closestDist = dist
                                    closestIdx = idx
                                }
                            }

                            if (closestIdx != -1) {
                                selectedPointIndex = closestIdx
                            } else if (points.size < 6) {
                                // Insertar nuevo punto
                                val newPt = CurveControlPoint(normX, normY)
                                points.add(points.size - 1, newPt)
                                selectedPointIndex = points.size - 2
                                notifyCurveUpdated()
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            if (selectedPointIndex in 1 until points.size - 1) {
                                val pt = points[selectedPointIndex]
                                val dx = dragAmount.x / size.width
                                val dy = -dragAmount.y / size.height

                                pt.x = (pt.x + dx).coerceIn(0.01f, 0.99f)
                                pt.y = (pt.y + dy).coerceIn(0.0f, 1.0f)
                                notifyCurveUpdated()
                            }
                        }
                    }
            ) {
                val w = size.width
                val h = size.height

                // Draw Grid (4x4)
                for (i in 1..3) {
                    val gx = w * (i / 4f)
                    val gy = h * (i / 4f)
                    drawLine(
                        color = Color.White.copy(alpha = 0.08f),
                        start = Offset(gx, 0f),
                        end = Offset(gx, h),
                        strokeWidth = 1f
                    )
                    drawLine(
                        color = Color.White.copy(alpha = 0.08f),
                        start = Offset(0f, gy),
                        end = Offset(w, gy),
                        strokeWidth = 1f
                    )
                }

                // Draw 45-degree diagonal reference
                drawLine(
                    color = Color.White.copy(alpha = 0.12f),
                    start = Offset(0f, h),
                    end = Offset(w, 0f),
                    strokeWidth = 1f
                )

                // Draw Cubic Bézier / Spline Curve
                val path = Path()
                path.moveTo(0f, h)

                val samples = 60
                for (s in 1..samples) {
                    val t = s / samples.toFloat()
                    val curveVal = if (points.size >= 4) {
                        val p1 = points[1]
                        val p2 = points[2]
                        CurveTransferFunction(p1.x, p1.y, p2.x, p2.y).evaluate(t)
                    } else t

                    val px = t * w
                    val py = (1f - curveVal) * h
                    path.lineTo(px, py)
                }

                drawPath(
                    path = path,
                    color = ElegantDarkPrimary,
                    style = Stroke(width = 3.5f)
                )

                // Draw Control Points & Handles
                for (i in points.indices) {
                    val pt = points[i]
                    val px = pt.x * w
                    val py = (1f - pt.y) * h
                    val isSelected = i == selectedPointIndex
                    val isLocked = (i == 0 || i == points.size - 1)

                    if (isSelected) {
                        drawCircle(
                            color = ElegantDarkPrimary.copy(alpha = 0.35f),
                            radius = 12f,
                            center = Offset(px, py)
                        )
                    }

                    drawCircle(
                        color = if (isSelected) ElegantDarkPrimary else if (isLocked) Color.LightGray else Color.White,
                        radius = if (isSelected) 6f else 4.5f,
                        center = Offset(px, py)
                    )

                    drawCircle(
                        color = Color.Black,
                        radius = if (isSelected) 3f else 2f,
                        center = Offset(px, py)
                    )
                }
            }
        }

        // Quick Preset Curves Row
        Text("PRESETS DE CURVA:", color = ElegantDarkMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        val curvePresets = listOf(
            "Lineal" to CurveTransferFunction.LINEAR,
            "Suave" to CurveTransferFunction.SOFT_PRESSURE,
            "Fuerte" to CurveTransferFunction.HARD_PRESSURE,
            "Curva S" to CurveTransferFunction.EASE_IN_OUT,
            "Ease-In" to CurveTransferFunction.EASE_IN,
            "Ease-Out" to CurveTransferFunction.EASE_OUT
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            items(curvePresets) { (label, presetCurve) ->
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color.White.copy(alpha = 0.05f),
                    modifier = Modifier.border(1.dp, ElegantDarkBorder.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                ) {
                    Text(
                        text = label,
                        color = ElegantDarkText,
                        fontSize = 10.sp,
                        modifier = Modifier
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                            .pointerInput(Unit) {
                                detectTapGestures {
                                    points[1] = CurveControlPoint(presetCurve.x1, presetCurve.y1)
                                    points[2] = CurveControlPoint(presetCurve.x2, presetCurve.y2)
                                    onCurveChanged(presetCurve)
                                }
                            }
                    )
                }
            }
        }
    }
}
