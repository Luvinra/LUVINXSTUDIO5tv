package com.example.animation

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Movie
import android.graphics.Paint
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import com.example.model.AnimationCel
import com.example.model.AnimationTrackFolder
import com.example.model.Layer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import kotlin.math.min

/**
 * 📥 High-performance Media Importer for Animation Mode:
 * Automatically parses and extracts frames from Videos (MP4, etc.), Animated GIFs,
 * WebP images, and organizes them cleanly into a new Animation Track Folder with timeline cels.
 */
class AnimationMediaImporter(private val context: Context) {

    data class ImportedAnimationResult(
        val folder: AnimationTrackFolder,
        val layers: List<Layer>,
        val extractedFrameCount: Int,
        val detectedFps: Int
    )

    suspend fun importMedia(
        uri: Uri,
        targetWidth: Int,
        targetHeight: Int,
        projectFps: Int,
        maxFrames: Int = 300,
        onProgress: (Float) -> Unit = {}
    ): Result<ImportedAnimationResult> = withContext(Dispatchers.IO) {
        try {
            val contentResolver = context.contentResolver
            val mimeType = contentResolver.getType(uri)?.lowercase() ?: ""
            val fileName = getFileName(uri).lowercase()

            val isVideo = mimeType.startsWith("video") || fileName.endsWith(".mp4") || fileName.endsWith(".mov") ||
                    fileName.endsWith(".mkv") || fileName.endsWith(".webm") || fileName.endsWith(".3gp") || fileName.endsWith(".avi")
            val isGif = mimeType.contains("gif") || fileName.endsWith(".gif")
            val isWebp = mimeType.contains("webp") || fileName.endsWith(".webp")

            val extractedBitmaps = mutableListOf<Bitmap>()
            var detectedFps = projectFps

            if (isVideo) {
                val videoFrames = extractVideoFrames(uri, targetWidth, targetHeight, projectFps, maxFrames, onProgress)
                extractedBitmaps.addAll(videoFrames)
            } else if (isGif) {
                val gifFrames = extractGifFrames(uri, targetWidth, targetHeight, projectFps, maxFrames, onProgress)
                extractedBitmaps.addAll(gifFrames)
                detectedFps = if (projectFps in listOf(8, 12, 15, 24, 30)) projectFps else 12
            } else if (isWebp) {
                val webpFrames = extractWebpFrames(uri, targetWidth, targetHeight, projectFps, maxFrames, onProgress)
                extractedBitmaps.addAll(webpFrames)
            } else {
                // Single image fallback
                val stream = contentResolver.openInputStream(uri)
                val rawBmp = BitmapFactory.decodeStream(stream)
                stream?.close()
                if (rawBmp != null) {
                    val scaled = scaleToFit(rawBmp, targetWidth, targetHeight)
                    extractedBitmaps.add(scaled)
                }
            }

            if (extractedBitmaps.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("No se pudieron extraer fotogramas del archivo multimedia seleccionado."))
            }

            // Create new AnimationTrackFolder and Layer objects for the imported sequence
            val folderId = System.currentTimeMillis()
            val rawName = getFileName(uri)
            val folderBaseName = rawName.substringBeforeLast(".").take(16)
            val folderName = "🎞️ $folderBaseName (Ref)"

            val newLayers = mutableListOf<Layer>()
            val newCels = mutableListOf<AnimationCel>()

            for (i in extractedBitmaps.indices) {
                val layerId = folderId + 1000L + i
                val bmp = extractedBitmaps[i]
                val layer = Layer(
                    id = layerId,
                    name = "Cuadro ${i + 1}",
                    visible = true,
                    opacity = 1f,
                    bitmap = bmp,
                    parentFolderId = folderId
                )
                newLayers.add(layer)

                val cel = AnimationCel(
                    id = folderId + 2000L + i,
                    frameIndex = i,
                    layerId = layerId,
                    durationFrames = 1,
                    name = "Cel ${i + 1}"
                )
                newCels.add(cel)
            }

            // Initial opacity 0.65f for easy tracing / rotoscoping ("para calcar")
            val animationFolder = AnimationTrackFolder(
                id = folderId,
                name = folderName,
                visible = true,
                opacity = 0.65f,
                cels = newCels,
                colorTag = androidx.compose.ui.graphics.Color(0xFFFFB74D)
            )

            Result.success(
                ImportedAnimationResult(
                    folder = animationFolder,
                    layers = newLayers,
                    extractedFrameCount = extractedBitmaps.size,
                    detectedFps = detectedFps
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun extractVideoFrames(
        uri: Uri,
        targetWidth: Int,
        targetHeight: Int,
        fps: Int,
        maxFrames: Int,
        onProgress: (Float) -> Unit
    ): List<Bitmap> {
        val retriever = MediaMetadataRetriever()
        val frames = mutableListOf<Bitmap>()
        try {
            retriever.setDataSource(context, uri)
            val durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            val durationMs = durationStr?.toLongOrNull() ?: 3000L

            val safeFps = fps.coerceIn(6, 60)
            val frameIntervalUs = (1_000_000L / safeFps)
            val totalUs = durationMs * 1000L
            val frameCount = min(maxFrames.toLong(), (totalUs / frameIntervalUs).coerceAtLeast(1L)).toInt()

            for (i in 0 until frameCount) {
                val timeUs = i * frameIntervalUs
                val rawFrame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    retriever.getScaledFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST, targetWidth, targetHeight)
                } else {
                    retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                }

                if (rawFrame != null) {
                    val scaled = scaleToFit(rawFrame, targetWidth, targetHeight)
                    frames.add(scaled)
                    if (scaled != rawFrame) {
                        rawFrame.recycle()
                    }
                }
                onProgress((i + 1).toFloat() / frameCount)
            }
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {}
        }
        return frames
    }

    private fun extractGifFrames(
        uri: Uri,
        targetWidth: Int,
        targetHeight: Int,
        projectFps: Int,
        maxFrames: Int,
        onProgress: (Float) -> Unit
    ): List<Bitmap> {
        val frames = mutableListOf<Bitmap>()
        val input = context.contentResolver.openInputStream(uri) ?: return frames
        val bytes = input.readBytes()
        input.close()

        val movie = Movie.decodeByteArray(bytes, 0, bytes.size)
        if (movie != null && movie.duration() > 0) {
            val movieW = movie.width().coerceAtLeast(1)
            val movieH = movie.height().coerceAtLeast(1)
            val duration = movie.duration()

            // Calculate sampling step based on project FPS or default 12 FPS
            val effectiveFps = projectFps.coerceIn(8, 30)
            val stepMs = (1000 / effectiveFps).coerceAtLeast(20)
            val count = min(maxFrames, (duration / stepMs).coerceAtLeast(1))

            for (i in 0 until count) {
                val timeMs = i * stepMs
                movie.setTime(timeMs)

                val tempBmp = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(tempBmp)

                // Scale movie centered inside canvas
                val scale = min(targetWidth.toFloat() / movieW, targetHeight.toFloat() / movieH)
                val drawW = movieW * scale
                val drawH = movieH * scale
                val left = (targetWidth - drawW) / 2f
                val top = (targetHeight - drawH) / 2f

                canvas.save()
                canvas.translate(left, top)
                canvas.scale(scale, scale)
                movie.draw(canvas, 0f, 0f)
                canvas.restore()

                frames.add(tempBmp)
                onProgress((i + 1).toFloat() / count)
            }
        } else {
            // Fallback decode single frame or using BitmapFactory
            val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            if (raw != null) {
                frames.add(scaleToFit(raw, targetWidth, targetHeight))
            }
        }
        return frames
    }

    private fun extractWebpFrames(
        uri: Uri,
        targetWidth: Int,
        targetHeight: Int,
        projectFps: Int,
        maxFrames: Int,
        onProgress: (Float) -> Unit
    ): List<Bitmap> {
        val frames = mutableListOf<Bitmap>()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                val drawable = ImageDecoder.decodeDrawable(source)
                if (drawable is android.graphics.drawable.AnimatedImageDrawable) {
                    val durationMs = 2000L // default estimation for webp loop
                    val effectiveFps = projectFps.coerceIn(8, 30)
                    val stepMs = 1000 / effectiveFps
                    val count = min(maxFrames, (durationMs / stepMs).toInt()).coerceAtLeast(1)

                    drawable.start()
                    for (i in 0 until count) {
                        val tempBmp = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(tempBmp)
                        drawable.setBounds(0, 0, targetWidth, targetHeight)
                        drawable.draw(canvas)
                        frames.add(tempBmp)
                        onProgress((i + 1).toFloat() / count)
                    }
                    drawable.stop()
                    if (frames.isNotEmpty()) return frames
                }
            }
        } catch (_: Exception) {}

        // Fallback: decode as standard bitmap or video stream
        try {
            val input = context.contentResolver.openInputStream(uri)
            val raw = BitmapFactory.decodeStream(input)
            input?.close()
            if (raw != null) {
                frames.add(scaleToFit(raw, targetWidth, targetHeight))
            }
        } catch (_: Exception) {}

        return frames
    }

    private fun scaleToFit(src: Bitmap, targetW: Int, targetH: Int): Bitmap {
        val output = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        val scale = min(targetW.toFloat() / src.width, targetH.toFloat() / src.height)
        val drawW = src.width * scale
        val drawH = src.height * scale
        val left = (targetW - drawW) / 2f
        val top = (targetH - drawH) / 2f

        val srcRect = android.graphics.Rect(0, 0, src.width, src.height)
        val destRect = android.graphics.RectF(left, top, left + drawW, top + drawH)
        canvas.drawBitmap(src, srcRect, destRect, paint)
        return output
    }

    private fun getFileName(uri: Uri): String {
        var name = "archivo_animacion"
        try {
            val cursor = context.contentResolver.query(uri, null, null, null, null)
            cursor?.use {
                if (it.moveToFirst()) {
                    val nameIndex = it.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (nameIndex != -1) {
                        name = it.getString(nameIndex)
                    }
                }
            }
        } catch (_: Exception) {}
        return name
    }
}
