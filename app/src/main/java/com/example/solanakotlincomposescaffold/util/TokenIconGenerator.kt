package com.example.solanakotlincomposescaffold.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import java.security.MessageDigest
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

object TokenIconGenerator {

    fun generateIcon(tokenName: String, symbol: String, size: Int = 128): Bitmap {
        val hash = sha256(tokenName)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val center = size / 2f
        val radius = size / 2f

        // Derive HSV background color from hash bytes
        val hue = ((hash[0].toInt() and 0xFF) / 255f) * 360f
        val saturation = 0.5f + ((hash[1].toInt() and 0xFF) / 255f) * 0.4f
        val brightness = 0.6f + ((hash[2].toInt() and 0xFF) / 255f) * 0.3f
        val bgColor = Color.HSVToColor(floatArrayOf(hue, saturation, brightness))

        // Draw circular background
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bgColor
            style = Paint.Style.FILL
        }
        canvas.drawCircle(center, center, radius, bgPaint)

        // Derive pattern type from hash
        val patternType = (hash[3].toInt() and 0xFF) % 4
        val patternPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(60, 255, 255, 255)
            style = Paint.Style.FILL
        }

        when (patternType) {
            0 -> drawStarPattern(canvas, center, radius, patternPaint, hash)
            1 -> drawDiamondPattern(canvas, center, radius, patternPaint, hash)
            2 -> drawRingsPattern(canvas, center, radius, patternPaint, hash)
            3 -> drawDotsPattern(canvas, center, radius, patternPaint, hash)
        }

        // Draw symbol letter overlay
        val letter = if (symbol.isNotEmpty()) symbol.first().uppercaseChar().toString() else "?"
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = size * 0.45f
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }
        val textY = center - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(letter, center, textY, textPaint)

        return bitmap
    }

    private fun sha256(input: String): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest(input.toByteArray(Charsets.UTF_8))
    }

    private fun drawStarPattern(canvas: Canvas, center: Float, radius: Float, paint: Paint, hash: ByteArray) {
        val points = 5 + ((hash[4].toInt() and 0xFF) % 4) // 5-8 points
        val innerRadius = radius * 0.3f
        val outerRadius = radius * 0.65f
        val path = Path()
        val angleStep = Math.PI * 2.0 / (points * 2)
        val startAngle = -Math.PI / 2.0

        for (i in 0 until points * 2) {
            val r = if (i % 2 == 0) outerRadius else innerRadius
            val angle = startAngle + i * angleStep
            val x = center + (r * cos(angle)).toFloat()
            val y = center + (r * sin(angle)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        canvas.drawPath(path, paint)
    }

    private fun drawDiamondPattern(canvas: Canvas, center: Float, radius: Float, paint: Paint, hash: ByteArray) {
        val diamondSize = radius * 0.45f
        val path = Path().apply {
            moveTo(center, center - diamondSize)
            lineTo(center + diamondSize, center)
            lineTo(center, center + diamondSize)
            lineTo(center - diamondSize, center)
            close()
        }
        canvas.drawPath(path, paint)
    }

    private fun drawRingsPattern(canvas: Canvas, center: Float, radius: Float, paint: Paint, hash: ByteArray) {
        val ringPaint = Paint(paint).apply {
            style = Paint.Style.STROKE
            strokeWidth = radius * 0.08f
        }
        val ringCount = 2 + ((hash[5].toInt() and 0xFF) % 2)
        for (i in 1..ringCount) {
            val r = radius * (0.25f + i * 0.18f)
            canvas.drawCircle(center, center, r, ringPaint)
        }
    }

    private fun drawDotsPattern(canvas: Canvas, center: Float, radius: Float, paint: Paint, hash: ByteArray) {
        val dotCount = 4 + ((hash[6].toInt() and 0xFF) % 4)
        val dotRadius = radius * 0.08f
        val orbitRadius = radius * 0.55f
        for (i in 0 until dotCount) {
            val angle = (Math.PI * 2.0 / dotCount) * i
            val x = center + (orbitRadius * cos(angle)).toFloat()
            val y = center + (orbitRadius * sin(angle)).toFloat()
            canvas.drawCircle(x, y, dotRadius, paint)
        }
    }
}
