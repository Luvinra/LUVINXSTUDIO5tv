package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.model.TimelapseCaptureMode
import com.example.model.TimelapseConfig
import com.example.model.TimelapseExportDuration
import com.example.model.TimelapseResolution
import com.example.model.TimelapseSpeed
import com.example.model.WatermarkPosition
import com.example.service.TimelapseServiceBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class TimelapseManager(private val context: Context) {

    var config by mutableStateOf(TimelapseConfig())
        private set

    private val scope = CoroutineScope(Dispatchers.Main.immediate)

    init {
        // Observe real-time state from the background recording service
        scope.launch {
            TimelapseServiceBridge.configState.collectLatest { serviceConfig ->
                config = serviceConfig
            }
        }
    }

    fun updateSpeed(speed: TimelapseSpeed) {
        val updated = config.copy(
            speed = speed,
            frameIntervalMs = speed.intervalMs
        )
        config = updated
        TimelapseServiceBridge.updateConfig(updated)
    }

    fun updateCaptureMode(mode: TimelapseCaptureMode) {
        val updated = config.copy(captureMode = mode)
        config = updated
        TimelapseServiceBridge.updateConfig(updated)
    }

    fun updateResolution(resolution: TimelapseResolution) {
        val updated = config.copy(
            resolution = resolution,
            outputWidth = resolution.width,
            outputHeight = resolution.height
        )
        config = updated
        TimelapseServiceBridge.updateConfig(updated)
    }

    fun updateFps(fps: Int) {
        val updated = config.copy(fps = fps.coerceIn(15, 60))
        config = updated
        TimelapseServiceBridge.updateConfig(updated)
    }

    fun updateExportDuration(mode: TimelapseExportDuration) {
        val updated = config.copy(exportDurationMode = mode)
        config = updated
        TimelapseServiceBridge.updateConfig(updated)
    }

    fun toggleWatermark(enable: Boolean) {
        val updated = config.copy(addWatermark = enable)
        config = updated
        TimelapseServiceBridge.updateConfig(updated)
    }

    fun updateWatermarkText(text: String) {
        val updated = config.copy(watermarkText = text)
        config = updated
        TimelapseServiceBridge.updateConfig(updated)
    }

    fun updateWatermarkOpacity(opacity: Float) {
        val updated = config.copy(watermarkOpacity = opacity.coerceIn(0.1f, 1f))
        config = updated
        TimelapseServiceBridge.updateConfig(updated)
    }

    fun setWatermarkPosition(position: WatermarkPosition) {
        val updated = config.copy(watermarkPosition = position)
        config = updated
        TimelapseServiceBridge.updateConfig(updated)
    }

    fun startRecording(compositeBitmapSupplier: () -> Bitmap?) {
        if (config.isRecording) return
        TimelapseServiceBridge.startServiceRecording(
            context = context,
            config = config,
            bitmapSupplier = compositeBitmapSupplier
        )
    }

    fun pauseRecording() {
        if (!config.isRecording || config.isPaused) return
        TimelapseServiceBridge.pauseServiceRecording(context)
    }

    fun resumeRecording() {
        if (!config.isRecording || !config.isPaused) return
        TimelapseServiceBridge.resumeServiceRecording(context)
    }

    fun togglePause() {
        if (config.isPaused) {
            resumeRecording()
        } else {
            pauseRecording()
        }
    }

    fun stopRecording(onComplete: (Result<Uri>) -> Unit) {
        if (!config.isRecording) {
            onComplete(Result.failure(IllegalStateException("No hay grabación activa")))
            return
        }
        TimelapseServiceBridge.stopServiceRecording(context, onComplete)
    }

    suspend fun stopRecordingAsync(): Result<Uri> = suspendCancellableCoroutine { continuation ->
        stopRecording { result ->
            if (continuation.isActive) {
                continuation.resume(result)
            }
        }
    }

    fun discardRecording() {
        TimelapseServiceBridge.discardServiceRecording(context)
    }

    fun captureFrameOnStrokeCommit(compositeBitmap: Bitmap) {
        if (!config.isRecording || config.isPaused) return
        TimelapseServiceBridge.notifyStrokeCommitted(compositeBitmap)
    }

    fun getEstimatedDurationSeconds(): Long {
        val frames = config.recordedFrames
        val fps = config.fps.coerceAtLeast(1)
        val targetSeconds = config.exportDurationMode.targetSeconds
        return if (targetSeconds != null && frames > 0) {
            targetSeconds.toLong()
        } else {
            (frames.toDouble() / fps.toDouble()).toLong().coerceAtLeast(0)
        }
    }

    fun clear() {
        discardRecording()
    }
}
