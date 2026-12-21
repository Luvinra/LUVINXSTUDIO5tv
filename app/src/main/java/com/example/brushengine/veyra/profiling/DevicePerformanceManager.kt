package com.example.brushengine.veyra.profiling

import android.app.ActivityManager
import android.content.Context
import android.os.Process
import kotlin.math.max

/**
 * Nivel de capacidad de hardware del dispositivo.
 */
enum class DevicePerformanceTier(val label: String) {
    LOW("Gama de Entrada (Bajo Consumo)"),
    MEDIUM("Gama Media (Equilibrado)"),
    HIGH("Gama Alta / Pro (Máximo Rendimiento)")
}

/**
 * Perfil de configuración adaptativa según las capacidades del dispositivo.
 */
data class DeviceProfileConfig(
    val tier: DevicePerformanceTier,
    val maxUndoHistorySteps: Int,
    val maxTipCacheSizeBytes: Int,
    val maxBitmapPoolSizeBytes: Long,
    val adaptiveResamplingThreshold: Float,
    val targetDabFps: Int,
    val enableDirtyRectRendering: Boolean,
    val useFastPathRendering: Boolean
)

/**
 * Gestor de rendimiento del dispositivo para Veyra Brush Engine.
 * Detecta dinámicamente RAM disponible, procesadores y memoria nativa
 * para adaptar el motor y mantener 60/120 FPS sin bloqueos ni GC spikes.
 */
class DevicePerformanceManager private constructor() {

    var currentConfig: DeviceProfileConfig = detectDeviceProfile(null)
        private set

    fun initialize(context: Context) {
        currentConfig = detectDeviceProfile(context)
    }

    private fun detectDeviceProfile(context: Context?): DeviceProfileConfig {
        var totalMemoryMb = 4096L
        var isLowRamDevice = false

        if (context != null) {
            try {
                val actManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                if (actManager != null) {
                    val memInfo = ActivityManager.MemoryInfo()
                    actManager.getMemoryInfo(memInfo)
                    totalMemoryMb = memInfo.totalMem / (1024L * 1024L)
                    isLowRamDevice = actManager.isLowRamDevice
                }
            } catch (_: Exception) {}
        } else {
            val maxJvmMem = Runtime.getRuntime().maxMemory() / (1024L * 1024L)
            totalMemoryMb = max(2048L, maxJvmMem * 4)
        }

        val cores = Runtime.getRuntime().availableProcessors()

        val tier = when {
            isLowRamDevice || totalMemoryMb < 3500L || cores <= 4 -> DevicePerformanceTier.LOW
            totalMemoryMb < 6000L || cores <= 6 -> DevicePerformanceTier.MEDIUM
            else -> DevicePerformanceTier.HIGH
        }

        return when (tier) {
            DevicePerformanceTier.LOW -> DeviceProfileConfig(
                tier = DevicePerformanceTier.LOW,
                maxUndoHistorySteps = 6,
                maxTipCacheSizeBytes = 16 * 1024 * 1024,
                maxBitmapPoolSizeBytes = 32L * 1024L * 1024L,
                adaptiveResamplingThreshold = 0.65f,
                targetDabFps = 60,
                enableDirtyRectRendering = true,
                useFastPathRendering = true
            )
            DevicePerformanceTier.MEDIUM -> DeviceProfileConfig(
                tier = DevicePerformanceTier.MEDIUM,
                maxUndoHistorySteps = 12,
                maxTipCacheSizeBytes = 32 * 1024 * 1024,
                maxBitmapPoolSizeBytes = 64L * 1024L * 1024L,
                adaptiveResamplingThreshold = 0.50f,
                targetDabFps = 90,
                enableDirtyRectRendering = true,
                useFastPathRendering = true
            )
            DevicePerformanceTier.HIGH -> DeviceProfileConfig(
                tier = DevicePerformanceTier.HIGH,
                maxUndoHistorySteps = 24,
                maxTipCacheSizeBytes = 64 * 1024 * 1024,
                maxBitmapPoolSizeBytes = 128L * 1024L * 1024L,
                adaptiveResamplingThreshold = 0.40f,
                targetDabFps = 120,
                enableDirtyRectRendering = true,
                useFastPathRendering = true
            )
        }
    }

    companion object {
        val instance by lazy { DevicePerformanceManager() }
    }
}
