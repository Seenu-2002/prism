package dev.seenu.prism.ui.charts.common

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import dev.seenu.prism.ui.charts.contract.ChartTheme

/**
 * Draws the X-axis (horizontal baseline) and Y-axis (vertical left line).
 *
 * @param bounds The inner plot area defining axis line endpoints.
 * @param theme  The chart theme supplying [ChartTheme.axisColor] and [ChartTheme.strokeWidth].
 */
internal fun DrawScope.drawAxes(bounds: ChartBounds, theme: ChartTheme) {
    val strokePx = theme.strokeWidth.toPx()
    // Y-axis
    drawLine(
        color = theme.axisColor,
        start = Offset(bounds.left, bounds.top),
        end = Offset(bounds.left, bounds.bottom),
        strokeWidth = strokePx
    )
    // X-axis
    drawLine(
        color = theme.axisColor,
        start = Offset(bounds.left, bounds.bottom),
        end = Offset(bounds.right, bounds.bottom),
        strokeWidth = strokePx
    )
}

/**
 * Draws evenly spaced Y-axis tick marks and value labels to the left of the plot area.
 *
 * Tick count is [tickCount] + 1 (including the baseline at [ChartBounds.bottom] and
 * the top tick at [ChartBounds.top]).
 *
 * @param bounds       The inner plot area.
 * @param minValue     Minimum data value (drawn at [ChartBounds.bottom]).
 * @param maxValue     Maximum data value (drawn at [ChartBounds.top]).
 * @param tickCount    Number of ticks to draw. Pass [ChartTheme.yAxisTickCount].
 * @param theme        The chart theme supplying label style and gap.
 * @param textMeasurer Text measurer from `rememberTextMeasurer()`.
 */
internal fun DrawScope.drawYAxisLabels(
    bounds: ChartBounds,
    minValue: Double,
    maxValue: Double,
    tickCount: Int,
    theme: ChartTheme,
    textMeasurer: TextMeasurer
) {
    val gapPx = theme.axisLabelGap.toPx()
    for (i in 0..tickCount) {
        val fraction = i.toFloat() / tickCount
        val value = minValue + (maxValue - minValue) * fraction
        val y = bounds.bottom - fraction * bounds.height

        // Short tick mark on the axis
        drawLine(
            color = theme.axisColor,
            start = Offset(bounds.left - 4f, y),
            end = Offset(bounds.left, y),
            strokeWidth = 1f
        )

        // Label right-aligned to the tick
        val label = formatAxisValue(value)
        val result = textMeasurer.measure(label, theme.axisLabelStyle)
        val textX = bounds.left - result.size.width - gapPx - 4f
        val textY = y - result.size.height / 2f
        if (textX >= 0f) {
            drawText(result, topLeft = Offset(textX, textY))
        }
    }
}

/**
 * Draws X-axis labels centered beneath each data-point or bar position.
 *
 * Labels are automatically skipped when they would overlap, ensuring readability
 * regardless of data density.
 *
 * @param bounds       The inner plot area.
 * @param labels       One label string per data point.
 * @param xPositions   One pixel-X position per data point (matching [labels] by index).
 * @param theme        The chart theme.
 * @param textMeasurer Text measurer from `rememberTextMeasurer()`.
 */
internal fun DrawScope.drawXAxisLabels(
    bounds: ChartBounds,
    labels: List<String>,
    xPositions: List<Float>,
    theme: ChartTheme,
    textMeasurer: TextMeasurer
) {
    if (labels.isEmpty() || xPositions.size != labels.size) return

    val gapPx = theme.axisLabelGap.toPx()
    val baselineY = bounds.bottom + gapPx

    // Measure the widest label to determine skip factor
    val widest = labels.maxBy { it.length }
    val sampleWidth = textMeasurer.measure(widest, theme.axisLabelStyle).size.width.toFloat()

    // Minimum pixel gap between label centers to avoid overlap
    val minSpacing = sampleWidth + 8f
    var lastDrawnX = Float.NEGATIVE_INFINITY

    labels.forEachIndexed { index, label ->
        val x = xPositions[index]

        // Always draw the first and last label; skip others that would overlap
        val isFirst = index == 0
        val isLast = index == labels.lastIndex
        if (!isFirst && !isLast && x - lastDrawnX < minSpacing) return@forEachIndexed

        val result = textMeasurer.measure(label, theme.axisLabelStyle)
        val textX = x - result.size.width / 2f
        if (textX >= 0f && textX + result.size.width <= size.width) {
            drawText(result, topLeft = Offset(textX, baselineY))
        }
        lastDrawnX = x
    }
}
