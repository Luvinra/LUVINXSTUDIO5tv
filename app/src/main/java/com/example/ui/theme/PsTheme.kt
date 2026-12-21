package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Adobe Photoshop Tablet Design System (PsTheme)
 * Central design tokens providing authentic Photoshop tablet ergonomics:
 * Compact, dark neutral palette with precision borders and electric blue accents.
 */
object PsTheme {
    // Colors
    val panelBg = Color(0xFF323232)
    val barBg = Color(0xFF2B2B2B)
    val border = Color(0xFF1E1E1E)
    val canvasWorkspace = Color(0xFF535353) // Neutral gray canvas surrounding
    val text = Color(0xFFE6E6E6)
    val textSecondary = Color(0xFF9A9A9A)
    val accent = Color(0xFF2D8CEB) // Photoshop Blue Accent
    val accentHover = Color(0xFF3B99F8)
    val selectionBg = Color(0x332D8CEB)

    // Secondary UI fills
    val surfaceHighlight = Color(0xFF3E3E3E)
    val surfacePressed = Color(0xFF242424)
    val inputBg = Color(0xFF222222)
    val disabled = Color(0xFF666666)
    val error = Color(0xFFE05555)

    // Shapes: Nearly straight corners (2-4 dp)
    val cornerRadius = 3.dp
    val shapeCorner = RoundedCornerShape(3.dp)
    val shapeCornerSm = RoundedCornerShape(2.dp)
    val shapeCornerMd = RoundedCornerShape(4.dp)

    // Iconography (20-24 dp)
    val iconSizeSm = 18.dp
    val iconSize = 20.dp
    val iconSizeLg = 24.dp

    // Layout Dimensions
    val topMenuBarHeight = 38.dp // 36-40 dp
    val docTabBarHeight = 32.dp
    val optionsBarHeight = 44.dp
    val toolsBarWidth = 52.dp
    val statusBarHeight = 24.dp
    val dockDefaultWidth = 300.dp // 280-320 dp
    val dockCollapsedWidth = 46.dp
    val minTouchTarget = 44.dp

    // Typography (11-13 sp)
    val fontBadge = 10.sp
    val fontCompact = 11.sp
    val fontRegular = 12.sp
    val fontTitle = 13.sp
}
