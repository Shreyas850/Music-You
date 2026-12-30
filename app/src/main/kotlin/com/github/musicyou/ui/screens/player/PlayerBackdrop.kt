package com.github.musicyou.ui.screens.player

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope

/**
 * Full-bleed backdrop for the expanded player. It renders a breathing glow built from the
 * artwork-derived palette while audio is playing, which gives the player a "Live" feel without
 * needing a real-time FFT.
 */
@Composable
fun BoxScope.PlayerBackdrop(
    accent: Color,
    isPlaying: Boolean
) {
    val transition = rememberInfiniteTransition(label = "playerBackdrop")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    val breathing = if (isPlaying) 0.55f + 0.45f * pulse else 0.25f

    Canvas(modifier = Modifier.fillMaxSize()) {
        drawGlow(accent = accent, intensity = breathing)
    }
}

private fun DrawScope.drawGlow(accent: Color, intensity: Float) {
    val base = accent.copy(alpha = 0.10f + 0.22f * intensity)
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                base,
                accent.copy(alpha = 0.04f + 0.10f * intensity),
                Color.Transparent
            )
        )
    )

    val radius = size.minDimension * (0.55f + 0.10f * intensity)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                accent.copy(alpha = 0.28f * intensity),
                accent.copy(alpha = 0.10f * intensity),
                Color.Transparent
            ),
            center = Offset(size.width / 2f, size.height * 0.28f),
            radius = radius
        ),
        radius = radius,
        center = Offset(size.width / 2f, size.height * 0.28f)
    )
}

