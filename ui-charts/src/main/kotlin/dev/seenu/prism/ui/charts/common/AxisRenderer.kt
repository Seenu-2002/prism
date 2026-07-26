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
 * Draws Y-axis tick marks and value labels to the left of the plot area.
 *
 * Tick marks and labels are drawn for each value in [ticks], positioned
 * proportionally between [minValue] and [niceMax].
 *
 * @param bounds          The inner plot area.
 * @param ticks           List of Y-axis tick values (from [NiceScale.ticks]).
 * @param niceMax         The maximum Y-axis value (from [NiceScale.niceMax]).
 * @param minValue        The minimum Y-axis value (data minimum or 0 for bar charts).
 * @param theme           The chart theme supplying label style and gap.
 * @param textMeasurer    Text measurer from `rememberTextMeasurer()`.
 * @param valueFormatter  Optional callback to format numeric values for display. If provided,
 *                        it is applied to each axis label. If it throws or returns null, the
 *                        raw label is used.
 */
internal fun DrawScope.drawYAxisLabels(
    bounds: ChartBounds,
    ticks: List<Double>,
    niceMax: Double,
    minValue: Double,
    theme: ChartTheme,
    textMeasurer: TextMeasurer,
    valueFormatter: ((String) -> String)? = null
) {
    val gapPx = theme.axisLabelGap.toPx()
    val valueRange = niceMax - minValue
    for (tick in ticks) {
        val fraction = if (valueRange > 0) ((tick - minValue) / valueRange).toFloat() else 0f
        val y = bounds.bottom - fraction * bounds.height

        // Short tick mark on the axis
        drawLine(
            color = theme.axisColor,
            start = Offset(bounds.left - 4f, y),
            end = Offset(bounds.left, y),
            strokeWidth = 1f
        )

        // Label right-aligned to the tick
        val rawLabel = formatAxisValue(tick)
        val label = try {
            valueFormatter?.invoke(rawLabel) ?: rawLabel
        } catch (e: Exception) {
            rawLabel
        }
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
 * @param bounds          The inner plot area.
 * @param labels          One label string per data point.
 * @param xPositions      One pixel-X position per data point (matching [labels] by index).
 * @param theme           The chart theme.
 * @param textMeasurer    Text measurer from `rememberTextMeasurer()`.
 * @param valueFormatter  Optional callback to format label text for display. If provided,
 *                        it is applied to each label. If it throws or returns null, the
 *                        raw label is used.
 */
internal fun DrawScope.drawXAxisLabels(
    bounds: ChartBounds,
    labels: List<String>,
    xPositions: List<Float>,
    theme: ChartTheme,
    textMeasurer: TextMeasurer,
    valueFormatter: ((String) -> String)? = null
) {
    if (labels.isEmpty() || xPositions.size != labels.size) return

    val gapPx = theme.axisLabelGap.toPx()
    val baselineY = bounds.bottom + gapPx

    // Format all labels first using the formatter
    val formattedLabels = labels.map { raw ->
        try {
            valueFormatter?.invoke(raw) ?: raw
        } catch (e: Exception) {
            raw
        }
    }

    // Measure the widest label to determine skip factor
    val widest = formattedLabels.maxBy { it.length }
    val sampleWidth = textMeasurer.measure(widest, theme.axisLabelStyle).size.width.toFloat()

    // Minimum pixel gap between label centers to avoid overlap
    val minSpacing = sampleWidth + 8f
    var lastDrawnX = Float.NEGATIVE_INFINITY

    formattedLabels.forEachIndexed { index, label ->
        val x = xPositions[index]

        // Always draw the first and last label; skip others that would overlap
        val isFirst = index == 0
        val isLast = index == formattedLabels.lastIndex
        if (!isFirst && !isLast && x - lastDrawnX < minSpacing) return@forEachIndexed

        val result = textMeasurer.measure(label, theme.axisLabelStyle)
        val textX = x - result.size.width / 2f
        val clampedX = textX.coerceIn(0f, (size.width - result.size.width).coerceAtLeast(0f))
        drawText(result, topLeft = Offset(clampedX, baselineY))
        lastDrawnX = x
    }
}
