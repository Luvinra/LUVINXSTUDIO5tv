package com.example.brushengine.veyra.dynamics

import com.example.brushengine.veyra.curve.VeyraCurve
import com.example.brushengine.veyra.curve.VeyraCurveLut
import kotlin.random.Random

/**
 * Fuentes de entrada de hardware y cinemática para el sistema de dinámicas de Veyra.
 */
enum class VeyraDynamicInput(val label: String) {
    NONE("Ninguno"),
    PRESSURE("Presión del Stylus"),
    VELOCITY("Velocidad del Trazo"),
    TILT_X("Inclinación X"),
    TILT_Y("Inclinación Y"),
    TILT_MAGNITUDE("Magnitud de Inclinación"),
    ROTATION("Rotación del Lápiz (Barrel Roll)"),
    DIRECTION("Dirección Tangencial del Trazo"),
    DISTANCE("Distancia Recorrida"),
    RANDOM("Aleatorio (Jitter)"),
    TIME("Tiempo Transcurrido")
}

/**
 * Parámetros del motor de pincel controlables dinámicamente.
 */
enum class VeyraDynamicOutput(val label: String) {
    SIZE("Tamaño / Diámetro"),
    OPACITY("Opacidad"),
    FLOW("Flujo de Tinta"),
    ANGLE("Ángulo / Rotación"),
    SPACING("Espaciado de Sellos"),
    SCATTER("Dispersión (Scatter)"),
    TEXTURE_DEPTH("Profundidad de Textura"),
    COLOR_HUE("Tono de Color"),
    COLOR_SAT("Saturación de Color"),
    COLOR_VAL("Brillo de Color"),
    WETNESS("Humedad / Mezcla"),
    JITTER("Jitter General")
}

/**
 * Mapeo configurable entre una fuente de entrada y un parámetro de salida de pincel.
 */
data class VeyraDynamicMapping(
    val input: VeyraDynamicInput = VeyraDynamicInput.NONE,
    val output: VeyraDynamicOutput = VeyraDynamicOutput.SIZE,
    val enabled: Boolean = true,
    val minOutputRatio: Float = 0.0f,
    val maxOutputRatio: Float = 1.0f,
    val curve: VeyraCurve = VeyraCurve.linear(),
    val invert: Boolean = false
)

/**
 * Muestra de entrada cinemática recibida del digitalizador o calculada por el interpolador.
 */
data class VeyraInputSample(
    var x: Float = 0f,
    var y: Float = 0f,
    var pressure: Float = 1.0f,
    var tiltX: Float = 0f,
    var tiltY: Float = 0f,
    var tiltMagnitude: Float = 0f,
    var orientation: Float = 0f,
    var angle: Float = 0f,                 // Radianes
    var velocity: Float = 0f,              // Pixels / seg
    var distanceAlongStroke: Float = 0f,
    var timestampNanos: Long = 0L,
    var randomHash: Float = 0.5f
) {
    fun set(
        x: Float,
        y: Float,
        pressure: Float = 1.0f,
        tiltX: Float = 0f,
        tiltY: Float = 0f,
        tiltMagnitude: Float = 0f,
        orientation: Float = 0f,
        angle: Float = 0f,
        velocity: Float = 0f,
        distanceAlongStroke: Float = 0f,
        timestampNanos: Long = 0L,
        randomHash: Float = 0.5f
    ) {
        this.x = x
        this.y = y
        this.pressure = pressure
        this.tiltX = tiltX
        this.tiltY = tiltY
        this.tiltMagnitude = tiltMagnitude
        this.orientation = orientation
        this.angle = angle
        this.velocity = velocity
        this.distanceAlongStroke = distanceAlongStroke
        this.timestampNanos = timestampNanos
        this.randomHash = randomHash
    }
}

/**
 * Parámetros resultantes de evaluar las dinámicas para un dab individual.
 * Se utiliza como estructura reutilizable para evitar asignaciones GC.
 */
class VeyraDabParams {
    var size: Float = 24f
    var opacity: Float = 1.0f
    var flow: Float = 1.0f
    var angleDegrees: Float = 0f
    var spacing: Float = 0.08f
    var scatterOffsetX: Float = 0f
    var scatterOffsetY: Float = 0f
    var textureDepth: Float = 0.5f
    var hueOffset: Float = 0f
    var satMultiplier: Float = 1f
    var valMultiplier: Float = 1f
    var wetnessRatio: Float = 1f

    fun reset(
        baseSize: Float,
        baseOpacity: Float,
        baseFlow: Float,
        baseAngle: Float,
        baseSpacing: Float,
        baseTextureDepth: Float
    ) {
        size = baseSize
        opacity = baseOpacity
        flow = baseFlow
        angleDegrees = baseAngle
        spacing = baseSpacing
        scatterOffsetX = 0f
        scatterOffsetY = 0f
        textureDepth = baseTextureDepth
        hueOffset = 0f
        satMultiplier = 1f
        valMultiplier = 1f
        wetnessRatio = 1f
    }
}

/**
 * Ejecutor compilado de dinámicas para alto rendimiento durante el trazo.
 */
class VeyraCompiledDynamics(
    mappings: List<VeyraDynamicMapping>
) {
    private class CompiledMapping(
        val input: VeyraDynamicInput,
        val output: VeyraDynamicOutput,
        val minRatio: Float,
        val maxRatio: Float,
        val lut: VeyraCurveLut,
        val invert: Boolean
    ) {
        fun evaluateRatio(rawInput: Float): Float {
            val normalized = if (rawInput < 0f) 0f else if (rawInput > 1f) 1f else rawInput
            val inputVal = if (invert) 1f - normalized else normalized
            val curveVal = lut.evaluate(inputVal)
            return minRatio + (maxRatio - minRatio) * curveVal
        }
    }

    private val compiledList: Array<CompiledMapping> = mappings
        .filter { it.enabled && it.input != VeyraDynamicInput.NONE }
        .map {
            CompiledMapping(
                input = it.input,
                output = it.output,
                minRatio = it.minOutputRatio,
                maxRatio = it.maxOutputRatio,
                lut = it.curve.bakeToLut(256),
                invert = it.invert
            )
        }.toTypedArray()

    /**
     * Evalúa todas las dinámicas compiladas en el objeto [outParams] sin ninguna asignación de memoria.
     */
    fun evaluate(
        sample: VeyraInputSample,
        outParams: VeyraDabParams,
        baseSize: Float,
        baseOpacity: Float,
        baseFlow: Float,
        baseAngle: Float,
        baseScatter: Float,
        baseTextureDepth: Float,
        randomSource: Random = Random.Default
    ) {
        var sizeMult = 1.0f
        var opacityMult = 1.0f
        var flowMult = 1.0f
        var angleOffset = 0f
        var scatterMult = 1.0f
        var textureMult = 1.0f

        for (mapping in compiledList) {
            val inputValue = when (mapping.input) {
                VeyraDynamicInput.NONE -> 1.0f
                VeyraDynamicInput.PRESSURE -> (sample.pressure / 1.5f).coerceIn(0f, 1f)
                VeyraDynamicInput.VELOCITY -> (sample.velocity / 3000f).coerceIn(0f, 1f)
                VeyraDynamicInput.TILT_X -> ((sample.tiltX + 1f) * 0.5f).coerceIn(0f, 1f)
                VeyraDynamicInput.TILT_Y -> ((sample.tiltY + 1f) * 0.5f).coerceIn(0f, 1f)
                VeyraDynamicInput.TILT_MAGNITUDE -> (sample.tiltMagnitude / (Math.PI.toFloat() / 2f)).coerceIn(0f, 1f)
                VeyraDynamicInput.ROTATION -> (sample.orientation / (2 * Math.PI.toFloat())).coerceIn(0f, 1f)
                VeyraDynamicInput.DIRECTION -> (sample.angle / (2 * Math.PI.toFloat()) + 0.5f).coerceIn(0f, 1f)
                VeyraDynamicInput.DISTANCE -> ((sample.distanceAlongStroke % 500f) / 500f).coerceIn(0f, 1f)
                VeyraDynamicInput.RANDOM -> sample.randomHash
                VeyraDynamicInput.TIME -> ((sample.timestampNanos % 2_000_000_000L) / 2_000_000_000f).coerceIn(0f, 1f)
            }

            val ratio = mapping.evaluateRatio(inputValue)

            when (mapping.output) {
                VeyraDynamicOutput.SIZE -> sizeMult *= ratio
                VeyraDynamicOutput.OPACITY -> opacityMult *= ratio
                VeyraDynamicOutput.FLOW -> flowMult *= ratio
                VeyraDynamicOutput.ANGLE -> {
                    if (mapping.input == VeyraDynamicInput.DIRECTION) {
                        angleOffset += Math.toDegrees(sample.angle.toDouble()).toFloat()
                    } else if (mapping.input == VeyraDynamicInput.ROTATION || mapping.input == VeyraDynamicInput.TILT_MAGNITUDE) {
                        angleOffset += Math.toDegrees(sample.orientation.toDouble()).toFloat()
                    } else {
                        angleOffset += ratio * 360f
                    }
                }
                VeyraDynamicOutput.SCATTER -> scatterMult *= ratio
                VeyraDynamicOutput.TEXTURE_DEPTH -> textureMult *= ratio
                VeyraDynamicOutput.COLOR_HUE -> outParams.hueOffset = (ratio - 0.5f) * 360f
                VeyraDynamicOutput.COLOR_SAT -> outParams.satMultiplier = ratio
                VeyraDynamicOutput.COLOR_VAL -> outParams.valMultiplier = ratio
                VeyraDynamicOutput.WETNESS -> outParams.wetnessRatio = ratio
                VeyraDynamicOutput.SPACING -> outParams.spacing = (outParams.spacing * ratio).coerceIn(0.01f, 1.0f)
                VeyraDynamicOutput.JITTER -> {
                    val j = (sample.randomHash - 0.5f) * 2f * ratio
                    sizeMult *= (1f + j * 0.5f).coerceAtLeast(0.1f)
                }
            }
        }

        outParams.size = (baseSize * sizeMult).coerceIn(0.2f, 2000f)
        outParams.opacity = (baseOpacity * opacityMult).coerceIn(0.005f, 1.0f)
        outParams.flow = (baseFlow * flowMult).coerceIn(0.005f, 1.0f)
        outParams.angleDegrees = (baseAngle + angleOffset) % 360f
        outParams.textureDepth = (baseTextureDepth * textureMult).coerceIn(0.0f, 1.0f)

        if (baseScatter > 0.001f || scatterMult > 1.0f) {
            val finalScatter = baseScatter * scatterMult
            val maxOffset = outParams.size * finalScatter * 1.5f
            outParams.scatterOffsetX = (randomSource.nextFloat() * 2f - 1f) * maxOffset
            outParams.scatterOffsetY = (randomSource.nextFloat() * 2f - 1f) * maxOffset
        }
    }
}
