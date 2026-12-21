package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import com.example.MainActivity
import com.example.R
import com.example.engine.TimelapseVideoEncoder
import com.example.model.TimelapseCaptureMode
import com.example.model.TimelapseConfig
import com.example.model.WatermarkPosition
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

class TimelapseRecordingService : Service() {

    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.IO + serviceJob)

    private var captureJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    private var sessionDir: File? = null
    private val frameFiles = ArrayList<File>()
    private val frameCounter = AtomicInteger(0)

    private var lastHash: Long = 0L

    companion object {
        private const val TAG = "TimelapseService"
        const val CHANNEL_ID = "livinx_timelapse_recording_channel"
        const val NOTIFICATION_ID = 9021

        const val ACTION_START = "com.example.service.action.START_RECORDING"
        const val ACTION_PAUSE = "com.example.service.action.PAUSE_RECORDING"
        const val ACTION_RESUME = "com.example.service.action.RESUME_RECORDING"
        const val ACTION_STOP = "com.example.service.action.STOP_RECORDING"
        const val ACTION_DISCARD = "com.example.service.action.DISCARD_RECORDING"

        private var activeServiceInstance: TimelapseRecordingService? = null

        fun captureStrokeFrame(bitmap: Bitmap) {
            activeServiceInstance?.handleStrokeCaptured(bitmap)
        }
    }

    override fun onCreate() {
        super.onCreate()
        activeServiceInstance = this
        createNotificationChannel()

        try {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
            wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "LivinxStudio:TimelapseWakeLock")
            wakeLock?.acquire(2 * 60 * 60 * 1000L) // 2 hours max
        } catch (_: Exception) {
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startRecordingSession()
            ACTION_PAUSE -> pauseRecordingSession()
            ACTION_RESUME -> resumeRecordingSession()
            ACTION_STOP -> stopAndExportRecordingSession()
            ACTION_DISCARD -> discardRecordingSession()
            else -> {
                if (TimelapseServiceBridge.configState.value.isRecording) {
                    updateNotification()
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Grabación de Timelapse de Dibujo",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Notificación persistente de la captura periódica de timelapse en segundo plano"
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun startRecordingSession() {
        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val exportDir = File(cacheDir, "timelapses").apply { mkdirs() }
        val currentSessionDir = File(exportDir, "session_$timeStamp").apply { mkdirs() }
        sessionDir = currentSessionDir

        frameFiles.clear()
        frameCounter.set(0)
        lastHash = 0L

        startForeground(NOTIFICATION_ID, buildRecordingNotification("Iniciando grabación...", 0, false))

        TimelapseServiceBridge.updateState {
            it.copy(
                isRecording = true,
                isPaused = false,
                isEncoding = false,
                recordedFrames = 0,
                recordingStartTime = System.currentTimeMillis()
            )
        }

        startCaptureLoop()
    }

    private fun startCaptureLoop() {
        captureJob?.cancel()
        captureJob = serviceScope.launch {
            while (isActive) {
                val config = TimelapseServiceBridge.configState.value
                if (!config.isRecording) break

                if (!config.isPaused && config.captureMode != TimelapseCaptureMode.ON_STROKE) {
                    val supplier = TimelapseServiceBridge.canvasBitmapProvider
                    val bitmap = supplier?.invoke()
                    if (bitmap != null && !bitmap.isRecycled) {
                        saveFrame(bitmap, config)
                    }
                }

                delay(config.frameIntervalMs.coerceAtLeast(150L))
            }
        }
    }

    private fun handleStrokeCaptured(sourceBitmap: Bitmap) {
        val config = TimelapseServiceBridge.configState.value
        if (!config.isRecording || config.isPaused) return
        if (config.captureMode == TimelapseCaptureMode.INTERVAL) return

        serviceScope.launch {
            if (!sourceBitmap.isRecycled) {
                saveFrame(sourceBitmap, config)
            }
        }
    }

    private fun saveFrame(sourceBitmap: Bitmap, config: TimelapseConfig) {
        val dir = sessionDir ?: return
        try {
            // Check for duplicate static frame via lightweight sample hash
            val currentHash = computeBitmapHash(sourceBitmap)
            if (currentHash == lastHash && frameCounter.get() > 0) {
                return
            }
            lastHash = currentHash

            // Target dimensions based on configuration
            val targetW = (config.resolution.width * 0.75f).toInt().coerceIn(640, 1920)
            val targetH = (targetW.toFloat() * sourceBitmap.height / sourceBitmap.width).toInt().coerceAtLeast(360)

            val scaledBmp = Bitmap.createScaledBitmap(sourceBitmap, targetW, targetH, true)

            // Apply watermark if requested
            if (config.addWatermark) {
                applyWatermark(scaledBmp, config.watermarkText, config.watermarkPosition, config.watermarkOpacity)
            }

            val index = frameCounter.incrementAndGet()
            val frameFile = File(dir, String.format(Locale.US, "frame_%06d.jpg", index))

            FileOutputStream(frameFile).use { fos ->
                scaledBmp.compress(Bitmap.CompressFormat.JPEG, 88, fos)
                fos.flush()
            }
            scaledBmp.recycle()

            synchronized(frameFiles) {
                frameFiles.add(frameFile)
            }

            val total = frameFiles.size
            TimelapseServiceBridge.updateState { it.copy(recordedFrames = total) }

            // Update notification periodically
            if (index % 5 == 0 || index == 1) {
                updateNotification()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error saving timelapse frame", e)
        }
    }

    private fun computeBitmapHash(bmp: Bitmap): Long {
        return try {
            val w = bmp.width
            val h = bmp.height
            var hCode = 17L
            val p1 = bmp.getPixel(w / 4, h / 4)
            val p2 = bmp.getPixel(w / 2, h / 2)
            val p3 = bmp.getPixel((w * 3) / 4, (h * 3) / 4)
            val p4 = bmp.getPixel(w / 4, (h * 3) / 4)
            val p5 = bmp.getPixel((w * 3) / 4, h / 4)
            hCode = 31L * hCode + p1
            hCode = 31L * hCode + p2
            hCode = 31L * hCode + p3
            hCode = 31L * hCode + p4
            hCode = 31L * hCode + p5
            hCode
        } catch (_: Exception) {
            System.currentTimeMillis()
        }
    }

    private fun applyWatermark(
        bitmap: Bitmap,
        text: String,
        position: WatermarkPosition,
        opacity: Float
    ) {
        val canvas = Canvas(bitmap)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.WHITE
            alpha = (opacity * 255).toInt().coerceIn(0, 255)
            textSize = (bitmap.height * 0.035f).coerceIn(20f, 42f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setShadowLayer(4f, 2f, 2f, AndroidColor.BLACK)
        }

        val textWidth = textPaint.measureText(text)
        val textHeight = textPaint.textSize
        val padding = 20f

        val (x, y) = when (position) {
            WatermarkPosition.TOP_LEFT -> Pair(padding, padding + textHeight)
            WatermarkPosition.TOP_RIGHT -> Pair(bitmap.width - textWidth - padding, padding + textHeight)
            WatermarkPosition.BOTTOM_LEFT -> Pair(padding, bitmap.height - padding)
            WatermarkPosition.BOTTOM_RIGHT -> Pair(bitmap.width - textWidth - padding, bitmap.height - padding)
            WatermarkPosition.CENTER -> Pair((bitmap.width - textWidth) / 2f, (bitmap.height + textHeight) / 2f)
        }

        val bgPaint = Paint().apply {
            color = AndroidColor.BLACK
            alpha = ((opacity * 0.45f) * 255).toInt().coerceIn(0, 255)
        }
        canvas.drawRoundRect(
            x - 10f,
            y - textHeight - 4f,
            x + textWidth + 10f,
            y + 8f,
            8f,
            8f,
            bgPaint
        )
        canvas.drawText(text, x, y, textPaint)
    }

    private fun pauseRecordingSession() {
        captureJob?.cancel()
        TimelapseServiceBridge.updateState { it.copy(isPaused = true) }
        updateNotification()
    }

    private fun resumeRecordingSession() {
        TimelapseServiceBridge.updateState { it.copy(isPaused = false) }
        startCaptureLoop()
        updateNotification()
    }

    private fun stopAndExportRecordingSession() {
        captureJob?.cancel()
        val config = TimelapseServiceBridge.configState.value

        serviceScope.launch {
            val totalFrames = synchronized(frameFiles) { frameFiles.toList() }
            if (totalFrames.isEmpty()) {
                withContext(Dispatchers.Main) {
                    TimelapseServiceBridge.updateState {
                        it.copy(isRecording = false, isPaused = false, isEncoding = false)
                    }
                    TimelapseServiceBridge.onRecordingFinishedListener?.invoke(
                        Result.failure(IllegalStateException("No se grabaron fotogramas"))
                    )
                    cleanupAndStop()
                }
                return@launch
            }

            // Update state & notification to Encoding mode
            TimelapseServiceBridge.updateState {
                it.copy(isRecording = true, isEncoding = true, encodingProgress = 0f)
            }
            showEncodingNotification(0f)

            val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val exportDir = File(cacheDir, "timelapses").apply { mkdirs() }
            val outputFile = File(exportDir, "LIVINX_TIMELAPSE_$timeStamp.mp4")

            val encodeResult = TimelapseVideoEncoder.encodeFramesToMp4(
                frameFiles = totalFrames,
                outputFile = outputFile,
                config = config,
                onProgress = { progress ->
                    TimelapseServiceBridge.updateState { it.copy(encodingProgress = progress) }
                    showEncodingNotification(progress)
                }
            )

            withContext(Dispatchers.Main) {
                if (encodeResult.isSuccess) {
                    val finalFile = encodeResult.getOrNull() ?: outputFile
                    val fileUri = FileProvider.getUriForFile(
                        this@TimelapseRecordingService,
                        "${packageName}.fileprovider",
                        finalFile
                    )

                    TimelapseServiceBridge.updateState {
                        it.copy(
                            isRecording = false,
                            isPaused = false,
                            isEncoding = false,
                            lastExportedUri = fileUri.toString()
                        )
                    }

                    showCompletedNotification(fileUri, finalFile.name)
                    TimelapseServiceBridge.onRecordingFinishedListener?.invoke(Result.success(fileUri))
                } else {
                    TimelapseServiceBridge.updateState {
                        it.copy(isRecording = false, isPaused = false, isEncoding = false)
                    }
                    TimelapseServiceBridge.onRecordingFinishedListener?.invoke(
                        Result.failure(encodeResult.exceptionOrNull() ?: Exception("Fallo en la exportación"))
                    )
                }

                cleanupAndStop()
            }
        }
    }

    private fun discardRecordingSession() {
        captureJob?.cancel()
        serviceScope.launch {
            try {
                sessionDir?.deleteRecursively()
            } catch (_: Exception) {
            }
            withContext(Dispatchers.Main) {
                cleanupAndStop()
            }
        }
    }

    private fun cleanupAndStop() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (_: Exception) {
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun updateNotification() {
        val config = TimelapseServiceBridge.configState.value
        val elapsedSec = ((System.currentTimeMillis() - config.recordingStartTime) / 1000).coerceAtLeast(0)
        val durationFormatted = String.format(Locale.US, "%02d:%02d", elapsedSec / 60, elapsedSec % 60)
        val text = "Fotogramas: ${config.recordedFrames} • Tiempo: $durationFormatted"

        val notification = buildRecordingNotification(text, config.recordedFrames, config.isPaused)
        val nm = getSystemService(NotificationManager::class.java)
        nm?.notify(NOTIFICATION_ID, notification)
    }

    private fun buildRecordingNotification(contentText: String, frames: Int, isPaused: Boolean): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            this, 0, openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Pause / Resume Action
        val pauseResumeIntent = Intent(this, TimelapseRecordingService::class.java).apply {
            action = if (isPaused) ACTION_RESUME else ACTION_PAUSE
        }
        val pauseResumePendingIntent = PendingIntent.getService(
            this, 1, pauseResumeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Stop Action
        val stopIntent = Intent(this, TimelapseRecordingService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this, 2, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isPaused) "⏸️ Timelapse en Pausa" else "🔴 Grabando Timelapse de Dibujo"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(contentText)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentIntent(openPendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(
                0,
                if (isPaused) "▶️ Reanudar" else "⏸️ Pausar",
                pauseResumePendingIntent
            )
            .addAction(
                0,
                "⏹️ Detener y Guardar",
                stopPendingIntent
            )
            .build()
    }

    private fun showEncodingNotification(progress: Float) {
        val percent = (progress * 100).toInt().coerceIn(0, 100)
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("🎬 Procesando Video MP4...")
            .setContentText("Generando timelapse: $percent%")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setProgress(100, percent, false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()

        val nm = getSystemService(NotificationManager::class.java)
        nm?.notify(NOTIFICATION_ID, notification)
    }

    private fun showCompletedNotification(fileUri: Uri, fileName: String) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, fileUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val sharePendingIntent = PendingIntent.getActivity(
            this, 3,
            Intent.createChooser(shareIntent, "Compartir Timelapse"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("✅ Timelapse Guardado con Éxito")
            .setContentText(fileName)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentIntent(sharePendingIntent)
            .setAutoCancel(true)
            .addAction(0, "📤 Compartir Video", sharePendingIntent)
            .build()

        val nm = getSystemService(NotificationManager::class.java)
        nm?.notify(NOTIFICATION_ID + 1, notification)
    }

    override fun onDestroy() {
        super.onDestroy()
        activeServiceInstance = null
        serviceScope.cancel()
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (_: Exception) {
        }
    }
}
