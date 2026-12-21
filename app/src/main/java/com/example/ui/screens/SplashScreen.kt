package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.LivinxStudioBrand
import kotlinx.coroutines.delay

/**
 * Splash Screen for LIVINXSTUDIO
 *
 * Sequence:
 * 1. Clean app background displays.
 * 2. Centered LIVINXSTUDIO logo icon animates in with gentle scale + fade.
 * 3. Exact typography "LIVINXSTUDIO" appears progressively below.
 * 4. Smooth, fast transition (approx 1.2s total) to main workspace without delays.
 */
@Composable
fun SplashScreen(
    onSplashFinished: () -> Unit
) {
    val splashAlpha = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        // Hold logo animation for 1100ms
        delay(1100)
        // Smooth crossfade exit (250ms)
        splashAlpha.animateTo(0f, animationSpec = tween(250, easing = FastOutSlowInEasing))
        onSplashFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(splashAlpha.value)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF14161C),
                        Color(0xFF0E0F14),
                        Color(0xFF090A0D)
                    )
                )
            )
            .testTag("livinx_splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        LivinxStudioBrand(
            iconSize = 136.dp,
            textSize = 22.sp,
            letterSpacing = 6.sp,
            isDarkBackground = true,
            animated = true,
            modifier = Modifier.padding(24.dp)
        )
    }
}
