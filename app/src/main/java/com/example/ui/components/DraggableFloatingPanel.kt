package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.PanelConfig
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkMuted
import com.example.ui.theme.ElegantDarkSurface
import com.example.ui.theme.ElegantDarkSurfaceContainer
import com.example.ui.theme.ElegantDarkText
import kotlin.math.roundToInt

@Composable
fun DraggableFloatingPanel(
    config: PanelConfig,
    onDismiss: () -> Unit,
    onPositionChange: (Offset) -> Unit,
    content: @Composable () -> Unit
) {
    if (!config.isVisible) return

    var currentOffset by remember(config.floatingOffset) { mutableStateOf(config.floatingOffset) }

    Surface(
        modifier = Modifier
            .offset { IntOffset(currentOffset.x.roundToInt(), currentOffset.y.roundToInt()) }
            .width(config.width)
            .then(if (config.height != Dp.Unspecified) Modifier.height(config.height) else Modifier)
            .shadow(16.dp, RoundedCornerShape(18.dp))
            .border(1.dp, ElegantDarkBorder, RoundedCornerShape(18.dp))
            .testTag("floating_panel_${config.id}"),
        shape = RoundedCornerShape(18.dp),
        color = ElegantDarkSurface
    ) {
        Column {
            // Drag Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ElegantDarkBorder.copy(alpha = 0.35f))
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            currentOffset += dragAmount
                            onPositionChange(currentOffset)
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = config.name.uppercase(),
                    color = ElegantDarkText.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(24.dp).testTag("close_panel_${config.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cerrar panel",
                        tint = ElegantDarkMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            HorizontalDivider(color = ElegantDarkBorder, thickness = 1.dp)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
            ) {
                content()
            }
        }
    }
}

@Composable
fun DockedSidePanel(
    config: PanelConfig,
    onClose: () -> Unit,
    content: @Composable () -> Unit
) {
    if (!config.isVisible) return

    Surface(
        modifier = Modifier
            .width(config.width)
            .fillMaxHeight()
            .border(1.dp, ElegantDarkBorder),
        color = ElegantDarkSurface
    ) {
        Column(modifier = Modifier.fillMaxHeight()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ElegantDarkBorder.copy(alpha = 0.3f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = config.name.uppercase(),
                    color = ElegantDarkText.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(22.dp).testTag("docked_close_${config.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cerrar",
                        tint = ElegantDarkMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            HorizontalDivider(color = ElegantDarkBorder)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(8.dp)
            ) {
                content()
            }
        }
    }
}
