package com.example.model

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// ============================================================
// 📋 ENUMERATIONS
// ============================================================

enum class Tool(val label: String, val iconName: String) {
    BRUSH("Pincel", "brush"),
    PENCIL("Lápiz", "edit"),
    ERASER("Borrador", "auto_fix_normal"),
    LASSO("Lazo", "gesture"),
    MAGIC_WAND("Varita Mágica", "auto_fix_high"),
    SELECT("Selección", "crop_free"),
    FRAME_BORDER("Viñetas Cómic", "dashboard"),
    SPEECH_BALLOON("Globos de Diálogo", "chat_bubble"),
    MANGA_TONE("Tramas Manga", "texture"),
    FILL("Relleno", "format_color_fill"),
    COLOR_PICKER("Cuentagotas", "colorize"),
    GRADIENT("Degradado", "gradient"),
    SHAPES("Formas", "shapes"),
    MOVE("Mover", "open_with"),
    FREE_TRANSFORM("Transformación Libre", "transform"),
    TRANSFORM("Transformar", "open_with"),
    PERSPECTIVE("Perspectiva 4 Pts", "grid_4x4"),
    TEXT("Texto", "title"),
    SMUDGE("Difuminar", "blur_on"),
    CLONE("Clonar", "content_copy"),
    RULER("Regla", "straighten"),
    HAND("Mano", "pan_tool"),
    ZOOM("Zoom", "zoom_in")
}

enum class MangaToneType(val label: String) {
    DOT_HALFTONE("Puntos de Semitono"),
    GRADIENT_TONE("Degradado con Trama"),
    LINE_HATCH("Rayado Paralelo"),
    CROSS_HATCH("Trama Cruzada"),
    SAND_NOISE("Trama de Arena"),
    SPEED_LINES_RADIAL("Líneas de Concentración"),
    SPEED_LINES_LINEAR("Líneas de Velocidad")
}

enum class MangaToneDotShape(val label: String) {
    CIRCLE("Círculo Clásico"),
    SQUARE("Cuadrado / Pixel"),
    DIAMOND("Rombo / Diamante"),
    LINE("Líneas"),
    CROSS("Cruz"),
    STAR("Estrellas")
}

data class MangaToneConfig(
    val type: MangaToneType = MangaToneType.DOT_HALFTONE,
    val dotShape: MangaToneDotShape = MangaToneDotShape.CIRCLE,
    val frequencyLpi: Float = 45f,
    val density: Float = 0.30f,
    val angle: Float = 45f,
    val invert: Boolean = false,
    val color: Color = Color.Black,
    val speedLinesDensity: Float = 0.5f,
    val speedLinesLength: Float = 0.75f,
    val applyToSelectionOnly: Boolean = true
)

enum class BrushTipShape(val label: String) {
    ROUND("Redonda Clásica"),
    ELLIPSE("Elíptica Dinámica"),
    CALLIGRAPHY("Cincel Caligráfico"),
    SQUARE("Cuadrada / Pixel"),
    FLAT_BRISTLE("Cerdas Planas"),
    AIRBRUSH("Aerógrafo Difuso"),
    SPLATTER("Salpicadura FX"),
    CUSTOM_IMAGE("Punta Personalizada (Imagen)")
}

enum class BrushEdgeMode(
    val label: String,
    val description: String,
    val targetHardness: Float,
    val flowMultiplier: Float,
    val falloffExponent: Float
) {
    DURA(
        label = "Dura",
        description = "Borde sólido nítido de tinta o píxel",
        targetHardness = 1.0f,
        flowMultiplier = 1.0f,
        falloffExponent = 0.0f
    ),
    REGULAR(
        label = "Regular",
        description = "Borde equilibrado con suavizado natural",
        targetHardness = 0.78f,
        flowMultiplier = 0.96f,
        falloffExponent = 1.0f
    ),
    SUAVE(
        label = "Suave",
        description = "Transición suave para sombreado pictórico",
        targetHardness = 0.38f,
        flowMultiplier = 0.82f,
        falloffExponent = 1.65f
    ),
    DIFU(
        label = "Difu",
        description = "Difuminado gaussiano ultra suave estilo aerógrafo",
        targetHardness = 0.0f,
        flowMultiplier = 0.58f,
        falloffExponent = 2.6f
    );

    companion object {
        fun fromHardness(hardness: Float, tipShape: BrushTipShape = BrushTipShape.ROUND): BrushEdgeMode {
            if (tipShape == BrushTipShape.AIRBRUSH && hardness <= 0.25f) return DIFU
            return when {
                hardness >= 0.92f -> DURA
                hardness >= 0.60f -> REGULAR
                hardness >= 0.20f -> SUAVE
                else -> DIFU
            }
        }
    }
}

enum class BlendMode(val label: String) {
    NORMAL("Normal"),
    MULTIPLY("Multiplicar"),
    SCREEN("Trama / Screen"),
    OVERLAY("Superponer"),
    DARKEN("Oscurecer"),
    LIGHTEN("Aclarar"),
    COLOR_DODGE("Sobreexponer Color"),
    COLOR_BURN("Subexponer Color"),
    LINEAR_BURN("Subexposición Lineal"),
    SOFT_LIGHT("Luz Suave"),
    HARD_LIGHT("Luz Fuerte"),
    DIFFERENCE("Diferencia"),
    EXCLUSION("Exclusión"),
    ADD("Añadir / Esquivar"),
    SUBTRACT("Sustraer"),
    HUE("Tono"),
    SATURATION("Saturación"),
    COLOR("Color"),
    LUMINOSITY("Luminosidad"),
    ERASE("Borrador")
}

enum class FingerTouchAction(val label: String) {
    DRAW("Dibujar con dedo"),
    CANVAS_NAVIGATION("Mover / Rotar / Zoom (Navegación)"),
    COLOR_PICKER("Cuentagotas"),
    DISABLED("Desactivado (Solo Stylus)")
}

enum class StylusTouchAction(val label: String) {
    DRAW("Dibujar"),
    ERASER_ON_INVERT("Borrador al invertir"),
    COLOR_PICKER("Cuentagotas")
}

enum class MouseTouchAction(val label: String) {
    DRAW("Dibujar / Pintar"),
    CANVAS_NAVIGATION("Desplazamiento y Zoom")
}

enum class PalmRejectionSensitivity(val label: String, val minSizeThreshold: Float) {
    LOW("Baja", 0.65f),
    MEDIUM("Media (Recomendada)", 0.45f),
    HIGH("Alta", 0.30f),
    AGGRESSIVE("Agresiva (Solo Stylus Estricto)", 0.15f)
}

enum class ExportFormat(val label: String, val extension: String, val mimeType: String) {
    PNG("PNG Imagen", "png", "image/png"),
    JPG("JPG Imagen", "jpg", "image/jpeg"),
    WEBP("WebP Alta Eficiencia", "webp", "image/webp"),
    PSD("Adobe Photoshop (.PSD)", "psd", "image/vnd.adobe.photoshop"),
    PDF("Documento PDF / Fanzine", "pdf", "application/pdf"),
    EPUB("Libro EPUB / Cómic", "epub", "application/epub+zip"),
    MP4("MP4 Timelapse Video", "mp4", "video/mp4")
}

enum class AdjustmentType(val label: String, val min: Float, val max: Float, val default: Float) {
    BRIGHTNESS("Brillo", -100f, 100f, 0f),
    CONTRAST("Contraste", 0.1f, 3f, 1f),
    SATURATION("Saturación", 0f, 3f, 1f),
    HUE("Tono", -180f, 180f, 0f),
    EXPOSURE("Exposición", -2f, 2f, 0f),
    BLUR("Desenfoque", 0f, 50f, 0f),
    SHARPNESS("Nitidez", 0f, 20f, 0f),
    INVERT("Invertir", 0f, 1f, 0f),
    GRAYSCALE("Escala de Grises", 0f, 1f, 0f),
    SEPIA("Sepia", 0f, 1f, 0f),
    VIGNETTE("Viñeta", 0f, 100f, 0f)
}

enum class ShapeType(val label: String) {
    LINE("Línea"),
    RECTANGLE("Rectángulo"),
    CIRCLE("Círculo"),
    OVAL("Óvalo"),
    STAR("Estrella"),
    ARROW("Flecha")
}

enum class ShapeStyle { VECTOR, BRUSH }

enum class GrainType { NONE, PAPER, CANVAS, CHARCOAL }

enum class SelectionMode(val label: String, val shortLabel: String) {
    REPLACE("Reemplazar Selección", "Nuevo"),
    ADD("Añadir a Selección (+)", "Añadir"),
    SUBTRACT("Restar de Selección (-)", "Restar"),
    INTERSECT("Intersección (∩)", "Intersección")
}
enum class TransformMode { SCALE, ROTATE, TRANSLATE, SKEW, PERSPECTIVE }
enum class FillMode { SOLID, LINEAR_GRADIENT, RADIAL_GRADIENT, PATTERN }
enum class CustomTextAlign { LEFT, CENTER, RIGHT, JUSTIFY }
enum class PanelPosition { LEFT, RIGHT, TOP, BOTTOM, FLOATING, HIDDEN }
enum class WorkspaceMode(val label: String, val description: String) {
    SIMPLE("Diseño Clásico (Photoshop)", "Interfaz clásica estilo escritorio con barra de menús superior, riel lateral y dock derecho."),
    STUDIO_LANDSCAPE("Diseño Clásico Horizontal", "Diseño clásico adaptado para orientación horizontal."),
    STUDIO_1_0("Modo Studio 1.0", "Nuevo diseño ergonómico para tabletas en horizontal con barras flotantes, deslizadores táctiles y línea de tiempo panorámica para dibujo y animación.")
}
enum class QualityMode { PERFORMANCE, BALANCED, QUALITY }
enum class TimelapseSpeed(val label: String, val intervalMs: Long) {
    ULTRA_FAST("⚡ Extremo (0.2s)", 200L),
    FAST("🚀 Rápido (0.5s)", 500L),
    NORMAL("⏱️ Normal (1.0s)", 1000L),
    SLOW("🐢 Lento (2.0s)", 2000L),
    MINIMAL("🌿 Intervalo Largo (5.0s)", 5000L)
}
enum class TimelapseCaptureMode(val label: String, val description: String) {
    HYBRID("Híbrido (Tiempo + Trazos)", "Captura por intervalo y ante cada trazo finalizado"),
    INTERVAL("Sólo Tiempo", "Captura periódica constante por reloj"),
    ON_STROKE("Sólo Trazos", "Captura únicamente al finalizar trazos o cambios en lienzo")
}
enum class TimelapseResolution(val label: String, val width: Int, val height: Int) {
    HD_720P("720p HD", 1280, 720),
    FULL_HD_1080P("1080p Full HD", 1920, 1080),
    SQUARE_1080P("1080x1080 Cuadrado", 1080, 1080),
    PORTRAIT_1080P("1080x1920 Vertical / Shorts", 1080, 1920)
}
enum class TimelapseExportDuration(val label: String, val targetSeconds: Int?) {
    NATURAL("Tiempo Natural (30 FPS)", null),
    REEL_15S("Reel 15 Segundos", 15),
    SHORT_30S("Short 30 Segundos", 30),
    SUMMARY_60S("Resumen 60 Segundos", 60)
}
enum class WatermarkPosition(val label: String) {
    TOP_LEFT("Arriba Izquierda"),
    TOP_RIGHT("Arriba Derecha"),
    BOTTOM_LEFT("Abajo Izquierda"),
    BOTTOM_RIGHT("Abajo Derecha"),
    CENTER("Centro")
}
enum class TabletButtonAction(val label: String) {
    NONE("Ninguna"),
    UNDO("Deshacer"),
    REDO("Rehacer"),
    ERASER("Alternar Borrador"),
    BRUSH_PREV("Pincel Anterior"),
    BRUSH_NEXT("Pincel Siguiente"),
    ZOOM_IN("Acercar Zoom"),
    ZOOM_OUT("Alejar Zoom"),
    FILL("Bote de Relleno"),
    COLOR_PICKER("Cuentagotas"),
    SAVE("Guardar"),
    COPY("Copiar"),
    CUT("Cortar"),
    PASTE("Pegar"),
    CLEAR_LAYER("Limpiar Capa")
}

enum class StudioAction(val label: String, val category: String) {
    UNDO("Deshacer", "Edición"),
    REDO("Rehacer", "Edición"),
    SELECT_BRUSH("Herramienta Pincel", "Herramientas"),
    SELECT_PENCIL("Herramienta Lápiz", "Herramientas"),
    SELECT_ERASER("Herramienta Borrador", "Herramientas"),
    SELECT_FILL("Bote de Relleno", "Herramientas"),
    SELECT_COLOR_PICKER("Cuentagotas / Color", "Herramientas"),
    SELECT_GRADIENT("Degradado", "Herramientas"),
    SELECT_SHAPES("Formas Geométricas", "Herramientas"),
    SELECT_SMUDGE("Difuminar", "Herramientas"),
    SELECT_TEXT("Insertar Texto", "Herramientas"),
    SELECT_HAND("Mano (Navegación)", "Navegación"),
    SELECT_ZOOM("Herramienta Zoom", "Navegación"),
    TOGGLE_LAYERS("Panel de Capas", "Paneles"),
    TOGGLE_COLOR("Panel de Color", "Paneles"),
    TOGGLE_BRUSHES("Panel de Pinceles", "Paneles"),
    TOGGLE_ADJUSTMENTS("Panel de Ajustes", "Paneles"),
    RESET_VIEW("Ajustar Lienzo (100%)", "Lienzo"),
    RESET_ROTATION("Enderezar Lienzo (0°)", "Lienzo"),
    FLIP_HORIZONTAL("Voltear Espejo", "Lienzo"),
    INCREASE_BRUSH_SIZE("Aumentar Tamaño Pincel", "Pincel"),
    DECREASE_BRUSH_SIZE("Reducir Tamaño Pincel", "Pincel"),
    PREV_BRUSH("Pincel Anterior", "Pincel"),
    NEXT_BRUSH("Pincel Siguiente", "Pincel"),
    SAVE_PROJECT("Guardar Proyecto", "Archivo"),
    CLEAR_ACTIVE_LAYER("Limpiar Capa Actual", "Capas"),
    EXPORT_DIALOG("Exportar Obra", "Archivo")
}

enum class TimelineHeightMode(val label: String, val heightDp: Dp) {
    COMPACT("Mini / Compacta", 48.dp),
    MEDIUM("Estándar", 108.dp),
    EXPANDED("Expandida", 168.dp)
}

enum class ControllerType(val label: String) {
    XBOX("Mando Xbox"),
    PLAYSTATION("Mando PlayStation (PS4 / PS5)"),
    GRAPHIC_TABLET("Tableta Gráfica / Stylus"),
    GENERIC("Genérico / Teclado")
}

data class ButtonComboShortcut(
    val id: String,
    val name: String,
    val controllerType: ControllerType = ControllerType.XBOX,
    val primaryButton: String,
    val modifierButton: String? = null,
    val action: StudioAction
) {
    fun getFormattedComboText(): String {
        return if (!modifierButton.isNullOrBlank()) {
            "$modifierButton + $primaryButton"
        } else {
            primaryButton
        }
    }
}

enum class BrushCategory(val label: String) {
    PENCIL("Lápiz"),
    INK("Tinta"),
    PEN("Pluma"),
    PAINT("Pintura"),
    AIRBRUSH("Aerógrafo"),
    WATERCOLOR("Acuarela"),
    OIL("Óleo"),
    CHARCOAL("Carboncillo"),
    TEXTURE("Textura"),
    SMUDGE_MIX("Mezcla"),
    ERASER("Goma"),
    CUSTOM("Personalizados"),
    BASIC("Básicos"),
    FX("Efectos & Brillo"),
    IMPORTED("Importados")
}

enum class BrushFormat(val label: String) {
    VBR("VBR"),
    ABR("ABR (Photoshop)"),
    SUT("SUT (Clip Studio)"),
    PNG("PNG"),
    JPG("JPG"),
    JSON("JSON"),
    UNKNOWN("Personalizado")
}

// ============================================================
// 🎨 CORE DATA STRUCTURES
// ============================================================

data class PointF(val x: Float, val y: Float)

data class StrokePoint(
    val x: Float,
    val y: Float,
    val pressure: Float = 1f,
    val tiltX: Float = 0f,
    val tiltY: Float = 0f,
    val timestamp: Long = System.currentTimeMillis()
)

data class DrawingStroke(
    val id: Long = System.currentTimeMillis(),
    val points: List<StrokePoint>,
    val color: Color,
    val size: Float,
    val hardness: Float = 0.8f,
    val opacity: Float = 1f,
    val isEraser: Boolean = false,
    val blendMode: BlendMode = BlendMode.NORMAL,
    val smoothing: Float = 0.5f,
    val shapeType: ShapeType? = null
)

data class BrushPreset(
    val id: Long,
    val name: String,
    val category: BrushCategory = BrushCategory.BASIC,
    val customCategory: String? = null,
    val tipShape: BrushTipShape = BrushTipShape.ROUND,
    val size: Float = 16f,
    val hardness: Float = 0.85f,
    val opacity: Float = 1f,
    val flow: Float = 1f,
    val spacing: Float = 0.08f,
    val color: Color = Color.Black,
    val pressureSensitivity: Float = 1f,
    val tiltSensitivity: Float = 0.5f,
    val smoothing: Float = 0.4f,
    val angle: Float = 0f,
    val roundness: Float = 1.0f,
    val followStroke: Boolean = false,
    val scatter: Float = 0f,
    val jitterSize: Float = 0f,
    val jitterAngle: Float = 0f,
    val minSizeRatio: Float = 0.1f,
    val isEraser: Boolean = false,
    val brushBlendMode: BlendMode = BlendMode.NORMAL,
    
    // Grain & Dynamics (BrushEngineV2)
    val pressureOpacity: Float = 0.75f,
    val grain: GrainType = GrainType.NONE,
    val grainDepth: Float = 0.5f,
    val grainScale: Float = 1f,
    val grainMoving: Boolean = false,
    val wetEdges: Boolean = false,
    val wetEdgesIntensity: Float = 0.5f,
    
    // Dynamics Switches & Sensitivities
    val dynamicsSizeEnabled: Boolean = true,
    val dynamicsOpacityEnabled: Boolean = true,
    val dynamicsFlowEnabled: Boolean = false,
    val dynamicsAngleFollowStroke: Boolean = false,
    val dynamicsScatterEnabled: Boolean = false,
    val dynamicsTextureDepthEnabled: Boolean = false,
    val velocitySizeSensitivity: Float = 0f,
    val velocityOpacitySensitivity: Float = 0f,
    val tiltAngleSensitivity: Float = 0f,
    val directionAngleEnabled: Boolean = false,
    
    // Scatter & Jitter
    val scatterCount: Int = 1,
    val scatterDirection: Float = 0f,
    
    // Color Dynamics
    val hueJitter: Float = 0f,
    val saturationJitter: Float = 0f,
    val brightnessJitter: Float = 0f,
    val colorVariation: Float = 0f,
    
    // Wet Media & Mixing
    val wetMode: com.example.brushengine.wetmedia.WetMediaMode = com.example.brushengine.wetmedia.WetMediaMode.NONE,
    val pickup: Float = 0.0f,
    val deposit: Float = 1.0f,
    val smudge: Float = 0.0f,
    val dilution: Float = 0.0f,
    val persistence: Float = 0.5f,
    val mixing: Float = 0.0f,
    val wetness: Float = 0.0f,
    val wetBleed: Float = 0f,
    val paintLoadCapacity: Float = 1.0f,
    val oilBristleDensity: Float = 0.5f,
    val watercolorPaperGrain: Boolean = false,
    
    // Tip Mask & Resources
    val textureResId: Int? = null,
    val customTipUri: String? = null,
    var customTipBitmap: Bitmap? = null,
    val importedFrom: BrushFormat = BrushFormat.UNKNOWN,
    val sourcePath: String? = null,
    val modifiedTimestamp: Long = System.currentTimeMillis(),
    val edgeMode: BrushEdgeMode = BrushEdgeMode.fromHardness(hardness, tipShape),
    val pressureCurveExponent: Float = 1.0f,
    var customGrainBitmap: Bitmap? = null,
    val importAnalysisSummary: String? = null
) {
    fun withEdgeMode(mode: BrushEdgeMode): BrushPreset {
        val nextTip = if (mode == BrushEdgeMode.DURA && tipShape == BrushTipShape.AIRBRUSH) {
            BrushTipShape.ROUND
        } else {
            tipShape
        }
        return copy(
            edgeMode = mode,
            hardness = mode.targetHardness,
            tipShape = nextTip
        )
    }
}

data class PerspectiveQuad(
    val tl: PointF = PointF(0f, 0f),
    val tr: PointF = PointF(100f, 0f),
    val br: PointF = PointF(100f, 100f),
    val bl: PointF = PointF(0f, 100f)
)

data class SelectionData(
    val points: List<PointF> = emptyList(),
    val bounds: Rect = Rect.Zero,
    val isActive: Boolean = false,
    val isLasso: Boolean = true,
    val isWand: Boolean = false,
    val wandPoints: List<PointF> = emptyList(),
    val featherRadius: Float = 0f,
    val selectionMode: SelectionMode = SelectionMode.REPLACE
)

data class Layer(
    val id: Long,
    val name: String,
    val visible: Boolean = true,
    val locked: Boolean = false,
    val alphaLocked: Boolean = false,
    val opacity: Float = 1f,
    val blendMode: BlendMode = BlendMode.NORMAL,
    val x: Float = 0f,
    val y: Float = 0f,
    val scale: Float = 1f,
    val rotation: Float = 0f,
    val parentFolderId: Long? = null,
    val isClippingMask: Boolean = false,
    val clipToBelow: Boolean = false,
    var bitmap: Bitmap? = null,
    var maskBitmap: Bitmap? = null,
    val maskEnabled: Boolean = true,
    val isMaskActive: Boolean = false
)

// ============================================================
// 🎬 ANIMATION MODELS (CLIP STUDIO PAINT EX & TOON BOOM STYLE)
// ============================================================

enum class ProjectType(val label: String) {
    ILLUSTRATION("Ilustración"),
    ANIMATION("Animación")
}

data class AnimationCel(
    val id: Long = System.currentTimeMillis(),
    val frameIndex: Int = 0, // 0-indexed frame position on the timeline
    val layerId: Long,       // Associated Layer holding the artwork bitmap
    val durationFrames: Int = 1, // Number of frames this cel is displayed on timeline
    val name: String = "Cel ${frameIndex + 1}"
)

data class AnimationTrackFolder(
    val id: Long = System.currentTimeMillis(),
    val name: String = "Carpeta Animación 1",
    val visible: Boolean = true,
    val locked: Boolean = false,
    val opacity: Float = 1f,
    val blendMode: BlendMode = BlendMode.NORMAL,
    val cels: List<AnimationCel> = emptyList(),
    val colorTag: Color = Color(0xFF2979FF)
)

data class OnionSkinConfig(
    val enabled: Boolean = false,
    val prevFramesCount: Int = 2, // 1 to 5
    val nextFramesCount: Int = 1, // 1 to 5
    val prevFrameColor: Color = Color(0xFFFF3366), // Customizable previous frame color (Red/Orange/Pink)
    val nextFrameColor: Color = Color(0xFF00E5FF), // Customizable next frame color (Cyan/Blue/Green)
    val startOpacity: Float = 0.55f, // 0.1 to 1.0
    val falloff: Float = 0.50f // Opacity multiplier for frames further away
)

data class AnimationProjectSettings(
    val fps: Int = 24, // Standard options: 12, 15, 24
    val totalFrames: Int = 24,
    val playbackStartFrame: Int = 0,
    val playbackEndFrame: Int = 23,
    val isLooping: Boolean = true,
    val onionSkin: OnionSkinConfig = OnionSkinConfig()
)

data class LayerFolder(
    val id: Long,
    val name: String,
    val isExpanded: Boolean = true,
    val visible: Boolean = true,
    val locked: Boolean = false,
    val layerIds: List<Long> = emptyList(),
    val opacity: Float = 1f,
    val blendMode: BlendMode = BlendMode.NORMAL
)

data class DocumentSettings(
    val width: Int = 1920,
    val height: Int = 1080,
    val dpi: Int = 300,
    val backgroundColor: Color = Color.White
)

data class Document(
    val id: Long = System.currentTimeMillis(),
    val name: String = "Ilustración Sin Título",
    val projectType: ProjectType = ProjectType.ILLUSTRATION,
    val settings: DocumentSettings = DocumentSettings(),
    val animationSettings: AnimationProjectSettings = AnimationProjectSettings(),
    val animationFolders: List<AnimationTrackFolder> = emptyList(),
    val layers: List<Layer> = listOf(Layer(1, "Capa 1")),
    val folders: List<LayerFolder> = emptyList(),
    val activeLayerId: Long = 1,
    val activeAnimationFolderId: Long? = null,
    val currentFrameIndex: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val modifiedAt: Long = System.currentTimeMillis()
)

enum class AppScreen {
    GALLERY,
    EDITOR
}

data class RecentProject(
    val id: Long,
    val name: String,
    val filePath: String,
    val thumbnailPath: String? = null,
    val lastModified: Long,
    val width: Int,
    val height: Int,
    val layerCount: Int = 1,
    val projectType: ProjectType = ProjectType.ILLUSTRATION,
    val fps: Int = 24,
    val totalFrames: Int = 1
)

data class Adjustment(
    val type: AdjustmentType,
    val value: Float,
    val enabled: Boolean = true
)

data class Selection(
    val id: Long,
    val bounds: Rect,
    val mode: SelectionMode = SelectionMode.REPLACE,
    val feather: Float = 0f,
    val invert: Boolean = false
)

data class TransformState(
    val mode: TransformMode = TransformMode.SCALE,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val rotation: Float = 0f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f
)

data class ImportedImage(
    val id: Long,
    val uri: Uri,
    val width: Int,
    val height: Int,
    val x: Float = 0f,
    val y: Float = 0f,
    val rotation: Float = 0f,
    val scale: Float = 1f,
    val opacity: Float = 1f,
    val layerId: Long? = null
)

data class TextLayerItem(
    val id: Long = System.currentTimeMillis(),
    val text: String = "LIVINXSTUDIO",
    val fontSize: Float = 36f,
    val fontFamily: String = "sans-serif",
    val color: Color = Color.Black,
    val x: Float = 100f,
    val y: Float = 100f,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val alignment: CustomTextAlign = CustomTextAlign.LEFT,
    val layerId: Long? = null
)

data class FillSettings(
    val mode: FillMode = FillMode.SOLID,
    val color1: Color = Color.Black,
    val color2: Color = Color.White,
    val tolerance: Float = 32f,
    val alpha: Float = 1f,
    val sampleAllLayers: Boolean = true
)

data class PerformanceSettings(
    val renderQuality: QualityMode = QualityMode.BALANCED,
    val maxPreviewSize: Int = 2048,
    val cacheHistorySteps: Int = 50,
    val livePreview: Boolean = true,
    val showFps: Boolean = true,
    val thumbnailSize: Int = 96
)

data class TabletSettings(
    val penButton1: TabletButtonAction = TabletButtonAction.UNDO,
    val penButton2: TabletButtonAction = TabletButtonAction.ERASER,
    val tabletButton1: TabletButtonAction = TabletButtonAction.ZOOM_IN,
    val tabletButton2: TabletButtonAction = TabletButtonAction.ZOOM_OUT,
    val tabletButton3: TabletButtonAction = TabletButtonAction.REDO,
    val tabletButton4: TabletButtonAction = TabletButtonAction.SAVE,
    val pressureCurve: Float = 1.0f,
    val pressureSensitivityEnabled: Boolean = true,
    val tiltSensitivityEnabled: Boolean = true,
    val palmRejection: Boolean = true,
    val palmRejectionSensitivity: PalmRejectionSensitivity = PalmRejectionSensitivity.MEDIUM,
    val multiTouchGesturesEnabled: Boolean = true,
    val immersiveFullscreen: Boolean = true,
    val keepScreenOn: Boolean = true,
    val fingerAction: FingerTouchAction = FingerTouchAction.DRAW,
    val stylusAction: StylusTouchAction = StylusTouchAction.DRAW,
    val mouseAction: MouseTouchAction = MouseTouchAction.DRAW,
    val strokePredictionEnabled: Boolean = true,
    val strokePredictionLeadMs: Int = 16,
    val customCombos: List<ButtonComboShortcut> = listOf(
        // Xbox defaults & combos
        ButtonComboShortcut("xb_undo", "Deshacer (Xbox)", ControllerType.XBOX, "B", "LB", StudioAction.UNDO),
        ButtonComboShortcut("xb_redo", "Rehacer (Xbox)", ControllerType.XBOX, "Y", "LB", StudioAction.REDO),
        ButtonComboShortcut("xb_brush", "Pincel (Xbox)", ControllerType.XBOX, "X", null, StudioAction.SELECT_BRUSH),
        ButtonComboShortcut("xb_eraser", "Borrador (Xbox)", ControllerType.XBOX, "Y", null, StudioAction.SELECT_ERASER),
        ButtonComboShortcut("xb_color", "Cuentagotas (Xbox)", ControllerType.XBOX, "A", null, StudioAction.SELECT_COLOR_PICKER),
        ButtonComboShortcut("xb_layers", "Capas (Xbox)", ControllerType.XBOX, "RB", "LB", StudioAction.TOGGLE_LAYERS),
        ButtonComboShortcut("xb_size_up", "Pincel + (Xbox)", ControllerType.XBOX, "DPAD_UP", null, StudioAction.INCREASE_BRUSH_SIZE),
        ButtonComboShortcut("xb_size_down", "Pincel - (Xbox)", ControllerType.XBOX, "DPAD_DOWN", null, StudioAction.DECREASE_BRUSH_SIZE),
        ButtonComboShortcut("xb_reset_view", "Ajustar Lienzo (Xbox)", ControllerType.XBOX, "LS_CLICK", null, StudioAction.RESET_VIEW),

        // PlayStation defaults & combos
        ButtonComboShortcut("ps_undo", "Deshacer (PS4/PS5)", ControllerType.PLAYSTATION, "Circle", "L1", StudioAction.UNDO),
        ButtonComboShortcut("ps_redo", "Rehacer (PS4/PS5)", ControllerType.PLAYSTATION, "Triangle", "L1", StudioAction.REDO),
        ButtonComboShortcut("ps_brush", "Pincel (PS4/PS5)", ControllerType.PLAYSTATION, "Square", null, StudioAction.SELECT_BRUSH),
        ButtonComboShortcut("ps_eraser", "Borrador (PS4/PS5)", ControllerType.PLAYSTATION, "Triangle", null, StudioAction.SELECT_ERASER),
        ButtonComboShortcut("ps_color", "Cuentagotas (PS4/PS5)", ControllerType.PLAYSTATION, "Cross", null, StudioAction.SELECT_COLOR_PICKER),
        ButtonComboShortcut("ps_layers", "Capas (PS4/PS5)", ControllerType.PLAYSTATION, "R1", "L1", StudioAction.TOGGLE_LAYERS),
        ButtonComboShortcut("ps_size_up", "Pincel + (PS4/PS5)", ControllerType.PLAYSTATION, "DPAD_UP", null, StudioAction.INCREASE_BRUSH_SIZE),
        ButtonComboShortcut("ps_size_down", "Pincel - (PS4/PS5)", ControllerType.PLAYSTATION, "DPAD_DOWN", null, StudioAction.DECREASE_BRUSH_SIZE),

        // Graphic Tablet defaults & combos
        ButtonComboShortcut("tab_btn1", "Boton Stylus 1", ControllerType.GRAPHIC_TABLET, "STYLUS_BTN_1", null, StudioAction.UNDO),
        ButtonComboShortcut("tab_btn2", "Boton Stylus 2", ControllerType.GRAPHIC_TABLET, "STYLUS_BTN_2", null, StudioAction.SELECT_ERASER),
        ButtonComboShortcut("tab_combo1", "Stylus 1 + 2", ControllerType.GRAPHIC_TABLET, "STYLUS_BTN_2", "STYLUS_BTN_1", StudioAction.SELECT_COLOR_PICKER)
    )
)

data class TimelapseConfig(
    val isRecording: Boolean = false,
    val isPaused: Boolean = false,
    val isEncoding: Boolean = false,
    val encodingProgress: Float = 0f,
    val captureMode: TimelapseCaptureMode = TimelapseCaptureMode.HYBRID,
    val speed: TimelapseSpeed = TimelapseSpeed.NORMAL,
    val frameIntervalMs: Long = 1000L,
    val addWatermark: Boolean = true,
    val watermarkText: String = "LUVINXSTUDIO",
    val watermarkOpacity: Float = 0.75f,
    val watermarkPosition: WatermarkPosition = WatermarkPosition.BOTTOM_RIGHT,
    val resolution: TimelapseResolution = TimelapseResolution.FULL_HD_1080P,
    val outputWidth: Int = 1920,
    val outputHeight: Int = 1080,
    val fps: Int = 30,
    val exportDurationMode: TimelapseExportDuration = TimelapseExportDuration.NATURAL,
    val recordedFrames: Int = 0,
    val recordingStartTime: Long = 0,
    val lastExportedUri: String? = null
)

data class PanelConfig(
    val id: String,
    val name: String,
    val position: PanelPosition,
    val isVisible: Boolean = true,
    val width: Dp = 280.dp,
    val height: Dp = Dp.Unspecified,
    val floatingOffset: androidx.compose.ui.geometry.Offset = androidx.compose.ui.geometry.Offset.Zero,
    val isPinned: Boolean = true
)
