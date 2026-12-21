package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

/**
 * Gradient colors for LIVINXSTUDIO brand identity
 * Matching the electric blue to magenta/violet brush stroke
 */
val LivinxBlue = Color(0xFF2962FF)
val LivinxPurple = Color(0xFF8E24AA)
val LivinxPink = Color(0xFFE040FB)
val LivinxDarkText = Color(0xFF1E2026)
val LivinxLightText = Color(0xFFECEFF4)

val LivinxBrandBrush = Brush.linearGradient(
    colors = listOf(
        LivinxBlue,
        Color(0xFF651FFF),
        LivinxPink
    )
)

/**
 * Compact Icon / Badge for LIVINXSTUDIO
 */
@Composable
fun LivinxLogoIcon(
    size: Dp = 48.dp,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    elevation: Dp = 4.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .shadow(elevation, RoundedCornerShape(cornerRadius), clip = false)
            .clip(RoundedCornerShape(cornerRadius))
            .background(Color(0xFF131520))
            .border(1.dp, Color(0x338A99AD), RoundedCornerShape(cornerRadius)),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_app_icon_modern),
            contentDescription = "LIVINXSTUDIO Logo",
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(cornerRadius)),
            contentScale = ContentScale.Crop
        )
    }
}

/**
 * Full LIVINXSTUDIO Branding (Icon + Centered Text)
 */
@Composable
fun LivinxStudioBrand(
    iconSize: Dp = 120.dp,
    textSize: TextUnit = 24.sp,
    letterSpacing: TextUnit = 5.sp,
    isDarkBackground: Boolean = true,
    animated: Boolean = false,
    modifier: Modifier = Modifier
) {
    val iconAlpha = remember { Animatable(if (animated) 0f else 1f) }
    val iconScale = remember { Animatable(if (animated) 0.88f else 1f) }
    val textAlpha = remember { Animatable(if (animated) 0f else 1f) }
    val textSlide = remember { Animatable(if (animated) 14f else 0f) }

    LaunchedEffect(Unit) {
        if (animated) {
            // 1. Icon fades in and scales smoothly (0ms - 500ms)
            iconAlpha.animateTo(1f, animationSpec = tween(500, easing = FastOutSlowInEasing))
        }
    }

    LaunchedEffect(Unit) {
        if (animated) {
            iconScale.animateTo(1f, animationSpec = tween(650, easing = FastOutSlowInEasing))
        }
    }

    LaunchedEffect(Unit) {
        if (animated) {
            // 2. Text appears progressively shortly after (300ms - 800ms)
            kotlinx.coroutines.delay(260)
            textSlide.animateTo(0f, animationSpec = tween(500, easing = FastOutSlowInEasing))
        }
    }

    LaunchedEffect(Unit) {
        if (animated) {
            kotlinx.coroutines.delay(260)
            textAlpha.animateTo(1f, animationSpec = tween(500, easing = FastOutSlowInEasing))
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier.testTag("livinx_studio_brand")
    ) {
        // Centered Emblem Icon
        Box(
            modifier = Modifier
                .alpha(iconAlpha.value)
                .scale(iconScale.value),
            contentAlignment = Alignment.Center
        ) {
            LivinxLogoIcon(
                size = iconSize,
                cornerRadius = (iconSize.value * 0.22f).dp,
                elevation = 16.dp
            )
        }

        Spacer(modifier = Modifier.height((iconSize.value * 0.24f).coerceAtLeast(16f).dp))

        // Styled LIVINXSTUDIO Typography
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .alpha(textAlpha.value)
                .padding(top = textSlide.value.dp)
        ) {
            Text(
                text = "LIVINXSTUDIO",
                color = if (isDarkBackground) LivinxLightText else LivinxDarkText,
                fontSize = textSize,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = letterSpacing,
                fontFamily = FontFamily.SansSerif,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("livinx_studio_text")
            )
        }
    }
}
