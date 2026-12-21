package com.example.service

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import com.example.model.TimelapseCaptureMode
import com.example.model.TimelapseConfig
import com.example.model.TimelapseExportDuration
import com.example.model.TimelapseResolution
import com.example.model.TimelapseSpeed
import com.example.model.WatermarkPosition
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference

object TimelapseServiceBridge {

    private val _configState = MutableStateFlow(TimelapseConfig())
    val configState: StateFlow<TimelapseConfig> = _configState.asStateFlow()

    // Weak reference to composite bitmap provider to avoid leaks
    var canvasBitmapProvider: (() -> Bitmap?)? = null

    // Callbacks
    var onRecordingFinishedListener: ((Result<Uri>) -> Unit)? = null

    fun updateConfig(config: TimelapseConfig) {
        _configState.value = config
    }

    fun updateState(transform: (TimelapseConfig) -> TimelapseConfig) {
        _configState.value = transform(_configState.value)
    }

    fun startServiceRecording(
        context: Context,
        config: TimelapseConfig,
        bitmapSupplier: () -> Bitmap?
    ) {
        canvasBitmapProvider = bitmapSupplier
        _configState.value = config.copy(
            isRecording = true,
            isPaused = false,
            isEncoding = false,
            recordedFrames = 0,
            recordingStartTime = System.currentTimeMillis()
        )

        val intent = Intent(context, TimelapseRecordingService::class.java).apply {
            action = TimelapseRecordingService.ACTION_START
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    }

    fun pauseServiceRecording(context: Context) {
        _configState.value = _configState.value.copy(isPaused = true)
        val intent = Intent(context, TimelapseRecordingService::class.java).apply {
            action = TimelapseRecordingService.ACTION_PAUSE
        }
        context.startService(intent)
    }

    fun resumeServiceRecording(context: Context) {
        _configState.value = _configState.value.copy(isPaused = false)
        val intent = Intent(context, TimelapseRecordingService::class.java).apply {
            action = TimelapseRecordingService.ACTION_RESUME
        }
        context.startService(intent)
    }

    fun stopServiceRecording(
        context: Context,
        onComplete: (Result<Uri>) -> Unit
    ) {
        onRecordingFinishedListener = onComplete
        val intent = Intent(context, TimelapseRecordingService::class.java).apply {
            action = TimelapseRecordingService.ACTION_STOP
        }
        context.startService(intent)
    }

    fun discardServiceRecording(context: Context) {
        _configState.value = _configState.value.copy(
            isRecording = false,
            isPaused = false,
            isEncoding = false,
            recordedFrames = 0
        )
        val intent = Intent(context, TimelapseRecordingService::class.java).apply {
            action = TimelapseRecordingService.ACTION_DISCARD
        }
        context.startService(intent)
    }

    fun notifyStrokeCommitted(bitmap: Bitmap) {
        if (!_configState.value.isRecording || _configState.value.isPaused) return
        TimelapseRecordingService.captureStrokeFrame(bitmap)
    }
}
