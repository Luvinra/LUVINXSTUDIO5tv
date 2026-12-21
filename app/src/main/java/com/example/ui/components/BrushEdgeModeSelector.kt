package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.BrushEdgeMode

/**
 * Selector de los 4 estados de trazo del pincel:
 * - Dura (sólido, borde nítido)
 * - Regular (transición equilibrada)
 * - Suave (pictórico suave)
 * - Difu (difuminado ultra suave tipo aerógrafo)
 */
@Composable
fun BrushEdgeModeSelector(
    selectedMode: BrushEdgeMode,
    onSelectMode: (BrushEdgeMode) -> Unit,
    accentColor: Color,
    containerColor: Color,
    borderColor: Color,
    textColor: Color,
    mutedTextColor: Color,
    modifier: Modifier = Modifier,
    showLabel: Boolean = true,
    compact: Boolean = false
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (showLabel) {
            Text(
                text = stringResource(R.string.brush_edge_state),
                color = mutedTextColor,
                fontSize = if (compact) 10.sp else 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(if (compact) 6.dp else 8.dp))
                .background(containerColor)
                .border(1.dp, borderColor, RoundedCornerShape(if (compact) 6.dp else 8.dp))
                .padding(2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            BrushEdgeMode.entries.forEach { mode ->
                val isSelected = selectedMode == mode
                val label = when (mode) {
                    BrushEdgeMode.DURA -> stringResource(R.string.brush_edge_dura)
                    BrushEdgeMode.REGULAR -> stringResource(R.string.brush_edge_regular)
                    BrushEdgeMode.SUAVE -> stringResource(R.string.brush_edge_suave)
                    BrushEdgeMode.DIFU -> stringResource(R.string.brush_edge_difu)
                }
                Surface(
                    modifier = Modifier
                        .heightIn(min = if (compact) 26.dp else 30.dp)
                        .clip(RoundedCornerShape(if (compact) 4.dp else 6.dp))
                        .semantics {
                            contentDescription = "${mode.label}: ${mode.description}"
                        }
                        .clickable(role = Role.RadioButton) { onSelectMode(mode) }
                        .testTag("brush_edge_${mode.name}"),
                    color = if (isSelected) accentColor else Color.Transparent,
                    shape = RoundedCornerShape(if (compact) 4.dp else 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(
                            horizontal = if (compact) 7.dp else 10.dp,
                            vertical = if (compact) 4.dp else 5.dp
                        ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            color = if (isSelected) Color.White else mutedTextColor,
                            fontSize = if (compact) 10.sp else 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
