package dev.seenu.prism.ui.charts.common

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.seenu.prism.ui.charts.contract.ChartTheme

/**
 * Draws a floating label + value tooltip anchored above the given point.
 *
 * The tooltip is clipped to the canvas bounds so it never overflows.
 *
 * @param label           Category / series name shown in small text on the first row.
 * @param value           Formatted numeric value shown in bold on the second row.
 * @param anchorX         Horizontal center of the element being annotated (pixels).
 * @param anchorY         Top edge of the element being annotated (pixels). The tooltip
 *                        is placed above this y-coordinate.
 * @param theme           The chart theme supplying tooltip colors and corner radius.
 * @param textMeasurer    Text measurer from `rememberTextMeasurer()`.
 * @param valueFormatter  Optional callback to format the value text. If provided,
 *                        it is applied to the value. If it throws or returns null, the
 *                        original value is used.
 */
internal fun DrawScope.drawSelectionTooltip(
    label: String,
    value: String,
    anchorX: Float,
    anchorY: Float,
    theme: ChartTheme,
    textMeasurer: TextMeasurer,
    valueFormatter: ((String) -> String)? = null
) {
    val pad = 8.dp.toPx()
    val gap = 3.dp.toPx()
    val offset = 6.dp.toPx()

    val formattedValue = try {
        valueFormatter?.invoke(value) ?: value
    } catch (e: Exception) {
        value
    }

    val lResult = textMeasurer.measure(
        label,
        TextStyle(fontSize = 10.sp, color = theme.tooltipTextColor)
    )
    val vResult = textMeasurer.measure(
        formattedValue,
        TextStyle(fontSize = 12.sp, color = theme.tooltipTextColor, fontWeight = FontWeight.SemiBold)
    )

    val boxW = maxOf(lResult.size.width, vResult.size.width) + pad * 2
    val boxH = lResult.size.height + gap + vResult.size.height + pad * 2

    val left = (anchorX - boxW / 2f).coerceIn(0f, (size.width - boxW).coerceAtLeast(0f))
    val top = (anchorY - boxH - offset).coerceIn(0f, (size.height - boxH).coerceAtLeast(0f))

    drawRoundRect(
        color = theme.tooltipBackgroundColor,
        topLeft = Offset(left, top),
        size = Size(boxW, boxH),
        cornerRadius = CornerRadius(theme.tooltipCornerRadius.toPx())
    )
    drawText(lResult, topLeft = Offset(left + pad, top + pad))
    drawText(vResult, topLeft = Offset(left + pad, top + pad + lResult.size.height + gap))
}
