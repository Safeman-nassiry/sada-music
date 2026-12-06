package com.sadamusic.player.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sadamusic.player.ui.theme.StudioThemeSpec
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * 30 FPS calm ambient aurora backdrop with silky 650ms color crossfades between tracks.
 * - Strictly throttled to 30 FPS (33.3ms) to keep battery & GPU draw ultra-light.
 * - Automatically pauses its animation loop when the app is backgrounded.
 * - When motion is disabled, renders a still, calm tinted gradient using the same palette.
 */
@Composable
fun LivingBackdrop(
    theme: StudioThemeSpec,
    animateMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember { mutableStateOf(true) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isResumed = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val animatedBg by animateColorAsState(
        targetValue = theme.bg,
        animationSpec = tween(durationMillis = 650),
        label = "bgColor"
    )
    val orb0Color by animateColorAsState(
        targetValue = theme.orbs.getOrNull(0)?.color ?: Color.Transparent,
        animationSpec = tween(durationMillis = 650),
        label = "orb0"
    )
    val orb1Color by animateColorAsState(
        targetValue = theme.orbs.getOrNull(1)?.color ?: Color.Transparent,
        animationSpec = tween(durationMillis = 650),
        label = "orb1"
    )
    val orb2Color by animateColorAsState(
        targetValue = theme.orbs.getOrNull(2)?.color ?: Color.Transparent,
        animationSpec = tween(durationMillis = 650),
        label = "orb2"
    )

    val shouldAnimate = theme.isLiving && animateMotion && theme.orbs.isNotEmpty() && isResumed
    var timeSec by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(shouldAnimate) {
        if (!shouldAnimate) return@LaunchedEffect
        var lastDrawNanos = 0L
        var prevNanos = 0L
        val frameIntervalNanos = 33_333_333L // 30 FPS cap
        while (true) {
            withFrameNanos { now ->
                if (prevNanos == 0L) prevNanos = now
                if (now - lastDrawNanos >= frameIntervalNanos) {
                    val deltaSec = ((now - prevNanos) / 1_000_000_000f).coerceIn(0f, 0.1f)
                    prevNanos = now
                    lastDrawNanos = now
                    timeSec += deltaSec
                }
            }
        }
    }

    val animatedOrbColors = listOf(orb0Color, orb1Color, orb2Color)

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(color = animatedBg)
        if (theme.orbs.isEmpty()) return@Canvas

        val maxDim = max(size.width, size.height)
        val t = if (shouldAnimate) timeSec else 0f

        theme.orbs.forEachIndexed { idx, orb ->
            val color = animatedOrbColors.getOrElse(idx) { orb.color }
            if (color.alpha <= 0.01f) return@forEachIndexed

            val ox = (orb.x + sin(t * orb.speedX + orb.phase) * orb.ampX) * size.width
            val oy = (orb.y + cos(t * orb.speedY + orb.phase * 1.3f) * orb.ampY) * size.height
            val breathe = 1f + 0.12f * sin(t * 0.7f + orb.phase)
            val rad = (orb.radius * maxDim * breathe).coerceAtLeast(1f)
            val pulse = 0.88f + 0.12f * cos(t * 0.6f + orb.phase)
            val peakAlpha = (orb.alpha * pulse).coerceIn(0f, 1f)

            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to color.copy(alpha = peakAlpha),
                        0.45f to color.copy(alpha = peakAlpha * 0.45f),
                        1.0f to Color.Transparent
                    ),
                    center = Offset(ox, oy),
                    radius = rad
                ),
                radius = rad,
                center = Offset(ox, oy)
            )
        }
    }
}
