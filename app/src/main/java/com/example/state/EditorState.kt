package com.example.state

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.net.Uri
import android.view.KeyEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.sync.withLock
import com.example.engine.BrushEngine
import com.example.engine.DrawingEngine
import com.example.engine.StorageManager
import com.example.engine.TimelapseManager
import com.example.engine.TransformEngine
import com.example.engine.TransformHandleType
import com.example.engine.TransformSession
import com.example.model.Adjustment
import com.example.model.AdjustmentType
import com.example.model.BlendMode
import com.example.model.BrushCategory
import com.example.model.BrushPreset
import com.example.model.CustomTextAlign
import com.example.model.Document
import com.example.model.DocumentSettings
import com.example.model.ExportFormat
import com.example.model.FillMode
import com.example.model.FillSettings
import com.example.model.Layer
import com.example.model.LayerFolder
import com.example.model.PanelConfig
import com.example.model.PanelPosition
import com.example.model.PerformanceSettings
import com.example.model.RecentProject
import com.example.model.ShapeType
import com.example.model.StrokePoint
import com.example.model.TabletButtonAction
import com.example.model.TabletSettings
import com.example.model.TimelineHeightMode
import com.example.brushengine.input.StylusInputManager
import com.example.layers.LayerCompositor
import com.example.layers.LayerManager
import com.example.layers.LayerThumbnailManager
import com.example.model.TextLayerItem
import com.example.model.Tool
import com.example.model.TransformMode
import com.example.model.TransformState
import com.example.animation.AnimationEngine
import com.example.animation.AnimationExporter
import com.example.animation.AnimationExportFormat
import com.example.perspective.PerspectiveTool
import com.example.perspective.PerspectiveUiState
import com.example.animation.AnimationExportSettings
import com.example.animation.AnimationMediaImporter
import com.example.model.AnimationCel
import com.example.model.AnimationProjectSettings
import com.example.model.AnimationTrackFolder
import com.example.model.OnionSkinConfig
import com.example.model.ProjectType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Collections

class PanelManager {
    val panels = mutableStateListOf(
        PanelConfig("layers", "Capas", PanelPosition.RIGHT, true, 260.dp),
        PanelConfig("color", "Color & Paleta", PanelPosition.RIGHT, true, 260.dp),
        PanelConfig("brush", "Propiedades de Pincel", PanelPosition.LEFT, true, 260.dp),
        PanelConfig("manga_comic", "Viñetas y Globos Cómic", PanelPosition.FLOATING, false, 330.dp, floatingOffset = Offset(70f, 110f)),
        PanelConfig("manga_tones", "Tramas Manga Clip Studio", PanelPosition.FLOATING, false, 320.dp, floatingOffset = Offset(80f, 90f)),
        PanelConfig("history", "Historial", PanelPosition.FLOATING, false, 240.dp, floatingOffset = Offset(20f, 100f)),
        PanelConfig("adjustments", "Ajustes de Imagen", PanelPosition.FLOATING, false, 320.dp, floatingOffset = Offset(40f, 120f)),
        PanelConfig("timelapse", "Timelapse", PanelPosition.FLOATING, false, 340.dp, floatingOffset = Offset(60f, 140f)),
        PanelConfig("tablet_settings", "Tableta Gráfica", PanelPosition.FLOATING, false, 340.dp, floatingOffset = Offset(80f, 160f)),
        PanelConfig("shapes", "Formas Geométricas", PanelPosition.FLOATING, false, 280.dp, floatingOffset = Offset(50f, 150f))
    )

    fun getPanel(id: String) = panels.find { it.id == id }

    fun togglePanel(id: String) {
        val idx = panels.indexOfFirst { it.id == id }
        if (idx != -1) {
            panels[idx] = panels[idx].copy(isVisible = !panels[idx].isVisible)
        }
    }

    fun setPanelVisibility(id: String, visible: Boolean) {
        val idx = panels.indexOfFirst { it.id == id }
        if (idx != -1) {
            panels[idx] = panels[idx].copy(isVisible = visible)
        }
    }

    fun setPosition(id: String, pos: PanelPosition) {
        val idx = panels.indexOfFirst { it.id == id }
        if (idx != -1) {
            panels[idx] = panels[idx].copy(position = pos)
        }
    }

    fun setFloatingOffset(id: String, offset: Offset) {
        val idx = panels.indexOfFirst { it.id == id }
        if (idx != -1) {
            panels[idx] = panels[idx].copy(floatingOffset = offset)
        }
    }
}

class EditorState(
    val context: Context,
    val storageManager: StorageManager = StorageManager(context),
    val timelapseManager: TimelapseManager = TimelapseManager(context)
) {
    val drawingEngine = DrawingEngine()
    val brushEngine = BrushEngine()
    val panelManager = PanelManager()
    val layerManager = LayerManager { w, h -> drawingEngine.createLayerBitmap(w, h) }
    val thumbnailManager = LayerThumbnailManager()
    val stylusInputManager = StylusInputManager()
    val layerCompositor = LayerCompositor()
    val brushImporter = com.example.engine.BrushImporter(context)

    var document by mutableStateOf<Document?>(null)
    var compositeBitmap by mutableStateOf<Bitmap?>(null)
    private var compositeBackBuffer: Bitmap? = null
    var compositeVersion by mutableIntStateOf(0)

    val customBrushes = mutableStateListOf<BrushPreset>()
    val allBrushes = mutableStateListOf<BrushPreset>()

    var activeBrush by mutableStateOf(BrushEngine.getDefaultPresets().first())
    var selectedTool by mutableStateOf(Tool.BRUSH)
    var selectedShape by mutableStateOf(ShapeType.RECTANGLE)

    var currentColor by mutableStateOf(Color(0xFF2979FF))
    var secondaryColor by mutableStateOf(Color.White)
    val recentColors = mutableStateListOf(
        Color(0xFF2979FF), Color(0xFFE91E63), Color(0xFFFF9800),
        Color(0xFF4CAF50), Color(0xFF9C27B0), Color(0xFF00E676),
        Color.Black, Color.White
    )
    val favoriteColors = mutableStateListOf(
        Color(0xFF0A0A0A), Color(0xFFFFFFFF), Color(0xFFE63946),
        Color(0xFF2A9D8F), Color(0xFFE76F51), Color(0xFFF4A261),
        Color(0xFF264653), Color(0xFF9B5DE5)
    )

    val palettes = mutableStateListOf<com.example.model.ColorPalette>()
    var activePaletteId by mutableStateOf("manga_shonen")
    var colorPickerType by mutableStateOf(com.example.model.ColorPickerType.WHEEL_TRIANGLE)
    var eyedropperSampleMode by mutableStateOf(com.example.model.EyedropperSampleMode.ALL_VISIBLE_LAYERS)

    // Eyedropper Magnifier state
    var isEyedropperActive by mutableStateOf(false)
    var eyedropperLiveColor by mutableStateOf<Color?>(null)
    var eyedropperPreviousColor by mutableStateOf<Color>(Color.Black)
    var eyedropperScreenPosition by mutableStateOf(Offset.Zero)
    var eyedropperDocPosition by mutableStateOf(Offset.Zero)
    var previousToolBeforeEyedropper by mutableStateOf<Tool?>(null)

    // Live scratch buffer & stroke version
    var liveStrokeBitmap by mutableStateOf<Bitmap?>(null)
    private var liveStrokeCanvas: Canvas? = null
    var liveStrokeVersion by mutableIntStateOf(0)

    // Live drawing stroke
    val activeStrokePoints = mutableStateListOf<StrokePoint>()
    var isDrawing by mutableStateOf(false)
    var shapeStartPoint by mutableStateOf<Offset?>(null)
    var shapeEndPoint by mutableStateOf<Offset?>(null)
    private var smudgeCarriedColor: Int? = null
    private var smudgeLastAnchor: StrokePoint? = null
    private val nextIdCounter = java.util.concurrent.atomic.AtomicLong(System.currentTimeMillis())

    private fun nextUniqueId(): Long = nextIdCounter.incrementAndGet()

    // Canvas view transforms
    var zoom by mutableFloatStateOf(1f)
    var panOffset by mutableStateOf(Offset.Zero)
    var canvasRotation by mutableFloatStateOf(0f)
    var isFlippedHorizontally by mutableStateOf(false)
    var isFlippedVertically by mutableStateOf(false)

    // History (incremental CoW & regional patches for multi-layer performance)
    val historyManager = HistoryManager()
    var historyIndex by mutableIntStateOf(-1)
    private var historyEntryCount by mutableIntStateOf(0)
    val canUndo get() = historyIndex > 0
    val canRedo get() = historyIndex < historyEntryCount - 1

    // Per-layer content & save version tracking (O(1) composite caching + incremental disk saves)
    private val layerContentVersions = java.util.concurrent.ConcurrentHashMap<Long, Int>()
    private val maskContentVersions = java.util.concurrent.ConcurrentHashMap<Long, Int>()
    private val savedLayerVersions = java.util.concurrent.ConcurrentHashMap<Long, Int>()
    private val savedMaskVersions = java.util.concurrent.ConcurrentHashMap<Long, Int>()
    private var savedProjectDocId: Long = -1L
    private val saveMutex = kotlinx.coroutines.sync.Mutex()

    private fun bumpLayerContentVersion(layerId: Long, isMask: Boolean = false) {
        if (isMask) {
            maskContentVersions[layerId] = (maskContentVersions[layerId] ?: 0) + 1
        } else {
            layerContentVersions[layerId] = (layerContentVersions[layerId] ?: 0) + 1
        }
    }

    private fun resetSaveTrackingForDocument(doc: Document?, alreadySavedOnDisk: Boolean) {
        layerContentVersions.clear()
        maskContentVersions.clear()
        savedLayerVersions.clear()
        savedMaskVersions.clear()
        if (doc != null) {
            savedProjectDocId = if (alreadySavedOnDisk) doc.id else -1L
            for (l in doc.layers) {
                layerContentVersions[l.id] = 1
                if (alreadySavedOnDisk) savedLayerVersions[l.id] = 1
                if (l.maskBitmap != null) {
                    maskContentVersions[l.id] = 1
                    if (alreadySavedOnDisk) savedMaskVersions[l.id] = 1
                }
            }
        } else {
            savedProjectDocId = -1L
        }
    }

    // Settings & Features
    var tabletSettings by mutableStateOf(TabletSettings())
    var performanceSettings by mutableStateOf(PerformanceSettings())
    var fillSettings by mutableStateOf(FillSettings())
    var transformState by mutableStateOf(TransformState())
    val textLayers = mutableStateListOf<TextLayerItem>()
    val mangaFrames = mutableStateListOf<com.example.manga.MangaFramePanel>()
    val speechBalloons = mutableStateListOf<com.example.manga.SpeechBalloonItem>()

    // Selection & Perspective Tools State
    val perspectiveState = PerspectiveUiState(PerspectiveTool(1080f, 1920f, context.resources.displayMetrics.density))
    var selectionData by mutableStateOf(com.example.model.SelectionData())
    val isSelectionActive get() = selectionData.isActive && (selectionData.points.isNotEmpty() || selectionData.wandPoints.isNotEmpty())
    val activeLassoPoints = mutableStateListOf<com.example.model.PointF>()

    var perspectiveQuad by mutableStateOf(com.example.model.PerspectiveQuad())
    var initialPerspectiveQuad by mutableStateOf(com.example.model.PerspectiveQuad())
    var isTransformActive by mutableStateOf(false)
    var transformSession by mutableStateOf<TransformSession?>(null)
    var transformVersion by mutableIntStateOf(0)

    // Manga Screentones State (Clip Studio Style)
    var mangaToneConfig by mutableStateOf(com.example.model.MangaToneConfig())
    var showMangaToneDialog by mutableStateOf(false)

    // Adjustments
    var activeAdjustments = mutableStateListOf<Adjustment>()
    var previewAdjustment by mutableStateOf<Adjustment?>(null)

    // Animation Dialog flags & tools
    val scope = CoroutineScope(Dispatchers.Main + kotlinx.coroutines.SupervisorJob())
    var showAnimationExportDialog by mutableStateOf(false)
    var showOnionSkinDialog by mutableStateOf(false)
    var showImportAnimationMediaDialog by mutableStateOf(false)

    val animationExporter by lazy { AnimationExporter(context, layerCompositor) }
    val animationMediaImporter by lazy { AnimationMediaImporter(context) }

    var timelineHeightMode by mutableStateOf(TimelineHeightMode.MEDIUM)

    fun toggleTimelineHeight() {
        timelineHeightMode = when (timelineHeightMode) {
            TimelineHeightMode.COMPACT -> TimelineHeightMode.MEDIUM
            TimelineHeightMode.MEDIUM -> TimelineHeightMode.EXPANDED
            TimelineHeightMode.EXPANDED -> TimelineHeightMode.COMPACT
        }
    }

    val animationEngine = AnimationEngine(
        scope = scope,
        onFrameChanged = { newFrame ->
            document?.let { doc ->
                document = doc.copy(currentFrameIndex = newFrame)
                // If active animation folder exists, switch activeLayerId to the cel's layer
                val activeFolder = doc.animationFolders.find { it.id == doc.activeAnimationFolderId }
                    ?: doc.animationFolders.firstOrNull()
                val cel = activeFolder?.let { af ->
                    af.cels.find { newFrame >= it.frameIndex && newFrame < (it.frameIndex + it.durationFrames) }
                }
                if (cel != null) {
                    document = document?.copy(activeLayerId = cel.layerId)
                }
                invalidateComposite()
            }
        },
        onDocumentNeedsUpdate = {
            invalidateComposite()
        }
    )

    // Dialog flags
    var showNewCanvasDialog by mutableStateOf(false)
    var showStudioSettingsDialog by mutableStateOf(false)
    var showExportDialog by mutableStateOf(false)
    var showImportBrushDialog by mutableStateOf(false)
    var showBrushEditorDialog by mutableStateOf(false)
    var showTextDialog by mutableStateOf(false)
    var showProjectsGallery by mutableStateOf(false)
    var toastMessage by mutableStateOf<String?>(null)
    var isSaving by mutableStateOf(false)

    // Photoshop Tablet Workspace States
    var isFocusMode by mutableStateOf(false)
    var isDockCollapsed by mutableStateOf(false)
    var activeDockTab by mutableStateOf("layers")
    var dockWidth by mutableStateOf(300.dp)

    // Studio 1.0 Tablet Workspace States
    var studio10InspectorCollapsed by mutableStateOf(false)
    var studio10InspectorTab by mutableStateOf("layers")
    var studio10SplitMode by mutableStateOf(false)
    var studio10ShowSliders by mutableStateOf(true)
    val isStudio10Mode get() = workspaceMode == com.example.model.WorkspaceMode.STUDIO_1_0

    fun toggleStudio10Design() {
        val next = if (workspaceMode == com.example.model.WorkspaceMode.STUDIO_1_0) {
            com.example.model.WorkspaceMode.SIMPLE
        } else {
            com.example.model.WorkspaceMode.STUDIO_1_0
        }
        switchWorkspaceMode(next)
    }

    fun switchDocumentToDrawingOrAnimation(enableAnimation: Boolean) {
        val doc = document ?: return
        if (enableAnimation) {
            if (doc.projectType == ProjectType.ANIMATION) return
            if (doc.animationFolders.isEmpty()) {
                val targetLayer = doc.layers.lastOrNull { it.id != 1L }
                val updatedDoc = if (targetLayer != null) {
                    val firstCel = AnimationCel(
                        id = System.currentTimeMillis(),
                        frameIndex = 0,
                        layerId = targetLayer.id,
                        durationFrames = 1,
                        name = "Cel 1"
                    )
                    val folder = AnimationTrackFolder(
                        id = System.currentTimeMillis() + 10,
                        name = "Pista 1",
                        visible = true,
                        cels = listOf(firstCel),
                        colorTag = Color(0xFF38BDF8)
                    )
                    doc.copy(
                        projectType = ProjectType.ANIMATION,
                        animationFolders = listOf(folder),
                        activeAnimationFolderId = folder.id,
                        currentFrameIndex = 0
                    )
                } else {
                    val newLayerId = (doc.layers.maxOfOrNull { it.id } ?: 1L) + 1L
                    val celLayer = Layer(id = newLayerId, name = "Fotograma 1", visible = true).apply {
                        bitmap = drawingEngine.createLayerBitmap(doc.settings.width, doc.settings.height)
                    }
                    val firstCel = AnimationCel(
                        id = System.currentTimeMillis(),
                        frameIndex = 0,
                        layerId = newLayerId,
                        durationFrames = 1,
                        name = "Cel 1"
                    )
                    val folder = AnimationTrackFolder(
                        id = System.currentTimeMillis() + 10,
                        name = "Pista 1",
                        visible = true,
                        cels = listOf(firstCel),
                        colorTag = Color(0xFF38BDF8)
                    )
                    doc.copy(
                        projectType = ProjectType.ANIMATION,
                        layers = doc.layers + celLayer,
                        activeLayerId = newLayerId,
                        animationFolders = listOf(folder),
                        activeAnimationFolderId = folder.id,
                        currentFrameIndex = 0
                    )
                }
                document = updatedDoc
            } else {
                document = doc.copy(projectType = ProjectType.ANIMATION)
            }
            invalidateComposite()
            markDirty()
            toastMessage = "Modo Animación activado"
        } else {
            if (doc.projectType == ProjectType.ILLUSTRATION) return
            stopAnimation()
            document = doc.copy(projectType = ProjectType.ILLUSTRATION)
            invalidateComposite()
            markDirty()
            toastMessage = "Modo Dibujo activado"
        }
    }

    fun toggleColors() {
        val tmp = currentColor
        currentColor = secondaryColor
        secondaryColor = tmp
    }

    fun resetDefaultColors() {
        currentColor = Color.Black
        secondaryColor = Color.White
    }

    // Grouped Responsibilities for UI Granular Observation
    class ToolBrushState(
        var activeBrush: BrushPreset,
        var selectedTool: Tool,
        var selectedShape: ShapeType,
        var currentColor: Color,
        var secondaryColor: Color
    )
    class DocumentLayersState(
        var document: Document?,
        var compositeBitmap: Bitmap?,
        var compositeVersion: Int
    )
    class PanelsUiState(
        var isFocusMode: Boolean = false,
        var isDockCollapsed: Boolean = false,
        var activeDockTab: String = "layers",
        var dockWidth: androidx.compose.ui.unit.Dp = 300.dp
    )
    class TabletState(
        var tabletSettings: TabletSettings = TabletSettings(),
        var performanceSettings: PerformanceSettings = PerformanceSettings()
    )
    class TimelapseState(
        val timelapseManager: TimelapseManager
    )

    val toolState by lazy { ToolBrushState(activeBrush, selectedTool, selectedShape, currentColor, secondaryColor) }
    val docState by lazy { DocumentLayersState(document, compositeBitmap, compositeVersion) }
    val uiState by lazy { PanelsUiState(isFocusMode, isDockCollapsed, activeDockTab, dockWidth) }
    val tabletState by lazy { TabletState(tabletSettings, performanceSettings) }
    val timelapseState by lazy { TimelapseState(timelapseManager) }

    // Workspace Mode (Simple vs Studio Landscape)
    var workspaceMode by mutableStateOf<com.example.model.WorkspaceMode>(com.example.model.WorkspaceMode.SIMPLE)

    fun switchWorkspaceMode(mode: com.example.model.WorkspaceMode) {
        workspaceMode = mode
        storageManager.setWorkspaceMode(mode)
        triggerGestureFeedback("Espacio: ${mode.label}")
    }

    // Customizable Panel Layout (Reordering & Collapsing)
    val brushSections = mutableStateListOf<com.example.model.BrushSectionId>()
    val colorSections = mutableStateListOf<com.example.model.ColorSectionId>()
    val collapsedSections = mutableStateMapOf<String, Boolean>()

    fun isSectionCollapsed(key: String): Boolean = collapsedSections[key] == true

    fun toggleSectionCollapsed(key: String) {
        val current = collapsedSections[key] ?: false
        collapsedSections[key] = !current
    }

    fun moveBrushSectionUp(index: Int) {
        if (index > 0 && index < brushSections.size) {
            val item = brushSections.removeAt(index)
            brushSections.add(index - 1, item)
            storageManager.setBrushSectionOrder(brushSections.toList())
            triggerGestureFeedback("Sección Reordenada")
        }
    }

    fun moveBrushSectionDown(index: Int) {
        if (index >= 0 && index < brushSections.size - 1) {
            val item = brushSections.removeAt(index)
            brushSections.add(index + 1, item)
            storageManager.setBrushSectionOrder(brushSections.toList())
            triggerGestureFeedback("Sección Reordenada")
        }
    }

    fun resetBrushSectionOrder() {
        brushSections.clear()
        brushSections.addAll(com.example.model.PanelLayoutDefaults.defaultBrushSections)
        storageManager.setBrushSectionOrder(brushSections.toList())
        triggerGestureFeedback("Orden de Pinceles Restaurado")
    }

    fun moveColorSectionUp(index: Int) {
        if (index > 0 && index < colorSections.size) {
            val item = colorSections.removeAt(index)
            colorSections.add(index - 1, item)
            storageManager.setColorSectionOrder(colorSections.toList())
            triggerGestureFeedback("Sección Reordenada")
        }
    }

    fun moveColorSectionDown(index: Int) {
        if (index >= 0 && index < colorSections.size - 1) {
            val item = colorSections.removeAt(index)
            colorSections.add(index + 1, item)
            storageManager.setColorSectionOrder(colorSections.toList())
            triggerGestureFeedback("Sección Reordenada")
        }
    }

    fun resetColorSectionOrder() {
        colorSections.clear()
        colorSections.addAll(com.example.model.PanelLayoutDefaults.defaultColorSections)
        storageManager.setColorSectionOrder(colorSections.toList())
        triggerGestureFeedback("Orden de Color Restaurado")
    }

    // Selection Mode & Optimization
    var currentSelectionMode by mutableStateOf(com.example.model.SelectionMode.REPLACE)

    fun setSelectionMode(mode: com.example.model.SelectionMode) {
        currentSelectionMode = mode
        triggerGestureFeedback("Modo Selección: ${mode.shortLabel}")
    }

    // App Theme & UI Color Customization
    var appTheme by mutableStateOf(com.example.model.AppThemeConfig())

    fun applyAppTheme(theme: com.example.model.AppThemeConfig) {
        appTheme = theme
        storageManager.setAppThemeConfig(theme)
    }

    fun setThemePreset(preset: com.example.model.AppThemeConfig) {
        applyAppTheme(preset)
        triggerGestureFeedback("Tema: ${preset.presetName}")
    }

    private fun Color.toArgbLong(): Long {
        val a = (alpha * 255).toInt().coerceIn(0, 255)
        val r = (red * 255).toInt().coerceIn(0, 255)
        val g = (green * 255).toInt().coerceIn(0, 255)
        val b = (blue * 255).toInt().coerceIn(0, 255)
        return ((a.toLong() and 0xFFL) shl 24) or
               ((r.toLong() and 0xFFL) shl 16) or
               ((g.toLong() and 0xFFL) shl 8) or
               (b.toLong() and 0xFFL)
    }

    fun updateThemePrimary(color: Long) {
        val updated = appTheme.copy(primaryColor = color, presetName = "Personalizado")
        appTheme = updated
        storageManager.setAppThemeConfig(updated)
    }
    fun updateThemePrimary(color: Color) = updateThemePrimary(color.toArgbLong())

    fun updateThemeSurface(color: Long) {
        val updated = appTheme.copy(surfaceColor = color, presetName = "Personalizado")
        appTheme = updated
        storageManager.setAppThemeConfig(updated)
    }
    fun updateThemeSurface(color: Color) = updateThemeSurface(color.toArgbLong())

    fun updateThemeContainer(color: Long) {
        val updated = appTheme.copy(surfaceContainerColor = color, presetName = "Personalizado")
        appTheme = updated
        storageManager.setAppThemeConfig(updated)
    }
    fun updateThemeContainer(color: Color) = updateThemeContainer(color.toArgbLong())

    fun updateThemeGalleryBg(color: Long) {
        val updated = appTheme.copy(galleryBgColor = color, presetName = "Personalizado")
        appTheme = updated
        storageManager.setAppThemeConfig(updated)
    }
    fun updateThemeGalleryBg(color: Color) = updateThemeGalleryBg(color.toArgbLong())

    fun updateThemeCanvasBg(color: Long) {
        val updated = appTheme.copy(canvasBgColor = color, presetName = "Personalizado")
        appTheme = updated
        storageManager.setAppThemeConfig(updated)
    }
    fun updateThemeCanvasBg(color: Color) = updateThemeCanvasBg(color.toArgbLong())

    // App Screen & Gallery state
    var currentScreen by mutableStateOf(com.example.model.AppScreen.GALLERY)
    val projectsList = mutableStateListOf<RecentProject>()
    var isLoadingProjects by mutableStateOf(false)
    var isOpeningProject by mutableStateOf(false)
    var isDirty by mutableStateOf(false)
    private var autoSaveJob: kotlinx.coroutines.Job? = null

    // Gamepad & Input device state
    var activeGamepadType by mutableStateOf<com.example.model.ControllerType?>(null)
    var lastGamepadComboTriggered by mutableStateOf<String?>(null)

    init {
        workspaceMode = storageManager.getWorkspaceMode()
        appTheme = storageManager.getAppThemeConfig()
        brushSections.addAll(storageManager.getBrushSectionOrder())
        colorSections.addAll(storageManager.getColorSectionOrder())
        allBrushes.addAll(BrushEngine.getDefaultPresets())
        palettes.addAll(com.example.model.DefaultStudioPalettes.getAllDefaultPalettes())
        // Start in Gallery without auto-creating canvas
        refreshProjectsList()
        loadPersistedCustomBrushes()
    }

    fun refreshProjectsList() {
        isLoadingProjects = true
        scope.launch {
            val list = storageManager.getAllProjects()
            projectsList.clear()
            projectsList.addAll(list)
            isLoadingProjects = false
        }
    }

    fun markDirty() {
        isDirty = true
        autoSaveJob?.cancel()
        autoSaveJob = scope.launch {
            kotlinx.coroutines.delay(2500)
            if (isDirty && document != null && compositeBitmap != null) {
                saveCurrentProject(showToast = false)
            }
        }
    }

    fun openProject(project: RecentProject) {
        isOpeningProject = true
        scope.launch {
            val res = storageManager.loadProject(project.id)
            isOpeningProject = false
            if (res.isSuccess) {
                val loadedDoc = res.getOrThrow()

                clearCurrentDocumentBitmaps()

                document = loadedDoc
                textLayers.clear()
                activeAdjustments.clear()
                previewAdjustment = null

                // Create composite bitmap
                compositeBitmap = drawingEngine.createLayerBitmap(loadedDoc.settings.width, loadedDoc.settings.height)

                historyManager.clear()
                historyIndex = -1
                historyEntryCount = 0
                resetSaveTrackingForDocument(loadedDoc, alreadySavedOnDisk = true)

                saveStateToHistory()
                invalidateComposite()
                resetView()

                if (loadedDoc.projectType == ProjectType.ANIMATION) {
                    if (workspaceMode != com.example.model.WorkspaceMode.STUDIO_1_0) {
                        workspaceMode = com.example.model.WorkspaceMode.STUDIO_LANDSCAPE
                    }
                    val activeFolder = loadedDoc.animationFolders.find { it.id == loadedDoc.activeAnimationFolderId }
                        ?: loadedDoc.animationFolders.firstOrNull()
                    val cel = activeFolder?.let { af ->
                        af.cels.find { loadedDoc.currentFrameIndex >= it.frameIndex && loadedDoc.currentFrameIndex < (it.frameIndex + it.durationFrames) }
                    }
                    if (cel != null) {
                        document = document?.copy(activeLayerId = cel.layerId)
                    }
                }

                isDirty = false
                currentScreen = com.example.model.AppScreen.EDITOR
                toastMessage = "Proyecto abierto: ${loadedDoc.name}"
            } else {
                toastMessage = "Error al abrir proyecto: ${res.exceptionOrNull()?.message}"
            }
        }
    }

    fun exitToGallery() {
        autoSaveJob?.cancel()
        val doc = document
        val comp = compositeBitmap
        if (doc != null && comp != null) {
            isSaving = true
            scope.launch {
                val dirtyLayers = if (savedProjectDocId == doc.id) {
                    doc.layers.mapNotNull { l ->
                        val ver = layerContentVersions[l.id] ?: 1
                        if (savedLayerVersions[l.id] != ver) l.id else null
                    }.toSet()
                } else null
                val dirtyMasks = if (savedProjectDocId == doc.id) {
                    doc.layers.mapNotNull { l ->
                        if (l.maskBitmap == null) null
                        else {
                            val ver = maskContentVersions[l.id] ?: 1
                            if (savedMaskVersions[l.id] != ver) l.id else null
                        }
                    }.toSet()
                } else null
                saveMutex.withLock {
                    storageManager.saveProject(doc, comp, dirtyLayers, dirtyMasks)
                }
                isSaving = false
                isDirty = false
                clearCurrentDocumentBitmaps()
                document = null
                compositeBitmap = null
                currentScreen = com.example.model.AppScreen.GALLERY
                refreshProjectsList()
            }
        } else {
            clearCurrentDocumentBitmaps()
            document = null
            currentScreen = com.example.model.AppScreen.GALLERY
            refreshProjectsList()
        }
    }

    fun duplicateProject(project: RecentProject) {
        scope.launch {
            val res = storageManager.duplicateProject(project.id)
            if (res.isSuccess) {
                refreshProjectsList()
                toastMessage = "Proyecto duplicado: ${res.getOrNull()?.name}"
            } else {
                toastMessage = "Error al duplicar: ${res.exceptionOrNull()?.message}"
            }
        }
    }

    fun deleteProject(project: RecentProject) {
        scope.launch {
            val success = storageManager.deleteProject(project.id)
            if (success) {
                refreshProjectsList()
                toastMessage = "Proyecto eliminado"
            } else {
                toastMessage = "Error al eliminar proyecto"
            }
        }
    }

    fun renameProject(project: RecentProject, newName: String) {
        scope.launch {
            val success = storageManager.renameProject(project.id, newName)
            if (success) {
                if (document?.id == project.id) {
                    document = document?.copy(name = newName.trim())
                }
                refreshProjectsList()
                toastMessage = "Proyecto renombrado"
            } else {
                toastMessage = "Error al renombrar proyecto"
            }
        }
    }

    fun renameCurrentDocument(newName: String) {
        val doc = document ?: return
        if (newName.isNotBlank()) {
            document = doc.copy(name = newName.trim())
            markDirty()
            scope.launch {
                storageManager.renameProject(doc.id, newName.trim())
                refreshProjectsList()
            }
        }
    }

    private fun clearCurrentDocumentBitmaps() {
        val pool = com.example.brushengine.veyra.cache.VeyraBitmapPool.defaultInstance
        historyManager.clear()
        historyIndex = -1
        historyEntryCount = 0
        thumbnailManager.clear()
        drawingEngine.releaseCaches()
        layerCompositor.releaseCaches()
        resetSaveTrackingForDocument(null, alreadySavedOnDisk = false)

        document?.layers?.forEach { l ->
            l.bitmap?.let { pool.release(it) }
            l.bitmap = null
            l.maskBitmap?.let { pool.release(it) }
            l.maskBitmap = null
        }
        compositeBackBuffer?.let { pool.release(it) }
        compositeBackBuffer = null
        compositeBitmap?.let { pool.release(it) }
        compositeBitmap = null
        liveStrokeBitmap?.let { pool.release(it) }
        liveStrokeBitmap = null
        liveStrokeCanvas = null
    }

    fun ensureLiveStrokeBitmap(width: Int, height: Int): Bitmap {
        val pool = com.example.brushengine.veyra.cache.VeyraBitmapPool.defaultInstance
        val current = liveStrokeBitmap
        if (current != null && !current.isRecycled && current.width == width && current.height == height) {
            return current
        }
        current?.let { pool.release(it) }
        val newBmp = pool.acquire(width, height, Bitmap.Config.ARGB_8888)
        newBmp.eraseColor(android.graphics.Color.TRANSPARENT)
        liveStrokeBitmap = newBmp
        liveStrokeCanvas = Canvas(newBmp)
        return newBmp
    }

    fun createNewDocument(settings: DocumentSettings, name: String = "LIVINX Ilustración") {
        clearCurrentDocumentBitmaps()

        val newDoc = Document(
            id = System.currentTimeMillis(),
            name = name.ifBlank { "Ilustración Sin Título" },
            settings = settings,
            layers = listOf(
                Layer(id = 1L, name = "Fondo", visible = true),
                Layer(id = 2L, name = "Capa 1", visible = true)
            ),
            activeLayerId = 2L
        )

        // Initialize layer bitmaps
        for (layer in newDoc.layers) {
            val bmp = drawingEngine.createLayerBitmap(settings.width, settings.height)
            if (layer.id == 1L && settings.backgroundColor != Color.Transparent) {
                val canvas = Canvas(bmp)
                canvas.drawColor(android.graphics.Color.WHITE)
            }
            layer.bitmap = bmp
        }

        document = newDoc
        perspectiveState.tool.resize(settings.width.toFloat(), settings.height.toFloat())
        perspectiveState.invalidate()
        textLayers.clear()
        activeAdjustments.clear()
        previewAdjustment = null

        // Recreate composite bitmap
        compositeBitmap = drawingEngine.createLayerBitmap(settings.width, settings.height)

        historyManager.clear()
        historyIndex = -1
        historyEntryCount = 0
        resetSaveTrackingForDocument(newDoc, alreadySavedOnDisk = false)

        saveStateToHistory()
        invalidateComposite()
        resetView()

        currentScreen = com.example.model.AppScreen.EDITOR
        saveCurrentProject(showToast = false)
    }

    fun invalidateComposite(dirtyRect: android.graphics.Rect? = null) {
        val doc = document ?: return
        val w = doc.settings.width
        val h = doc.settings.height

        var front = compositeBitmap
        val hadValidFront = front != null && !front.isRecycled && front.width == w && front.height == h
        if (!hadValidFront) {
            front?.let { com.example.brushengine.veyra.cache.VeyraBitmapPool.defaultInstance.release(it) }
            front = drawingEngine.createLayerBitmap(w, h)
            compositeBitmap = front
        }

        var back = compositeBackBuffer
        if (back == null || back.isRecycled || back.width != w || back.height != h) {
            back?.let { com.example.brushengine.veyra.cache.VeyraBitmapPool.defaultInstance.release(it) }
            back = drawingEngine.createLayerBitmap(w, h)
            compositeBackBuffer = back
        }

        val renderTarget = back!!
        drawingEngine.renderComposite(
            document = doc,
            destBitmap = renderTarget,
            activeStroke = if (isDrawing && selectedTool == Tool.SMUDGE) activeStrokePoints else null,
            activeBrush = activeBrush,
            pressureCurve = tabletSettings.pressureCurve,
            textItems = textLayers,
            previewAdjustment = previewAdjustment,
            mangaFrames = mangaFrames,
            speechBalloons = speechBalloons,
            layerContentVersions = layerContentVersions,
            dirtyRect = if (hadValidFront) dirtyRect else null,
            previousComposite = if (hadValidFront) front else null
        )

        // Swap front and back buffer atomically so Compose always displays a complete, non-tearing frame
        compositeBitmap = renderTarget
        compositeBackBuffer = front
        compositeVersion++
    }

    fun resetView() {
        zoom = 1f
        panOffset = Offset.Zero
        canvasRotation = 0f
        isFlippedHorizontally = false
        isFlippedVertically = false
    }

    fun flipCanvasHorizontally() {
        isFlippedHorizontally = !isFlippedHorizontally
        triggerGestureFeedback(if (isFlippedHorizontally) "Espejo Horizontal Activo" else "Espejo Desactivado")
    }

    fun flipCanvasVertically() {
        isFlippedVertically = !isFlippedVertically
        triggerGestureFeedback(if (isFlippedVertically) "Espejo Vertical Activo" else "Espejo Desactivado")
    }

    fun selectTool(tool: Tool) {
        if (selectedTool == Tool.FREE_TRANSFORM && tool != Tool.FREE_TRANSFORM) {
            if (transformSession != null) {
                commitTransform()
            }
        }
        if (selectedTool == Tool.MOVE && tool != Tool.MOVE) {
            if (transformSession != null) {
                commitTransform()
            }
        }
        selectedTool = tool
        if (tool == Tool.ERASER) {
            activeBrush = activeBrush.copy(isEraser = true)
        } else if (tool == Tool.BRUSH || tool == Tool.PENCIL) {
            activeBrush = activeBrush.copy(isEraser = false)
        } else if (tool == Tool.FREE_TRANSFORM) {
            startFreeTransform()
        } else if (tool == Tool.MOVE) {
            startMoveSession()
        }
    }

    val adjustments = androidx.compose.runtime.mutableStateMapOf<AdjustmentType, Float>()

    val brushSize get() = activeBrush.size
    val brushOpacity get() = activeBrush.opacity
    val brushSmoothing get() = activeBrush.smoothing

    val undoCount get() = (historyIndex + 1).coerceAtLeast(0)
    val redoCount get() = (historyEntryCount - 1 - historyIndex).coerceAtLeast(0)

    fun setBrushSize(size: Float) {
        activeBrush = activeBrush.copy(size = size)
    }

    fun setBrushOpacity(opacity: Float) {
        activeBrush = activeBrush.copy(opacity = opacity)
    }

    fun setBrushSmoothing(smoothing: Float) {
        activeBrush = activeBrush.copy(smoothing = smoothing)
    }

    fun setBrushEdgeMode(mode: com.example.model.BrushEdgeMode) {
        val updated = activeBrush.withEdgeMode(mode)
        activeBrush = updated
        if (updated.category == BrushCategory.CUSTOM || updated.customCategory != null) {
            saveBrushPreset(updated)
        }
        triggerGestureFeedback("Estado: ${mode.label}")
    }

    fun selectBrush(preset: BrushPreset) {
        activeBrush = preset
        selectedTool = if (preset.isEraser) Tool.ERASER else Tool.BRUSH
    }

    fun selectColor(color: Color) {
        currentColor = color
        activeBrush = activeBrush.copy(color = color)
        if (!recentColors.contains(color)) {
            recentColors.add(0, color)
            if (recentColors.size > 24) recentColors.removeAt(recentColors.lastIndex)
        }
    }

    fun setColor(color: Color) {
        selectColor(color)
    }

    fun swapPrimarySecondaryColors() {
        swapColors()
    }

    fun resetToDefaultColors() {
        currentColor = Color.Black
        secondaryColor = Color.White
        activeBrush = activeBrush.copy(color = Color.Black)
        triggerGestureFeedback("Colores Restablecidos (Negro / Blanco)")
    }

    fun toggleFavoriteColor(color: Color) {
        if (favoriteColors.contains(color)) {
            favoriteColors.remove(color)
            triggerGestureFeedback("Color eliminado de favoritos")
        } else {
            favoriteColors.add(0, color)
            triggerGestureFeedback("Color añadido a favoritos ★")
        }
    }

    fun addFavoriteColor(color: Color) {
        if (!favoriteColors.contains(color)) {
            favoriteColors.add(0, color)
            triggerGestureFeedback("Color añadido a favoritos ★")
        }
    }

    fun removeFavoriteColor(color: Color) {
        favoriteColors.remove(color)
    }

    fun createPalette(name: String, initialColors: List<Color> = emptyList()) {
        val newPal = com.example.model.ColorPalette(
            id = java.util.UUID.randomUUID().toString(),
            name = name.ifBlank { "Nueva Paleta" },
            colors = if (initialColors.isEmpty()) listOf(currentColor) else initialColors,
            isBuiltIn = false
        )
        palettes.add(0, newPal)
        activePaletteId = newPal.id
        triggerGestureFeedback("Paleta '${newPal.name}' creada")
    }

    fun deletePalette(paletteId: String) {
        val idx = palettes.indexOfFirst { it.id == paletteId }
        if (idx != -1 && !palettes[idx].isBuiltIn) {
            val name = palettes[idx].name
            palettes.removeAt(idx)
            if (activePaletteId == paletteId) {
                activePaletteId = palettes.firstOrNull()?.id ?: "manga_shonen"
            }
            triggerGestureFeedback("Paleta '$name' eliminada")
        }
    }

    fun duplicatePalette(paletteId: String) {
        val original = palettes.find { it.id == paletteId } ?: return
        val duplicate = com.example.model.ColorPalette(
            id = java.util.UUID.randomUUID().toString(),
            name = "${original.name} (Copia)",
            colors = original.colors.toList(),
            isBuiltIn = false
        )
        val idx = palettes.indexOf(original)
        if (idx != -1) palettes.add(idx + 1, duplicate) else palettes.add(duplicate)
        activePaletteId = duplicate.id
        triggerGestureFeedback("Paleta '${duplicate.name}' duplicada")
    }

    fun renamePalette(paletteId: String, newName: String) {
        val idx = palettes.indexOfFirst { it.id == paletteId }
        if (idx != -1 && !palettes[idx].isBuiltIn && newName.isNotBlank()) {
            palettes[idx] = palettes[idx].copy(name = newName.trim())
            triggerGestureFeedback("Paleta renombrada a '$newName'")
        }
    }

    fun addColorToActivePalette(color: Color) {
        val idx = palettes.indexOfFirst { it.id == activePaletteId }
        if (idx != -1) {
            val currentList = palettes[idx].colors.toMutableList()
            if (!currentList.contains(color)) {
                currentList.add(color)
                palettes[idx] = palettes[idx].copy(colors = currentList)
                triggerGestureFeedback("Muestra añadida a la paleta")
            }
        }
    }

    fun removeColorFromPalette(paletteId: String, colorIndex: Int) {
        val idx = palettes.indexOfFirst { it.id == paletteId }
        if (idx != -1) {
            val currentList = palettes[idx].colors.toMutableList()
            if (colorIndex in currentList.indices) {
                currentList.removeAt(colorIndex)
                palettes[idx] = palettes[idx].copy(colors = currentList)
                triggerGestureFeedback("Muestra eliminada")
            }
        }
    }

    fun importPaletteFromJson(jsonStr: String): Boolean {
        val pal = com.example.model.PaletteJsonSerializer.importFromJson(jsonStr)
        return if (pal != null) {
            palettes.add(0, pal)
            activePaletteId = pal.id
            triggerGestureFeedback("Paleta '${pal.name}' importada exitosamente")
            true
        } else {
            false
        }
    }

    fun importPaletteFromHexText(name: String, text: String): Boolean {
        val pal = com.example.model.PaletteJsonSerializer.importFromHexList(name, text)
        palettes.add(0, pal)
        activePaletteId = pal.id
        triggerGestureFeedback("Paleta '${pal.name}' importada con ${pal.colors.size} colores")
        return true
    }

    fun exportPaletteToJson(palette: com.example.model.ColorPalette): String {
        return com.example.model.PaletteJsonSerializer.exportToJson(palette)
    }

    fun sampleCanvasColorAt(docX: Int, docY: Int, mode: com.example.model.EyedropperSampleMode = eyedropperSampleMode): Color {
        val doc = document ?: return Color.Black
        if (docX !in 0 until doc.settings.width || docY !in 0 until doc.settings.height) {
            return Color.Black
        }

        return when (mode) {
            com.example.model.EyedropperSampleMode.ALL_VISIBLE_LAYERS -> {
                compositeBitmap?.let { bmp ->
                    if (!bmp.isRecycled && docX < bmp.width && docY < bmp.height) {
                        drawingEngine.sampleColorAt(bmp, docX, docY)
                    } else Color.Black
                } ?: Color.Black
            }
            com.example.model.EyedropperSampleMode.CURRENT_LAYER -> {
                val activeLayer = doc.layers.find { it.id == doc.activeLayerId }
                val layerBmp = activeLayer?.bitmap
                if (layerBmp != null && !layerBmp.isRecycled && docX < layerBmp.width && docY < layerBmp.height) {
                    drawingEngine.sampleColorAt(layerBmp, docX, docY)
                } else Color.Transparent
            }
        }
    }

    fun selectShape(shape: ShapeType) {
        selectedShape = shape
        selectTool(Tool.SHAPES)
    }

    fun setAdjustment(type: AdjustmentType, value: Float) {
        adjustments[type] = value
        previewAdjustment = Adjustment(type, value)
        invalidateComposite()
    }

    fun resetAdjustments() {
        adjustments.clear()
        previewAdjustment = null
        invalidateComposite()
    }

    fun applyAdjustmentsToActiveLayer() {
        val doc = document ?: return
        val activeLayer = doc.layers.find { it.id == doc.activeLayerId } ?: return
        val bmp = activeLayer.bitmap ?: return
        historyManager.markLayerLiveMutated(activeLayer.id)
        // Render adjustments into layer bitmap
        for ((type, value) in adjustments) {
            drawingEngine.applyAdjustmentToBitmap(bmp, Adjustment(type, value))
        }
        adjustments.clear()
        previewAdjustment = null
        bumpLayerContentVersion(activeLayer.id)
        thumbnailManager.markDirty(activeLayer.id)
        saveStateToHistory(changedLayerIds = setOf(activeLayer.id))
        invalidateComposite()
    }


    fun swapColors() {
        val temp = currentColor
        currentColor = secondaryColor
        secondaryColor = temp
        activeBrush = activeBrush.copy(color = currentColor)
    }

    var gestureFeedbackMessage by mutableStateOf<String?>(null)

    fun triggerGestureFeedback(msg: String) {
        gestureFeedbackMessage = msg
    }

    fun cancelCurrentStroke() {
        if (isDrawing) {
            drawingEngine.strokeRenderer.cancel()
            liveStrokeBitmap?.eraseColor(android.graphics.Color.TRANSPARENT)
            isDrawing = false
            activeStrokePoints.clear()
            smudgeCarriedColor = null
            smudgeLastAnchor = null
            liveStrokeVersion++
            invalidateComposite()
        }
        shapeStartPoint = null
        shapeEndPoint = null
    }

    // ============================================================
    // 🎨 DRAWING & GESTURE PIPELINE (STROKERENDERER ZERO-LATENCY)
    // ============================================================

    fun onTouchDown(point: Offset, pressure: Float = 1f, tiltX: Float = 0f, tiltY: Float = 0f) {
        var doc = document ?: return

        // In animation mode, ensure a cel exists on the current frame or add one automatically
        if (doc.projectType == ProjectType.ANIMATION) {
            val activeFolder = doc.animationFolders.find { it.id == doc.activeAnimationFolderId }
                ?: doc.animationFolders.firstOrNull()
            if (activeFolder != null) {
                val existingCel = activeFolder.cels.find { doc.currentFrameIndex >= it.frameIndex && doc.currentFrameIndex < (it.frameIndex + it.durationFrames) }
                if (existingCel == null) {
                    addBlankCelToCurrentFrame()
                    doc = document ?: return
                }
            }
        }

        val activeLayer = doc.layers.find { it.id == doc.activeLayerId } ?: return
        if (activeLayer.locked || !activeLayer.visible) return

        val strokePoint = StrokePoint(point.x, point.y, pressure, tiltX, tiltY)
        val selectionPath = if (isSelectionActive && selectionData.points.size >= 3) {
            drawingEngine.createPathFromPoints(selectionData.points)
        } else {
            null
        }

        when (selectedTool) {
            Tool.BRUSH, Tool.PENCIL -> {
                isDrawing = true
                val editingMask = activeLayer.isMaskActive && activeLayer.maskBitmap != null
                val targetBmp = if (editingMask) {
                    activeLayer.maskBitmap!!
                } else {
                    drawingEngine.ensureLayerBitmap(activeLayer, doc.settings.width, doc.settings.height)
                }
                historyManager.markLayerLiveMutated(activeLayer.id, isMask = editingMask)
                drawingEngine.strokeRenderer.begin(
                    layer = targetBmp,
                    preset = activeBrush,
                    pressureCurve = tabletSettings.pressureCurve,
                    smoothing = activeBrush.smoothing,
                    alphaLocked = if (editingMask) false else activeLayer.alphaLocked,
                    selectionPath = selectionPath
                )
                drawingEngine.strokeRenderer.addPoint(point.x, point.y, pressure, tiltX)
                liveStrokeVersion++
                if (activeBrush.isEraser) {
                    bumpLayerContentVersion(activeLayer.id, isMask = editingMask)
                    invalidateComposite()
                }
            }
            Tool.ERASER -> {
                isDrawing = true
                val editingMask = activeLayer.isMaskActive && activeLayer.maskBitmap != null
                val targetBmp = if (editingMask) {
                    activeLayer.maskBitmap!!
                } else {
                    drawingEngine.ensureLayerBitmap(activeLayer, doc.settings.width, doc.settings.height)
                }
                historyManager.markLayerLiveMutated(activeLayer.id, isMask = editingMask)
                val eraserBrush = activeBrush.copy(isEraser = true)
                drawingEngine.strokeRenderer.begin(
                    layer = targetBmp,
                    preset = eraserBrush,
                    pressureCurve = tabletSettings.pressureCurve,
                    smoothing = activeBrush.smoothing,
                    alphaLocked = false,
                    selectionPath = selectionPath
                )
                drawingEngine.strokeRenderer.addPoint(point.x, point.y, pressure, tiltX)
                liveStrokeVersion++
                bumpLayerContentVersion(activeLayer.id, isMask = editingMask)
                invalidateComposite()
            }
            Tool.SMUDGE -> {
                isDrawing = true
                activeStrokePoints.clear()
                activeStrokePoints.add(strokePoint)
                smudgeCarriedColor = null
                smudgeLastAnchor = strokePoint
                historyManager.markLayerLiveMutated(activeLayer.id)
                smudgeCarriedColor = drawingEngine.applySmudgeStrokeToLayer(
                    layer = activeLayer,
                    docWidth = doc.settings.width,
                    docHeight = doc.settings.height,
                    points = listOf(strokePoint),
                    brush = activeBrush,
                    pressureCurve = tabletSettings.pressureCurve,
                    selectionPoints = if (isSelectionActive) selectionData.points else null,
                    initialCarriedColor = null
                )
                bumpLayerContentVersion(activeLayer.id)
                invalidateComposite()
            }
            Tool.LASSO -> {
                activeLassoPoints.clear()
                activeLassoPoints.add(com.example.model.PointF(point.x, point.y))
            }
            Tool.SELECT -> {
                shapeStartPoint = point
                shapeEndPoint = point
            }
            Tool.MAGIC_WAND -> {
                selectByMagicWand(point.x.toInt(), point.y.toInt(), fillSettings.tolerance)
            }
            Tool.MOVE -> {
                if (transformSession == null || transformSession?.isMoveOnly != true) {
                    startMoveSession()
                }
                transformSession?.startDrag(TransformHandleType.BODY, com.example.model.PointF(point.x, point.y))
                transformVersion++
            }
            Tool.FREE_TRANSFORM -> {
                if (transformSession == null || transformSession?.isMoveOnly == true) {
                    startFreeTransform()
                }
                val tolerance = (36f / zoom).coerceIn(12f, 150f)
                val hit = transformSession?.hitTest(com.example.model.PointF(point.x, point.y), tolerance)
                    ?: TransformHandleType.NONE
                val handleToDrag = if (hit != TransformHandleType.NONE) hit else TransformHandleType.BODY
                transformSession?.startDrag(handleToDrag, com.example.model.PointF(point.x, point.y))
                transformVersion++
            }
            Tool.TRANSFORM, Tool.PERSPECTIVE -> {
                if (!isTransformActive) {
                    initPerspectiveQuad()
                }
            }
            Tool.SHAPES -> {
                shapeStartPoint = point
                shapeEndPoint = point
            }
            Tool.FILL -> {
                if (isSelectionActive && selectionData.points.size >= 3) {
                    fillCurrentSelection()
                } else {
                    historyManager.markLayerLiveMutated(activeLayer.id)
                    drawingEngine.executeFloodFill(
                        layer = activeLayer,
                        docWidth = doc.settings.width,
                        docHeight = doc.settings.height,
                        startX = point.x.toInt(),
                        startY = point.y.toInt(),
                        fillColor = currentColor,
                        tolerance = fillSettings.tolerance,
                        areaScaling = 1,
                        sampleBitmap = if (fillSettings.sampleAllLayers) compositeBitmap else null
                    )
                    bumpLayerContentVersion(activeLayer.id)
                    thumbnailManager.markDirty(activeLayer.id)
                    saveStateToHistory(changedLayerIds = setOf(activeLayer.id))
                    invalidateComposite()
                }
            }
            Tool.COLOR_PICKER -> {
                val comp = compositeBitmap ?: return
                val sampled = drawingEngine.sampleColorAt(comp, point.x.toInt(), point.y.toInt())
                selectColor(sampled)
            }
            Tool.GRADIENT -> {
                shapeStartPoint = point
                shapeEndPoint = point
            }
            Tool.MANGA_TONE -> {
                applyMangaTone(mangaToneConfig)
            }
            else -> {}
        }
    }

    fun onTouchMoveBatch(
        pointsX: FloatArray,
        pointsY: FloatArray,
        pressures: FloatArray,
        tilts: FloatArray,
        count: Int
    ) {
        if (!isDrawing || count <= 0) return
        when (selectedTool) {
            Tool.BRUSH, Tool.PENCIL, Tool.ERASER -> {
                for (i in 0 until count) {
                    drawingEngine.strokeRenderer.addPoint(pointsX[i], pointsY[i], pressures[i], tilts[i])
                }
                liveStrokeVersion++
                if (selectedTool == Tool.ERASER || activeBrush.isEraser) {
                    document?.let { d ->
                        d.layers.find { it.id == d.activeLayerId }?.let { active ->
                            bumpLayerContentVersion(active.id, isMask = active.isMaskActive && active.maskBitmap != null)
                        }
                    }
                    invalidateComposite()
                }
            }
            Tool.SMUDGE -> {
                val doc = document ?: return
                val activeLayer = doc.layers.find { it.id == doc.activeLayerId } ?: return
                val delta = ArrayList<StrokePoint>(count + 1)
                smudgeLastAnchor?.let { delta.add(it) }
                for (i in 0 until count) {
                    val pt = StrokePoint(pointsX[i], pointsY[i], pressures[i], tilts[i], 0f)
                    activeStrokePoints.add(pt)
                    delta.add(pt)
                }
                if (delta.isNotEmpty()) {
                    smudgeCarriedColor = drawingEngine.applySmudgeStrokeToLayer(
                        layer = activeLayer,
                        docWidth = doc.settings.width,
                        docHeight = doc.settings.height,
                        points = delta,
                        brush = activeBrush,
                        pressureCurve = tabletSettings.pressureCurve,
                        selectionPoints = if (isSelectionActive) selectionData.points else null,
                        initialCarriedColor = smudgeCarriedColor
                    )
                    smudgeLastAnchor = delta.last()
                    bumpLayerContentVersion(activeLayer.id)
                    invalidateComposite()
                }
            }
            else -> {
                onTouchMove(Offset(pointsX[count - 1], pointsY[count - 1]), pressures[count - 1], tilts[count - 1], 0f)
            }
        }
    }

    fun onTouchMove(point: Offset, pressure: Float = 1f, tiltX: Float = 0f, tiltY: Float = 0f) {
        when (selectedTool) {
            Tool.BRUSH, Tool.PENCIL, Tool.ERASER -> {
                if (!isDrawing) return
                drawingEngine.strokeRenderer.addPoint(point.x, point.y, pressure, tiltX)
                liveStrokeVersion++
                if (selectedTool == Tool.ERASER || activeBrush.isEraser) {
                    document?.let { d ->
                        d.layers.find { it.id == d.activeLayerId }?.let { active ->
                            bumpLayerContentVersion(active.id, isMask = active.isMaskActive && active.maskBitmap != null)
                        }
                    }
                    invalidateComposite()
                }
            }
            Tool.SMUDGE -> {
                if (!isDrawing) return
                val doc = document ?: return
                val activeLayer = doc.layers.find { it.id == doc.activeLayerId } ?: return
                val pt = StrokePoint(point.x, point.y, pressure, tiltX, tiltY)
                activeStrokePoints.add(pt)
                val delta = ArrayList<StrokePoint>(2)
                smudgeLastAnchor?.let { delta.add(it) }
                delta.add(pt)
                smudgeCarriedColor = drawingEngine.applySmudgeStrokeToLayer(
                    layer = activeLayer,
                    docWidth = doc.settings.width,
                    docHeight = doc.settings.height,
                    points = delta,
                    brush = activeBrush,
                    pressureCurve = tabletSettings.pressureCurve,
                    selectionPoints = if (isSelectionActive) selectionData.points else null,
                    initialCarriedColor = smudgeCarriedColor
                )
                smudgeLastAnchor = pt
                bumpLayerContentVersion(activeLayer.id)
                invalidateComposite()
            }
            Tool.LASSO -> {
                activeLassoPoints.add(com.example.model.PointF(point.x, point.y))
            }
            Tool.SELECT -> {
                shapeEndPoint = point
            }
            Tool.SHAPES, Tool.GRADIENT -> {
                shapeEndPoint = point
            }
            Tool.MOVE, Tool.FREE_TRANSFORM -> {
                transformSession?.onDrag(com.example.model.PointF(point.x, point.y))
                transformVersion++
            }
            Tool.COLOR_PICKER -> {
                val comp = compositeBitmap ?: return
                val sampled = drawingEngine.sampleColorAt(comp, point.x.toInt(), point.y.toInt())
                currentColor = sampled
            }
            else -> {}
        }
    }

    fun onTouchUp() {
        val doc = document ?: return
        val activeLayer = doc.layers.find { it.id == doc.activeLayerId } ?: return

        when (selectedTool) {
            Tool.BRUSH, Tool.PENCIL, Tool.ERASER -> {
                if (isDrawing) {
                    isDrawing = false
                    val area = drawingEngine.strokeRenderer.end()
                    liveStrokeVersion++
                    if (area != null) {
                        val editingMask = activeLayer.isMaskActive && activeLayer.maskBitmap != null
                        bumpLayerContentVersion(activeLayer.id, isMask = editingMask)
                        if (editingMask) {
                            thumbnailManager.markMaskDirty(activeLayer.id)
                        } else {
                            thumbnailManager.markDirty(activeLayer.id)
                        }
                        saveStateToHistory(
                            changedLayerIds = if (editingMask) emptySet() else setOf(activeLayer.id),
                            changedMaskIds = if (editingMask) setOf(activeLayer.id) else emptySet(),
                            dirtyRect = area
                        )
                        invalidateComposite(
                            dirtyRect = if (selectedTool == Tool.ERASER || activeBrush.isEraser) null else area
                        )
                        compositeBitmap?.let { timelapseManager.captureFrameOnStrokeCommit(it) }
                    } else {
                        invalidateComposite()
                    }
                }
            }
            Tool.SMUDGE -> {
                if (isDrawing) {
                    isDrawing = false
                    smudgeCarriedColor = null
                    smudgeLastAnchor = null
                    activeStrokePoints.clear()
                    bumpLayerContentVersion(activeLayer.id)
                    thumbnailManager.markDirty(activeLayer.id)
                    saveStateToHistory(changedLayerIds = setOf(activeLayer.id))
                    invalidateComposite()
                    compositeBitmap?.let { timelapseManager.captureFrameOnStrokeCommit(it) }
                }
            }
            Tool.LASSO -> {
                if (activeLassoPoints.size > 2) {
                    val rawPts = activeLassoPoints.toList()
                    val smoothedPts = com.example.engine.LassoEngine.smoothLassoPoints(rawPts)
                    val finalPoints = if (selectionData.isActive && selectionData.points.isNotEmpty()) {
                        com.example.engine.LassoEngine.combineSelection(
                            existingPoints = selectionData.points,
                            newPoints = smoothedPts,
                            mode = currentSelectionMode
                        )
                    } else {
                        smoothedPts
                    }

                    if (finalPoints.isNotEmpty()) {
                        selectionData = com.example.model.SelectionData(
                            points = finalPoints,
                            isActive = true,
                            isLasso = true,
                            selectionMode = currentSelectionMode
                        )
                        triggerGestureFeedback("Lazo: ${finalPoints.size} nodos")
                    } else {
                        clearSelection()
                    }
                    activeLassoPoints.clear()
                }
            }
            Tool.SELECT -> {
                val start = shapeStartPoint
                val end = shapeEndPoint
                if (start != null && end != null) {
                    val minX = minOf(start.x, end.x)
                    val maxX = maxOf(start.x, end.x)
                    val minY = minOf(start.y, end.y)
                    val maxY = maxOf(start.y, end.y)
                    val pts = listOf(
                        com.example.model.PointF(minX, minY),
                        com.example.model.PointF(maxX, minY),
                        com.example.model.PointF(maxX, maxY),
                        com.example.model.PointF(minX, maxY)
                    )
                    selectionData = com.example.model.SelectionData(
                        points = pts,
                        isActive = true,
                        isLasso = false
                    )
                    shapeStartPoint = null
                    shapeEndPoint = null
                    triggerGestureFeedback("Selección Rectangular")
                }
            }
            Tool.SHAPES -> {
                val start = shapeStartPoint
                val end = shapeEndPoint
                if (start != null && end != null) {
                    historyManager.markLayerLiveMutated(activeLayer.id)
                    drawingEngine.drawShapeOnLayer(
                        layer = activeLayer,
                        docWidth = doc.settings.width,
                        docHeight = doc.settings.height,
                        shapeType = selectedShape,
                        startX = start.x,
                        startY = start.y,
                        endX = end.x,
                        endY = end.y,
                        brush = activeBrush,
                        isFilled = fillSettings.mode == FillMode.SOLID,
                        style = com.example.model.ShapeStyle.BRUSH
                    )
                    shapeStartPoint = null
                    shapeEndPoint = null
                    bumpLayerContentVersion(activeLayer.id)
                    thumbnailManager.markDirty(activeLayer.id)
                    saveStateToHistory(changedLayerIds = setOf(activeLayer.id))
                    invalidateComposite()
                    compositeBitmap?.let { timelapseManager.captureFrameOnStrokeCommit(it) }
                }
            }
            Tool.GRADIENT -> {
                val start = shapeStartPoint
                val end = shapeEndPoint
                if (start != null && end != null) {
                    historyManager.markLayerLiveMutated(activeLayer.id)
                    drawingEngine.executeGradientFill(
                        layer = activeLayer,
                        docWidth = doc.settings.width,
                        docHeight = doc.settings.height,
                        x1 = start.x,
                        y1 = start.y,
                        x2 = end.x,
                        y2 = end.y,
                        fillSettings = fillSettings.copy(color1 = currentColor, color2 = secondaryColor)
                    )
                    shapeStartPoint = null
                    shapeEndPoint = null
                    bumpLayerContentVersion(activeLayer.id)
                    thumbnailManager.markDirty(activeLayer.id)
                    saveStateToHistory(changedLayerIds = setOf(activeLayer.id))
                    invalidateComposite()
                }
            }
            Tool.MOVE -> {
                if (transformSession != null && transformSession?.isMoveOnly == true) {
                    val session = transformSession!!
                    historyManager.markLayerLiveMutated(activeLayer.id)
                    val newPoints = TransformEngine.commitSession(
                        session = session,
                        layer = activeLayer,
                        docWidth = doc.settings.width,
                        docHeight = doc.settings.height
                    )
                    if (newPoints != null && newPoints.isNotEmpty()) {
                        selectionData = selectionData.copy(points = newPoints)
                    }
                    transformSession = null
                    bumpLayerContentVersion(activeLayer.id)
                    thumbnailManager.markDirty(activeLayer.id)
                    saveStateToHistory(changedLayerIds = setOf(activeLayer.id))
                    invalidateComposite()
                    triggerGestureFeedback(if (isSelectionActive) "Selección Movida" else "Capa Movida")
                }
            }
            Tool.FREE_TRANSFORM -> {
                transformSession?.dragStartHandle = TransformHandleType.NONE
            }
            else -> {}
        }
    }

    fun commitLiveStrokeToLayer() {
        val doc = document ?: return
        val activeLayer = doc.layers.find { it.id == doc.activeLayerId } ?: return
        val strokeBmp = liveStrokeBitmap
        val editingMask = activeLayer.isMaskActive && activeLayer.maskBitmap != null
        historyManager.markLayerLiveMutated(activeLayer.id, isMask = editingMask)
        if (strokeBmp != null && !strokeBmp.isRecycled) {
            val targetBmp = if (editingMask) {
                activeLayer.maskBitmap!!
            } else {
                drawingEngine.ensureLayerBitmap(activeLayer, doc.settings.width, doc.settings.height)
            }
            val canvas = Canvas(targetBmp)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG or Paint.FILTER_BITMAP_FLAG)
            if (!editingMask && activeLayer.alphaLocked) {
                paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
            }
            canvas.drawBitmap(strokeBmp, 0f, 0f, paint)
        }

        bumpLayerContentVersion(activeLayer.id, isMask = editingMask)
        if (editingMask) {
            thumbnailManager.markMaskDirty(activeLayer.id)
        } else {
            thumbnailManager.markDirty(activeLayer.id)
        }
        // 1. Re-render composite first so the screen has seamless pixel continuity
        invalidateComposite()
        saveStateToHistory(
            changedLayerIds = if (editingMask) emptySet() else setOf(activeLayer.id),
            changedMaskIds = if (editingMask) setOf(activeLayer.id) else emptySet()
        )

        // 2. Clear scratch buffer only after composite is updated
        strokeBmp?.eraseColor(android.graphics.Color.TRANSPARENT)
        isDrawing = false
        liveStrokeVersion++
        compositeBitmap?.let { timelapseManager.captureFrameOnStrokeCommit(it) }
    }

    // ============================================================
    // 🪄 SELECTION & PERSPECTIVE ACTIONS
    // ============================================================

    fun selectByMagicWand(startX: Int, startY: Int, tolerance: Float = 32f) {
        val doc = document ?: return
        val activeLayer = doc.layers.find { it.id == doc.activeLayerId } ?: return
        val pts = drawingEngine.findMagicWandSelection(
            layer = activeLayer,
            docWidth = doc.settings.width,
            docHeight = doc.settings.height,
            startX = startX,
            startY = startY,
            tolerance = tolerance,
            sampleAllLayersBitmap = if (fillSettings.sampleAllLayers) compositeBitmap else null
        )
        if (pts.isNotEmpty()) {
            selectionData = com.example.model.SelectionData(
                points = pts,
                wandPoints = pts,
                isActive = true,
                isWand = true
            )
            triggerGestureFeedback("Varita Mágica: ${pts.size} px seleccionados")
        } else {
            triggerGestureFeedback("Sin coincidencias")
        }
    }

    fun clearSelection() {
        selectionData = com.example.model.SelectionData()
        activeLassoPoints.clear()
        triggerGestureFeedback("Selección Desmarcada")
    }

    fun expandSelection(deltaPx: Float = 10f) {
        val doc = document ?: return
        if (selectionData.points.size >= 3) {
            val expanded = com.example.engine.LassoEngine.expandOrContract(
                points = selectionData.points,
                deltaPx = deltaPx,
                docWidth = doc.settings.width,
                docHeight = doc.settings.height
            )
            selectionData = selectionData.copy(points = expanded)
            invalidateComposite()
            triggerGestureFeedback("Expandir Selección +${deltaPx.toInt()}px")
        }
    }

    fun contractSelection(deltaPx: Float = 10f) {
        val doc = document ?: return
        if (selectionData.points.size >= 3) {
            val contracted = com.example.engine.LassoEngine.expandOrContract(
                points = selectionData.points,
                deltaPx = -deltaPx,
                docWidth = doc.settings.width,
                docHeight = doc.settings.height
            )
            selectionData = selectionData.copy(points = contracted)
            invalidateComposite()
            triggerGestureFeedback("Contraer Selección -${deltaPx.toInt()}px")
        }
    }

    fun smoothCurrentSelection() {
        if (selectionData.points.size >= 4) {
            val smoothed = com.example.engine.LassoEngine.smoothLassoPoints(selectionData.points)
            selectionData = selectionData.copy(points = smoothed)
            invalidateComposite()
            triggerGestureFeedback("Suavizado de Lazo Aplicado")
        }
    }

    fun invertSelection() {
        val doc = document ?: return
        val w = doc.settings.width.toFloat()
        val h = doc.settings.height.toFloat()
        if (selectionData.points.isEmpty()) {
            selectionData = selectionData.copy(
                points = listOf(
                    com.example.model.PointF(0f, 0f),
                    com.example.model.PointF(w, 0f),
                    com.example.model.PointF(w, h),
                    com.example.model.PointF(0f, h)
                ),
                isActive = true
            )
        } else {
            // Invert mathematically using difference against the full canvas bounding box
            val canvasBounds = listOf(
                com.example.model.PointF(0f, 0f),
                com.example.model.PointF(w, 0f),
                com.example.model.PointF(w, h),
                com.example.model.PointF(0f, h)
            )
            val inverted = com.example.engine.LassoEngine.combineSelection(
                existingPoints = canvasBounds,
                newPoints = selectionData.points,
                mode = com.example.model.SelectionMode.SUBTRACT
            )
            if (inverted.isNotEmpty()) {
                selectionData = selectionData.copy(points = inverted, isActive = true)
            } else {
                selectionData = selectionData.copy(isActive = !selectionData.isActive)
            }
        }
        invalidateComposite()
        triggerGestureFeedback("Invertir Selección")
    }

    fun copyPasteSelectionToNewLayer() {
        val doc = document ?: return
        val activeLayer = doc.layers.find { it.id == doc.activeLayerId } ?: return
        val srcBmp = activeLayer.bitmap ?: return
        val w = doc.settings.width
        val h = doc.settings.height

        val newLayerBmp = drawingEngine.createLayerBitmap(w, h)
        val canvas = android.graphics.Canvas(newLayerBmp)

        if (selectionData.points.size >= 3) {
            val path = android.graphics.Path().apply {
                val pts = selectionData.points
                moveTo(pts[0].x, pts[0].y)
                for (i in 1 until pts.size) {
                    lineTo(pts[i].x, pts[i].y)
                }
                close()
            }
            canvas.save()
            canvas.clipPath(path)
            canvas.drawBitmap(srcBmp, 0f, 0f, null)
            canvas.restore()
        } else {
            canvas.drawBitmap(srcBmp, 0f, 0f, null)
        }

        val newId = nextUniqueId()
        val newLayer = Layer(
            id = newId,
            name = "${activeLayer.name} - Copia",
            visible = true,
            opacity = activeLayer.opacity,
            blendMode = activeLayer.blendMode,
            bitmap = newLayerBmp
        )

        val idx = doc.layers.indexOfFirst { it.id == activeLayer.id }
        val newLayers = doc.layers.toMutableList().apply { add(idx + 1, newLayer) }
        document = doc.copy(layers = newLayers, activeLayerId = newId)

        bumpLayerContentVersion(newId)
        thumbnailManager.markDirty(newId)
        saveStateToHistory(changedLayerIds = setOf(newId))
        invalidateComposite()
        triggerGestureFeedback("Copiado y Pegado a Nueva Capa")
    }

    fun fillCurrentSelection() {
        val doc = document ?: return
        val activeLayer = doc.layers.find { it.id == doc.activeLayerId } ?: return
        if (selectionData.points.size >= 3) {
            historyManager.markLayerLiveMutated(activeLayer.id)
            drawingEngine.fillSelectionOnLayer(
                layer = activeLayer,
                docWidth = doc.settings.width,
                docHeight = doc.settings.height,
                points = selectionData.points,
                color = currentColor
            )
            bumpLayerContentVersion(activeLayer.id)
            thumbnailManager.markDirty(activeLayer.id)
            saveStateToHistory(changedLayerIds = setOf(activeLayer.id))
            invalidateComposite()
            triggerGestureFeedback("Selección Rellenada")
        }
    }

    fun clearSelectionPixels() {
        val doc = document ?: return
        val activeLayer = doc.layers.find { it.id == doc.activeLayerId } ?: return
        if (selectionData.points.size >= 3) {
            historyManager.markLayerLiveMutated(activeLayer.id)
            drawingEngine.clearSelectionOnLayer(
                layer = activeLayer,
                docWidth = doc.settings.width,
                docHeight = doc.settings.height,
                points = selectionData.points
            )
            bumpLayerContentVersion(activeLayer.id)
            thumbnailManager.markDirty(activeLayer.id)
            saveStateToHistory(changedLayerIds = setOf(activeLayer.id))
            invalidateComposite()
            triggerGestureFeedback("Pixeles de Selección Borrados")
        }
    }

    fun startMoveSession() {
        val doc = document ?: return
        val activeLayer = doc.layers.find { it.id == doc.activeLayerId } ?: return
        if (transformSession != null) {
            commitTransform()
        }
        val session = TransformEngine.createSession(
            layer = activeLayer,
            docWidth = doc.settings.width,
            docHeight = doc.settings.height,
            selectionPoints = if (isSelectionActive) selectionData.points else null,
            isMoveOnly = true
        )
        if (session != null) {
            transformSession = session
            isTransformActive = true
            transformVersion++
            invalidateComposite()
            triggerGestureFeedback(if (isSelectionActive) "Mover Selección" else "Mover Dibujo")
        }
    }

    fun startFreeTransform() {
        val doc = document ?: return
        val activeLayer = doc.layers.find { it.id == doc.activeLayerId } ?: return
        if (transformSession != null) {
            commitTransform()
        }
        val session = TransformEngine.createSession(
            layer = activeLayer,
            docWidth = doc.settings.width,
            docHeight = doc.settings.height,
            selectionPoints = if (isSelectionActive) selectionData.points else null,
            isMoveOnly = false
        )
        if (session != null) {
            transformSession = session
            isTransformActive = true
            transformVersion++
            invalidateComposite()
            triggerGestureFeedback(if (isSelectionActive) "Transformar Selección" else "Transformar Capa")
        }
    }

    fun commitTransform() {
        val session = transformSession ?: return
        val doc = document ?: return
        val activeLayer = doc.layers.find { it.id == doc.activeLayerId } ?: return
        historyManager.markLayerLiveMutated(activeLayer.id)
        val newPoints = TransformEngine.commitSession(
            session = session,
            layer = activeLayer,
            docWidth = doc.settings.width,
            docHeight = doc.settings.height
        )
        if (newPoints != null && newPoints.isNotEmpty()) {
            selectionData = selectionData.copy(points = newPoints)
        }
        transformSession = null
        isTransformActive = false
        transformVersion++
        bumpLayerContentVersion(activeLayer.id)
        thumbnailManager.markDirty(activeLayer.id)
        saveStateToHistory(changedLayerIds = setOf(activeLayer.id))
        invalidateComposite()
        triggerGestureFeedback("Transformación Aplicada")
    }

    fun cancelTransform() {
        val session = transformSession ?: return
        val doc = document ?: return
        val activeLayer = doc.layers.find { it.id == doc.activeLayerId } ?: return
        TransformEngine.cancelSession(session, activeLayer)
        transformSession = null
        isTransformActive = false
        transformVersion++
        invalidateComposite()
        triggerGestureFeedback("Transformación Cancelada")
    }

    fun flipTransformHorizontal() {
        transformSession?.let {
            it.isFlippedH = !it.isFlippedH
            transformVersion++
            triggerGestureFeedback(if (it.isFlippedH) "Volteado Horizontal" else "Orientación Normal")
        }
    }

    fun flipTransformVertical() {
        transformSession?.let {
            it.isFlippedV = !it.isFlippedV
            transformVersion++
            triggerGestureFeedback(if (it.isFlippedV) "Volteado Vertical" else "Orientación Normal")
        }
    }

    fun rotateTransformBy(degrees: Float) {
        transformSession?.let {
            it.rotationDegrees = (it.rotationDegrees + degrees) % 360f
            if (it.rotationDegrees < 0f) it.rotationDegrees += 360f
            transformVersion++
            triggerGestureFeedback("Rotado ${it.rotationDegrees.toInt()}°")
        }
    }

    fun toggleTransformProportional() {
        transformSession?.let {
            it.isProportional = !it.isProportional
            transformVersion++
            triggerGestureFeedback(if (it.isProportional) "Escala Proporcional" else "Escala Libre")
        }
    }

    fun resetTransform() {
        transformSession?.let {
            it.translationX = 0f
            it.translationY = 0f
            it.scaleX = 1f
            it.scaleY = 1f
            it.rotationDegrees = 0f
            it.isFlippedH = false
            it.isFlippedV = false
            transformVersion++
            triggerGestureFeedback("Transformación Restablecida")
        }
    }

    fun initPerspectiveQuad() {
        val doc = document ?: return
        val w = doc.settings.width.toFloat()
        val h = doc.settings.height.toFloat()
        val marginX = w * 0.1f
        val marginY = h * 0.1f
        val quad = com.example.model.PerspectiveQuad(
            tl = com.example.model.PointF(marginX, marginY),
            tr = com.example.model.PointF(w - marginX, marginY),
            br = com.example.model.PointF(w - marginX, h - marginY),
            bl = com.example.model.PointF(marginX, h - marginY)
        )
        perspectiveQuad = quad
        initialPerspectiveQuad = quad
        isTransformActive = true
        triggerGestureFeedback("Modo Perspectiva / Transformación Activo")
    }

    fun updatePerspectiveCorner(cornerIndex: Int, newPos: com.example.model.PointF) {
        perspectiveQuad = when (cornerIndex) {
            0 -> perspectiveQuad.copy(tl = newPos)
            1 -> perspectiveQuad.copy(tr = newPos)
            2 -> perspectiveQuad.copy(br = newPos)
            3 -> perspectiveQuad.copy(bl = newPos)
            else -> perspectiveQuad
        }
    }

    fun applyPerspectiveTransform() {
        val doc = document ?: return
        val activeLayer = doc.layers.find { it.id == doc.activeLayerId } ?: return
        historyManager.markLayerLiveMutated(activeLayer.id)
        drawingEngine.applyPerspectiveWarp(
            layer = activeLayer,
            docWidth = doc.settings.width,
            docHeight = doc.settings.height,
            srcQuad = initialPerspectiveQuad,
            dstQuad = perspectiveQuad
        )
        isTransformActive = false
        bumpLayerContentVersion(activeLayer.id)
        thumbnailManager.markDirty(activeLayer.id)
        saveStateToHistory(changedLayerIds = setOf(activeLayer.id))
        invalidateComposite()
        triggerGestureFeedback("Transformación de Perspectiva Aplicada")
    }

    fun cancelPerspectiveTransform() {
        isTransformActive = false
        triggerGestureFeedback("Transformación Cancelada")
    }

    // ============================================================
    // 🌸 MANGA SCREENTONES OPERATIONS
    // ============================================================

    fun applyMangaTone(config: com.example.model.MangaToneConfig = mangaToneConfig) {
        val doc = document ?: return
        val activeLayer = doc.layers.find { it.id == doc.activeLayerId } ?: return
        if (activeLayer.locked || !activeLayer.visible) return

        val selPoints = if (isSelectionActive && config.applyToSelectionOnly) {
            if (selectionData.wandPoints.isNotEmpty()) selectionData.wandPoints else selectionData.points
        } else null

        historyManager.markLayerLiveMutated(activeLayer.id)
        drawingEngine.applyMangaToneToLayer(
            layer = activeLayer,
            docWidth = doc.settings.width,
            docHeight = doc.settings.height,
            config = config,
            selectionPoints = selPoints
        )
        bumpLayerContentVersion(activeLayer.id)
        thumbnailManager.markDirty(activeLayer.id)
        saveStateToHistory(changedLayerIds = setOf(activeLayer.id))
        invalidateComposite()
        triggerGestureFeedback("Trama Manga Aplicada")
        toastMessage = "Trama Manga (${config.type.label}) aplicada"
    }

    fun convertActiveLayerToHalftone(
        frequencyLpi: Float = mangaToneConfig.frequencyLpi,
        angle: Float = mangaToneConfig.angle,
        dotShape: com.example.model.MangaToneDotShape = mangaToneConfig.dotShape
    ) {
        val doc = document ?: return
        val activeLayer = doc.layers.find { it.id == doc.activeLayerId } ?: return
        if (activeLayer.locked || !activeLayer.visible) return

        historyManager.markLayerLiveMutated(activeLayer.id)
        drawingEngine.convertLayerToMangaHalftone(
            layer = activeLayer,
            docWidth = doc.settings.width,
            docHeight = doc.settings.height,
            frequencyLpi = frequencyLpi,
            angle = angle,
            dotShape = dotShape,
            color = currentColor
        )
        bumpLayerContentVersion(activeLayer.id)
        thumbnailManager.markDirty(activeLayer.id)
        saveStateToHistory(changedLayerIds = setOf(activeLayer.id))
        invalidateComposite()
        triggerGestureFeedback("Capa Convertida a Trama Manga")
        toastMessage = "Capa convertida a trama de semitonos"
    }

    // ============================================================
    // 📑 LAYER MANAGEMENT
    // ============================================================

    fun addLayer() {
        val doc = document ?: return
        val newId = nextUniqueId()
        val activeIdx = doc.layers.indexOfFirst { it.id == doc.activeLayerId }
        val activeLayer = if (activeIdx >= 0) doc.layers[activeIdx] else null

        // If the active layer is clipped, the new layer created above it automatically continues the clipping mask chain
        val shouldAutoClip = activeLayer?.clipToBelow == true
        val newLayer = Layer(
            id = newId,
            name = "Capa ${doc.layers.size + 1}",
            visible = true,
            clipToBelow = shouldAutoClip
        )
        newLayer.bitmap = drawingEngine.createLayerBitmap(doc.settings.width, doc.settings.height)

        val newLayers = if (activeIdx >= 0 && activeIdx < doc.layers.size - 1) {
            doc.layers.toMutableList().apply { add(activeIdx + 1, newLayer) }
        } else {
            doc.layers + newLayer
        }

        document = doc.copy(
            layers = newLayers,
            activeLayerId = newId
        )
        bumpLayerContentVersion(newId)
        saveStateToHistory(changedLayerIds = emptySet(), changedMaskIds = emptySet())
        invalidateComposite()
        if (shouldAutoClip) {
            triggerGestureFeedback("Capa creada y recortada a la base")
        }
    }

    fun duplicateLayer(id: Long) {
        val doc = document ?: return
        val srcLayer = doc.layers.find { it.id == id } ?: return
        val newId = nextUniqueId()
        val copyBmp = srcLayer.bitmap?.let { src ->
            if (!src.isRecycled) {
                drawingEngine.createLayerBitmap(src.width, src.height).also { dst ->
                    Canvas(dst).drawBitmap(src, 0f, 0f, null)
                }
            } else null
        } ?: drawingEngine.createLayerBitmap(doc.settings.width, doc.settings.height)
        val copyMask = srcLayer.maskBitmap?.let { m ->
            if (!m.isRecycled) {
                drawingEngine.createLayerBitmap(m.width, m.height).also { dst ->
                    Canvas(dst).drawBitmap(m, 0f, 0f, null)
                }
            } else null
        }
        val newLayer = srcLayer.copy(
            id = newId,
            name = "${srcLayer.name} (Copia)",
            bitmap = copyBmp,
            maskBitmap = copyMask
        )
        val idx = doc.layers.indexOfFirst { it.id == id }
        val newLayers = doc.layers.toMutableList().apply { add(idx + 1, newLayer) }
        document = doc.copy(layers = newLayers, activeLayerId = newId)
        bumpLayerContentVersion(newId)
        if (copyMask != null) bumpLayerContentVersion(newId, isMask = true)
        thumbnailManager.markDirty(newId)
        saveStateToHistory(changedLayerIds = setOf(newId), changedMaskIds = if (copyMask != null) setOf(newId) else emptySet())
        invalidateComposite()
    }

    fun deleteLayer(id: Long) {
        val doc = document ?: return
        if (doc.layers.size <= 1) {
            toastMessage = "No se puede eliminar la única capa"
            return
        }
        val removed = doc.layers.find { it.id == id }
        val newLayers = doc.layers.filter { it.id != id }
        val newActiveId = if (doc.activeLayerId == id) newLayers.last().id else doc.activeLayerId
        document = doc.copy(layers = newLayers, activeLayerId = newActiveId)
        val pool = com.example.brushengine.veyra.cache.VeyraBitmapPool.defaultInstance
        removed?.bitmap?.let { pool.release(it) }
        removed?.maskBitmap?.let { pool.release(it) }
        thumbnailManager.invalidate(id)
        layerContentVersions.remove(id)
        maskContentVersions.remove(id)
        historyManager.markLayerLiveMutated(id, isMask = false)
        historyManager.markLayerLiveMutated(id, isMask = true)
        saveStateToHistory(changedLayerIds = emptySet(), changedMaskIds = emptySet())
        invalidateComposite()
    }

    fun moveLayerUp(id: Long) {
        val doc = document ?: return
        val list = doc.layers.toMutableList()
        val idx = list.indexOfFirst { it.id == id }
        if (idx < list.size - 1) {
            Collections.swap(list, idx, idx + 1)
            document = doc.copy(layers = list)
            saveStateToHistory(changedLayerIds = emptySet(), changedMaskIds = emptySet())
            invalidateComposite()
        }
    }

    fun moveLayerDown(id: Long) {
        val doc = document ?: return
        val list = doc.layers.toMutableList()
        val idx = list.indexOfFirst { it.id == id }
        if (idx > 0) {
            Collections.swap(list, idx, idx - 1)
            document = doc.copy(layers = list)
            saveStateToHistory(changedLayerIds = emptySet(), changedMaskIds = emptySet())
            invalidateComposite()
        }
    }

    fun toggleLayerVisibility(id: Long) {
        val doc = document ?: return
        document = doc.copy(
            layers = doc.layers.map { if (it.id == id) it.copy(visible = !it.visible) else it }
        )
        invalidateComposite()
    }

    fun toggleLayerLock(id: Long) {
        val doc = document ?: return
        document = doc.copy(
            layers = doc.layers.map { if (it.id == id) it.copy(locked = !it.locked) else it }
        )
    }

    fun toggleAlphaLock(id: Long) {
        val doc = document ?: return
        document = doc.copy(
            layers = doc.layers.map { if (it.id == id) it.copy(alphaLocked = !it.alphaLocked) else it }
        )
    }

    fun toggleClippingMask(id: Long) {
        val doc = document ?: return
        val layer = doc.layers.find { it.id == id } ?: return
        val newClipped = !layer.clipToBelow
        document = doc.copy(
            layers = doc.layers.map { if (it.id == id) it.copy(clipToBelow = newClipped) else it }
        )
        triggerGestureFeedback(if (newClipped) "Máscara de Recorte Activada" else "Máscara Desactivada")
        saveStateToHistory(changedLayerIds = emptySet(), changedMaskIds = emptySet())
        invalidateComposite()
    }

    fun createFolder(name: String = "Carpeta") {
        val doc = document ?: return
        val newFolder = LayerFolder(
            id = nextUniqueId(),
            name = "$name ${doc.folders.size + 1}",
            isExpanded = true,
            visible = true
        )
        document = doc.copy(folders = doc.folders + newFolder)
        toastMessage = "Carpeta '${newFolder.name}' creada"
        saveStateToHistory(changedLayerIds = emptySet(), changedMaskIds = emptySet())
    }

    fun deleteFolder(folderId: Long) {
        val doc = document ?: return
        val folder = doc.folders.find { it.id == folderId } ?: return
        // Unassign layers from this folder
        val updatedLayers = doc.layers.map {
            if (it.parentFolderId == folderId) it.copy(parentFolderId = null) else it
        }
        document = doc.copy(
            folders = doc.folders.filter { it.id != folderId },
            layers = updatedLayers
        )
        toastMessage = "Carpeta '${folder.name}' eliminada"
        saveStateToHistory(changedLayerIds = emptySet(), changedMaskIds = emptySet())
        invalidateComposite()
    }

    fun toggleFolderVisibility(folderId: Long) {
        val doc = document ?: return
        document = doc.copy(
            folders = doc.folders.map { if (it.id == folderId) it.copy(visible = !it.visible) else it }
        )
        invalidateComposite()
    }

    fun toggleFolderLock(folderId: Long) {
        val doc = document ?: return
        document = doc.copy(
            folders = doc.folders.map { if (it.id == folderId) it.copy(locked = !it.locked) else it }
        )
    }

    fun toggleFolderExpanded(folderId: Long) {
        val doc = document ?: return
        document = doc.copy(
            folders = doc.folders.map { if (it.id == folderId) it.copy(isExpanded = !it.isExpanded) else it }
        )
    }

    fun renameFolder(folderId: Long, newName: String) {
        val doc = document ?: return
        document = doc.copy(
            folders = doc.folders.map { if (it.id == folderId) it.copy(name = newName) else it }
        )
    }

    fun moveLayerToFolder(layerId: Long, folderId: Long?) {
        val doc = document ?: return
        document = doc.copy(
            layers = doc.layers.map { if (it.id == layerId) it.copy(parentFolderId = folderId) else it }
        )
        saveStateToHistory(changedLayerIds = emptySet(), changedMaskIds = emptySet())
        invalidateComposite()
    }

    fun importImageAsLayer(bitmap: Bitmap, name: String = "Imagen Importada") {
        val doc = document ?: return
        val docW = doc.settings.width
        val docH = doc.settings.height

        // Create a canvas-sized bitmap and scale/center the imported image
        val layerBmp = drawingEngine.createLayerBitmap(docW, docH)
        val canvas = android.graphics.Canvas(layerBmp)

        val srcW = bitmap.width.toFloat()
        val srcH = bitmap.height.toFloat()
        val scale = Math.min(docW.toFloat() / srcW, docH.toFloat() / srcH)
        val targetW = srcW * scale
        val targetH = srcH * scale
        val left = (docW - targetW) / 2f
        val top = (docH - targetH) / 2f

        val destRect = android.graphics.RectF(left, top, left + targetW, top + targetH)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(bitmap, null, destRect, paint)

        val newId = nextUniqueId()
        val newLayer = Layer(
            id = newId,
            name = name,
            visible = true,
            opacity = 1f,
            bitmap = layerBmp
        )

        document = doc.copy(
            layers = doc.layers + newLayer,
            activeLayerId = newId
        )
        bumpLayerContentVersion(newId)
        thumbnailManager.markDirty(newId)
        toastMessage = "Imagen importada como nueva capa"
        saveStateToHistory(changedLayerIds = setOf(newId))
        invalidateComposite()
    }

    fun importImageFromUri(uri: Uri, name: String = "Imagen Externa") {
        scope.launch(Dispatchers.IO) {
            try {
                val inputStream = context.contentResolver.openInputStream(uri)
                val bmp = android.graphics.BitmapFactory.decodeStream(inputStream)
                inputStream?.close()
                if (bmp != null) {
                    withContext(Dispatchers.Main) {
                        importImageAsLayer(bmp, name)
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        toastMessage = "No se pudo decodificar la imagen seleccionada"
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    toastMessage = "Error al importar imagen: ${e.message}"
                }
            }
        }
    }

    fun setLayerOpacity(id: Long, opacity: Float) {
        val doc = document ?: return
        document = doc.copy(
            layers = doc.layers.map { if (it.id == id) it.copy(opacity = opacity.coerceIn(0f, 1f)) else it }
        )
        invalidateComposite()
    }

    fun setLayerBlendMode(id: Long, mode: BlendMode) {
        val doc = document ?: return
        document = doc.copy(
            layers = doc.layers.map { if (it.id == id) it.copy(blendMode = mode) else it }
        )
        invalidateComposite()
    }

    fun clearActiveLayer() {
        val doc = document ?: return
        val activeLayer = doc.layers.find { it.id == doc.activeLayerId } ?: return
        historyManager.markLayerLiveMutated(activeLayer.id)
        activeLayer.bitmap?.eraseColor(android.graphics.Color.TRANSPARENT)
        bumpLayerContentVersion(activeLayer.id)
        thumbnailManager.markDirty(activeLayer.id)
        saveStateToHistory(changedLayerIds = setOf(activeLayer.id))
        invalidateComposite()
    }

    fun mergeDownLayer(id: Long) {
        val doc = document ?: return
        val removed = doc.layers.find { it.id == id }
        val updatedDoc = layerManager.mergeDown(doc, id)
        if (updatedDoc !== doc) {
            val pool = com.example.brushengine.veyra.cache.VeyraBitmapPool.defaultInstance
            removed?.bitmap?.let { pool.release(it) }
            removed?.maskBitmap?.let { pool.release(it) }
            thumbnailManager.invalidate(id)
            layerContentVersions.remove(id)
            maskContentVersions.remove(id)
            historyManager.markLayerLiveMutated(id)
            historyManager.markLayerLiveMutated(updatedDoc.activeLayerId)
            document = updatedDoc
            bumpLayerContentVersion(updatedDoc.activeLayerId)
            thumbnailManager.markDirty(updatedDoc.activeLayerId)
            saveStateToHistory(changedLayerIds = setOf(updatedDoc.activeLayerId))
            invalidateComposite()
        }
    }

    fun flattenLayers() {
        val doc = document ?: return
        val comp = compositeBitmap ?: return
        val w = doc.settings.width
        val h = doc.settings.height
        val flattenedBmp = drawingEngine.createLayerBitmap(w, h)
        val canvas = android.graphics.Canvas(flattenedBmp)
        canvas.drawBitmap(comp, 0f, 0f, null)

        val pool = com.example.brushengine.veyra.cache.VeyraBitmapPool.defaultInstance
        for (old in doc.layers) {
            old.bitmap?.let { pool.release(it) }
            old.maskBitmap?.let { pool.release(it) }
            thumbnailManager.invalidate(old.id)
            layerContentVersions.remove(old.id)
            maskContentVersions.remove(old.id)
        }

        val newId = nextUniqueId()
        val flatLayer = Layer(
            id = newId,
            name = "Fondo Aplanado",
            visible = true,
            opacity = 1f,
            bitmap = flattenedBmp
        )
        document = doc.copy(
            layers = listOf(flatLayer),
            activeLayerId = newId,
            folders = emptyList()
        )
        bumpLayerContentVersion(newId)
        thumbnailManager.markDirty(newId)
        saveStateToHistory(changedLayerIds = setOf(newId))
        invalidateComposite()
        triggerGestureFeedback("Capas Aplanadas")
        toastMessage = "Todas las capas combinadas en una sola"
    }

    fun invertActiveLayerColors() {
        val doc = document ?: return
        val activeLayer = doc.layers.find { it.id == doc.activeLayerId } ?: return
        val bmp = activeLayer.bitmap ?: return
        historyManager.markLayerLiveMutated(activeLayer.id)
        val w = bmp.width
        val h = bmp.height
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)
        for (i in pixels.indices) {
            val a = (pixels[i] ushr 24) and 0xFF
            if (a > 0) {
                val r = 255 - ((pixels[i] ushr 16) and 0xFF)
                val g = 255 - ((pixels[i] ushr 8) and 0xFF)
                val b = 255 - (pixels[i] and 0xFF)
                pixels[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        bmp.setPixels(pixels, 0, w, 0, 0, w, h)
        bumpLayerContentVersion(activeLayer.id)
        thumbnailManager.markDirty(activeLayer.id)
        saveStateToHistory(changedLayerIds = setOf(activeLayer.id))
        invalidateComposite()
        triggerGestureFeedback("Colores Invertidos")
    }

    // ============================================================
    // 🎭 LAYER MASKS (MÁSCARAS DE CAPA)
    // ============================================================

    fun addLayerMask(layerId: Long) {
        val doc = document ?: return
        val updatedDoc = layerManager.addLayerMask(doc, layerId)
        if (updatedDoc !== doc) {
            document = updatedDoc
            bumpLayerContentVersion(layerId, isMask = true)
            thumbnailManager.markMaskDirty(layerId)
            toastMessage = "Máscara de capa creada"
            saveStateToHistory(changedLayerIds = emptySet(), changedMaskIds = setOf(layerId))
            invalidateComposite()
        }
    }

    fun deleteLayerMask(layerId: Long) {
        val doc = document ?: return
        val oldMask = doc.layers.find { it.id == layerId }?.maskBitmap
        val updatedDoc = layerManager.deleteLayerMask(doc, layerId)
        if (updatedDoc !== doc) {
            oldMask?.let { com.example.brushengine.veyra.cache.VeyraBitmapPool.defaultInstance.release(it) }
            historyManager.markLayerLiveMutated(layerId, isMask = true)
            maskContentVersions.remove(layerId)
            document = updatedDoc
            thumbnailManager.markMaskDirty(layerId)
            toastMessage = "Máscara de capa eliminada"
            saveStateToHistory(changedLayerIds = emptySet(), changedMaskIds = emptySet())
            invalidateComposite()
        }
    }

    fun toggleLayerMask(layerId: Long) {
        val doc = document ?: return
        val updatedDoc = layerManager.toggleLayerMask(doc, layerId)
        if (updatedDoc !== doc) {
            document = updatedDoc
            thumbnailManager.markMaskDirty(layerId)
            invalidateComposite()
        }
    }

    fun invertLayerMask(layerId: Long) {
        val doc = document ?: return
        historyManager.markLayerLiveMutated(layerId, isMask = true)
        val updatedDoc = layerManager.invertLayerMask(doc, layerId)
        if (updatedDoc !== doc) {
            document = updatedDoc
            bumpLayerContentVersion(layerId, isMask = true)
            thumbnailManager.markMaskDirty(layerId)
            toastMessage = "Máscara invertida"
            saveStateToHistory(changedLayerIds = emptySet(), changedMaskIds = setOf(layerId))
            invalidateComposite()
        }
    }

    fun setMaskEditingActive(layerId: Long, isMaskActive: Boolean) {
        val doc = document ?: return
        val updatedDoc = layerManager.setMaskEditingActive(doc, layerId, isMaskActive)
        if (updatedDoc !== doc) {
            document = updatedDoc
        }
    }

    fun applyLayerMask(layerId: Long) {
        val doc = document ?: return
        val oldMask = doc.layers.find { it.id == layerId }?.maskBitmap
        historyManager.markLayerLiveMutated(layerId, isMask = false)
        val updatedDoc = layerManager.applyLayerMask(doc, layerId)
        if (updatedDoc !== doc) {
            oldMask?.let { com.example.brushengine.veyra.cache.VeyraBitmapPool.defaultInstance.release(it) }
            historyManager.markLayerLiveMutated(layerId, isMask = true)
            bumpLayerContentVersion(layerId, isMask = false)
            maskContentVersions.remove(layerId)
            document = updatedDoc
            thumbnailManager.markDirty(layerId)
            thumbnailManager.markMaskDirty(layerId)
            toastMessage = "Máscara aplicada permanentemente a la capa"
            saveStateToHistory(changedLayerIds = setOf(layerId), changedMaskIds = emptySet())
            invalidateComposite()
        }
    }

    // ============================================================
    // ⏪ UNDO / REDO INCREMENTAL (COPY-ON-WRITE + REGION PATCH)
    // ============================================================

    fun saveStateToHistory(
        changedLayerIds: Set<Long>? = null,
        changedMaskIds: Set<Long>? = null,
        dirtyRect: android.graphics.Rect? = null
    ) {
        val doc = document ?: return
        val maxSteps = minOf(
            performanceSettings.cacheHistorySteps,
            com.example.brushengine.veyra.profiling.DevicePerformanceManager.instance.currentConfig.maxUndoHistorySteps
        )
        historyManager.saveState(
            doc = doc,
            changedLayerIds = changedLayerIds,
            changedMaskIds = changedMaskIds,
            dirtyRect = dirtyRect,
            maxSteps = maxSteps
        )
        historyIndex = historyManager.currentIndex
        historyEntryCount = historyManager.size
        markDirty()
    }

    fun undo() {
        if (!canUndo) return
        val prevIndex = historyManager.currentIndex
        if (!historyManager.undo()) return
        restoreFromHistoryIndex(historyManager.currentIndex, prevIndex)
    }

    fun redo() {
        if (!canRedo) return
        val prevIndex = historyManager.currentIndex
        if (!historyManager.redo()) return
        restoreFromHistoryIndex(historyManager.currentIndex, prevIndex)
    }

    private fun restoreFromHistoryIndex(index: Int, previousIndex: Int = index) {
        val currentDoc = document
        val restored = historyManager.restoreAt(
            targetIndex = index,
            previousIndex = previousIndex,
            currentDoc = currentDoc,
            onAllocateBitmap = { w, h -> drawingEngine.createLayerBitmap(w, h) }
        ) ?: return
        val (targetDoc, changedIds) = restored
        for (id in changedIds) {
            bumpLayerContentVersion(id, isMask = false)
            bumpLayerContentVersion(id, isMask = true)
            thumbnailManager.markDirty(id)
            thumbnailManager.markMaskDirty(id)
        }
        document = targetDoc
        historyIndex = historyManager.currentIndex
        historyEntryCount = historyManager.size
        invalidateComposite()
    }

    // ============================================================
    // ⌨️ TABLET EXPRESS KEYS
    // ============================================================

    fun handleTabletAction(action: TabletButtonAction) {
        when (action) {
            TabletButtonAction.UNDO -> undo()
            TabletButtonAction.REDO -> redo()
            TabletButtonAction.ERASER -> {
                if (selectedTool == Tool.ERASER) {
                    selectTool(Tool.BRUSH)
                } else {
                    selectTool(Tool.ERASER)
                }
            }
            TabletButtonAction.BRUSH_NEXT -> {
                val idx = allBrushes.indexOfFirst { it.id == activeBrush.id }
                if (idx != -1 && idx < allBrushes.size - 1) {
                    activeBrush = allBrushes[idx + 1]
                }
            }
            TabletButtonAction.BRUSH_PREV -> {
                val idx = allBrushes.indexOfFirst { it.id == activeBrush.id }
                if (idx > 0) {
                    activeBrush = allBrushes[idx - 1]
                }
            }
            TabletButtonAction.ZOOM_IN -> zoom = (zoom * 1.25f).coerceAtMost(10f)
            TabletButtonAction.ZOOM_OUT -> zoom = (zoom / 1.25f).coerceAtLeast(0.1f)
            TabletButtonAction.FILL -> selectTool(Tool.FILL)
            TabletButtonAction.COLOR_PICKER -> selectTool(Tool.COLOR_PICKER)
            TabletButtonAction.SAVE -> saveCurrentProject()
            TabletButtonAction.CLEAR_LAYER -> clearActiveLayer()
            else -> {}
        }
    }

    // ============================================================
    // 💾 STORAGE & EXPORT
    // ============================================================

    fun saveCurrentProject(showToast: Boolean = true, onComplete: ((Boolean) -> Unit)? = null) {
        val doc = document ?: run {
            onComplete?.invoke(false)
            return
        }
        val comp = compositeBitmap ?: run {
            onComplete?.invoke(false)
            return
        }
        isSaving = true
        scope.launch {
            val res = saveMutex.withLock {
                val snapLayerVer = HashMap<Long, Int>(doc.layers.size)
                val snapMaskVer = HashMap<Long, Int>()
                val dirtyLayers = if (savedProjectDocId == doc.id) HashSet<Long>() else null
                val dirtyMasks = if (savedProjectDocId == doc.id) HashSet<Long>() else null

                for (l in doc.layers) {
                    val lVer = layerContentVersions[l.id] ?: 1
                    snapLayerVer[l.id] = lVer
                    if (dirtyLayers != null && savedLayerVersions[l.id] != lVer) {
                        dirtyLayers.add(l.id)
                    }
                    if (l.maskBitmap != null) {
                        val mVer = maskContentVersions[l.id] ?: 1
                        snapMaskVer[l.id] = mVer
                        if (dirtyMasks != null && savedMaskVersions[l.id] != mVer) {
                            dirtyMasks.add(l.id)
                        }
                    }
                }

                val result = storageManager.saveProject(doc, comp, dirtyLayers, dirtyMasks)
                if (result.isSuccess) {
                    savedProjectDocId = doc.id
                    for ((id, v) in snapLayerVer) {
                        savedLayerVersions[id] = v
                    }
                    for ((id, v) in snapMaskVer) {
                        savedMaskVersions[id] = v
                    }
                }
                result
            }
            isSaving = false
            if (res.isSuccess) {
                val hasNewEdits = document?.let { cur ->
                    cur.id != doc.id || cur.layers.any { l ->
                        (layerContentVersions[l.id] ?: 1) != savedLayerVersions[l.id] ||
                            (l.maskBitmap != null && (maskContentVersions[l.id] ?: 1) != savedMaskVersions[l.id])
                    }
                } ?: false
                if (!hasNewEdits) {
                    isDirty = false
                }
                refreshProjectsList()
                if (showToast) {
                    toastMessage = "¡Proyecto guardado con éxito!"
                }
                onComplete?.invoke(true)
            } else {
                if (showToast) {
                    toastMessage = "Error al guardar: ${res.exceptionOrNull()?.message}"
                }
                onComplete?.invoke(false)
            }
        }
    }

    fun exportArtwork(
        format: ExportFormat,
        quality: Int = 100,
        pdfPageSize: com.example.export.PdfEpubExporter.PdfPageSize = com.example.export.PdfEpubExporter.PdfPageSize.CANVAS_MATCH,
        isMangaRtl: Boolean = false,
        onResult: (Uri?) -> Unit = {}
    ) {
        val comp = compositeBitmap ?: return
        val doc = document
        scope.launch {
            val res = storageManager.exportImage(
                bitmap = comp,
                format = format,
                quality = quality,
                document = doc,
                pdfPageSize = pdfPageSize,
                isMangaRtl = isMangaRtl
            )
            if (res.isSuccess) {
                val uri = res.getOrNull()
                onResult(uri)
                if (uri != null) {
                    storageManager.shareExportedFile(uri, format.mimeType)
                }
            } else {
                toastMessage = "Error al exportar: ${res.exceptionOrNull()?.message}"
                onResult(null)
            }
        }
    }

    fun executeStudioAction(action: com.example.model.StudioAction) {
        when (action) {
            com.example.model.StudioAction.UNDO -> undo()
            com.example.model.StudioAction.REDO -> redo()
            com.example.model.StudioAction.SELECT_BRUSH -> {
                selectTool(Tool.BRUSH)
                triggerGestureFeedback("Pincel")
            }
            com.example.model.StudioAction.SELECT_PENCIL -> {
                selectTool(Tool.PENCIL)
                triggerGestureFeedback("Lápiz")
            }
            com.example.model.StudioAction.SELECT_ERASER -> {
                selectTool(Tool.ERASER)
                triggerGestureFeedback("Borrador")
            }
            com.example.model.StudioAction.SELECT_FILL -> {
                selectTool(Tool.FILL)
                triggerGestureFeedback("Bote de Relleno")
            }
            com.example.model.StudioAction.SELECT_COLOR_PICKER -> {
                selectTool(Tool.COLOR_PICKER)
                triggerGestureFeedback("Cuentagotas")
            }
            com.example.model.StudioAction.SELECT_GRADIENT -> {
                selectTool(Tool.GRADIENT)
                triggerGestureFeedback("Degradado")
            }
            com.example.model.StudioAction.SELECT_SHAPES -> {
                selectTool(Tool.SHAPES)
                panelManager.togglePanel("shapes")
                triggerGestureFeedback("Formas")
            }
            com.example.model.StudioAction.SELECT_SMUDGE -> {
                selectTool(Tool.SMUDGE)
                triggerGestureFeedback("Difuminar")
            }
            com.example.model.StudioAction.SELECT_TEXT -> {
                showTextDialog = true
                triggerGestureFeedback("Texto")
            }
            com.example.model.StudioAction.SELECT_HAND -> {
                selectTool(Tool.HAND)
                triggerGestureFeedback("Mano (Navegación)")
            }
            com.example.model.StudioAction.SELECT_ZOOM -> {
                selectTool(Tool.ZOOM)
                triggerGestureFeedback("Zoom")
            }
            com.example.model.StudioAction.TOGGLE_LAYERS -> {
                panelManager.togglePanel("layers")
                triggerGestureFeedback("Capas")
            }
            com.example.model.StudioAction.TOGGLE_COLOR -> {
                panelManager.togglePanel("color")
                triggerGestureFeedback("Color")
            }
            com.example.model.StudioAction.TOGGLE_BRUSHES -> {
                panelManager.togglePanel("brush")
                triggerGestureFeedback("Pinceles")
            }
            com.example.model.StudioAction.TOGGLE_ADJUSTMENTS -> {
                panelManager.togglePanel("adjustments")
                triggerGestureFeedback("Ajustes")
            }
            com.example.model.StudioAction.RESET_VIEW -> {
                resetView()
                triggerGestureFeedback("Lienzo 100%")
            }
            com.example.model.StudioAction.RESET_ROTATION -> {
                canvasRotation = 0f
                triggerGestureFeedback("Rotación 0°")
            }
            com.example.model.StudioAction.FLIP_HORIZONTAL -> {
                flipCanvasHorizontally()
            }
            com.example.model.StudioAction.INCREASE_BRUSH_SIZE -> {
                val newSize = (activeBrush.size * 1.25f).coerceAtMost(500f)
                activeBrush = activeBrush.copy(size = newSize)
                triggerGestureFeedback("Pincel: ${newSize.toInt()}px")
            }
            com.example.model.StudioAction.DECREASE_BRUSH_SIZE -> {
                val newSize = (activeBrush.size / 1.25f).coerceAtLeast(1f)
                activeBrush = activeBrush.copy(size = newSize)
                triggerGestureFeedback("Pincel: ${newSize.toInt()}px")
            }
            com.example.model.StudioAction.PREV_BRUSH -> {
                val idx = allBrushes.indexOfFirst { it.id == activeBrush.id }
                if (idx > 0) {
                    activeBrush = allBrushes[idx - 1]
                    triggerGestureFeedback("Pincel: ${activeBrush.name}")
                }
            }
            com.example.model.StudioAction.NEXT_BRUSH -> {
                val idx = allBrushes.indexOfFirst { it.id == activeBrush.id }
                if (idx != -1 && idx < allBrushes.size - 1) {
                    activeBrush = allBrushes[idx + 1]
                    triggerGestureFeedback("Pincel: ${activeBrush.name}")
                }
            }
            com.example.model.StudioAction.SAVE_PROJECT -> saveCurrentProject()
            com.example.model.StudioAction.CLEAR_ACTIVE_LAYER -> clearActiveLayer()
            com.example.model.StudioAction.EXPORT_DIALOG -> {
                showExportDialog = true
            }
        }
    }

    fun resizeDocument(newWidth: Int, newHeight: Int, newDpi: Int, resample: Boolean = true) {
        val doc = document ?: return
        val safeW = newWidth.coerceIn(100, 8192)
        val safeH = newHeight.coerceIn(100, 8192)
        val safeDpi = newDpi.coerceIn(72, 1200)
        val pool = com.example.brushengine.veyra.cache.VeyraBitmapPool.defaultInstance

        val updatedLayers = doc.layers.map { layer ->
            val oldBmp = layer.bitmap
            val newBmp = if (oldBmp != null && !oldBmp.isRecycled) {
                if (resample) {
                    Bitmap.createScaledBitmap(oldBmp, safeW, safeH, true)
                } else {
                    val target = drawingEngine.createLayerBitmap(safeW, safeH)
                    val canvas = android.graphics.Canvas(target)
                    canvas.drawBitmap(oldBmp, 0f, 0f, null)
                    target
                }
            } else {
                drawingEngine.createLayerBitmap(safeW, safeH)
            }
            if (oldBmp !== newBmp) oldBmp?.let { pool.release(it) }
            bumpLayerContentVersion(layer.id)
            thumbnailManager.markDirty(layer.id)
            layer.copy(bitmap = newBmp)
        }

        val updatedSettings = doc.settings.copy(width = safeW, height = safeH, dpi = safeDpi)
        val updatedDoc = doc.copy(settings = updatedSettings, layers = updatedLayers)
        document = updatedDoc

        compositeBackBuffer?.let { pool.release(it) }
        compositeBackBuffer = null
        compositeBitmap?.let { pool.release(it) }
        compositeBitmap = drawingEngine.createLayerBitmap(safeW, safeH)
        drawingEngine.releaseCaches()

        saveStateToHistory(changedLayerIds = updatedLayers.map { it.id }.toSet())
        invalidateComposite()
        triggerGestureFeedback("Lienzo redimensionado: ${safeW}x${safeH} @ ${safeDpi} PPP")
    }

    fun addOrUpdateCustomCombo(combo: com.example.model.ButtonComboShortcut) {
        val updated = tabletSettings.customCombos.filter { it.id != combo.id } + combo
        tabletSettings = tabletSettings.copy(customCombos = updated)
        toastMessage = "Atajo '${combo.name}' guardado"
    }

    fun removeCustomCombo(comboId: String) {
        val updated = tabletSettings.customCombos.filter { it.id != comboId }
        tabletSettings = tabletSettings.copy(customCombos = updated)
    }

    fun updatePressureCurve(curve: Float) {
        tabletSettings = tabletSettings.copy(pressureCurve = curve.coerceIn(0.2f, 3.0f))
        val label = when {
            curve < 0.7f -> "Muy Sensible (Trazo Suave)"
            curve in 0.7f..1.3f -> "Estándar / Lineal"
            else -> "Dura (Presión Firme)"
        }
        triggerGestureFeedback("Curva de Presión: $label")
    }

    private val activeHeldKeys = mutableSetOf<String>()

    private fun isKeyMatching(comboKey: String, pressedKey: String): Boolean {
        if (comboKey.equals(pressedKey, ignoreCase = true)) return true
        val aliases = mapOf(
            "A" to listOf("Cross", "KEYCODE_BUTTON_A"),
            "Cross" to listOf("A", "KEYCODE_BUTTON_A"),
            "B" to listOf("Circle", "KEYCODE_BUTTON_B"),
            "Circle" to listOf("B", "KEYCODE_BUTTON_B"),
            "X" to listOf("Square", "KEYCODE_BUTTON_X"),
            "Square" to listOf("X", "KEYCODE_BUTTON_X"),
            "Y" to listOf("Triangle", "KEYCODE_BUTTON_Y"),
            "Triangle" to listOf("Y", "KEYCODE_BUTTON_Y"),
            "LB" to listOf("L1", "KEYCODE_BUTTON_L1"),
            "L1" to listOf("LB", "KEYCODE_BUTTON_L1"),
            "RB" to listOf("R1", "KEYCODE_BUTTON_R1"),
            "R1" to listOf("RB", "KEYCODE_BUTTON_R1"),
            "LT" to listOf("L2", "KEYCODE_BUTTON_L2"),
            "L2" to listOf("LT", "KEYCODE_BUTTON_L2"),
            "LS_CLICK" to listOf("L3", "KEYCODE_BUTTON_THUMBL"),
            "L3" to listOf("LS_CLICK", "KEYCODE_BUTTON_THUMBL"),
            "RS_CLICK" to listOf("R3", "KEYCODE_BUTTON_THUMBR"),
            "R3" to listOf("RS_CLICK", "KEYCODE_BUTTON_THUMBR")
        )
        return aliases[comboKey]?.any { it.equals(pressedKey, ignoreCase = true) } == true
    }

    fun handleInputKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            val isCtrl = event.isCtrlPressed
            val isShift = event.isShiftPressed

            // Physical Keyboard Shortcuts (Adobe Photoshop Standard)
            if (isCtrl && isShift && event.keyCode == KeyEvent.KEYCODE_Z) {
                if (canRedo) redo()
                triggerGestureFeedback("↪ Rehacer")
                return true
            }
            if (isCtrl && event.keyCode == KeyEvent.KEYCODE_Z) {
                if (canUndo) undo()
                triggerGestureFeedback("↩ Deshacer")
                return true
            }
            if (!isCtrl) {
                when (event.keyCode) {
                    KeyEvent.KEYCODE_B -> {
                        selectedTool = Tool.BRUSH
                        triggerGestureFeedback("Pincel (B)")
                        return true
                    }
                    KeyEvent.KEYCODE_E -> {
                        selectedTool = Tool.ERASER
                        triggerGestureFeedback("Borrador (E)")
                        return true
                    }
                    KeyEvent.KEYCODE_V -> {
                        selectedTool = Tool.MOVE
                        triggerGestureFeedback("Mover / Transformar (V)")
                        return true
                    }
                    KeyEvent.KEYCODE_M -> {
                        selectedTool = Tool.SELECT
                        triggerGestureFeedback("Marco de Selección (M)")
                        return true
                    }
                    KeyEvent.KEYCODE_L -> {
                        selectedTool = Tool.LASSO
                        triggerGestureFeedback("Lazo (L)")
                        return true
                    }
                    KeyEvent.KEYCODE_W -> {
                        selectedTool = Tool.MAGIC_WAND
                        triggerGestureFeedback("Varita Mágica (W)")
                        return true
                    }
                    KeyEvent.KEYCODE_I -> {
                        selectedTool = Tool.COLOR_PICKER
                        triggerGestureFeedback("Cuentagotas (I)")
                        return true
                    }
                    KeyEvent.KEYCODE_T -> {
                        selectedTool = Tool.TEXT
                        triggerGestureFeedback("Texto (T)")
                        return true
                    }
                    KeyEvent.KEYCODE_LEFT_BRACKET -> {
                        activeBrush = activeBrush.copy(size = (activeBrush.size * 0.8f).coerceAtLeast(1f))
                        triggerGestureFeedback("Pincel: ${activeBrush.size.toInt()} px")
                        return true
                    }
                    KeyEvent.KEYCODE_RIGHT_BRACKET -> {
                        activeBrush = activeBrush.copy(size = (activeBrush.size * 1.25f).coerceAtMost(500f))
                        triggerGestureFeedback("Pincel: ${activeBrush.size.toInt()} px")
                        return true
                    }
                    KeyEvent.KEYCODE_X -> {
                        toggleColors()
                        triggerGestureFeedback("Intercambiar Colores (X)")
                        return true
                    }
                    KeyEvent.KEYCODE_D -> {
                        resetDefaultColors()
                        triggerGestureFeedback("Colores por Defecto (D)")
                        return true
                    }
                    KeyEvent.KEYCODE_TAB -> {
                        isFocusMode = !isFocusMode
                        triggerGestureFeedback(if (isFocusMode) "Modo Enfoque (Tab)" else "Mostrar Paneles (Tab)")
                        return true
                    }
                }
            }
        }

        val keyName = mapKeyCodeToButtonName(event.keyCode) ?: return false

        if (event.action == KeyEvent.ACTION_DOWN) {
            activeHeldKeys.add(keyName)

            // Look for matching combo in customCombos
            val matchedCombo = tabletSettings.customCombos.firstOrNull { combo ->
                val primaryMatches = isKeyMatching(combo.primaryButton, keyName)
                val modifierMatches = if (combo.modifierButton.isNullOrBlank()) {
                    true
                } else {
                    activeHeldKeys.any { held -> isKeyMatching(combo.modifierButton, held) }
                }
                primaryMatches && modifierMatches
            }

            if (matchedCombo != null) {
                lastGamepadComboTriggered = matchedCombo.getFormattedComboText()
                activeGamepadType = matchedCombo.controllerType
                executeStudioAction(matchedCombo.action)
                return true
            }
        } else if (event.action == KeyEvent.ACTION_UP) {
            activeHeldKeys.remove(keyName)
        }
        return false
    }

    private fun mapKeyCodeToButtonName(keyCode: Int): String? {
        return when (keyCode) {
            KeyEvent.KEYCODE_BUTTON_A -> "A" // or "Cross"
            KeyEvent.KEYCODE_BUTTON_B -> "B" // or "Circle"
            KeyEvent.KEYCODE_BUTTON_X -> "X" // or "Square"
            KeyEvent.KEYCODE_BUTTON_Y -> "Y" // or "Triangle"
            KeyEvent.KEYCODE_BUTTON_L1 -> "LB" // or "L1"
            KeyEvent.KEYCODE_BUTTON_R1 -> "RB" // or "R1"
            KeyEvent.KEYCODE_BUTTON_L2 -> "LT" // or "L2"
            KeyEvent.KEYCODE_BUTTON_R2 -> "RT" // or "R2"
            KeyEvent.KEYCODE_BUTTON_THUMBL -> "LS_CLICK" // or "L3"
            KeyEvent.KEYCODE_BUTTON_THUMBR -> "RS_CLICK" // or "R3"
            KeyEvent.KEYCODE_BUTTON_START -> "START"
            KeyEvent.KEYCODE_BUTTON_SELECT -> "BACK"
            KeyEvent.KEYCODE_DPAD_UP -> "DPAD_UP"
            KeyEvent.KEYCODE_DPAD_DOWN -> "DPAD_DOWN"
            KeyEvent.KEYCODE_DPAD_LEFT -> "DPAD_LEFT"
            KeyEvent.KEYCODE_DPAD_RIGHT -> "DPAD_RIGHT"
            KeyEvent.KEYCODE_STYLUS_BUTTON_PRIMARY -> "STYLUS_BTN_1"
            KeyEvent.KEYCODE_STYLUS_BUTTON_SECONDARY -> "STYLUS_BTN_2"
            KeyEvent.KEYCODE_STYLUS_BUTTON_TERTIARY -> "STYLUS_BTN_3"
            KeyEvent.KEYCODE_STYLUS_BUTTON_TAIL -> "STYLUS_TAIL"
            else -> null
        }
    }

    fun loadPersistedCustomBrushes() {
        scope.launch {
            try {
                val persisted = storageManager.loadCustomBrushes()
                if (persisted.isNotEmpty()) {
                    customBrushes.clear()
                    customBrushes.addAll(persisted)
                    allBrushes.removeAll { it.category == BrushCategory.CUSTOM || it.category == BrushCategory.IMPORTED || it.customCategory != null }
                    allBrushes.addAll(persisted)
                }
            } catch (_: Exception) {}
        }
    }

    fun importBrushFile(uri: Uri) {
        scope.launch {
            try {
                val folderName = brushImporter.getFolderName(uri)
                val result = brushImporter.importBrushesFromUri(uri)
                if (result.isSuccess) {
                    val newPresets = result.getOrNull() ?: emptyList()
                    if (newPresets.isNotEmpty()) {
                        customBrushes.addAll(newPresets)
                        allBrushes.addAll(newPresets)
                        activeBrush = newPresets.first()
                        storageManager.saveCustomBrushes(customBrushes.toList())
                        toastMessage = "¡Se importaron ${newPresets.size} pinceles en la carpeta '$folderName'!"
                        triggerGestureFeedback("Pinceles Importados: ${newPresets.size}")
                    } else {
                        toastMessage = "No se encontraron pinceles legibles en el archivo"
                    }
                } else {
                    toastMessage = "Error al importar archivo: ${result.exceptionOrNull()?.localizedMessage ?: "Formato no compatible"}"
                }
            } catch (e: Exception) {
                toastMessage = "Error al procesar pincel: ${e.localizedMessage}"
            }
        }
    }

    fun importImageBrush(uri: Uri) {
        importBrushFile(uri)
    }

    fun addCustomBrush(brush: BrushPreset) {
        customBrushes.add(brush)
        allBrushes.add(brush)
        activeBrush = brush
        scope.launch {
            storageManager.saveCustomBrushes(customBrushes.toList())
        }
        toastMessage = "Pincel '${brush.name}' añadido a la paleta"
    }

    fun saveBrushPreset(updatedPreset: BrushPreset) {
        val allIdx = allBrushes.indexOfFirst { it.id == updatedPreset.id }
        if (allIdx != -1) {
            allBrushes[allIdx] = updatedPreset
        } else {
            allBrushes.add(updatedPreset)
        }

        val customIdx = customBrushes.indexOfFirst { it.id == updatedPreset.id }
        if (customIdx != -1) {
            customBrushes[customIdx] = updatedPreset
        } else if (updatedPreset.category == BrushCategory.CUSTOM || updatedPreset.customCategory != null) {
            customBrushes.add(updatedPreset)
        }

        activeBrush = updatedPreset
        scope.launch {
            storageManager.saveCustomBrushes(customBrushes.toList())
        }
        toastMessage = "Pincel '${updatedPreset.name}' guardado correctamente"
    }

    fun duplicateBrushPreset(preset: BrushPreset) {
        val newPreset = preset.copy(
            id = nextUniqueId(),
            name = "${preset.name} (Copia)",
            category = BrushCategory.CUSTOM,
            modifiedTimestamp = System.currentTimeMillis()
        )
        addCustomBrush(newPreset)
    }

    fun deleteBrushPreset(presetId: Long) {
        allBrushes.removeAll { it.id == presetId }
        customBrushes.removeAll { it.id == presetId }
        if (activeBrush.id == presetId) {
            activeBrush = allBrushes.firstOrNull() ?: BrushEngine.getDefaultPresets().first()
        }
        scope.launch {
            storageManager.deleteCustomBrush(presetId)
        }
        toastMessage = "Pincel eliminado"
    }

    fun deleteCustomFolder(folderName: String) {
        val toDelete = customBrushes.filter { it.customCategory == folderName }
        customBrushes.removeAll(toDelete)
        allBrushes.removeAll(toDelete)
        if (activeBrush.customCategory == folderName) {
            activeBrush = allBrushes.firstOrNull() ?: BrushEngine.getDefaultPresets().first()
        }
        scope.launch {
            storageManager.saveCustomBrushes(customBrushes.toList())
        }
        toastMessage = "Carpeta '$folderName' eliminada (${toDelete.size} pinceles)"
    }

    fun getBrushesForCategory(category: BrushCategory): List<BrushPreset> {
        return allBrushes.filter { it.category == category && it.customCategory == null }
    }

    fun getBrushesForCustomFolder(folderName: String): List<BrushPreset> {
        return allBrushes.filter { it.customCategory == folderName }
    }

    fun getCustomFolders(): List<String> {
        return allBrushes.mapNotNull { it.customCategory }.distinct()
    }

    fun exportBrushToVbr(brush: BrushPreset): String {
        val veyraDef = com.example.brushengine.veyra.compat.VeyraCompatibilityAdapter.toVeyraDefinition(brush)
        val json = com.example.brushengine.veyra.io.VeyraBrushSerializer.serialize(veyraDef)
        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
        val clip = android.content.ClipData.newPlainText("Veyra Brush .VBR", json)
        clipboard?.setPrimaryClip(clip)
        toastMessage = "Pincel '${brush.name}' exportado (.vbr copiado)"
        return json
    }

    fun exportBrushToFile(brush: BrushPreset, format: com.example.model.BrushFormat) {
        if (format == com.example.model.BrushFormat.VBR) {
            exportBrushToVbr(brush)
            return
        }
        scope.launch {
            val res = storageManager.exportBrushFile(brush, format)
            if (res.isSuccess) {
                val uri = res.getOrThrow()
                val extLabel = format.name
                toastMessage = "Pincel '${brush.name}' exportado en .$extLabel"
                try {
                    storageManager.shareExportedFile(uri, "application/octet-stream")
                } catch (_: Exception) {}
            } else {
                toastMessage = "Error al exportar pincel: ${res.exceptionOrNull()?.localizedMessage ?: "desconocido"}"
            }
        }
    }

    fun importBrushFromVbrJson(json: String): Boolean {
        val veyraDef = com.example.brushengine.veyra.io.VeyraBrushSerializer.deserialize(json)
        return if (veyraDef != null) {
            val preset = com.example.brushengine.veyra.compat.VeyraCompatibilityAdapter.toBrushPreset(veyraDef)
            addCustomBrush(preset)
            activeBrush = preset
            toastMessage = "Pincel Veyra '${preset.name}' importado con éxito"
            true
        } else {
            toastMessage = "Error: Formato .vbr no válido"
            false
        }
    }

    fun addTextLayer(item: TextLayerItem) {
        textLayers.add(item)
        saveStateToHistory(changedLayerIds = emptySet(), changedMaskIds = emptySet())
        invalidateComposite()
    }

    // =========================================================================
    // 🎬 ANIMATION SUITE ENGINE & WORKFLOW METHODS
    // =========================================================================

    fun createNewAnimationDocument(
        settings: DocumentSettings,
        name: String = "Animación Sin Título",
        animSettings: AnimationProjectSettings = AnimationProjectSettings()
    ) {
        clearCurrentDocumentBitmaps()

        // 1. Base static Background Layer
        val bgLayer = Layer(id = 1L, name = "Fondo", visible = true)
        val bgBmp = drawingEngine.createLayerBitmap(settings.width, settings.height)
        if (settings.backgroundColor != Color.Transparent) {
            Canvas(bgBmp).drawColor(android.graphics.Color.WHITE)
        }
        bgLayer.bitmap = bgBmp

        // 2. Initial Animation Cel & Layer
        val firstCelLayer = Layer(id = 2L, name = "Fotograma 1", visible = true)
        firstCelLayer.bitmap = drawingEngine.createLayerBitmap(settings.width, settings.height)

        val firstCel = AnimationCel(
            id = System.currentTimeMillis(),
            frameIndex = 0,
            layerId = 2L,
            durationFrames = 1,
            name = "Cel 1"
        )

        val initialFolder = AnimationTrackFolder(
            id = System.currentTimeMillis() + 10,
            name = "Carpeta Animación 1",
            visible = true,
            cels = listOf(firstCel),
            colorTag = Color(0xFF2979FF)
        )

        val newDoc = Document(
            id = System.currentTimeMillis(),
            name = name.ifBlank { "Animación Sin Título" },
            projectType = ProjectType.ANIMATION,
            settings = settings,
            animationSettings = animSettings,
            animationFolders = listOf(initialFolder),
            layers = listOf(bgLayer, firstCelLayer),
            activeLayerId = 2L,
            activeAnimationFolderId = initialFolder.id,
            currentFrameIndex = 0
        )

        document = newDoc
        textLayers.clear()
        activeAdjustments.clear()
        previewAdjustment = null

        compositeBitmap = drawingEngine.createLayerBitmap(settings.width, settings.height)

        historyManager.clear()
        historyIndex = -1
        historyEntryCount = 0
        resetSaveTrackingForDocument(newDoc, alreadySavedOnDisk = false)

        saveStateToHistory()
        invalidateComposite()
        resetView()

        // Preserve Studio 1.0 if active; otherwise switch to landscape studio mode
        if (workspaceMode != com.example.model.WorkspaceMode.STUDIO_1_0) {
            workspaceMode = com.example.model.WorkspaceMode.STUDIO_LANDSCAPE
        }
        currentScreen = com.example.model.AppScreen.EDITOR
        saveCurrentProject(showToast = false)
        toastMessage = "Modo Animación iniciado (${animSettings.fps} FPS)"
    }

    fun playAnimation() {
        document?.let { doc ->
            animationEngine.play(doc)
        }
    }

    fun stopAnimation() {
        animationEngine.stop()
    }

    fun togglePlayAnimation() {
        document?.let { doc ->
            animationEngine.togglePlay(doc)
        }
    }

    fun stepAnimationForward() {
        document?.let { doc ->
            animationEngine.stepForward(doc)
        }
    }

    fun stepAnimationBackward() {
        document?.let { doc ->
            animationEngine.stepBackward(doc)
        }
    }

    fun goToFirstAnimationFrame() {
        animationEngine.goToFirstFrame()
    }

    fun goToLastAnimationFrame() {
        document?.let { doc ->
            animationEngine.goToLastFrame(doc)
        }
    }

    fun scrubToAnimationFrame(frameIndex: Int) {
        document?.let { doc ->
            animationEngine.scrubToFrame(frameIndex, doc)
        }
    }

    fun addBlankCelToCurrentFrame(folderId: Long? = null) {
        val doc = document ?: return
        if (doc.projectType != ProjectType.ANIMATION) return

        val targetFolderId = folderId ?: doc.activeAnimationFolderId ?: doc.animationFolders.firstOrNull()?.id ?: return
        val currentFrame = doc.currentFrameIndex

        // Create new layer & bitmap
        val newLayerId = System.currentTimeMillis()
        val newLayer = Layer(
            id = newLayerId,
            name = "Fotograma ${currentFrame + 1}",
            visible = true
        ).apply {
            bitmap = drawingEngine.createLayerBitmap(doc.settings.width, doc.settings.height)
        }

        val newCel = AnimationCel(
            id = System.currentTimeMillis() + 1,
            frameIndex = currentFrame,
            layerId = newLayerId,
            durationFrames = 1,
            name = "Cel ${currentFrame + 1}"
        )

        val updatedFolders = doc.animationFolders.map { folder ->
            if (folder.id == targetFolderId) {
                val updatedCels = folder.cels.filter { it.frameIndex != currentFrame }.toMutableList()
                updatedCels.add(newCel)
                updatedCels.sortBy { it.frameIndex }
                folder.copy(cels = updatedCels)
            } else folder
        }

        val updatedLayers = doc.layers.toMutableList().apply { add(newLayer) }

        document = doc.copy(
            animationFolders = updatedFolders,
            layers = updatedLayers,
            activeLayerId = newLayerId,
            activeAnimationFolderId = targetFolderId
        )

        bumpLayerContentVersion(newLayerId)
        saveStateToHistory(changedLayerIds = emptySet(), changedMaskIds = emptySet())
        invalidateComposite()
        markDirty()
        toastMessage = "Nuevo fotograma añadido en F$currentFrame"
    }

    fun duplicateCurrentCel() {
        val doc = document ?: return
        if (doc.projectType != ProjectType.ANIMATION) return

        val activeFolder = doc.animationFolders.find { it.id == doc.activeAnimationFolderId }
            ?: doc.animationFolders.firstOrNull() ?: return
        val currentFrame = doc.currentFrameIndex
        val currentCel = activeFolder.cels.find { currentFrame >= it.frameIndex && currentFrame < (it.frameIndex + it.durationFrames) }
            ?: return

        val sourceLayer = doc.layers.find { it.id == currentCel.layerId } ?: return
        val nextFrame = (currentFrame + 1).coerceAtMost(doc.animationSettings.totalFrames - 1)

        // Duplicate bitmap
        val newLayerId = nextUniqueId()
        val duplicatedBmp = drawingEngine.createLayerBitmap(doc.settings.width, doc.settings.height)
        sourceLayer.bitmap?.let { src ->
            if (!src.isRecycled) {
                Canvas(duplicatedBmp).drawBitmap(src, 0f, 0f, null)
            }
        }

        val newLayer = sourceLayer.copy(
            id = newLayerId,
            name = "${sourceLayer.name} (Copia)",
            bitmap = duplicatedBmp
        )

        val newCel = AnimationCel(
            id = nextUniqueId(),
            frameIndex = nextFrame,
            layerId = newLayerId,
            durationFrames = 1,
            name = "Cel ${nextFrame + 1}"
        )

        val updatedFolders = doc.animationFolders.map { folder ->
            if (folder.id == activeFolder.id) {
                val updatedCels = folder.cels.filter { it.frameIndex != nextFrame }.toMutableList()
                updatedCels.add(newCel)
                updatedCels.sortBy { it.frameIndex }
                folder.copy(cels = updatedCels)
            } else folder
        }

        val updatedLayers = doc.layers.toMutableList().apply { add(newLayer) }

        document = doc.copy(
            animationFolders = updatedFolders,
            layers = updatedLayers,
            activeLayerId = newLayerId,
            currentFrameIndex = nextFrame
        )

        bumpLayerContentVersion(newLayerId)
        thumbnailManager.markDirty(newLayerId)
        saveStateToHistory(changedLayerIds = setOf(newLayerId))
        invalidateComposite()
        markDirty()
        toastMessage = "Fotograma duplicado en F$nextFrame"
    }

    fun deleteCurrentCel() {
        val doc = document ?: return
        if (doc.projectType != ProjectType.ANIMATION) return

        val activeFolder = doc.animationFolders.find { it.id == doc.activeAnimationFolderId }
            ?: doc.animationFolders.firstOrNull() ?: return
        val currentFrame = doc.currentFrameIndex
        val currentCel = activeFolder.cels.find { currentFrame >= it.frameIndex && currentFrame < (it.frameIndex + it.durationFrames) }
            ?: return

        if (activeFolder.cels.size <= 1) {
            toastMessage = "No se puede eliminar el único fotograma de la carpeta"
            return
        }

        val updatedFolders = doc.animationFolders.map { folder ->
            if (folder.id == activeFolder.id) {
                folder.copy(cels = folder.cels.filter { it.id != currentCel.id })
            } else folder
        }

        val removedLayer = doc.layers.find { it.id == currentCel.layerId }
        val updatedLayers = doc.layers.filter { it.id != currentCel.layerId }
        val fallbackLayerId = updatedLayers.lastOrNull()?.id ?: 1L

        document = doc.copy(
            animationFolders = updatedFolders,
            layers = updatedLayers,
            activeLayerId = fallbackLayerId
        )

        val pool = com.example.brushengine.veyra.cache.VeyraBitmapPool.defaultInstance
        removedLayer?.bitmap?.let { pool.release(it) }
        removedLayer?.maskBitmap?.let { pool.release(it) }
        thumbnailManager.invalidate(currentCel.layerId)
        layerContentVersions.remove(currentCel.layerId)
        maskContentVersions.remove(currentCel.layerId)

        saveStateToHistory(changedLayerIds = emptySet(), changedMaskIds = emptySet())
        invalidateComposite()
        markDirty()
        toastMessage = "Fotograma eliminado"
    }

    fun clearCurrentCel() {
        val doc = document ?: return
        val currentLayer = doc.layers.find { it.id == doc.activeLayerId } ?: return
        historyManager.markLayerLiveMutated(currentLayer.id)
        currentLayer.bitmap?.eraseColor(android.graphics.Color.TRANSPARENT)
        bumpLayerContentVersion(currentLayer.id)
        thumbnailManager.markDirty(currentLayer.id)
        invalidateComposite()
        saveStateToHistory(changedLayerIds = setOf(currentLayer.id))
        markDirty()
        toastMessage = "Fotograma limpiado"
    }

    fun addAnimationFolder(name: String = "Carpeta Animación") {
        val doc = document ?: return
        if (doc.projectType != ProjectType.ANIMATION) return

        val folderNum = doc.animationFolders.size + 1
        val newFolderId = nextUniqueId()
        val newLayerId = nextUniqueId()

        val newLayer = Layer(
            id = newLayerId,
            name = "$name $folderNum - F1",
            visible = true
        ).apply {
            bitmap = drawingEngine.createLayerBitmap(doc.settings.width, doc.settings.height)
        }

        val firstCel = AnimationCel(
            id = nextUniqueId(),
            frameIndex = doc.currentFrameIndex,
            layerId = newLayerId,
            durationFrames = 1,
            name = "Cel 1"
        )

        val newFolder = AnimationTrackFolder(
            id = newFolderId,
            name = "$name $folderNum",
            visible = true,
            cels = listOf(firstCel),
            colorTag = when (folderNum % 5) {
                0 -> Color(0xFF00E676)
                1 -> Color(0xFF2979FF)
                2 -> Color(0xFFFF9800)
                3 -> Color(0xFFE91E63)
                else -> Color(0xFF9C27B0)
            }
        )

        document = doc.copy(
            animationFolders = doc.animationFolders + newFolder,
            layers = doc.layers + newLayer,
            activeAnimationFolderId = newFolderId,
            activeLayerId = newLayerId
        )

        bumpLayerContentVersion(newLayerId)
        saveStateToHistory(changedLayerIds = emptySet(), changedMaskIds = emptySet())
        invalidateComposite()
        markDirty()
        toastMessage = "Carpeta '${newFolder.name}' creada"
    }

    fun deleteAnimationFolder(folderId: Long) {
        val doc = document ?: return
        if (doc.animationFolders.size <= 1) {
            toastMessage = "Debe existir al menos una carpeta de animación"
            return
        }

        val folderToDelete = doc.animationFolders.find { it.id == folderId } ?: return
        val celLayerIds = folderToDelete.cels.map { it.layerId }.toSet()

        val pool = com.example.brushengine.veyra.cache.VeyraBitmapPool.defaultInstance
        for (l in doc.layers) {
            if (celLayerIds.contains(l.id)) {
                l.bitmap?.let { pool.release(it) }
                l.maskBitmap?.let { pool.release(it) }
                thumbnailManager.invalidate(l.id)
                layerContentVersions.remove(l.id)
                maskContentVersions.remove(l.id)
            }
        }

        val updatedFolders = doc.animationFolders.filter { it.id != folderId }
        val updatedLayers = doc.layers.filter { !celLayerIds.contains(it.id) }

        val newActiveFolderId = updatedFolders.first().id
        val newActiveCel = updatedFolders.first().cels.firstOrNull()
        val newActiveLayerId = newActiveCel?.layerId ?: updatedLayers.first().id

        document = doc.copy(
            animationFolders = updatedFolders,
            layers = updatedLayers,
            activeAnimationFolderId = newActiveFolderId,
            activeLayerId = newActiveLayerId
        )

        saveStateToHistory(changedLayerIds = emptySet(), changedMaskIds = emptySet())
        invalidateComposite()
        markDirty()
        toastMessage = "Carpeta de animación eliminada"
    }

    fun setAnimationFolderOpacity(folderId: Long, opacity: Float) {
        val doc = document ?: return
        val updatedFolders = doc.animationFolders.map {
            if (it.id == folderId) it.copy(opacity = opacity.coerceIn(0f, 1f)) else it
        }
        document = doc.copy(animationFolders = updatedFolders)
        invalidateComposite()
        markDirty()
    }

    fun setAnimationFolderVisibility(folderId: Long, visible: Boolean) {
        val doc = document ?: return
        val updatedFolders = doc.animationFolders.map {
            if (it.id == folderId) it.copy(visible = visible) else it
        }
        document = doc.copy(animationFolders = updatedFolders)
        invalidateComposite()
        markDirty()
    }

    fun setAnimationFps(fps: Int) {
        val doc = document ?: return
        val validFps = fps.coerceIn(1, 60)
        val updatedSettings = doc.animationSettings.copy(fps = validFps)
        document = doc.copy(animationSettings = updatedSettings)
        markDirty()
        toastMessage = "Velocidad cambiada a $validFps FPS"
    }

    fun setAnimationTotalFrames(count: Int) {
        val doc = document ?: return
        val validCount = count.coerceIn(1, 1000)
        val updatedSettings = doc.animationSettings.copy(
            totalFrames = validCount,
            playbackEndFrame = validCount - 1
        )
        val clampedFrame = doc.currentFrameIndex.coerceIn(0, validCount - 1)
        document = doc.copy(animationSettings = updatedSettings, currentFrameIndex = clampedFrame)
        invalidateComposite()
        markDirty()
        toastMessage = "Línea de tiempo: $validCount fotogramas"
    }

    fun setOnionSkinEnabled(enabled: Boolean) {
        val doc = document ?: return
        val updatedOnion = doc.animationSettings.onionSkin.copy(enabled = enabled)
        val updatedSettings = doc.animationSettings.copy(onionSkin = updatedOnion)
        document = doc.copy(animationSettings = updatedSettings)
        invalidateComposite()
        toastMessage = if (enabled) "Papel Cebolla Activado" else "Papel Cebolla Desactivado"
    }

    fun setOnionSkinConfig(config: OnionSkinConfig) {
        val doc = document ?: return
        val updatedSettings = doc.animationSettings.copy(onionSkin = config)
        document = doc.copy(animationSettings = updatedSettings)
        invalidateComposite()
    }

    fun importMediaIntoAnimation(uri: Uri, onProgress: (Float) -> Unit, onComplete: (Boolean) -> Unit) {
        val doc = document ?: return
        scope.launch {
            try {
                val result = animationMediaImporter.importMedia(
                    uri = uri,
                    targetWidth = doc.settings.width,
                    targetHeight = doc.settings.height,
                    projectFps = doc.animationSettings.fps,
                    onProgress = onProgress
                ).getOrThrow()

                if (result.extractedFrameCount == 0) {
                    toastMessage = "No se pudieron extraer fotogramas del archivo"
                    onComplete(false)
                    return@launch
                }

                val newTotalFrames = maxOf(doc.animationSettings.totalFrames, result.extractedFrameCount)
                val updatedSettings = doc.animationSettings.copy(
                    totalFrames = newTotalFrames,
                    playbackEndFrame = newTotalFrames - 1
                )

                // Check if an existing drawing animation folder exists, otherwise create a dedicated Tracing/Drawing track
                val existingDrawingFolder = doc.animationFolders.firstOrNull { !it.name.contains("(Ref)") }
                val targetActiveFolderId: Long
                val targetActiveLayerId: Long
                val allFolders: List<AnimationTrackFolder>
                val allLayers: MutableList<Layer> = (doc.layers + result.layers).toMutableList()

                if (existingDrawingFolder != null) {
                    // Place imported reference folder underneath and keep drawing folder active
                    allFolders = listOf(result.folder) + doc.animationFolders
                    targetActiveFolderId = existingDrawingFolder.id
                    val firstCel = existingDrawingFolder.cels.firstOrNull { it.frameIndex == 0 } ?: existingDrawingFolder.cels.firstOrNull()
                    targetActiveLayerId = firstCel?.layerId ?: (doc.layers.firstOrNull()?.id ?: result.layers.first().id)
                } else {
                    // Create a dedicated top Tracing layer ("✏️ Calco / Animación") ready to draw over reference
                    val drawFolderId = System.currentTimeMillis() + 5000L
                    val drawLayerId = drawFolderId + 10L
                    val drawLayer = Layer(
                        id = drawLayerId,
                        name = "Trazo 1",
                        visible = true,
                        opacity = 1f,
                        bitmap = drawingEngine.createLayerBitmap(doc.settings.width, doc.settings.height),
                        parentFolderId = drawFolderId
                    )
                    allLayers.add(drawLayer)

                    val drawCel = AnimationCel(
                        id = drawFolderId + 20L,
                        frameIndex = 0,
                        layerId = drawLayerId,
                        durationFrames = 1,
                        name = "Cel 1"
                    )
                    val drawFolder = AnimationTrackFolder(
                        id = drawFolderId,
                        name = "✏️ Calco / Dibujo",
                        visible = true,
                        opacity = 1f,
                        cels = listOf(drawCel),
                        colorTag = androidx.compose.ui.graphics.Color(0xFF00E5FF)
                    )

                    allFolders = listOf(result.folder, drawFolder)
                    targetActiveFolderId = drawFolder.id
                    targetActiveLayerId = drawLayerId
                }

                document = doc.copy(
                    animationFolders = allFolders,
                    layers = allLayers,
                    animationSettings = updatedSettings,
                    activeAnimationFolderId = targetActiveFolderId,
                    activeLayerId = targetActiveLayerId,
                    currentFrameIndex = 0
                )

                saveStateToHistory()
                invalidateComposite()
                markDirty()
                toastMessage = "¡${result.extractedFrameCount} fotogramas importados! Duración: $newTotalFrames f. Listo para calcar."
                onComplete(true)
            } catch (e: Exception) {
                toastMessage = "Error al importar multimedia: ${e.message}"
                onComplete(false)
            }
        }
    }

    fun exportAnimationProject(
        settings: AnimationExportSettings,
        onProgress: (Float, String) -> Unit,
        onComplete: (Uri?) -> Unit
    ) {
        val doc = document ?: return
        scope.launch {
            val res = animationExporter.exportAnimation(doc, settings, onProgress)
            if (res.isSuccess) {
                val uri = res.getOrNull()
                toastMessage = "¡Animación exportada exitosamente!"
                onComplete(uri)
            } else {
                toastMessage = "Error en la exportación: ${res.exceptionOrNull()?.message}"
                onComplete(null)
            }
        }
    }

    // Manga Comic & Frame Tools
    fun addSpeechBalloon(balloon: com.example.manga.SpeechBalloonItem) {
        speechBalloons.add(balloon)
        invalidateComposite()
        saveStateToHistory(changedLayerIds = emptySet(), changedMaskIds = emptySet())
        markDirty()
    }

    fun removeSpeechBalloon(id: Long) {
        speechBalloons.removeAll { it.id == id }
        invalidateComposite()
        saveStateToHistory(changedLayerIds = emptySet(), changedMaskIds = emptySet())
        markDirty()
    }

    fun setMangaFrames(frames: List<com.example.manga.MangaFramePanel>) {
        mangaFrames.clear()
        mangaFrames.addAll(frames)
        invalidateComposite()
        saveStateToHistory(changedLayerIds = emptySet(), changedMaskIds = emptySet())
        markDirty()
    }

    fun createFullPageFrame(borderWidth: Float = 4f) {
        val doc = document ?: return
        val w = doc.settings.width.toFloat()
        val h = doc.settings.height.toFloat()
        val margin = 50f

        val fullPanel = com.example.manga.MangaFramePanel(
            id = System.currentTimeMillis(),
            name = "Marco Principal",
            bounds = android.graphics.RectF(margin, margin, w - margin, h - margin),
            polygonPoints = listOf(
                android.graphics.PointF(margin, margin),
                android.graphics.PointF(w - margin, margin),
                android.graphics.PointF(w - margin, h - margin),
                android.graphics.PointF(margin, h - margin)
            ),
            borderWidth = borderWidth
        )
        setMangaFrames(listOf(fullPanel))
    }

    fun divideActiveFrame(horizontal: Boolean, gutter: Float = 24f) {
        if (mangaFrames.isEmpty()) {
            createFullPageFrame()
        }
        val targetFrame = mangaFrames.lastOrNull() ?: return
        val bounds = targetFrame.bounds

        val p1: android.graphics.PointF
        val p2: android.graphics.PointF

        if (horizontal) {
            val midY = (bounds.top + bounds.bottom) / 2f
            p1 = android.graphics.PointF(bounds.left - 100f, midY)
            p2 = android.graphics.PointF(bounds.right + 100f, midY)
        } else {
            val midX = (bounds.left + bounds.right) / 2f
            p1 = android.graphics.PointF(midX, bounds.top - 100f)
            p2 = android.graphics.PointF(midX, bounds.bottom + 100f)
        }

        val cutResult = com.example.manga.MangaFrameEngine.sliceFramePanel(targetFrame, p1, p2, gutter)
        if (cutResult.size >= 2) {
            val updated = mangaFrames.toMutableList()
            updated.remove(targetFrame)
            updated.addAll(cutResult)
            setMangaFrames(updated)
        }
    }

    fun onTrimMemory(level: Int) {
        val pool = com.example.brushengine.veyra.cache.VeyraBitmapPool.defaultInstance
        drawingEngine.releaseTransientCaches()
        layerCompositor.releaseCaches()
        if (!isDrawing) {
            compositeBackBuffer?.let { pool.release(it) }
            compositeBackBuffer = null
            liveStrokeBitmap?.let { pool.release(it) }
            liveStrokeBitmap = null
            liveStrokeCanvas = null
        }
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
            level >= android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND
        ) {
            pool.trimMemory(0f)
        } else {
            pool.trimMemory(0.25f)
        }
    }
}
