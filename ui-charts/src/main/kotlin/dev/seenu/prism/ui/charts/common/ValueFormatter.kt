package dev.seenu.prism.ui.charts.common

import kotlin.math.abs
import kotlin.math.floor

/**
 * Formats a numeric axis value into a compact, human-readable string.
 *
 * Values are abbreviated with K (thousands) or M (millions) suffixes.
 * Trailing zeros after the decimal point are trimmed.
 *
 * Examples:
 * - `1500.0`     → `"1.5K"`
 * - `1000.0`     → `"1K"`
 * - `1_250_000.0`→ `"1.25M"`
 * - `999.0`      → `"999"`
 * - `42.5`       → `"42.5"`
 * - `0.0`        → `"0"`
 * - `-1500.0`    → `"-1.5K"`
 *
 * @param value The numeric value to format.
 * @return A formatted string suitable for chart axis tick labels.
 */
internal fun formatAxisValue(value: Double): String {
    if (value == 0.0) return "0"
    val absValue = abs(value)
    val sign = if (value < 0) "-" else ""
    return when {
        absValue >= 1_000_000.0 -> sign + formatCompact(absValue / 1_000_000.0) + "M"
        absValue >= 1_000.0 -> sign + formatCompact(absValue / 1_000.0) + "K"
        else -> sign + formatCompact(absValue)
    }
}

private fun formatCompact(value: Double): String {
    return if (value == floor(value)) {
        value.toLong().toString()
    } else {
        "%.2f".format(value).trimEnd('0').trimEnd('.')
    }
}
