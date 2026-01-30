package com.example.solanakotlincomposescaffold.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private data class Ember(
    val startX: Float,       // 0f..1f fraction of canvas width
    val startY: Float,       // 0.6f..1.0f (start from lower half)
    val speed: Float,        // rise speed multiplier
    val drift: Float,        // horizontal oscillation amplitude
    val phase: Float,        // sin phase offset
    val radius: Float,       // base radius in dp-ish units
    val hue: Float           // 0f=red, 0.5f=orange, 1f=yellow
)

/**
 * Full-screen fire burst overlay that animates embers rising and fading out.
 * Runs for [durationMs] then completes.
 */
@Composable
fun FireBurstOverlay(
    visible: Boolean,
    durationMs: Int = 2500,
    onFinished: () -> Unit = {}
) {
    if (!visible) return

    val progress = remember { Animatable(0f) }
    val embers = remember {
        List(80) {
            Ember(
                startX = Random.nextFloat(),
                startY = 0.55f + Random.nextFloat() * 0.45f,
                speed = 0.4f + Random.nextFloat() * 0.8f,
                drift = 0.02f + Random.nextFloat() * 0.06f,
                phase = Random.nextFloat() * 2f * PI.toFloat(),
                radius = 3f + Random.nextFloat() * 8f,
                hue = Random.nextFloat()
            )
        }
    }

    LaunchedEffect(visible) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMs, easing = LinearEasing)
        )
        onFinished()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val t = progress.value

            // Background flash: bright at start, fades out
            val flashAlpha = (1f - t).coerceIn(0f, 1f) * 0.15f
            drawRect(
                color = Color(0xFFFF6B00).copy(alpha = flashAlpha),
                size = size
            )

            embers.forEach { ember ->
                // Each ember has a staggered start (earlier embers start first)
                val stagger = ember.startY * 0.3f  // lower embers start slightly later
                val localT = ((t - stagger) / (1f - stagger)).coerceIn(0f, 1f)

                if (localT <= 0f) return@forEach

                // Rise from bottom
                val riseDistance = ember.speed * localT * h * 0.8f
                val y = ember.startY * h - riseDistance
                val x = ember.startX * w + sin(localT * 6f + ember.phase) * ember.drift * w

                // Fade: appear quickly, fade out toward end
                val fadeIn = (localT * 5f).coerceAtMost(1f)
                val fadeOut = (1f - localT).coerceIn(0f, 1f)
                val alpha = fadeIn * fadeOut * 0.9f

                // Size: shrink as they rise
                val sizeMultiplier = (1f - localT * 0.6f).coerceAtLeast(0.2f)
                val r = ember.radius * sizeMultiplier * (h / 800f) // scale to screen

                // Color based on hue: red → orange → yellow
                val color = when {
                    ember.hue < 0.3f -> Color(0xFFFF2D2D) // red
                    ember.hue < 0.6f -> Color(0xFFFF6B00) // orange
                    ember.hue < 0.85f -> Color(0xFFFF9500) // amber
                    else -> Color(0xFFFFD700) // gold core
                }

                if (y > -r && alpha > 0.01f) {
                    drawCircle(
                        color = color.copy(alpha = alpha),
                        radius = r,
                        center = Offset(x, y)
                    )
                    // Inner glow (brighter, smaller)
                    drawCircle(
                        color = Color.White.copy(alpha = alpha * 0.4f),
                        radius = r * 0.4f,
                        center = Offset(x, y)
                    )
                }
            }
        }
    }
}
