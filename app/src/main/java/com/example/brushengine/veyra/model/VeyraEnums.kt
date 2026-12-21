package com.example.brushengine.veyra.model

/**
 * Modos de acumulación de tinta del trazo en Veyra Brush Engine.
 */
enum class VeyraBuildupMode {
    /**
     * Trazo Normal: Límite de opacidad por trazo (Alpha-Capped).
     * Los dabs consecutivos del mismo trazo no superan la opacidad objetivo seleccionada.
     */
    NORMAL,

    /**
     * Trazo Acumulativo (Buildup / Airbrush):
     * Cada dab se superpone y acumula densidad de pigmento continuamente.
     */
    BUILDUP
}

/**
 * Modos de fusión de color soportados nativamente por Veyra Brush Engine.
 */
enum class VeyraBlendMode(val label: String) {
    NORMAL("Normal"),
    MULTIPLY("Multiplicar"),
    SCREEN("Trama / Screen"),
    OVERLAY("Superponer"),
    DARKEN("Oscurecer"),
    LIGHTEN("Aclarar"),
    COLOR_DODGE("Sobreexponer Color"),
    COLOR_BURN("Subexponer Color"),
    LINEAR_BURN("Subexposición Lineal"),
    SOFT_LIGHT("Luz Suave"),
    HARD_LIGHT("Luz Fuerte"),
    DIFFERENCE("Diferencia"),
    EXCLUSION("Exclusión"),
    ADD("Añadir / Esquivar"),
    SUBTRACT("Sustraer"),
    HUE("Tono"),
    SATURATION("Saturación"),
    COLOR("Color"),
    LUMINOSITY("Luminosidad"),
    ERASE("Borrador")
}

/**
 * Modos de estabilización del trazo.
 */
enum class VeyraStabilizationMode {
    NONE,
    NORMAL,
    ONE_EURO_FILTER,
    PREDICTIVE_STYLUS,
    PULL_STRING
}

/**
 * Jitter y variación de color del trazo.
 */
data class VeyraColorJitter(
    val hueJitter: Float = 0f,
    val saturationJitter: Float = 0f,
    val brightnessJitter: Float = 0f,
    val colorVariation: Float = 0f
)
