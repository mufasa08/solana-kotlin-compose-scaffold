package com.example.solanakotlincomposescaffold.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.solanakotlincomposescaffold.ui.theme.ElectricCyan
import com.example.solanakotlincomposescaffold.ui.theme.NeonViolet
import java.security.MessageDigest

@Composable
fun SparklineChart(
    tokenName: String,
    modifier: Modifier = Modifier
) {
    val points = remember(tokenName) { generateSparklinePoints(tokenName) }
    val isPositive = points.last() >= points.first()
    val strokeColor = if (isPositive) ElectricCyan else NeonViolet

    Canvas(
        modifier = modifier
            .width(60.dp)
            .height(30.dp)
    ) {
        val w = size.width
        val h = size.height
        val minY = points.min()
        val maxY = points.max()
        val range = (maxY - minY).coerceAtLeast(0.01f)
        val padding = h * 0.1f

        val path = Path()
        points.forEachIndexed { index, value ->
            val x = (index.toFloat() / (points.size - 1)) * w
            val y = h - padding - ((value - minY) / range) * (h - 2 * padding)
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }

        drawPath(
            path = path,
            color = strokeColor,
            style = Stroke(
                width = 2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}

private fun generateSparklinePoints(name: String): List<Float> {
    val digest = MessageDigest.getInstance("SHA-256")
    val hash = digest.digest(name.toByteArray(Charsets.UTF_8))
    return (0 until 12).map { i ->
        val byte = hash[i % hash.size].toInt() and 0xFF
        byte / 255f
    }
}
