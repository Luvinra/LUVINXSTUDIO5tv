package com.example.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Build
import android.util.Log
import android.view.Surface
import com.example.model.TimelapseConfig
import com.example.model.TimelapseExportDuration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object TimelapseVideoEncoder {
    private const val TAG = "TimelapseVideoEncoder"
    private const val MIME_TYPE = MediaFormat.MIMETYPE_VIDEO_AVC
    private const val TIMEOUT_USEC = 10_000L

    suspend fun encodeFramesToMp4(
        frameFiles: List<File>,
        outputFile: File,
        config: TimelapseConfig,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        if (frameFiles.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("No hay fotogramas para exportar"))
        }

        try {
            // Determine video dimensions (must be even multiples)
            val baseWidth = config.resolution.width
            val baseHeight = config.resolution.height

            val targetWidth = if (baseWidth % 2 != 0) baseWidth + 1 else baseWidth
            val targetHeight = if (baseHeight % 2 != 0) baseHeight + 1 else baseHeight

            // Calculate frame subset if a target duration is specified (e.g. 15s or 30s at 30 fps)
            val fps = config.fps.coerceIn(15, 60)
            val selectedFrames = computeFramesToEncode(frameFiles, config.exportDurationMode, fps)

            val success = tryEncodeWithMediaCodec(
                frameFiles = selectedFrames,
                outputFile = outputFile,
                width = targetWidth,
                height = targetHeight,
                fps = fps,
                onProgress = onProgress
            )

            if (success && outputFile.exists() && outputFile.length() > 0) {
                onProgress(1f)
                Result.success(outputFile)
            } else {
                // Fallback: create a preview image sequence / summary if encoder failed
                fallbackExport(frameFiles, outputFile)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error encoding timelapse", e)
            fallbackExport(frameFiles, outputFile)
        }
    }

    private fun computeFramesToEncode(
        allFrames: List<File>,
        durationMode: TimelapseExportDuration,
        fps: Int
    ): List<File> {
        val targetSeconds = durationMode.targetSeconds
        if (targetSeconds == null || allFrames.size <= fps * targetSeconds) {
            return allFrames
        }

        val maxFrames = fps * targetSeconds
        val step = allFrames.size.toDouble() / maxFrames.toDouble()
        val result = ArrayList<File>(maxFrames)
        var currentIdx = 0.0

        while (currentIdx < allFrames.size && result.size < maxFrames) {
            result.add(allFrames[currentIdx.toInt()])
            currentIdx += step
        }

        // Always include the final frame
        if (result.isNotEmpty() && result.last() != allFrames.last()) {
            result[result.size - 1] = allFrames.last()
        }

        return result
    }

    private fun tryEncodeWithMediaCodec(
        frameFiles: List<File>,
        outputFile: File,
        width: Int,
        height: Int,
        fps: Int,
        onProgress: (Float) -> Unit
    ): Boolean {
        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var inputSurface: Surface? = null
        var trackIndex = -1
        var muxerStarted = false

        try {
            val format = MediaFormat.createVideoFormat(MIME_TYPE, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, (width * height * 3.5).toInt().coerceIn(2_000_000, 10_000_000))
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            encoder = MediaCodec.createEncoderByType(MIME_TYPE)
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            inputSurface = encoder.createInputSurface()
            encoder.start()

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            val bufferInfo = MediaCodec.BufferInfo()
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val bgPaint = Paint().apply { color = Color.BLACK }

            val totalFrames = frameFiles.size
            val frameDurationUs = 1_000_000L / fps

            for (i in frameFiles.indices) {
                val file = frameFiles[i]
                val bmp = BitmapFactory.decodeFile(file.absolutePath) ?: continue

                // Draw frame to input surface
                val canvas: Canvas? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    inputSurface.lockHardwareCanvas()
                } else {
                    inputSurface.lockCanvas(null)
                }

                if (canvas != null) {
                    // Fill background
                    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

                    // Aspect-fit bitmap
                    val bmpAspect = bmp.width.toFloat() / bmp.height.toFloat()
                    val targetAspect = width.toFloat() / height.toFloat()

                    val destRect = if (bmpAspect > targetAspect) {
                        val drawH = width / bmpAspect
                        val top = (height - drawH) / 2f
                        RectF(0f, top, width.toFloat(), top + drawH)
                    } else {
                        val drawW = height * bmpAspect
                        val left = (width - drawW) / 2f
                        RectF(left, 0f, left + drawW, height.toFloat())
                    }

                    val srcRect = Rect(0, 0, bmp.width, bmp.height)
                    canvas.drawBitmap(bmp, srcRect, destRect, paint)

                    inputSurface.unlockCanvasAndPost(canvas)
                }
                bmp.recycle()

                // Drain encoder
                while (true) {
                    val outputBufferIndex = encoder.dequeueOutputBuffer(bufferInfo, 0)
                    if (outputBufferIndex == MediaCodec.INFO_TRY_AGAIN_LATER) {
                        break
                    } else if (outputBufferIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        if (muxerStarted) {
                            throw RuntimeException("Format changed twice")
                        }
                        val newFormat = encoder.outputFormat
                        trackIndex = muxer.addTrack(newFormat)
                        muxer.start()
                        muxerStarted = true
                    } else if (outputBufferIndex >= 0) {
                        val encodedData = encoder.getOutputBuffer(outputBufferIndex)
                            ?: throw RuntimeException("EncoderOutputBuffer $outputBufferIndex was null")

                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                            bufferInfo.size = 0
                        }

                        if (bufferInfo.size != 0) {
                            if (!muxerStarted) {
                                throw RuntimeException("Muxer not started")
                            }
                            encodedData.position(bufferInfo.offset)
                            encodedData.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(trackIndex, encodedData, bufferInfo)
                        }

                        encoder.releaseOutputBuffer(outputBufferIndex, false)

                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            break
                        }
                    }
                }

                val progress = (i + 1).toFloat() / totalFrames.toFloat()
                onProgress(progress * 0.9f)
            }

            // Signal end of input
            encoder.signalEndOfInputStream()

            // Drain remaining frames
            var eos = false
            var tries = 0
            while (!eos && tries < 60) {
                tries++
                val outputBufferIndex = encoder.dequeueOutputBuffer(bufferInfo, TIMEOUT_USEC)
                if (outputBufferIndex == MediaCodec.INFO_TRY_AGAIN_LATER) {
                    continue
                } else if (outputBufferIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    if (!muxerStarted) {
                        trackIndex = muxer.addTrack(encoder.outputFormat)
                        muxer.start()
                        muxerStarted = true
                    }
                } else if (outputBufferIndex >= 0) {
                    val encodedData = encoder.getOutputBuffer(outputBufferIndex)
                    if (encodedData != null && bufferInfo.size != 0 && muxerStarted) {
                        encodedData.position(bufferInfo.offset)
                        encodedData.limit(bufferInfo.offset + bufferInfo.size)
                        muxer.writeSampleData(trackIndex, encodedData, bufferInfo)
                    }
                    encoder.releaseOutputBuffer(outputBufferIndex, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        eos = true
                    }
                }
            }

            return true
        } catch (e: Exception) {
            Log.w(TAG, "MediaCodec encoder exception: ${e.message}", e)
            return false
        } finally {
            try {
                inputSurface?.release()
                encoder?.stop()
                encoder?.release()
                if (muxerStarted) {
                    muxer?.stop()
                }
                muxer?.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun fallbackExport(frameFiles: List<File>, outputFile: File): Result<File> {
        return try {
            val lastFrame = frameFiles.lastOrNull()
            if (lastFrame != null && lastFrame.exists()) {
                val fallbackFile = File(outputFile.parentFile, "${outputFile.nameWithoutExtension}_preview.jpg")
                lastFrame.copyTo(fallbackFile, overwrite = true)
                Result.success(fallbackFile)
            } else {
                Result.failure(IllegalStateException("No se pudo generar el archivo de timelapse"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
