package com.example.ui.panels

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChangeHistory
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.East
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ShapeType
import com.example.state.EditorState
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkMuted
import com.example.ui.theme.ElegantDarkPrimary
import com.example.ui.theme.ElegantDarkSurfaceContainer
import com.example.ui.theme.ElegantDarkText

@Composable
fun ShapesPanel(editorState: EditorState) {
    val currentShape = editorState.selectedShape

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Formas Vectoriales", color = ElegantDarkText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        HorizontalDivider(color = ElegantDarkBorder)

        ShapeSelectionItem(
            label = "Línea Recta",
            icon = Icons.Default.ShowChart,
            isSelected = currentShape == ShapeType.LINE,
            onClick = { editorState.selectShape(ShapeType.LINE) }
        )

        ShapeSelectionItem(
            label = "Rectángulo",
            icon = Icons.Default.CropSquare,
            isSelected = currentShape == ShapeType.RECTANGLE,
            onClick = { editorState.selectShape(ShapeType.RECTANGLE) }
        )

        ShapeSelectionItem(
            label = "Círculo",
            icon = Icons.Default.RadioButtonUnchecked,
            isSelected = currentShape == ShapeType.CIRCLE,
            onClick = { editorState.selectShape(ShapeType.CIRCLE) }
        )

        ShapeSelectionItem(
            label = "Estrella",
            icon = Icons.Default.Star,
            isSelected = currentShape == ShapeType.STAR,
            onClick = { editorState.selectShape(ShapeType.STAR) }
        )

        ShapeSelectionItem(
            label = "Flecha",
            icon = Icons.Default.East,
            isSelected = currentShape == ShapeType.ARROW,
            onClick = { editorState.selectShape(ShapeType.ARROW) }
        )
    }
}

@Composable
fun ShapeSelectionItem(
    label: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .border(
                1.dp,
                if (isSelected) ElegantDarkPrimary else ElegantDarkBorder.copy(alpha = 0.4f),
                RoundedCornerShape(10.dp)
            )
            .clickable { onClick() }
            .testTag("shape_item_${label}"),
        color = if (isSelected) ElegantDarkPrimary.copy(alpha = 0.18f) else ElegantDarkSurfaceContainer
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isSelected) ElegantDarkPrimary else ElegantDarkMuted,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                color = if (isSelected) ElegantDarkText else ElegantDarkMuted,
                fontSize = 12.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}
