package dev.seenu.prism.ui.charts.common

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import dev.seenu.prism.ui.charts.contract.ChartTheme
import dev.seenu.prism.ui.charts.contract.LegendPosition

/**
 * Associates a series name with its display color for legend rendering.
 *
 * @property label The text label for the series.
 * @property color The fill color of the legend swatch.
 */
internal data class LegendEntry(val label: String, val color: Color)

/**
 * Draws a legend for the chart, positioned according to [ChartTheme.legendPosition].
 *
 * - [LegendPosition.Top] / [LegendPosition.Bottom]: items are laid out in a wrapping
 *   horizontal row above or below the plot area respectively.
 * - [LegendPosition.Left] / [LegendPosition.Right]: items are stacked vertically in a
 *   fixed-width band ([ChartTheme.legendWidth]) to the left or right of the plot area.
 *
 * @param entries      Legend items to display. Build one per data series or slice.
 * @param bounds       The inner plot area used to anchor each legend position.
 * @param theme        The chart theme supplying legend style properties.
 * @param textMeasurer Text measurer from `rememberTextMeasurer()`.
 */
internal fun DrawScope.drawLegend(
    entries: List<LegendEntry>,
    bounds: ChartBounds,
    theme: ChartTheme,
    textMeasurer: TextMeasurer
) {
    if (entries.isEmpty()) return
    when (theme.legendPosition) {
        LegendPosition.Bottom -> drawLegendHorizontal(entries, theme, textMeasurer,
            startX = bounds.left, rightLimit = bounds.right,
            topY = bounds.bottom + theme.axisLabelGap.toPx() * 4)
        LegendPosition.Top -> drawLegendHorizontal(entries, theme, textMeasurer,
            startX = bounds.left, rightLimit = bounds.right,
            topY = theme.chartPadding.toPx())
        LegendPosition.Left -> drawLegendVertical(entries, theme, textMeasurer,
            startX = theme.chartPadding.toPx(), startY = bounds.top)
        LegendPosition.Right -> drawLegendVertical(entries, theme, textMeasurer,
            startX = bounds.right + theme.axisLabelGap.toPx() * 2, startY = bounds.top)
    }
}

private fun DrawScope.drawLegendHorizontal(
    entries: List<LegendEntry>,
    theme: ChartTheme,
    textMeasurer: TextMeasurer,
    startX: Float,
    rightLimit: Float,
    topY: Float
) {
    val swatch = theme.legendSwatchSize.toPx()
    val swatchGap = theme.legendSwatchLabelGap.toPx()
    val itemGap = theme.legendItemSpacing.toPx()
    val rowGap = theme.axisLabelGap.toPx() * 2
    var cursorX = startX
    var cursorY = topY
    entries.forEachIndexed { index, entry ->
        val label = textMeasurer.measure(entry.label, theme.legendLabelStyle)
        val itemWidth = swatch + swatchGap + label.size.width
        if (index > 0 && cursorX + itemWidth > rightLimit) {
            cursorX = startX
            cursorY += swatch + rowGap
        }
        val swatchTop = cursorY + (label.size.height - swatch) / 2f
        drawRect(color = entry.color, topLeft = Offset(cursorX, swatchTop), size = Size(swatch, swatch))
        drawText(label, topLeft = Offset(cursorX + swatch + swatchGap, cursorY))
        cursorX += itemWidth + itemGap
    }
}

private fun DrawScope.drawLegendVertical(
    entries: List<LegendEntry>,
    theme: ChartTheme,
    textMeasurer: TextMeasurer,
    startX: Float,
    startY: Float
) {
    val swatch = theme.legendSwatchSize.toPx()
    val swatchGap = theme.legendSwatchLabelGap.toPx()
    val rowGap = theme.axisLabelGap.toPx() * 2
    var cursorY = startY
    entries.forEach { entry ->
        val label = textMeasurer.measure(entry.label, theme.legendLabelStyle)
        val rowHeight = maxOf(swatch, label.size.height.toFloat())
        val swatchTop = cursorY + (rowHeight - swatch) / 2f
        drawRect(color = entry.color, topLeft = Offset(startX, swatchTop), size = Size(swatch, swatch))
        drawText(label, topLeft = Offset(startX + swatch + swatchGap, cursorY + (rowHeight - label.size.height) / 2f))
        cursorY += rowHeight + rowGap
    }
}
