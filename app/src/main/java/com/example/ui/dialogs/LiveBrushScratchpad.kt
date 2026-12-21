package com.example.ui.dialogs

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.PorterDuff
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.StrokeRenderer
import com.example.model.BrushEdgeMode
import com.example.model.BrushPreset
import com.example.model.BrushTipShape
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkMuted
import com.example.ui.theme.ElegantDarkPrimary
import com.example.ui.theme.ElegantDarkSurfaceContainer
import kotlin.math.roundToInt

/**
 * Ventana de vista previa (Scratchpad) conectada directamente a StrokeRenderer
 * para previsualizar en tiempo real los 4 estados (Dura, Regular, Suave, Difu), grano y bordes húmedos.
 */
@Composable
fun LiveBrushScratchpad(
    brushPreset: BrushPreset,
    modifier: Modifier = Modifier
) {
    val padWidth = 520
    val padHeight = 160

    val scratchBitmap = remember {
        Bitmap.createBitmap(padWidth, padHeight, Bitmap.Config.ARGB_8888)
    }
    val scratchCanvas = remember(scratchBitmap) {
        Canvas(scratchBitmap)
    }
    val renderer = remember { StrokeRenderer() }

    var triggerRedraw by remember { mutableIntStateOf(0) }
    var bgMode by remember { mutableIntStateOf(0) } // 0: White/Neutral, 1: Dark, 2: Checkerboard
    val scratchImage = remember(scratchBitmap, triggerRedraw) {
        if (!scratchBitmap.isRecycled) scratchBitmap.asImageBitmap() else null
    }

    fun clearPad() {
        renderer.cancel()
        scratchCanvas.drawColor(android.graphics.Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
        triggerRedraw++
    }

    DisposableEffect(Unit) {
        onDispose {
            renderer.cancel()
            if (!scratchBitmap.isRecycled) {
                scratchBitmap.recycle()
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(ElegantDarkSurfaceContainer, RoundedCornerShape(12.dp))
            .border(1.dp, ElegantDarkBorder, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "LIENZO DE PRUEBA EN VIVO · ${brushPreset.edgeMode.label.uppercase()}",
                color = ElegantDarkPrimary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = { bgMode = (bgMode + 1) % 3 },
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        Icons.Default.FormatColorFill,
                        contentDescription = "Cambiar Fondo",
                        tint = ElegantDarkMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }

                IconButton(
                    onClick = { clearPad() },
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        Icons.Default.CleaningServices,
                        contentDescription = "Limpiar Lienzo",
                        tint = ElegantDarkMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(
                    when (bgMode) {
                        0 -> Color(0xFFF3F3F5)
                        1 -> Color(0xFF16161A)
                        else -> Color(0xFFE0E0E0)
                    }
                )
                .border(1.dp, ElegantDarkBorder.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
        ) {
            if (bgMode == 2) {
                ComposeCanvas(modifier = Modifier.fillMaxSize()) {
                    val tileSize = 16.dp.toPx()
                    val cols = (size.width / tileSize).toInt() + 1
                    val rows = (size.height / tileSize).toInt() + 1
                    for (r in 0 until rows) {
                        for (c in 0 until cols) {
                            if ((r + c) % 2 == 0) {
                                drawRect(
                                    color = Color(0xFFCCCCCC),
                                    topLeft = Offset(c * tileSize, r * tileSize),
                                    size = androidx.compose.ui.geometry.Size(tileSize, tileSize)
                                )
                            }
                        }
                    }
                }
            }

            ComposeCanvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(brushPreset) {
                        detectDragGestures(
                            onDragStart = { startOffset ->
                                val sx = (startOffset.x / size.width.coerceAtLeast(1)) * padWidth
                                val sy = (startOffset.y / size.height.coerceAtLeast(1)) * padHeight
                                renderer.begin(
                                    layer = scratchBitmap,
                                    preset = brushPreset,
                                    pressureCurve = 1f,
                                    smoothing = brushPreset.smoothing
                                )
                                renderer.addPoint(sx, sy, 0.7f, 0f)
                                triggerRedraw++
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val sx = (change.position.x / size.width.coerceAtLeast(1)) * padWidth
                                val sy = (change.position.y / size.height.coerceAtLeast(1)) * padHeight
                                renderer.addPoint(sx, sy, 0.9f, 0f)
                                triggerRedraw++
                            },
                            onDragEnd = {
                                renderer.end()
                                triggerRedraw++
                            },
                            onDragCancel = {
                                renderer.cancel()
                                triggerRedraw++
                            }
                        )
                    }
            ) {
                val img = scratchImage
                if (img != null && triggerRedraw >= 0) {
                    val pixelSharp = brushPreset.tipShape == BrushTipShape.SQUARE &&
                        brushPreset.edgeMode == BrushEdgeMode.DURA
                    drawImage(
                        image = img,
                        dstSize = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1)),
                        filterQuality = if (pixelSharp) FilterQuality.None else FilterQuality.High
                    )
                }
                if (renderer.isActive) {
                    val nc = drawContext.canvas.nativeCanvas
                    nc.save()
                    nc.scale(size.width / padWidth.toFloat(), size.height / padHeight.toFloat())
                    renderer.drawPreview(nc)
                    nc.restore()
                }
            }
        }
    }
}
