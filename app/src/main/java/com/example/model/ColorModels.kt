package com.example.model

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class ColorPickerType(val label: String, val iconName: String) {
    WHEEL_TRIANGLE("Rueda + Triángulo", "wheel_triangle"),
    WHEEL_SQUARE("Rueda + Cuadrado", "wheel_square"),
    GRAYSCALE_WHEEL("Rueda Escala de Grises", "grayscale_wheel"),
    SV_BOX("Cuadrado SV + Tono", "sv_box"),
    SLIDERS_HSV("Sliders HSV / HSL", "sliders_hsv"),
    NUMERIC_RGB("RGB Numérico & HEX", "numeric_rgb"),
    HARMONIES("Armonías & Variaciones", "harmonies"),
    MIXER("Mezclador de Pintura", "mixer"),
    PALETTES("Paletas & Muestras", "palettes")
}

enum class EyedropperSampleMode(val label: String) {
    ALL_VISIBLE_LAYERS("Todas las capas visibles"),
    CURRENT_LAYER("Capa activa únicamente")
}

data class HsvColor(
    val hue: Float = 0f,         // 0..360
    val saturation: Float = 1f,  // 0..1
    val value: Float = 1f,       // 0..1
    val alpha: Float = 1f        // 0..1
) {
    fun toColor(): Color {
        val hsv = floatArrayOf(hue.coerceIn(0f, 360f), saturation.coerceIn(0f, 1f), value.coerceIn(0f, 1f))
        val argb = android.graphics.Color.HSVToColor((alpha.coerceIn(0f, 1f) * 255).roundToInt(), hsv)
        return Color(argb)
    }

    fun toHsl(): HslColor {
        val v = value.coerceIn(0f, 1f)
        val s = saturation.coerceIn(0f, 1f)
        val l = v * (1f - s / 2f)
        val sl = if (l == 0f || l == 1f) 0f else (v - l) / min(l, 1f - l)
        return HslColor(hue, sl.coerceIn(0f, 1f), l.coerceIn(0f, 1f), alpha)
    }

    fun toRgb(): RgbColor {
        val c = toColor()
        return RgbColor(
            red = (c.red * 255).roundToInt(),
            green = (c.green * 255).roundToInt(),
            blue = (c.blue * 255).roundToInt(),
            alpha = alpha
        )
    }

    fun toHex(includeAlpha: Boolean = false): String {
        val c = toColor()
        val r = (c.red * 255).roundToInt()
        val g = (c.green * 255).roundToInt()
        val b = (c.blue * 255).roundToInt()
        val a = (alpha * 255).roundToInt()
        return if (includeAlpha) {
            String.format("#%02X%02X%02X%02X", a, r, g, b)
        } else {
            String.format("#%02X%02X%02X", r, g, b)
        }
    }

    companion object {
        fun fromColor(color: Color): HsvColor {
            val hsv = FloatArray(3)
            android.graphics.Color.colorToHSV(color.toArgb(), hsv)
            return HsvColor(
                hue = hsv[0],
                saturation = hsv[1],
                value = hsv[2],
                alpha = color.alpha
            )
        }

        fun fromHex(hexStr: String, fallback: HsvColor = HsvColor()): HsvColor {
            val clean = hexStr.trim().removePrefix("#")
            return try {
                when (clean.length) {
                    6 -> {
                        val r = clean.substring(0, 2).toInt(16)
                        val g = clean.substring(2, 4).toInt(16)
                        val b = clean.substring(4, 6).toInt(16)
                        fromColor(Color(r, g, b, 255))
                    }
                    8 -> {
                        val a = clean.substring(0, 2).toInt(16)
                        val r = clean.substring(2, 4).toInt(16)
                        val g = clean.substring(4, 6).toInt(16)
                        val b = clean.substring(6, 8).toInt(16)
                        fromColor(Color(r, g, b, a))
                    }
                    3 -> {
                        val r = clean.substring(0, 1).repeat(2).toInt(16)
                        val g = clean.substring(1, 2).repeat(2).toInt(16)
                        val b = clean.substring(2, 3).repeat(2).toInt(16)
                        fromColor(Color(r, g, b, 255))
                    }
                    else -> fallback
                }
            } catch (e: Exception) {
                fallback
            }
        }
    }
}

data class HslColor(
    val hue: Float = 0f,         // 0..360
    val saturation: Float = 1f,  // 0..1
    val lightness: Float = 0.5f, // 0..1
    val alpha: Float = 1f        // 0..1
) {
    fun toHsv(): HsvColor {
        val l = lightness.coerceIn(0f, 1f)
        val sl = saturation.coerceIn(0f, 1f)
        val v = l + sl * min(l, 1f - l)
        val sv = if (v == 0f) 0f else 2f * (1f - l / v)
        return HsvColor(hue, sv.coerceIn(0f, 1f), v.coerceIn(0f, 1f), alpha)
    }

    fun toColor(): Color = toHsv().toColor()
}

data class RgbColor(
    val red: Int = 255,    // 0..255
    val green: Int = 0,    // 0..255
    val blue: Int = 0,     // 0..255
    val alpha: Float = 1f  // 0..1
) {
    fun toColor(): Color = Color(red.coerceIn(0, 255), green.coerceIn(0, 255), blue.coerceIn(0, 255), (alpha * 255).roundToInt())
    fun toHsv(): HsvColor = HsvColor.fromColor(toColor())
}

data class ColorPalette(
    val id: String = java.util.UUID.randomUUID().toString(),
    val name: String,
    val colors: List<Color>,
    val isBuiltIn: Boolean = false
)

enum class HarmonyType(val label: String) {
    COMPLEMENTARY("Complementario"),
    ANALOGOUS("Análogo"),
    TRIADIC("Tríada"),
    SPLIT_COMPLEMENTARY("Complementario Dividido"),
    TETRADIC("Tetrádico / Cuadrado"),
    MONOCHROMATIC("Monocromático / Sombras")
}

object ColorHarmonyGenerator {
    fun generateHarmonies(baseHsv: HsvColor, type: HarmonyType): List<Color> {
        val h = baseHsv.hue
        val s = baseHsv.saturation
        val v = baseHsv.value

        return when (type) {
            HarmonyType.COMPLEMENTARY -> {
                listOf(
                    baseHsv.toColor(),
                    baseHsv.copy(hue = (h + 180f) % 360f).toColor()
                )
            }
            HarmonyType.ANALOGOUS -> {
                listOf(
                    baseHsv.copy(hue = (h - 30f + 360f) % 360f).toColor(),
                    baseHsv.toColor(),
                    baseHsv.copy(hue = (h + 30f) % 360f).toColor(),
                    baseHsv.copy(hue = (h + 60f) % 360f).toColor()
                )
            }
            HarmonyType.TRIADIC -> {
                listOf(
                    baseHsv.toColor(),
                    baseHsv.copy(hue = (h + 120f) % 360f).toColor(),
                    baseHsv.copy(hue = (h + 240f) % 360f).toColor()
                )
            }
            HarmonyType.SPLIT_COMPLEMENTARY -> {
                listOf(
                    baseHsv.toColor(),
                    baseHsv.copy(hue = (h + 150f) % 360f).toColor(),
                    baseHsv.copy(hue = (h + 210f) % 360f).toColor()
                )
            }
            HarmonyType.TETRADIC -> {
                listOf(
                    baseHsv.toColor(),
                    baseHsv.copy(hue = (h + 90f) % 360f).toColor(),
                    baseHsv.copy(hue = (h + 180f) % 360f).toColor(),
                    baseHsv.copy(hue = (h + 270f) % 360f).toColor()
                )
            }
            HarmonyType.MONOCHROMATIC -> {
                listOf(
                    baseHsv.copy(value = (v * 0.3f).coerceIn(0.1f, 1f), saturation = (s * 0.9f).coerceIn(0f, 1f)).toColor(),
                    baseHsv.copy(value = (v * 0.6f).coerceIn(0.1f, 1f)).toColor(),
                    baseHsv.toColor(),
                    baseHsv.copy(value = 1f, saturation = (s * 0.6f).coerceIn(0f, 1f)).toColor(),
                    baseHsv.copy(value = 1f, saturation = (s * 0.2f).coerceIn(0f, 1f)).toColor()
                )
            }
        }
    }
}

object ColorVariationGenerator {
    /** Luces (Tints): Añade blanco de forma gradual */
    fun generateTints(baseColor: Color, steps: Int = 5): List<Color> {
        val list = mutableListOf<Color>()
        for (i in 0 until steps) {
            val factor = i.toFloat() / (steps - 1)
            val r = baseColor.red + (1f - baseColor.red) * factor
            val g = baseColor.green + (1f - baseColor.green) * factor
            val b = baseColor.blue + (1f - baseColor.blue) * factor
            list.add(Color(r, g, b, baseColor.alpha))
        }
        return list
    }

    /** Sombras (Shades): Añade negro de forma gradual */
    fun generateShades(baseColor: Color, steps: Int = 5): List<Color> {
        val list = mutableListOf<Color>()
        for (i in 0 until steps) {
            val factor = 1f - (i.toFloat() / (steps - 1))
            val r = baseColor.red * factor
            val g = baseColor.green * factor
            val b = baseColor.blue * factor
            list.add(Color(r, g, b, baseColor.alpha))
        }
        return list
    }

    /** Tonos (Tones): Desatura añadiendo gris medio */
    fun generateTones(baseColor: Color, steps: Int = 5): List<Color> {
        val hsv = HsvColor.fromColor(baseColor)
        val list = mutableListOf<Color>()
        for (i in 0 until steps) {
            val factor = 1f - (i.toFloat() / (steps - 1))
            list.add(hsv.copy(saturation = (hsv.saturation * factor).coerceIn(0f, 1f)).toColor())
        }
        return list
    }

    /** Luces cálidas y sombras frías (Estándar de pintura e ilustración) */
    fun generateWarmCoolShifts(baseColor: Color): List<Color> {
        val hsv = HsvColor.fromColor(baseColor)
        val warmHighlight = hsv.copy(
            hue = (hsv.hue - 15f + 360f) % 360f, // Giro hacia amarillo/cálido
            value = min(1f, hsv.value * 1.15f),
            saturation = (hsv.saturation * 0.85f).coerceIn(0f, 1f)
        ).toColor()

        val coolShadow = hsv.copy(
            hue = (hsv.hue + 25f) % 360f, // Giro hacia violeta/azul
            value = (hsv.value * 0.65f).coerceIn(0f, 1f),
            saturation = min(1f, hsv.saturation * 1.15f)
        ).toColor()

        return listOf(warmHighlight, baseColor, coolShadow)
    }
}

object ColorMixerHelper {
    /** Mezcla 2 colores mediante interpolación ponderada */
    fun blendTwoColors(c1: Color, c2: Color, ratio: Float): Color {
        val t = ratio.coerceIn(0f, 1f)
        val r = c1.red * (1f - t) + c2.red * t
        val g = c1.green * (1f - t) + c2.green * t
        val b = c1.blue * (1f - t) + c2.blue * t
        val a = c1.alpha * (1f - t) + c2.alpha * t
        return Color(r, g, b, a)
    }

    /** Mezcla múltiples colores ponderados */
    fun blendMultipleColors(colors: List<Color>, weights: List<Float>): Color {
        if (colors.isEmpty()) return Color.Black
        if (colors.size == 1) return colors[0]

        val totalWeight = weights.sum().coerceAtLeast(0.0001f)
        var sumR = 0f
        var sumG = 0f
        var sumB = 0f
        var sumA = 0f

        for (i in colors.indices) {
            val w = weights.getOrElse(i) { 1f } / totalWeight
            sumR += colors[i].red * w
            sumG += colors[i].green * w
            sumB += colors[i].blue * w
            sumA += colors[i].alpha * w
        }

        return Color(sumR.coerceIn(0f, 1f), sumG.coerceIn(0f, 1f), sumB.coerceIn(0f, 1f), sumA.coerceIn(0f, 1f))
    }
}

object PaletteJsonSerializer {
    fun exportToJson(palette: ColorPalette): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("id", palette.id)
        root.put("name", palette.name)
        val colorsArr = JSONArray()
        for (c in palette.colors) {
            val hsv = HsvColor.fromColor(c)
            colorsArr.put(hsv.toHex(includeAlpha = true))
        }
        root.put("colors", colorsArr)
        return root.toString(2)
    }

    fun importFromJson(jsonStr: String): ColorPalette? {
        return try {
            val root = JSONObject(jsonStr)
            val name = root.optString("name", "Paleta Importada")
            val colorsArr = root.optJSONArray("colors") ?: return null
            val list = mutableListOf<Color>()
            for (i in 0 until colorsArr.length()) {
                val hex = colorsArr.getString(i)
                list.add(HsvColor.fromHex(hex).toColor())
            }
            ColorPalette(
                id = java.util.UUID.randomUUID().toString(),
                name = name,
                colors = list,
                isBuiltIn = false
            )
        } catch (e: Exception) {
            null
        }
    }

    fun importFromHexList(name: String, text: String): ColorPalette {
        val hexRegex = Regex("#?([0-9a-fA-F]{6}|[0-9a-fA-F]{8}|[0-9a-fA-F]{3})")
        val matches = hexRegex.findAll(text).map { it.value }.toList()
        val colors = matches.map { HsvColor.fromHex(it).toColor() }
        val finalColors = if (colors.isEmpty()) listOf(Color.Black, Color.White) else colors
        return ColorPalette(
            id = java.util.UUID.randomUUID().toString(),
            name = name.ifBlank { "Paleta Hex" },
            colors = finalColors,
            isBuiltIn = false
        )
    }
}

object DefaultStudioPalettes {
    val MANGA_SHONEN = ColorPalette(
        id = "manga_shonen",
        name = "Manga Shonen & Tinta",
        isBuiltIn = true,
        colors = listOf(
            Color(0xFF0A0A0A), // Negro tinta puro
            Color(0xFF2C2C2E), // Sombra oscura
            Color(0xFF5A5A5E), // Gris medio trama
            Color(0xFF8E8E93), // Gris claro trama
            Color(0xFFD1D1D6), // Tono piel manga
            Color(0xFFF2F2F7), // Blanco papel
            Color(0xFFE63946), // Rojo impacto shonen
            Color(0xFF1D3557), // Azul oscuro capa
            Color(0xFFFFB703), // Dorado ki/aura
            Color(0xFF2A9D8F)  // Verde místico
        )
    )

    val ANIME_PASTEL = ColorPalette(
        id = "anime_pastel",
        name = "Anime Pastel & Luces",
        isBuiltIn = true,
        colors = listOf(
            Color(0xFFFFB5A7), // Piel melocotón
            Color(0xFFFCD5CE), // Luz cálida
            Color(0xFFF8EDEB), // Blanco cálido
            Color(0xFFF9DCC4), // Rubor anime
            Color(0xFFFEC89A), // Cabello rubio suave
            Color(0xFFB8C0FF), // Sombra lavanda
            Color(0xFFC8B6FF), // Púrpura mágico
            Color(0xFFE7C6FF), // Rosa neblina
            Color(0xFFFFD6FF), // Brillo destello
            Color(0xFFBEE1E6)  // Ojos turquesa
        )
    )

    val SKINTONES_PORTRAIT = ColorPalette(
        id = "skintones_portrait",
        name = "Retrato & Skintones",
        isBuiltIn = true,
        colors = listOf(
            Color(0xFF2D1B14), // Piel muy oscura
            Color(0xFF5C382A), // Piel oscura
            Color(0xFF8A533E), // Tono bronceado
            Color(0xFFB77B5E), // Tono medio cálido
            Color(0xFFD99B7D), // Piel natural
            Color(0xFFE8B59B), // Piel clara
            Color(0xFFF4D0BD), // Luz cutánea
            Color(0xFFFFE8DC), // Brillo especular
            Color(0xFFC85A5A), // Rubor mejillas
            Color(0xFF5C3348)  // Sombra violácea
        )
    )

    val CYBERPUNK_NEON = ColorPalette(
        id = "cyberpunk_neon",
        name = "Cyberpunk Neón",
        isBuiltIn = true,
        colors = listOf(
            Color(0xFFFF007F), // Magenta neón
            Color(0xFF00F0FF), // Cyan eléctrico
            Color(0xFF7000FF), // Púrpura synthwave
            Color(0xFFFFE600), // Amarillo láser
            Color(0xFF00FF66), // Verde matrix
            Color(0xFFFF3366), // Coral neón
            Color(0xFF120E24), // Fondo noche cyber
            Color(0xFF2A1B4E), // Sombra neón
            Color(0xFF0D0D11), // Negro azabache
            Color(0xFFFFFFFF)  // Destello puro
        )
    )

    val OIL_LANDSCAPE = ColorPalette(
        id = "oil_landscape",
        name = "Paisaje & Óleo Clásico",
        isBuiltIn = true,
        colors = listOf(
            Color(0xFF1B4332), // Verde bosque profundo
            Color(0xFF2D6A4F), // Verde pino
            Color(0xFF52B788), // Verde musgo
            Color(0xFFD8F3DC), // Niebla matutina
            Color(0xFF603813), // Siena tostado
            Color(0xFFB07D62), // Tierra ocre
            Color(0xFF4A6FA5), // Azul ultramar cielo
            Color(0xFF98C1D9), // Atmósfera lejana
            Color(0xFFE0FBFC), // Luz nubes
            Color(0xFFEE6C4D)  // Atardecer fuego
        )
    )

    val MANGA_GRAYS = ColorPalette(
        id = "manga_grays",
        name = "Escala Monocromo Manga",
        isBuiltIn = true,
        colors = listOf(
            Color(0xFF000000), // 100% Negro
            Color(0xFF1A1A1A), // 90%
            Color(0xFF333333), // 80%
            Color(0xFF4D4D4D), // 70% Sombra oscura
            Color(0xFF666666), // 60%
            Color(0xFF808080), // 50% Tono medio
            Color(0xFF999999), // 40%
            Color(0xFFB3B3B3), // 30% Trama estándar
            Color(0xFFCCCCCC), // 20% Luz suave
            Color(0xFFFFFFFF)  // 0% Blanco puro
        )
    )

    fun getAllDefaultPalettes(): List<ColorPalette> {
        return listOf(
            MANGA_SHONEN,
            ANIME_PASTEL,
            SKINTONES_PORTRAIT,
            CYBERPUNK_NEON,
            OIL_LANDSCAPE,
            MANGA_GRAYS
        )
    }
}
