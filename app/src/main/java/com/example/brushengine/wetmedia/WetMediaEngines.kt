package com.example.brushengine.wetmedia

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Modos de simulación de medios húmedos profesionales.
 */
enum class WetMediaMode(val label: String) {
    NONE("Pincel Seco / Estándar"),
    WET_BRUSH("Pincel Húmedo General"),
    COLOR_BLENDER("Mezclador de Color"),
    SMUDGE("Difuminador / Smudge"),
    OIL_PAINT("Pintura al Óleo (Impasto)"),
    WATERCOLOR("Acuarela Fluida"),
    ACRYLIC("Acrílico Satinado"),
    GOUACHE("Gouache Opaco")
}

/**
 * Parámetros completos de mezcla y deposición de medios húmedos.
 */
data class WetMixParams(
    val mode: WetMediaMode = WetMediaMode.NONE,
    val pickup: Float = 0.0f,       // 0.0 a 1.0: Cantidad de color recogida del lienzo
    val deposit: Float = 1.0f,      // 0.0 a 1.0: Cantidad de color depositada en el lienzo
    val smudge: Float = 0.0f,       // 0.0 a 1.0: Grado de arrastre / emborronado
    val dilution: Float = 0.0f,     // 0.0 a 1.0: Dilución con agua/solvente
    val persistence: Float = 0.5f,  // 0.0 a 1.0: Duración del color recogido en el pincel
    val mixing: Float = 0.5f,       // 0.0 a 1.0: Capacidad de fusionar los tonos
    val wetness: Float = 0.0f,      // 0.0 a 1.0: Humedad general del trazo
    val wetEdgesIntensity: Float = 0.0f, // Intensidad de acumulación en bordes
    val bleed: Float = 0.0f,        // Dispersión / Sangrado lateral
    val paintLoadCapacity: Float = 1.0f, // Capacidad del depósito de pintura
    val depletionRate: Float = 0.05f     // Tasa de agotamiento de pintura
)

/**
 * Interfaz principal para mezcladores de pintura.
 */
interface BrushMixer {
    fun mix(
        brushColor: Int,
        canvasColor: Int,
        pressure: Float,
        velocity: Float,
        params: WetMixParams
    ): Int
}

/**
 * Gestor del depósito y agotamiento de pintura (Paint Load) durante el trazo.
 */
class PaintLoad(
    var maxLoad: Float = 1.0f,
    var currentLoad: Float = 1.0f,
    var depletionRate: Float = 0.02f
) {
    private var heldColor: Int = Color.BLACK
    private var isHoldingPickup = false

    fun reset(initialColor: Int, capacity: Float = 1.0f, depletion: Float = 0.02f) {
        maxLoad = capacity.coerceIn(0.1f, 5.0f)
        currentLoad = maxLoad
        depletionRate = depletion.coerceIn(0.001f, 0.5f)
        heldColor = initialColor
        isHoldingPickup = false
    }

    /**
     * Consume pintura a lo largo de la distancia recorrida y modula el flujo restante.
     */
    fun consume(distance: Float, pressure: Float): Float {
        val consumption = (distance * 0.005f * (0.5f + pressure * 0.5f) * depletionRate)
        currentLoad = (currentLoad - consumption).coerceAtLeast(0.05f)
        return (currentLoad / maxLoad).coerceIn(0f, 1f)
    }

    fun pickUpColor(sampledColor: Int, amount: Float) {
        if (Color.alpha(sampledColor) < 5 || amount <= 0.01f) return
        val r1 = Color.red(heldColor)
        val g1 = Color.green(heldColor)
        val b1 = Color.blue(heldColor)

        val r2 = Color.red(sampledColor)
        val g2 = Color.green(sampledColor)
        val b2 = Color.blue(sampledColor)

        val blendRate = amount.coerceIn(0f, 0.8f)
        val nr = (r1 * (1f - blendRate) + r2 * blendRate).toInt().coerceIn(0, 255)
        val ng = (g1 * (1f - blendRate) + g2 * blendRate).toInt().coerceIn(0, 255)
        val nb = (b1 * (1f - blendRate) + b2 * blendRate).toInt().coerceIn(0, 255)

        heldColor = Color.argb(Color.alpha(heldColor), nr, ng, nb)
        isHoldingPickup = true
    }

    fun getHeldColor(): Int = heldColor
}

/**
 * 5.2 & 5.3: Motor de Pincel Húmedo (Wet Brush Engine)
 * Calcula la interacción de color por píxel considerando pigmento, alpha, humedad, presión y velocidad.
 */
class WetBrushEngine : BrushMixer {
    override fun mix(
        brushColor: Int,
        canvasColor: Int,
        pressure: Float,
        velocity: Float,
        params: WetMixParams
    ): Int {
        val canvasAlpha = Color.alpha(canvasColor) / 255f
        if (canvasAlpha <= 0.01f || params.pickup <= 0.01f) {
            return brushColor
        }

        // Modulación de mezcla por presión y velocidad
        val speedFactor = (1f - (velocity / 2500f).coerceIn(0f, 0.7f))
        val dynamicPickup = (params.pickup * (0.4f + pressure * 0.6f) * speedFactor).coerceIn(0f, 1f)
        val dynamicWetness = params.wetness.coerceIn(0f, 1f)

        val effectiveMix = (dynamicPickup * (1f - params.dilution * 0.5f) * canvasAlpha).coerceIn(0f, 0.95f)

        val r1 = Color.red(brushColor)
        val g1 = Color.green(brushColor)
        val b1 = Color.blue(brushColor)

        val r2 = Color.red(canvasColor)
        val g2 = Color.green(canvasColor)
        val b2 = Color.blue(canvasColor)

        // Interpolación gradual de colores
        val mixedR = (r1 * (1f - effectiveMix) + r2 * effectiveMix).toInt().coerceIn(0, 255)
        val mixedG = (g1 * (1f - effectiveMix) + g2 * effectiveMix).toInt().coerceIn(0, 255)
        val mixedB = (b1 * (1f - effectiveMix) + b2 * effectiveMix).toInt().coerceIn(0, 255)

        val dynamicAlpha = ((Color.alpha(brushColor) / 255f) * (1f - params.dilution * 0.4f) * 255).toInt().coerceIn(10, 255)
        return Color.argb(dynamicAlpha, mixedR, mixedG, mixedB)
    }
}

/**
 * 5.1: Motor de Smudge y Color Blender Real
 * Muestrea y arrastra activamente los píxeles del lienzo con persistencia.
 */
class ColorSmudgeEngine {
    private var lastSampledColor: Int = Color.TRANSPARENT
    private var hasSampled = false

    fun reset() {
        hasSampled = false
        lastSampledColor = Color.TRANSPARENT
    }

    /**
     * Muestrea una cuadrícula de píxeles alrededor de (centerX, centerY) y calcula el color medio ponderado.
     */
    fun sampleCanvasArea(bitmap: Bitmap, centerX: Float, centerY: Float, radius: Float): Int {
        val ix = centerX.toInt()
        val iy = centerY.toInt()
        val r = radius.toInt().coerceIn(1, 16)

        var totalR = 0L
        var totalG = 0L
        var totalB = 0L
        var totalA = 0L
        var count = 0

        val minX = max(0, ix - r)
        val maxX = min(bitmap.width - 1, ix + r)
        val minY = max(0, iy - r)
        val maxY = min(bitmap.height - 1, iy + r)

        val step = max(1, r / 3)
        for (y in minY..maxY step step) {
            for (x in minX..maxX step step) {
                val pixel = bitmap.getPixel(x, y)
                val a = Color.alpha(pixel)
                if (a > 0) {
                    totalA += a
                    totalR += Color.red(pixel) * a
                    totalG += Color.green(pixel) * a
                    totalB += Color.blue(pixel) * a
                    count++
                }
            }
        }

        if (count == 0 || totalA == 0L) {
            return Color.TRANSPARENT
        }

        val avgA = (totalA / count).toInt().coerceIn(0, 255)
        val avgR = (totalR / totalA).toInt().coerceIn(0, 255)
        val avgG = (totalG / totalA).toInt().coerceIn(0, 255)
        val avgB = (totalB / totalA).toInt().coerceIn(0, 255)

        val sampled = Color.argb(avgA, avgR, avgG, avgB)
        lastSampledColor = sampled
        hasSampled = true
        return sampled
    }

    /**
     * Calcula la mezcla para el smudge considerando pickup, persistence y dilution.
     */
    fun computeSmudgeDab(
        brushColor: Int,
        sampledColor: Int,
        params: WetMixParams,
        pressure: Float
    ): Int {
        if (Color.alpha(sampledColor) <= 5) {
            return brushColor
        }

        val smudgePower = (params.smudge * (0.3f + pressure * 0.7f)).coerceIn(0f, 1f)
        val persistenceFactor = params.persistence.coerceIn(0f, 1f)

        val baseMixColor = if (hasSampled && persistenceFactor > 0.1f) {
            // Mezclar muestra actual con la muestra previa según persistencia
            val rP = (Color.red(sampledColor) * (1f - persistenceFactor * 0.4f) + Color.red(lastSampledColor) * (persistenceFactor * 0.4f)).toInt().coerceIn(0, 255)
            val gP = (Color.green(sampledColor) * (1f - persistenceFactor * 0.4f) + Color.green(lastSampledColor) * (persistenceFactor * 0.4f)).toInt().coerceIn(0, 255)
            val bP = (Color.blue(sampledColor) * (1f - persistenceFactor * 0.4f) + Color.blue(lastSampledColor) * (persistenceFactor * 0.4f)).toInt().coerceIn(0, 255)
            Color.argb(Color.alpha(sampledColor), rP, gP, bP)
        } else {
            sampledColor
        }

        val r1 = Color.red(brushColor)
        val g1 = Color.green(brushColor)
        val b1 = Color.blue(brushColor)

        val r2 = Color.red(baseMixColor)
        val g2 = Color.green(baseMixColor)
        val b2 = Color.blue(baseMixColor)

        val finalR = (r1 * (1f - smudgePower) + r2 * smudgePower).toInt().coerceIn(0, 255)
        val finalG = (g1 * (1f - smudgePower) + g2 * smudgePower).toInt().coerceIn(0, 255)
        val finalB = (b1 * (1f - smudgePower) + b2 * smudgePower).toInt().coerceIn(0, 255)

        val outAlpha = (Color.alpha(brushColor) * (1f - params.dilution * 0.5f)).toInt().coerceIn(1, 255)
        return Color.argb(outAlpha, finalR, finalG, finalB)
    }
}

/**
 * 5.5: Motor de Acuarela (Watercolor Engine)
 * Modela acumulación de pigmento, transparencia, dispersión, bordes húmedos y absorción por grano de papel.
 */
class WatercolorEngine {

    fun computeWatercolorDabAlpha(
        baseAlpha: Float,
        distanceFromCenterRatio: Float,
        fringeIntensity: Float,
        paperGrainValue: Float,
        pressure: Float,
        dilution: Float
    ): Float {
        val dist = distanceFromCenterRatio.coerceIn(0f, 1f)

        // Acumulación perimetral de pigmento (Wet Edge Fringe)
        val edgeFringe = if (fringeIntensity > 0.05f && dist > 0.5f) {
            val edgeRatio = ((dist - 0.5f) / 0.5f)
            (edgeRatio * edgeRatio * fringeIntensity * 1.5f)
        } else 0.0f

        // Absorción de papel y variación de pigmento
        val paperMod = 1.0f - (paperGrainValue * 0.35f * (1.0f - pressure * 0.5f))
        val dilutionMod = (1.0f - dilution * 0.6f)

        val calculated = (baseAlpha * dilutionMod + edgeFringe) * paperMod
        return calculated.coerceIn(0.01f, 1.0f)
    }
}

/**
 * 5.6: Motor de Pintura al Óleo (Oil Paint Engine)
 * Simula carga de pincel con cerdas, agotamiento paulatino, arrastre y acumulación de pasta (impasto).
 */
class OilPaintEngine {
    private val paintLoad = PaintLoad()

    fun resetStroke(initialColor: Int, capacity: Float, depletion: Float) {
        paintLoad.reset(initialColor, capacity, depletion)
    }

    fun computeOilDab(
        brushColor: Int,
        sampledColor: Int,
        distanceFromLast: Float,
        pressure: Float,
        params: WetMixParams
    ): Pair<Int, Float> {
        val remainingLoad = paintLoad.consume(distanceFromLast, pressure)

        // Arrastre y mezcla de óleo
        if (params.pickup > 0.05f && Color.alpha(sampledColor) > 10) {
            paintLoad.pickUpColor(sampledColor, params.pickup * (1f - remainingLoad * 0.5f))
        }

        val currentColor = paintLoad.getHeldColor()
        val dynamicOpacity = (remainingLoad * (0.4f + pressure * 0.6f)).coerceIn(0.15f, 1.0f)

        return Pair(currentColor, dynamicOpacity)
    }
}
