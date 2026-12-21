package com.example.ui.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkMuted
import com.example.ui.theme.ElegantDarkPrimary
import com.example.ui.theme.ElegantDarkSurfaceContainer
import com.example.ui.theme.ElegantDarkText

@Composable
fun HistoryPanel(editorState: EditorState) {
    val undoCount = editorState.undoCount
    val redoCount = editorState.redoCount

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Historial de Acciones", color = ElegantDarkText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text("$undoCount estados", color = ElegantDarkMuted, fontSize = 11.sp)
        }

        HorizontalDivider(color = ElegantDarkBorder, modifier = Modifier.padding(vertical = 6.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Initial Creation Step
            item {
                HistoryItemRow(
                    index = 0,
                    title = "Creación de Lienzo",
                    isActive = undoCount == 0,
                    onClick = {
                        while (editorState.canUndo) {
                            editorState.undo()
                        }
                    }
                )
            }

            items(undoCount) { idx ->
                HistoryItemRow(
                    index = idx + 1,
                    title = "Acción / Trazo #${idx + 1}",
                    isActive = idx == undoCount - 1,
                    onClick = {
                        val stepsToUndo = undoCount - 1 - idx
                        for (i in 0 until stepsToUndo) {
                            editorState.undo()
                        }
                    }
                )
            }

            if (redoCount > 0) {
                items(redoCount) { rIdx ->
                    HistoryItemRow(
                        index = undoCount + rIdx + 1,
                        title = "Paso Rehacer #${rIdx + 1}",
                        isActive = false,
                        isRedo = true,
                        onClick = {
                            for (i in 0..rIdx) {
                                editorState.redo()
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun HistoryItemRow(
    index: Int,
    title: String,
    isActive: Boolean,
    isRedo: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .border(
                1.dp,
                if (isActive) ElegantDarkPrimary.copy(alpha = 0.5f) else ElegantDarkBorder.copy(alpha = 0.3f),
                RoundedCornerShape(8.dp)
            )
            .clickable { onClick() }
            .testTag("history_item_$index"),
        color = if (isActive) ElegantDarkPrimary.copy(alpha = 0.15f) else if (isRedo) Color.Transparent else ElegantDarkSurfaceContainer.copy(alpha = 0.5f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Default.History,
                contentDescription = null,
                tint = if (isActive) ElegantDarkPrimary else if (isRedo) ElegantDarkMuted.copy(alpha = 0.4f) else ElegantDarkMuted,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = title,
                color = if (isActive) ElegantDarkText else if (isRedo) ElegantDarkMuted.copy(alpha = 0.4f) else ElegantDarkMuted,
                fontSize = 11.sp,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}
