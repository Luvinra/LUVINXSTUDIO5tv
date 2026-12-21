package com.example.model

enum class BrushSectionId(val title: String, val subtitle: String) {
    CATALOG("Catálogo de Pinceles", "Familias, presets y categorías"),
    DYNAMICS("Dinámicas & Trazo", "Redondez, flujo, dureza y ángulo"),
    TIPS("Punta & Textura", "Formas de punta, sellos y grano"),
    STABILIZATION("Estabilización & Presión", "Suavizado de trazo y curvas"),
    MANGA_PATTERNS("Tramas Manga Clip Studio", "Semitonos, líneas y patrones")
}

enum class ColorSectionId(val title: String, val subtitle: String) {
    HEADER_BAR("Muestras & Acceso Rápido", "Primario, secundario y recientes"),
    MAIN_PICKER("Rueda & Selector Principal", "Triángulo, cuadrado, HSV y HEX"),
    PALETTES("Paletas & Muestrarios", "Swatches organizados e importación"),
    HARMONIES("Armonías Cromáticas", "Complementarios, análogos y tríadas"),
    TONES("Barras de Tono & Brillo", "Ajustes rápidos de matiz"),
    MIXER("Mezclador de Pintura", "Gradiente y paleta de mezcla en vivo")
}

data class PanelSectionConfig<T>(
    val id: T,
    val isCollapsed: Boolean = false,
    val isVisible: Boolean = true
)

object PanelLayoutDefaults {
    val defaultBrushSections: List<BrushSectionId> = listOf(
        BrushSectionId.CATALOG,
        BrushSectionId.DYNAMICS,
        BrushSectionId.TIPS,
        BrushSectionId.STABILIZATION,
        BrushSectionId.MANGA_PATTERNS
    )

    val defaultColorSections: List<ColorSectionId> = listOf(
        ColorSectionId.HEADER_BAR,
        ColorSectionId.MAIN_PICKER,
        ColorSectionId.PALETTES,
        ColorSectionId.HARMONIES,
        ColorSectionId.TONES,
        ColorSectionId.MIXER
    )
}
