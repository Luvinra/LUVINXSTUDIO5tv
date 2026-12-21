package com.example.manga

import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import androidx.compose.ui.graphics.Color

/**
 * Data structures for Comic / Manga Frame Borders & Vector Speech Balloons
 */

// ============================================================
// 🖼️ MANGA FRAME BORDER MODELS
// ============================================================

data class MangaFramePanel(
    val id: Long = System.currentTimeMillis(),
    val name: String = "Viñeta 1",
    val bounds: RectF = RectF(50f, 50f, 500f, 500f),
    val polygonPoints: List<PointF> = listOf(
        PointF(50f, 50f),
        PointF(500f, 50f),
        PointF(500f, 500f),
        PointF(50f, 500f)
    ),
    val borderWidth: Float = 3f,
    val borderColor: Color = Color.Black,
    val backgroundColor: Color = Color.Transparent,
    val isLocked: Boolean = false,
    val layerFolderId: Long? = null
)

data class MangaFrameConfig(
    val defaultBorderWidth: Float = 3.5f,
    val defaultGutterHorizontal: Float = 24f, // Space between columns
    val defaultGutterVertical: Float = 36f,   // Space between rows
    val defaultBorderColor: Color = Color.Black,
    val snapToMargins: Boolean = true,
    val pageMarginLeft: Float = 40f,
    val pageMarginTop: Float = 40f,
    val pageMarginRight: Float = 40f,
    val pageMarginBottom: Float = 40f
)

// ============================================================
// 💬 SPEECH BALLOONS & DIALOG MODELS
// ============================================================

enum class BalloonShape(val label: String) {
    OVAL("Óvalo / Redondo"),
    ROUNDED_RECT("Rectangular"),
    CLOUD_THOUGHT("Pensamiento (Nube)"),
    SCREAM_EXPLOSION("Grito / Explosión"),
    SHOUT_ACTION("Impacto / Acción"),
    WHISPER_DASHED("Susurro (Discontinuo)")
}

enum class TextOrientation(val label: String) {
    HORIZONTAL("Horizontal (Occidental)"),
    VERTICAL("Vertical (Manga Japonés)")
}

data class SpeechBalloonItem(
    val id: Long = System.currentTimeMillis(),
    val text: String = "¡Hola!",
    val x: Float = 200f,
    val y: Float = 200f,
    val width: Float = 220f,
    val height: Float = 140f,
    val shape: BalloonShape = BalloonShape.OVAL,
    val fillColor: Color = Color.White,
    val strokeColor: Color = Color.Black,
    val strokeWidth: Float = 3f,
    val cornerRadius: Float = 24f,

    // Orientable Tail (Rabillo)
    val hasTail: Boolean = true,
    val tailTipX: Float = 160f,
    val tailTipY: Float = 340f,
    val tailBaseWidth: Float = 28f,
    val tailCurvature: Float = 0f,

    // Typography
    val textColor: Color = Color.Black,
    val fontSize: Float = 22f,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val orientation: TextOrientation = TextOrientation.HORIZONTAL,
    val fontFamily: String = "sans-serif"
)
