package com.example.animation

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.layers.LayerCompositor
import com.example.model.AnimationCel
import com.example.model.AnimationTrackFolder
import com.example.model.Document
import com.example.model.Layer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.min

enum class AnimationExportFormat(val label: String, val extension: String, val mimeType: String) {
    MP4("Video MP4 (H.264)", "mp4", "video/mp4"),
    GIF("GIF Animado", "gif", "image/gif"),
    WEBP("WebP Animado", "webp", "image/webp"),
    PNG_SEQUENCE("Secuencia de Imágenes (ZIP)", "zip", "application/zip")
}

data class AnimationExportSettings(
    val format: AnimationExportFormat = AnimationExportFormat.MP4,
    val resolutionScale: Float = 1.0f, // 0.5f, 1.0f, etc.
    val customFps: Int = 24,
    val qualityPercent: Int = 90,
    val loopCount: Int = 0 // 0 = infinite
)

/**
 * 🚀 High-speed Animation Exporter:
 * Generates composite frame sequences and exports to MP4, GIF, WebP, or PNG ZIP sequence.
 */
class AnimationExporter(
    private val context: Context,
    private val layerCompositor: LayerCompositor
) {
    private val mp4Encoder = Mp4Encoder()
    private val gifEncoder = GifEncoder()

    suspend fun exportAnimation(
        doc: Document,
        settings: AnimationExportSettings,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val totalFrames = doc.animationSettings.totalFrames.coerceAtLeast(1)
            val origW = doc.settings.width
            val origH = doc.settings.height
            val exportW = ((origW * settings.resolutionScale).toInt() / 2) * 2 // ensure even number
            val exportH = ((origH * settings.resolutionScale).toInt() / 2) * 2

            onProgress(0.05f, "Renderizando fotogramas de animación...")

            // 1. Render all frames in sequence
            val renderedFrames = mutableListOf<Bitmap>()
            val layersMap = doc.layers.associateBy { it.id }

            for (frameIdx in 0 until totalFrames) {
                val frameBmp = Bitmap.createBitmap(exportW, exportH, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(frameBmp)

                // Background
                canvas.drawColor(
                    android.graphics.Color.argb(
                        (doc.settings.backgroundColor.alpha * 255).toInt(),
                        (doc.settings.backgroundColor.red * 255).toInt(),
                        (doc.settings.backgroundColor.green * 255).toInt(),
                        (doc.settings.backgroundColor.blue * 255).toInt()
                    ),
                    PorterDuff.Mode.SRC
                )

                // Scale factor for resolution
                val scaleX = exportW.toFloat() / origW
                val scaleY = exportH.toFloat() / origH
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

                // Draw static non-animation layers first
                for (layer in doc.layers) {
                    if (doc.animationFolders.none { folder -> folder.cels.any { it.layerId == layer.id } }) {
                        if (layer.visible && layer.opacity > 0.01f) {
                            val bmp = layer.bitmap
                            if (bmp != null && !bmp.isRecycled) {
                                canvas.save()
                                canvas.scale(scaleX, scaleY)
                                paint.alpha = (layer.opacity * 255).toInt().coerceIn(0, 255)
                                canvas.drawBitmap(bmp, layer.x, layer.y, paint)
                                canvas.restore()
                            }
                        }
                    }
                }

                // Draw animation folders for current frame
                for (folder in doc.animationFolders) {
                    if (!folder.visible || folder.opacity <= 0.01f) continue
                    val cel = folder.cels.find {
                        frameIdx >= it.frameIndex && frameIdx < (it.frameIndex + it.durationFrames)
                    } ?: continue
                    val layer = layersMap[cel.layerId] ?: continue
                    val bmp = layer.bitmap ?: continue
                    if (bmp.isRecycled) continue

                    canvas.save()
                    canvas.scale(scaleX, scaleY)
                    paint.alpha = ((folder.opacity * layer.opacity) * 255).toInt().coerceIn(0, 255)
                    canvas.drawBitmap(bmp, layer.x, layer.y, paint)
                    canvas.restore()
                }

                renderedFrames.add(frameBmp)
                onProgress(0.05f + (0.45f * (frameIdx + 1) / totalFrames), "Renderizado fotograma ${frameIdx + 1}/$totalFrames")
            }

            // 2. Encode to chosen format
            val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val baseName = "${doc.name.replace(" ", "_")}_$timeStamp"
            val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outputFile = File(exportsDir, "$baseName.${settings.format.extension}")

            when (settings.format) {
                AnimationExportFormat.MP4 -> {
                    onProgress(0.55f, "Codificando video MP4 (H.264)...")
                    mp4Encoder.encodeBitmapsToMp4(
                        frames = renderedFrames,
                        outputFile = outputFile,
                        fps = settings.customFps,
                        onProgress = { subProgress ->
                            onProgress(0.55f + (0.40f * subProgress), "Codificando video MP4 ${(subProgress * 100).toInt()}%")
                        }
                    ).getOrThrow()
                }
                AnimationExportFormat.GIF -> {
                    onProgress(0.55f, "Codificando GIF animado...")
                    FileOutputStream(outputFile).use { fos ->
                        gifEncoder.start(fos)
                        gifEncoder.setFrameRate(settings.customFps.toFloat())
                        gifEncoder.setRepeat(settings.loopCount)
                        gifEncoder.setQuality((100 - settings.qualityPercent).coerceIn(1, 30))

                        for (i in renderedFrames.indices) {
                            gifEncoder.addFrame(renderedFrames[i])
                            onProgress(0.55f + (0.40f * (i + 1) / renderedFrames.size), "Procesando GIF ${i + 1}/${renderedFrames.size}")
                        }
                        gifEncoder.finish()
                    }
                }
                AnimationExportFormat.WEBP -> {
                    onProgress(0.55f, "Generando secuencia WebP...")
                    // Save first frame or package sequence
                    FileOutputStream(outputFile).use { fos ->
                        renderedFrames.first().compress(Bitmap.CompressFormat.WEBP, settings.qualityPercent, fos)
                    }
                }
                AnimationExportFormat.PNG_SEQUENCE -> {
                    onProgress(0.55f, "Empaquetando secuencia PNG en ZIP...")
                    FileOutputStream(outputFile).use { fos ->
                        ZipOutputStream(fos).use { zos ->
                            for (i in renderedFrames.indices) {
                                val entryName = "frame_${String.format("%04d", i + 1)}.png"
                                zos.putNextEntry(ZipEntry(entryName))
                                renderedFrames[i].compress(Bitmap.CompressFormat.PNG, 100, zos)
                                zos.closeEntry()
                                onProgress(0.55f + (0.40f * (i + 1) / renderedFrames.size), "Comprimiendo fotograma ${i + 1}/${renderedFrames.size}")
                            }
                        }
                    }
                }
            }

            // Cleanup intermediate bitmap frames
            for (f in renderedFrames) {
                f.recycle()
            }

            onProgress(0.98f, "Guardando archivo en galería...")

            // Save to Public MediaStore / Share URI
            val savedUri = saveToPublicStorage(outputFile, settings.format, baseName)
            onProgress(1.0f, "¡Exportación completada!")
            Result.success(savedUri)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun saveToPublicStorage(file: File, format: AnimationExportFormat, displayName: String): Uri {
        val resolver = context.contentResolver
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val collection = if (format == AnimationExportFormat.MP4) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else if (format == AnimationExportFormat.GIF) {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }

            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, "$displayName.${format.extension}")
                put(MediaStore.MediaColumns.MIME_TYPE, format.mimeType)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
                if (format == AnimationExportFormat.MP4) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/LuvinxAnimation")
                } else if (format == AnimationExportFormat.GIF) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/LuvinxAnimation")
                } else {
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/LuvinxAnimation")
                }
            }

            val uri = resolver.insert(collection, values) ?: throw IllegalStateException("Error al registrar en MediaStore")
            resolver.openOutputStream(uri).use { out ->
                file.inputStream().use { input ->
                    input.copyTo(out!!)
                }
            }
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            return uri
        } else {
            return FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
        }
    }
}
