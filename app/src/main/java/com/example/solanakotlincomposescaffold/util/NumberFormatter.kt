package com.example.solanakotlincomposescaffold.util

import java.text.DecimalFormat
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10

object NumberFormatter {

    fun formatLargeNumber(value: Double): String {
        val absValue = abs(value)
        val sign = if (value < 0) "-" else ""
        return when {
            absValue >= 1_000_000_000 -> "${sign}${DecimalFormat("#.##").format(absValue / 1_000_000_000)}B"
            absValue >= 1_000_000 -> "${sign}${DecimalFormat("#.##").format(absValue / 1_000_000)}M"
            absValue >= 1_000 -> "${sign}${DecimalFormat("#.##").format(absValue / 1_000)}K"
            absValue >= 1 -> "${sign}${DecimalFormat("#.##").format(absValue)}"
            else -> formatSmallPrice(value)
        }
    }

    fun formatSmallPrice(value: Double): String {
        if (value == 0.0) return "0"
        val absValue = abs(value)
        val sign = if (value < 0) "-" else ""
        return when {
            absValue >= 0.01 -> "${sign}${DecimalFormat("0.####").format(absValue)}"
            absValue >= 0.0001 -> "${sign}${DecimalFormat("0.######").format(absValue)}"
            else -> {
                // For very small numbers, show up to 10 significant fractional digits
                val zeros = (-floor(log10(absValue)) - 1).toInt().coerceAtLeast(0)
                val pattern = "0." + "0".repeat(zeros + 4)
                "${sign}${DecimalFormat(pattern).format(absValue)}"
            }
        }
    }

    fun formatBalance(value: Double, decimals: Int = 2): String {
        val pattern = "#,##0" + if (decimals > 0) "." + "0".repeat(decimals) else ""
        return DecimalFormat(pattern).format(value)
    }

    fun formatTokenPrice(value: Double): String {
        return if (value >= 1.0) {
            "${formatBalance(value, 4)} SOL"
        } else {
            "${formatSmallPrice(value)} SOL"
        }
    }
}
