package com.example.solanakotlincomposescaffold.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.solanakotlincomposescaffold.ui.theme.ElectricCyan
import com.example.solanakotlincomposescaffold.ui.theme.TextDim

@Composable
fun NetworkStatusDot(
    isConnected: Boolean,
    modifier: Modifier = Modifier
) {
    if (isConnected) {
        val transition = rememberInfiniteTransition(label = "pulse")
        val scale by transition.animateFloat(
            initialValue = 0.8f,
            targetValue = 1.2f,
            animationSpec = infiniteRepeatable(
                animation = tween(1000),
                repeatMode = RepeatMode.Reverse
            ),
            label = "scale"
        )
        val alpha by transition.animateFloat(
            initialValue = 0.6f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1000),
                repeatMode = RepeatMode.Reverse
            ),
            label = "alpha"
        )
        Canvas(modifier = modifier.size(10.dp)) {
            drawCircle(
                color = ElectricCyan.copy(alpha = alpha),
                radius = size.minDimension / 2 * scale
            )
        }
    } else {
        Canvas(modifier = modifier.size(10.dp)) {
            drawCircle(color = TextDim)
        }
    }
}
