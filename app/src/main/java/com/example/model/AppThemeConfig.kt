package com.example.model

import androidx.compose.ui.graphics.Color

data class AppThemeConfig(
    val primaryColor: Long = 0xFF2D8CEB, // Photoshop Blue Accent
    val surfaceColor: Long = 0xFF323232, // Photoshop Panel Dark (#323232)
    val surfaceContainerColor: Long = 0xFF2B2B2B, // Photoshop Bars Dark (#2B2B2B)
    val galleryBgColor: Long = 0xFF242424, // Deep Gallery Studio
    val canvasBgColor: Long = 0xFF535353, // Photoshop Canvas Workspace Area (#535353)
    val presetName: String = "Photoshop Dark"
) {
    val primary: Color get() = Color(primaryColor)
    val surface: Color get() = Color(surfaceColor)
    val surfaceContainer: Color get() = Color(surfaceContainerColor)
    val galleryBg: Color get() = Color(galleryBgColor)
    val canvasBg: Color get() = Color(canvasBgColor)
    val bg: Color get() = surfaceContainer
    val text: Color get() = if (isLight) Color(0xFF18181B) else Color(0xFFE6E6E6)
    val muted: Color get() = if (isLight) Color(0xFF71717A) else Color(0xFF9A9A9A)
    val border: Color get() = if (isLight) Color(0xFFC0C0C0) else Color(0xFF1E1E1E)
    val isLight: Boolean
        get() {
            val r = ((surfaceColor shr 16) and 0xFF) / 255f
            val g = ((surfaceColor shr 8) and 0xFF) / 255f
            val b = (surfaceColor and 0xFF) / 255f
            val lum = 0.299f * r + 0.587f * g + 0.114f * b
            return lum > 0.5f
        }

    companion object {
        val PRESETS = listOf(
            AppThemeConfig(
                primaryColor = 0xFF2D8CEB,
                surfaceColor = 0xFF323232,
                surfaceContainerColor = 0xFF2B2B2B,
                galleryBgColor = 0xFF242424,
                canvasBgColor = 0xFF535353,
                presetName = "Photoshop Dark"
            ),
            AppThemeConfig(
                primaryColor = 0xFF2D8CEB,
                surfaceColor = 0xFFF0F0F0,
                surfaceContainerColor = 0xFFE0E0E0,
                galleryBgColor = 0xFFD8D8D8,
                canvasBgColor = 0xFFCCCCCC,
                presetName = "Photoshop Light"
            ),
            AppThemeConfig(
                primaryColor = 0xFFF4F4F5,
                surfaceColor = 0xFF141417,
                surfaceContainerColor = 0xFF1E1E24,
                galleryBgColor = 0xFF0D0D0F,
                canvasBgColor = 0xFF18181C,
                presetName = "Procreate Minimal Dark"
            ),
            AppThemeConfig(
                primaryColor = 0xFF38BDF8,
                surfaceColor = 0xFF121316,
                surfaceContainerColor = 0xFF1B1D22,
                galleryBgColor = 0xFF0A0B0D,
                canvasBgColor = 0xFF16171B,
                presetName = "Zafiro Grafito"
            ),
            AppThemeConfig(
                primaryColor = 0xFFD0BCFF,
                surfaceColor = 0xFF1A1C22,
                surfaceContainerColor = 0xFF24262E,
                galleryBgColor = 0xFF111318,
                canvasBgColor = 0xFF2D2D2D,
                presetName = "Violeta Obsidiana"
            ),
            AppThemeConfig(
                primaryColor = 0xFF00E5FF,
                surfaceColor = 0xFF0E1726,
                surfaceContainerColor = 0xFF18233C,
                galleryBgColor = 0xFF070C16,
                canvasBgColor = 0xFF121B2A,
                presetName = "Neón Ciberpunk"
            ),
            AppThemeConfig(
                primaryColor = 0xFF00E676,
                surfaceColor = 0xFF111F18,
                surfaceContainerColor = 0xFF1B2F25,
                galleryBgColor = 0xFF09140F,
                canvasBgColor = 0xFF15261E,
                presetName = "Esmeralda Pro"
            ),
            AppThemeConfig(
                primaryColor = 0xFFFFD54F,
                surfaceColor = 0xFF211D15,
                surfaceContainerColor = 0xFF302B20,
                galleryBgColor = 0xFF14110A,
                canvasBgColor = 0xFF262117,
                presetName = "Oro Imperial"
            ),
            AppThemeConfig(
                primaryColor = 0xFFE2E8F0,
                surfaceColor = 0xFF18181B,
                surfaceContainerColor = 0xFF27272A,
                galleryBgColor = 0xFF09090B,
                canvasBgColor = 0xFF18181B,
                presetName = "Titanio Puro"
            )
        )
    }
}
