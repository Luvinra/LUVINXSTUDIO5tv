package com.example.ui

import android.content.res.Configuration
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.PanelPosition
import com.example.model.WorkspaceMode
import com.example.state.EditorState
import com.example.ui.animation.AnimationExportDialog
import com.example.ui.animation.ImportMediaDialog
import com.example.ui.animation.OnionSkinDialog
import com.example.ui.components.CanvasViewport
import com.example.ui.components.DraggableFloatingPanel
import com.example.ui.components.PsContextualOptionsBar
import com.example.ui.components.PsDockRight
import com.example.ui.components.PsDocumentTabBar
import com.example.ui.components.PsStatusBar
import com.example.ui.components.PsToolbarRail
import com.example.ui.components.PsTopMenuBar
import com.example.ui.dialogs.BrushEditorDialog
import com.example.ui.dialogs.ExportDialog
import com.example.ui.dialogs.ImportBrushDialog
import com.example.ui.dialogs.NewCanvasDialog
import com.example.ui.dialogs.ProjectsGalleryDialog
import com.example.ui.dialogs.SettingsDialog
import com.example.ui.dialogs.TextLayerDialog
import com.example.ui.panels.AdjustmentsPanel
import com.example.ui.panels.BrushPanel
import com.example.ui.panels.ColorPanel
import com.example.ui.panels.HistoryPanel
import com.example.ui.panels.LayersPanel
import com.example.ui.panels.MangaComicPanel
import com.example.ui.panels.MangaTonePanel
import com.example.ui.panels.ShapesPanel
import com.example.ui.panels.TabletPanel
import com.example.ui.panels.TimelapsePanel
import com.example.ui.studio10.Studio10Workspace
import com.example.ui.theme.PsTheme
import com.example.ui.theme.Studio10Theme
import kotlinx.coroutines.launch

/**
 * LUVINX STUDIO - Workspace Unificado Estilo Adobe Photoshop para Tabletas Android
 * Optimizado para pantallas de 8" a 13" con orientación horizontal principal y adaptable a vertical.
 * 1. Barra de menús superior (38 dp)
 * 2. Pestañas de documentos (32 dp)
 * 3. Barra de opciones contextual (44 dp)
 * 4. Barra de herramientas izquierda (52 dp)
 * 5. Lienzo central con fondo #535353 y vista previa limpia
 * 6. Dock derecho (280-320 dp) apilable y colapsable
 * 7. Barra de estado inferior (24 dp)
 */
@Composable
fun MainStudioScreen(editorState: EditorState) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val isTablet = configuration.screenWidthDp >= 600
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // Show toast / snackbar when message changes
    LaunchedEffect(editorState.toastMessage) {
        editorState.toastMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            editorState.toastMessage = null
        }
    }

    val isStudio10 = editorState.workspaceMode == WorkspaceMode.STUDIO_1_0

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("ps_main_studio_scaffold"),
        containerColor = if (isStudio10) Studio10Theme.stageBg else PsTheme.canvasWorkspace,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (isStudio10) {
                Studio10Workspace(editorState = editorState)
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                // 1. Barra de Menús Superior (ocultable en modo enfoque)
                AnimatedVisibility(
                    visible = !editorState.isFocusMode,
                    enter = slideInVertically() + fadeIn(),
                    exit = slideOutVertically() + fadeOut()
                ) {
                    PsTopMenuBar(editorState = editorState)
                }

                // 2. Pestañas de Documentos
                AnimatedVisibility(
                    visible = !editorState.isFocusMode,
                    enter = slideInVertically() + fadeIn(),
                    exit = slideOutVertically() + fadeOut()
                ) {
                    PsDocumentTabBar(editorState = editorState)
                }

                // 3. Barra de Opciones Contextual
                AnimatedVisibility(
                    visible = !editorState.isFocusMode,
                    enter = slideInVertically() + fadeIn(),
                    exit = slideOutVertically() + fadeOut()
                ) {
                    PsContextualOptionsBar(editorState = editorState)
                }

                // Center Area: Left Toolbar + Canvas Viewport + Right Dock
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    // 4. Barra de Herramientas Izquierda (52 dp)
                    AnimatedVisibility(
                        visible = !editorState.isFocusMode,
                        enter = slideInHorizontally() + fadeIn(),
                        exit = slideOutHorizontally() + fadeOut()
                    ) {
                        PsToolbarRail(editorState = editorState)
                    }

                    // 5. Lienzo Central (Canvas Viewport)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(PsTheme.canvasWorkspace)
                    ) {
                        CanvasViewport(
                            editorState = editorState,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Floating Focus Mode Exit button when panels are hidden
                        if (editorState.isFocusMode) {
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(16.dp)
                                    .clip(PsTheme.shapeCornerMd)
                                    .clickable { editorState.isFocusMode = false }
                                    .border(1.dp, PsTheme.accent, PsTheme.shapeCornerMd)
                                    .testTag("ps_btn_exit_focus"),
                                color = PsTheme.panelBg.copy(alpha = 0.9f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FullscreenExit,
                                        contentDescription = "Mostrar Paneles (Tab)",
                                        tint = PsTheme.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Mostrar Paneles (Tab)",
                                        color = PsTheme.text,
                                        fontSize = PsTheme.fontRegular,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    // 6. Dock Derecho (280-320 dp) con paneles apilables y colapsables
                    AnimatedVisibility(
                        visible = !editorState.isFocusMode,
                        enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
                        exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut()
                    ) {
                        PsDockRight(editorState = editorState)
                    }
                }

                // 7. Barra de Estado Inferior (24 dp)
                AnimatedVisibility(
                    visible = !editorState.isFocusMode,
                    enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
                ) {
                    PsStatusBar(editorState = editorState)
                }
            }
            } // end Classic vs Studio 1.0 branch

            // Desacoplados / Paneles Flotantes (DraggableFloatingPanel)
            editorState.panelManager.panels.filter { it.position == PanelPosition.FLOATING && it.isVisible }.forEach { panel ->
                DraggableFloatingPanel(
                    config = panel,
                    onDismiss = { editorState.panelManager.setPanelVisibility(panel.id, false) },
                    onPositionChange = { newOffset -> editorState.panelManager.setFloatingOffset(panel.id, newOffset) }
                ) {
                    when (panel.id) {
                        "layers" -> LayersPanel(editorState = editorState)
                        "color" -> ColorPanel(editorState = editorState)
                        "brush" -> BrushPanel(editorState = editorState)
                        "history" -> HistoryPanel(editorState = editorState)
                        "adjustments" -> AdjustmentsPanel(editorState = editorState)
                        "timelapse" -> TimelapsePanel(editorState = editorState)
                        "tablet_settings" -> TabletPanel(editorState = editorState)
                        "shapes" -> ShapesPanel(editorState = editorState)
                        "manga_tones" -> MangaTonePanel(editorState = editorState)
                        "manga_comic" -> MangaComicPanel(editorState = editorState)
                    }
                }
            }

            // Modal Dialogs
            if (editorState.showNewCanvasDialog) {
                NewCanvasDialog(
                    onDismiss = { editorState.showNewCanvasDialog = false },
                    onCreateDocument = { settings, name ->
                        editorState.createNewDocument(settings, name)
                    },
                    onCreateAnimationDocument = { settings, name, animSettings ->
                        editorState.createNewAnimationDocument(settings, name, animSettings)
                    }
                )
            }

            if (editorState.showAnimationExportDialog) {
                AnimationExportDialog(
                    editorState = editorState,
                    onDismiss = { editorState.showAnimationExportDialog = false }
                )
            }

            if (editorState.showOnionSkinDialog) {
                OnionSkinDialog(
                    editorState = editorState,
                    onDismiss = { editorState.showOnionSkinDialog = false }
                )
            }

            if (editorState.showImportAnimationMediaDialog) {
                ImportMediaDialog(
                    editorState = editorState,
                    onDismiss = { editorState.showImportAnimationMediaDialog = false }
                )
            }

            if (editorState.showStudioSettingsDialog) {
                SettingsDialog(
                    editorState = editorState,
                    onDismiss = { editorState.showStudioSettingsDialog = false }
                )
            }

            if (editorState.showExportDialog) {
                ExportDialog(
                    onDismiss = { editorState.showExportDialog = false },
                    onExport = { format, quality, pdfSize, isMangaRtl ->
                        editorState.exportArtwork(
                            format = format,
                            quality = quality,
                            pdfPageSize = pdfSize,
                            isMangaRtl = isMangaRtl
                        ) { uri ->
                            if (uri != null) {
                                scope.launch {
                                    snackbarHostState.showSnackbar("Obra exportada correctamente")
                                }
                            }
                        }
                    }
                )
            }

            if (editorState.showImportBrushDialog) {
                ImportBrushDialog(
                    onDismiss = { editorState.showImportBrushDialog = false },
                    onBrushImported = { brush ->
                        editorState.addCustomBrush(brush)
                    },
                    onImportFile = { uri ->
                        editorState.importBrushFile(uri)
                    }
                )
            }

            if (editorState.showBrushEditorDialog) {
                BrushEditorDialog(
                    preset = editorState.activeBrush,
                    onDismiss = { editorState.showBrushEditorDialog = false },
                    onSavePreset = { updated ->
                        editorState.saveBrushPreset(updated)
                    },
                    onDuplicatePreset = { toDupe ->
                        editorState.duplicateBrushPreset(toDupe)
                    },
                    onExportVbr = { brushToExport ->
                        editorState.exportBrushToVbr(brushToExport)
                    },
                    onExportAbr = { brushToExport ->
                        editorState.exportBrushToFile(brushToExport, com.example.model.BrushFormat.ABR)
                    },
                    onExportSut = { brushToExport ->
                        editorState.exportBrushToFile(brushToExport, com.example.model.BrushFormat.SUT)
                    }
                )
            }

            if (editorState.showProjectsGallery) {
                ProjectsGalleryDialog(
                    projects = editorState.projectsList,
                    onDismiss = { editorState.showProjectsGallery = false },
                    onOpenProject = { proj ->
                        editorState.openProject(proj)
                    }
                )
            }

            if (editorState.showTextDialog) {
                TextLayerDialog(
                    initialColor = editorState.currentColor,
                    onDismiss = { editorState.showTextDialog = false },
                    onAddText = { item ->
                        editorState.addTextLayer(item)
                    }
                )
            }
        }
    }
}
