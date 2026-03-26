package dev.seenu.prism.ui.charts.common

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import dev.seenu.prism.ui.charts.contract.ChartTheme

/**
 * Associates a series name with its display color for legend rendering.
 *
 * @property label The text label for the series.
 * @property color The fill color of the legend swatch.
 */
internal data class LegendEntry(val label: String, val color: Color)

/**
 * Draws a legend row below the plot area.
 *
 * Items are laid out left-to-right. Each item consists of a filled square swatch
 * followed by the series label. Items that would overflow the canvas width wrap
 * to the next row.
 *
 * @param entries      Legend items to display. Build one per data series or slice.
 * @param bounds       The inner plot area (legend is drawn below [ChartBounds.bottom]).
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

    val swatchSizePx = theme.legendSwatchSize.toPx()
    val swatchLabelGapPx = theme.legendSwatchLabelGap.toPx()
    val itemSpacingPx = theme.legendItemSpacing.toPx()
    val gapPx = theme.axisLabelGap.toPx()

    val legendTopY = bounds.bottom + gapPx * 4
    var cursorX = bounds.left
    var cursorY = legendTopY

    entries.forEachIndexed { index, entry ->
        val labelResult = textMeasurer.measure(entry.label, theme.legendLabelStyle)
        val itemWidth = swatchSizePx + swatchLabelGapPx + labelResult.size.width

        // Wrap to next row if needed
        if (index > 0 && cursorX + itemWidth > bounds.right) {
            cursorX = bounds.left
            cursorY += swatchSizePx + gapPx * 2
        }

        // Color swatch
        val swatchTop = cursorY + (labelResult.size.height - swatchSizePx) / 2f
        drawRect(
            color = entry.color,
            topLeft = Offset(cursorX, swatchTop),
            size = Size(swatchSizePx, swatchSizePx)
        )

        // Label text
        val textX = cursorX + swatchSizePx + swatchLabelGapPx
        drawText(labelResult, topLeft = Offset(textX, cursorY))

        cursorX += itemWidth + itemSpacingPx
    }
}
