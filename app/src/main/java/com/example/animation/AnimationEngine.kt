package com.example.animation

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.model.AnimationCel
import com.example.model.AnimationTrackFolder
import com.example.model.Document
import com.example.model.Layer
import com.example.model.OnionSkinConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * 🎬 Professional Animation Engine (Clip Studio Paint EX & Toon Boom Harmony Architecture)
 * Manages frame playback, timeline scrubbing, track/folder operations, cel exposures,
 * and real-time color-tinted onion skinning.
 */
class AnimationEngine(
    private val scope: CoroutineScope,
    private val onFrameChanged: (Int) -> Unit,
    private val onDocumentNeedsUpdate: () -> Unit
) {
    var isPlaying = false
        private set

    private var playbackJob: Job? = null

    /**
     * Starts continuous timeline playback at the project's configured frame rate (12, 15, 24 FPS).
     */
    fun play(doc: Document) {
        if (isPlaying) return
        isPlaying = true
        val fps = doc.animationSettings.fps.coerceIn(1, 60)
        val frameIntervalMs = (1000L / fps).coerceAtLeast(16L)

        playbackJob?.cancel()
        playbackJob = scope.launch(Dispatchers.Main) {
            val totalFrames = max(1, doc.animationSettings.totalFrames)
            var current = doc.currentFrameIndex

            while (isActive && isPlaying) {
                delay(frameIntervalMs)
                current = (current + 1) % totalFrames
                onFrameChanged(current)
            }
        }
    }

    /**
     * Pauses or stops playback.
     */
    fun stop() {
        isPlaying = false
        playbackJob?.cancel()
        playbackJob = null
    }

    fun togglePlay(doc: Document) {
        if (isPlaying) {
            stop()
        } else {
            play(doc)
        }
    }

    fun stepForward(doc: Document) {
        stop()
        val total = max(1, doc.animationSettings.totalFrames)
        val next = (doc.currentFrameIndex + 1) % total
        onFrameChanged(next)
    }

    fun stepBackward(doc: Document) {
        stop()
        val total = max(1, doc.animationSettings.totalFrames)
        val prev = if (doc.currentFrameIndex - 1 < 0) total - 1 else doc.currentFrameIndex - 1
        onFrameChanged(prev)
    }

    fun goToFirstFrame() {
        stop()
        onFrameChanged(0)
    }

    fun goToLastFrame(doc: Document) {
        stop()
        val last = max(0, doc.animationSettings.totalFrames - 1)
        onFrameChanged(last)
    }

    fun scrubToFrame(frameIndex: Int, doc: Document) {
        stop()
        val clamped = frameIndex.coerceIn(0, max(0, doc.animationSettings.totalFrames - 1))
        onFrameChanged(clamped)
    }

    /**
     * Finds the active cel for the current frame index in a given animation folder.
     */
    fun getCelAtFrame(folder: AnimationTrackFolder, frameIndex: Int): AnimationCel? {
        // Direct match or duration hold
        return folder.cels.find { cel ->
            frameIndex >= cel.frameIndex && frameIndex < (cel.frameIndex + cel.durationFrames)
        }
    }

    /**
     * Renders Onion Skin overlays for past and future frames into a target canvas.
     * Generates distinct color tints (e.g. Red for Past, Cyan for Future) with progressive opacity falloff.
     * Note: Onion skin is NOT drawn when playing or exporting.
     */
    fun drawOnionSkin(
        canvas: Canvas,
        doc: Document,
        destWidth: Int,
        destHeight: Int
    ) {
        if (isPlaying) return
        val config = doc.animationSettings.onionSkin
        if (!config.enabled) return

        val currentFrame = doc.currentFrameIndex
        val layersMap = doc.layers.associateBy { it.id }

        // 1. Draw Previous Frames (Past) -> Red/Orange tint
        val prevCount = config.prevFramesCount.coerceIn(0, 5)
        for (step in prevCount downTo 1) {
            val targetFrame = currentFrame - step
            if (targetFrame < 0) continue

            val falloffMultiplier = config.falloff.pow(step - 1)
            val alpha = (config.startOpacity * falloffMultiplier).coerceIn(0.05f, 0.9f)
            val tintColor = config.prevFrameColor.toArgb()

            drawCompositeFrameWithTint(
                canvas = canvas,
                doc = doc,
                frameIndex = targetFrame,
                layersMap = layersMap,
                tintColor = tintColor,
                alpha = alpha
            )
        }

        // 2. Draw Next Frames (Future) -> Cyan/Blue tint
        val nextCount = config.nextFramesCount.coerceIn(0, 5)
        for (step in 1..nextCount) {
            val targetFrame = currentFrame + step
            if (targetFrame >= doc.animationSettings.totalFrames) continue

            val falloffMultiplier = config.falloff.pow(step - 1)
            val alpha = (config.startOpacity * falloffMultiplier).coerceIn(0.05f, 0.9f)
            val tintColor = config.nextFrameColor.toArgb()

            drawCompositeFrameWithTint(
                canvas = canvas,
                doc = doc,
                frameIndex = targetFrame,
                layersMap = layersMap,
                tintColor = tintColor,
                alpha = alpha
            )
        }
    }

    private fun drawCompositeFrameWithTint(
        canvas: Canvas,
        doc: Document,
        frameIndex: Int,
        layersMap: Map<Long, Layer>,
        tintColor: Int,
        alpha: Float
    ) {
        // Use PorterDuff.Mode.SRC_IN so that any drawn stroke or color (even pure black)
        // is tinted completely to the configured onion skin color (e.g. Red for previous, Cyan for next)
        val colorFilter = PorterDuffColorFilter(tintColor, PorterDuff.Mode.SRC_IN)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            this.colorFilter = colorFilter
        }

        for (folder in doc.animationFolders) {
            if (!folder.visible || folder.opacity <= 0.01f) continue
            val cel = getCelAtFrame(folder, frameIndex) ?: continue
            val layer = layersMap[cel.layerId] ?: continue
            val bmp = layer.bitmap ?: continue
            if (bmp.isRecycled) continue

            paint.alpha = ((alpha * folder.opacity * layer.opacity) * 255).toInt().coerceIn(0, 255)
            canvas.drawBitmap(bmp, 0f, 0f, paint)
        }
    }
}
