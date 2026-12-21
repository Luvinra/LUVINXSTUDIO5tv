package com.example.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.model.DocumentSettings
import com.example.model.ProjectType
import com.example.model.RecentProject
import com.example.state.EditorState
import com.example.ui.dialogs.NewCanvasDialog
import com.example.ui.dialogs.SettingsDialog
import com.example.ui.theme.ElegantDarkBg
import com.example.ui.theme.ElegantDarkBorder
import com.example.ui.theme.ElegantDarkError
import com.example.ui.theme.ElegantDarkMuted
import com.example.ui.theme.ElegantDarkOnPrimary
import com.example.ui.theme.ElegantDarkPrimary
import com.example.ui.theme.ElegantDarkSecondary
import com.example.ui.theme.ElegantDarkSurface
import com.example.ui.theme.ElegantDarkSurfaceContainer
import com.example.ui.theme.ElegantDarkText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 🎨 Procreate-style Minimalist Studio Gallery
 * Clean, distraction-free aesthetic with floating artwork cards, batch selection,
 * quick canvas creation presets, and deep obsidian/titanium color palette.
 */
@Composable
fun GalleryScreen(editorState: EditorState) {
    var showNewCanvasDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var projectToRename by remember { mutableStateOf<RecentProject?>(null) }
    var projectToDelete by remember { mutableStateOf<RecentProject?>(null) }
    var renameInputText by remember { mutableStateOf("") }
    var isSelectMode by remember { mutableStateOf(false) }
    val selectedProjects = remember { mutableStateListOf<Long>() }
    var currentFilter by remember { mutableStateOf("ALL") } // "ALL", "ART", "ANIM"

    val snackbarHostState = remember { SnackbarHostState() }
    val theme = editorState.appTheme

    val fileImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            editorState.importBrushFile(uri)
        }
    }

    LaunchedEffect(editorState.toastMessage) {
        editorState.toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            editorState.toastMessage = null
        }
    }

    val filteredProjects = remember(editorState.projectsList, currentFilter) {
        when (currentFilter) {
            "ART" -> editorState.projectsList.filter { it.projectType != ProjectType.ANIMATION }
            "ANIM" -> editorState.projectsList.filter { it.projectType == ProjectType.ANIMATION }
            else -> editorState.projectsList
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = theme.galleryBg,
        topBar = {
            ProcreateGalleryTopBar(
                projectCount = editorState.projectsList.size,
                isSelectMode = isSelectMode,
                selectedCount = selectedProjects.size,
                theme = theme,
                onToggleSelectMode = {
                    isSelectMode = !isSelectMode
                    if (!isSelectMode) selectedProjects.clear()
                },
                onSelectAll = {
                    selectedProjects.clear()
                    selectedProjects.addAll(filteredProjects.map { it.id })
                },
                onDeleteSelected = {
                    val toDelete = editorState.projectsList.filter { it.id in selectedProjects }
                    toDelete.forEach { editorState.deleteProject(it) }
                    selectedProjects.clear()
                    isSelectMode = false
                },
                onDuplicateSelected = {
                    val toDup = editorState.projectsList.filter { it.id in selectedProjects }
                    toDup.forEach { editorState.duplicateProject(it) }
                    selectedProjects.clear()
                    isSelectMode = false
                },
                onNewCanvasClick = { showNewCanvasDialog = true },
                onImportClick = { fileImportLauncher.launch("*/*") },
                onSettingsClick = { showSettingsDialog = true }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Secondary Filter bar (Minimal pill tabs)
            if (editorState.projectsList.isNotEmpty()) {
                GalleryFilterPills(
                    currentFilter = currentFilter,
                    totalCount = editorState.projectsList.size,
                    artCount = editorState.projectsList.count { it.projectType != ProjectType.ANIMATION },
                    animCount = editorState.projectsList.count { it.projectType == ProjectType.ANIMATION },
                    theme = theme,
                    onFilterChange = { currentFilter = it }
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when {
                    editorState.isLoadingProjects -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(
                                color = theme.primary,
                                modifier = Modifier.size(32.dp),
                                strokeWidth = 2.5.dp
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Cargando galería...",
                                color = theme.muted,
                                fontSize = 12.sp,
                                letterSpacing = 0.5.sp
                            )
                        }
                    }

                    filteredProjects.isEmpty() && editorState.projectsList.isEmpty() -> {
                        ProcreateEmptyState(
                            theme = theme,
                            onNewCanvasClick = { showNewCanvasDialog = true },
                            onQuickPreset = { settings, name ->
                                editorState.createNewDocument(settings, name)
                            }
                        )
                    }

                    filteredProjects.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No hay proyectos en esta categoría",
                                color = theme.muted,
                                fontSize = 13.sp
                            )
                        }
                    }

                    else -> {
                        ProcreateProjectGrid(
                            projects = filteredProjects,
                            isSelectMode = isSelectMode,
                            selectedProjects = selectedProjects,
                            theme = theme,
                            onOpenProject = { project ->
                                if (isSelectMode) {
                                    if (project.id in selectedProjects) {
                                        selectedProjects.remove(project.id)
                                    } else {
                                        selectedProjects.add(project.id)
                                    }
                                } else {
                                    editorState.openProject(project)
                                }
                            },
                            onRenameClick = { project ->
                                projectToRename = project
                                renameInputText = project.name
                            },
                            onDuplicateClick = { project -> editorState.duplicateProject(project) },
                            onDeleteClick = { project -> projectToDelete = project }
                        )
                    }
                }

                // Loading overlay when opening a canvas
                if (editorState.isOpeningProject) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.75f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = theme.surface,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, theme.border),
                            modifier = Modifier.shadow(16.dp, RoundedCornerShape(16.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = theme.primary,
                                    modifier = Modifier.size(24.dp),
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    "Abriendo lienzo...",
                                    color = theme.text,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Dialogs
    if (showNewCanvasDialog) {
        NewCanvasDialog(
            onDismiss = { showNewCanvasDialog = false },
            onCreateDocument = { settings, name ->
                editorState.createNewDocument(settings, name)
                showNewCanvasDialog = false
            },
            onCreateAnimationDocument = { settings, name, animSettings ->
                editorState.createNewAnimationDocument(settings, name, animSettings)
                showNewCanvasDialog = false
            }
        )
    }

    if (showSettingsDialog) {
        SettingsDialog(
            editorState = editorState,
            onDismiss = { showSettingsDialog = false }
        )
    }

    // Rename Dialog
    projectToRename?.let { project ->
        Dialog(onDismissRequest = { projectToRename = null }) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = theme.surface,
                border = BorderStroke(1.dp, theme.border),
                modifier = Modifier
                    .padding(16.dp)
                    .fillMaxWidth()
                    .testTag("gallery_rename_dialog")
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        "Renombrar Obra",
                        color = theme.text,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        letterSpacing = 0.5.sp
                    )
                    OutlinedTextField(
                        value = renameInputText,
                        onValueChange = { renameInputText = it },
                        singleLine = true,
                        label = { Text("Título del lienzo") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = theme.primary,
                            unfocusedBorderColor = theme.border,
                            focusedTextColor = theme.text,
                            unfocusedTextColor = theme.muted
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gallery_rename_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { projectToRename = null }) {
                            Text("Cancelar", color = theme.muted, fontSize = 13.sp)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (renameInputText.isNotBlank()) {
                                    editorState.renameProject(project, renameInputText)
                                }
                                projectToRename = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = theme.primary),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.testTag("gallery_confirm_rename_btn")
                        ) {
                            Text(
                                "Guardar",
                                color = if (theme.isLight) Color.White else Color(0xFF121214),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }
    }

    // Delete Confirmation Dialog
    projectToDelete?.let { project ->
        Dialog(onDismissRequest = { projectToDelete = null }) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = theme.surface,
                border = BorderStroke(1.dp, theme.border),
                modifier = Modifier
                    .padding(16.dp)
                    .fillMaxWidth()
                    .testTag("gallery_delete_dialog")
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("¿Eliminar obra?", color = theme.text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(
                        "Se eliminará permanentemente \"${project.name}\" y todas sus capas. Esta acción no se puede deshacer.",
                        color = theme.muted,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { projectToDelete = null }) {
                            Text("Cancelar", color = theme.muted, fontSize = 13.sp)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                editorState.deleteProject(project)
                                projectToDelete = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ElegantDarkError),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.testTag("gallery_confirm_delete_btn")
                        ) {
                            Text("Eliminar", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Modern Procreate-style Top Bar
 */
@Composable
private fun ProcreateGalleryTopBar(
    projectCount: Int,
    isSelectMode: Boolean,
    selectedCount: Int,
    theme: com.example.model.AppThemeConfig,
    onToggleSelectMode: () -> Unit,
    onSelectAll: () -> Unit,
    onDeleteSelected: () -> Unit,
    onDuplicateSelected: () -> Unit,
    onNewCanvasClick: () -> Unit,
    onImportClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .border(1.dp, theme.border.copy(alpha = 0.6f)),
        color = theme.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left Branding / Selection title
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!isSelectMode) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF121214))
                            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_app_icon_modern),
                            contentDescription = "Logo",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }

                    Column {
                        Text(
                            text = "Galería",
                            color = theme.text,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp,
                            fontSize = 18.sp
                        )
                        Text(
                            text = if (projectCount == 1) "1 obra" else "$projectCount obras",
                            color = theme.muted,
                            fontSize = 11.sp
                        )
                    }
                } else {
                    Text(
                        text = "$selectedCount seleccionadas",
                        color = theme.text,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            }

            // Right Actions
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isSelectMode) {
                    // Actions during selection
                    TextButton(onClick = onSelectAll) {
                        Text("Todas", color = theme.muted, fontSize = 12.sp)
                    }

                    if (selectedCount > 0) {
                        IconButton(
                            onClick = onDuplicateSelected,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Duplicar", tint = theme.text, modifier = Modifier.size(17.dp))
                        }

                        IconButton(
                            onClick = onDeleteSelected,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Eliminar", tint = ElegantDarkError, modifier = Modifier.size(17.dp))
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = theme.surfaceContainer,
                        modifier = Modifier.clickable { onToggleSelectMode() }
                    ) {
                        Text(
                            text = "Listo",
                            color = theme.text,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                } else {
                    // Standard Procreate Actions: Seleccionar, Importar, + Nuevo
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = theme.surfaceContainer.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, theme.border),
                        modifier = Modifier.clickable { onToggleSelectMode() }
                    ) {
                        Text(
                            text = "Seleccionar",
                            color = theme.text,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = theme.surfaceContainer.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, theme.border),
                        modifier = Modifier.clickable { onImportClick() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, tint = theme.muted, modifier = Modifier.size(13.dp))
                            Text(
                                text = "Importar",
                                color = theme.text,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    // Settings Gear Button
                    IconButton(
                        onClick = onSettingsClick,
                        modifier = Modifier.size(34.dp).testTag("gallery_theme_btn")
                    ) {
                        Icon(
                            Icons.Default.Tune,
                            contentDescription = "Ajustes",
                            tint = theme.muted,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    // Primary + New Canvas Button (Procreate Pill)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = theme.primary,
                        modifier = Modifier
                            .clickable { onNewCanvasClick() }
                            .testTag("gallery_new_canvas_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Default.Add,
                                contentDescription = null,
                                tint = if (theme.isLight) Color.White else Color(0xFF121214),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Nuevo",
                                color = if (theme.isLight) Color.White else Color(0xFF121214),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GalleryFilterPills(
    currentFilter: String,
    totalCount: Int,
    artCount: Int,
    animCount: Int,
    theme: com.example.model.AppThemeConfig,
    onFilterChange: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilterPill(
            label = "Todas",
            count = totalCount,
            isSelected = currentFilter == "ALL",
            theme = theme,
            onClick = { onFilterChange("ALL") }
        )
        FilterPill(
            label = "Ilustraciones",
            count = artCount,
            isSelected = currentFilter == "ART",
            theme = theme,
            onClick = { onFilterChange("ART") }
        )
        FilterPill(
            label = "Animaciones",
            count = animCount,
            isSelected = currentFilter == "ANIM",
            theme = theme,
            onClick = { onFilterChange("ANIM") }
        )
    }
}

@Composable
private fun FilterPill(
    label: String,
    count: Int,
    isSelected: Boolean,
    theme: com.example.model.AppThemeConfig,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (isSelected) theme.surfaceContainer else Color.Transparent,
        border = BorderStroke(1.dp, if (isSelected) theme.border else Color.Transparent),
        modifier = Modifier.clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                color = if (isSelected) theme.text else theme.muted,
                fontSize = 11.sp,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
            )
            Text(
                text = "$count",
                color = if (isSelected) theme.primary else theme.muted.copy(alpha = 0.6f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/**
 * Grid of Artwork Cards (Floating canvas aesthetic)
 */
@Composable
private fun ProcreateProjectGrid(
    projects: List<RecentProject>,
    isSelectMode: Boolean,
    selectedProjects: List<Long>,
    theme: com.example.model.AppThemeConfig,
    onOpenProject: (RecentProject) -> Unit,
    onRenameClick: (RecentProject) -> Unit,
    onDuplicateClick: (RecentProject) -> Unit,
    onDeleteClick: (RecentProject) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 190.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("gallery_projects_grid")
    ) {
        items(projects, key = { it.id }) { project ->
            val isSelected = project.id in selectedProjects
            ProcreateProjectCard(
                project = project,
                isSelected = isSelected,
                isSelectMode = isSelectMode,
                theme = theme,
                onClick = { onOpenProject(project) },
                onRenameClick = { onRenameClick(project) },
                onDuplicateClick = { onDuplicateClick(project) },
                onDeleteClick = { onDeleteClick(project) }
            )
        }
    }
}

@Composable
private fun ProcreateProjectCard(
    project: RecentProject,
    isSelected: Boolean,
    isSelectMode: Boolean,
    theme: com.example.model.AppThemeConfig,
    onClick: () -> Unit,
    onRenameClick: () -> Unit,
    onDuplicateClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("project_card_${project.id}")
    ) {
        // Floating Canvas Card
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = theme.surfaceContainer),
            border = BorderStroke(
                if (isSelected) 2.dp else 1.dp,
                if (isSelected) theme.primary else theme.border.copy(alpha = 0.8f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .shadow(elevation = if (isSelected) 10.dp else 4.dp, shape = RoundedCornerShape(14.dp))
                .clip(RoundedCornerShape(14.dp))
                .clickable { onClick() }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 11f)
                    .background(Color(0xFF111114)),
                contentAlignment = Alignment.Center
            ) {
                var thumbnailBitmap by remember(project.thumbnailPath, project.lastModified) {
                    mutableStateOf<android.graphics.Bitmap?>(null)
                }

                LaunchedEffect(project.thumbnailPath, project.lastModified) {
                    withContext(Dispatchers.IO) {
                        val path = project.thumbnailPath
                        if (path != null && File(path).exists()) {
                            try {
                                thumbnailBitmap = BitmapFactory.decodeFile(path)
                            } catch (_: Exception) {
                                thumbnailBitmap = null
                            }
                        } else {
                            thumbnailBitmap = null
                        }
                    }
                }

                if (thumbnailBitmap != null) {
                    Image(
                        bitmap = thumbnailBitmap!!.asImageBitmap(),
                        contentDescription = "Miniatura de ${project.name}",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Default.Brush,
                            contentDescription = null,
                            tint = theme.muted.copy(alpha = 0.35f),
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${project.width} × ${project.height}",
                            color = theme.muted.copy(alpha = 0.5f),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                // Checkbox indicator in selection mode
                if (isSelectMode) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) theme.primary else Color.Black.copy(alpha = 0.5f))
                            .border(1.5.dp, Color.White.copy(alpha = 0.8f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = null,
                                tint = if (theme.isLight) Color.White else Color(0xFF121214),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                // Resolution Badge overlay (Subtle bottom-left)
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "${project.width}×${project.height}",
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                // Animation or Layers badge overlay (Subtle bottom-right)
                val isAnim = project.projectType == ProjectType.ANIMATION
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = if (isAnim) Icons.Default.Movie else Icons.Default.Layers,
                            contentDescription = null,
                            tint = if (isAnim) Color(0xFF00E676) else Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(9.dp)
                        )
                        Text(
                            text = if (isAnim) "${project.fps} FPS" else "${project.layerCount} capas",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Info underneath artwork (Procreate minimal style)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onRenameClick() }
            ) {
                Text(
                    text = project.name,
                    color = theme.text,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val dateFormatted = SimpleDateFormat("d MMM, HH:mm", Locale.getDefault()).format(Date(project.lastModified))
                Text(
                    text = dateFormatted,
                    color = theme.muted,
                    fontSize = 9.sp
                )
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(24.dp).testTag("project_menu_btn_${project.id}")
                ) {
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = "Opciones",
                        tint = theme.muted,
                        modifier = Modifier.size(15.dp)
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    modifier = Modifier
                        .background(theme.surface)
                        .border(1.dp, theme.border, RoundedCornerShape(10.dp))
                ) {
                    DropdownMenuItem(
                        text = { Text("Abrir lienzo", color = theme.text, fontSize = 12.sp) },
                        onClick = {
                            menuExpanded = false
                            onClick()
                        },
                        leadingIcon = {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, tint = theme.primary, modifier = Modifier.size(15.dp))
                        },
                        modifier = Modifier.testTag("menu_open_${project.id}")
                    )
                    DropdownMenuItem(
                        text = { Text("Renombrar", color = theme.text, fontSize = 12.sp) },
                        onClick = {
                            menuExpanded = false
                            onRenameClick()
                        },
                        leadingIcon = {
                            Icon(Icons.Default.Edit, contentDescription = null, tint = theme.muted, modifier = Modifier.size(15.dp))
                        },
                        modifier = Modifier.testTag("menu_rename_${project.id}")
                    )
                    DropdownMenuItem(
                        text = { Text("Duplicar", color = theme.text, fontSize = 12.sp) },
                        onClick = {
                            menuExpanded = false
                            onDuplicateClick()
                        },
                        leadingIcon = {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, tint = theme.muted, modifier = Modifier.size(15.dp))
                        },
                        modifier = Modifier.testTag("menu_duplicate_${project.id}")
                    )
                    HorizontalDivider(color = theme.border.copy(alpha = 0.5f))
                    DropdownMenuItem(
                        text = { Text("Eliminar", color = ElegantDarkError, fontSize = 12.sp) },
                        onClick = {
                            menuExpanded = false
                            onDeleteClick()
                        },
                        leadingIcon = {
                            Icon(Icons.Default.Delete, contentDescription = null, tint = ElegantDarkError, modifier = Modifier.size(15.dp))
                        },
                        modifier = Modifier.testTag("menu_delete_${project.id}")
                    )
                }
            }
        }
    }
}

/**
 * Inspiring Empty State for the Gallery
 */
@Composable
private fun ProcreateEmptyState(
    theme: com.example.model.AppThemeConfig,
    onNewCanvasClick: () -> Unit,
    onQuickPreset: (DocumentSettings, String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .testTag("gallery_empty_state"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(theme.surfaceContainer)
                .border(1.dp, theme.border, RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_app_icon_modern),
                contentDescription = null,
                modifier = Modifier.size(60.dp).clip(RoundedCornerShape(14.dp)),
                contentScale = ContentScale.Crop
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "Crea tu próxima obra",
            color = theme.text,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Tu galería está lista. Elige un lienzo para comenzar a ilustrar con el motor de pinceles de alta fidelidad.",
            color = theme.muted,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(0.85f),
            lineHeight = 16.sp
        )

        Spacer(modifier = Modifier.height(22.dp))

        // Quick Preset Canvas Chips
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 16.dp)
        ) {
            QuickCanvasPresetChip(
                name = "Cuadrado",
                spec = "2048 × 2048",
                theme = theme,
                onClick = { onQuickPreset(DocumentSettings(width = 2048, height = 2048), "Obra Cuadrada") }
            )
            QuickCanvasPresetChip(
                name = "4K UHD",
                spec = "3840 × 2160",
                theme = theme,
                onClick = { onQuickPreset(DocumentSettings(width = 3840, height = 2160), "Obra 4K") }
            )
            QuickCanvasPresetChip(
                name = "Manga A4",
                spec = "2480 × 3508",
                theme = theme,
                onClick = { onQuickPreset(DocumentSettings(width = 2480, height = 3508), "Página Manga A4") }
            )
        }

        Button(
            onClick = onNewCanvasClick,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = theme.primary),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            modifier = Modifier.testTag("gallery_empty_new_canvas_btn")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = null,
                    tint = if (theme.isLight) Color.White else Color(0xFF121214),
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Personalizar Lienzo",
                    color = if (theme.isLight) Color.White else Color(0xFF121214),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun QuickCanvasPresetChip(
    name: String,
    spec: String,
    theme: com.example.model.AppThemeConfig,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = theme.surfaceContainer,
        border = BorderStroke(1.dp, theme.border),
        modifier = Modifier.clickable { onClick() }
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(name, color = theme.text, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(spec, color = theme.muted, fontSize = 9.sp)
        }
    }
}
