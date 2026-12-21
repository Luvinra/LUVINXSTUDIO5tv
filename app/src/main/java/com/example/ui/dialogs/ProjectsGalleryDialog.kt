package com.example.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.model.ProjectType
import com.example.model.RecentProject
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProjectsGalleryDialog(
    projects: List<RecentProject>,
    onDismiss: () -> Unit,
    onOpenProject: (RecentProject) -> Unit,
    onNewProject: (() -> Unit)? = null
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = ElegantDarkSurface),
            modifier = Modifier
                .padding(8.dp)
                .fillMaxWidth(0.95f)
                .border(1.dp, ElegantDarkBorder, RoundedCornerShape(24.dp))
                .testTag("projects_gallery_dialog")
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, tint = ElegantDarkPrimary)
                        Text("Galería de Proyectos", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = ElegantDarkText)
                    }

                    if (onNewProject != null) {
                        Button(
                            onClick = {
                                onDismiss()
                                onNewProject()
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = ElegantDarkPrimary),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Nuevo Proyecto", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                HorizontalDivider(color = ElegantDarkBorder)

                if (projects.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No hay proyectos guardados aún.", color = ElegantDarkMuted, fontSize = 12.sp)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(projects) { project ->
                            val isAnim = project.projectType == ProjectType.ANIMATION
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(
                                        1.dp,
                                        if (isAnim) Color(0xFF00E676).copy(alpha = 0.4f) else ElegantDarkBorder.copy(alpha = 0.5f),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable {
                                        onOpenProject(project)
                                        onDismiss()
                                    }
                                    .testTag("project_item_${project.id}"),
                                color = ElegantDarkSurfaceContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                if (isAnim) Color(0xFF00E676).copy(alpha = 0.2f)
                                                else ElegantDarkPrimary.copy(alpha = 0.2f)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isAnim) Icons.Default.Movie else Icons.Default.Image,
                                            contentDescription = null,
                                            tint = if (isAnim) Color(0xFF00E676) else ElegantDarkPrimary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(project.name, color = ElegantDarkText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                            if (isAnim) {
                                                Surface(
                                                    color = Color(0xFF00E676).copy(alpha = 0.15f),
                                                    shape = RoundedCornerShape(4.dp)
                                                ) {
                                                    Text(
                                                        text = "ANIMACIÓN ${project.fps} FPS",
                                                        color = Color(0xFF00E676),
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        val dateStr = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(project.lastModified))
                                        val descStr = if (isAnim) "${project.width}x${project.height}px • ${project.totalFrames} frames • $dateStr" else "${project.width}x${project.height}px • $dateStr"
                                        Text(descStr, color = ElegantDarkMuted, fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = ElegantDarkBorder)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = CircleShape
                    ) {
                        Text("Cerrar", color = ElegantDarkMuted, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
