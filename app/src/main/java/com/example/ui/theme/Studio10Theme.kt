package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * LUVINX STUDIO 1.0 — Design System para Tabletas Horizontales
 * Estética táctil "Obsidian Floating Deck":
 * Superficies oscuras profundas con cápsulas flotantes redondeadas,
 * acento Cian Eléctrico en Modo Dibujo y Coral Cinematográfico en Modo Animación.
 */
object Studio10Theme {
    // Superficies del espacio Studio 1.0
    val stageBg = Color(0xFF0B0D13)         // Fondo profundo que hace resaltar el lienzo
    val deckSurface = Color(0xEE151923)     // Cápsulas y consolas flotantes
    val cardSurface = Color(0xFF1D2332)     // Tarjetas de capas, botones e ítems
    val pillSurface = Color(0xFF252D40)     // Píldoras interactivas y chips
    val border = Color(0xFF2B3548)          // Bordes finos de precisión
    val borderSubtle = Color(0xFF1F2737)

    // Texto
    val textPrimary = Color(0xFFF1F5F9)
    val textSecondary = Color(0xFF94A3B8)
    val textMuted = Color(0xFF64748B)

    // Acentos por Modo
    val drawAccent = Color(0xFF38BDF8)      // Cian Eléctrico (Modo Dibujo)
    val drawAccentDeep = Color(0xFF0284C7)
    val animAccent = Color(0xFFFF6B4A)      // Coral Cine (Modo Animación)
    val animPlayhead = Color(0xFF00E5FF)    // Cabezal neón línea de tiempo
    val successAccent = Color(0xFF10B981)
    val warningAccent = Color(0xFFF59E0B)
    val dangerAccent = Color(0xFFEF4444)

    // Geometría táctil Studio 1.0 (distinta a las esquinas rectas de Photoshop)
    val deckCorner = RoundedCornerShape(16.dp)
    val cardCorner = RoundedCornerShape(12.dp)
    val toolCorner = RoundedCornerShape(12.dp)
    val pillCorner = RoundedCornerShape(999.dp)

    // Dimensiones optimizadas para tableta horizontal (8" - 13")
    val topDeckHeight = 46.dp
    val toolRailWidth = 60.dp
    val sliderStripWidth = 42.dp
    val inspectorDefaultWidth = 304.dp
    val inspectorCollapsedWidth = 52.dp
    val minTouchTarget = 44.dp

    // Tipografía Studio 1.0
    val fontMicro = 9.5.sp
    val fontCaption = 10.5.sp
    val fontBody = 12.sp
    val fontTitle = 13.5.sp
}
