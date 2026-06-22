package dev.seenu.prism.ui.charts.common

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.Density
import dev.seenu.prism.ui.charts.contract.ChartTheme
import dev.seenu.prism.ui.charts.contract.LegendPosition

/**
 * A legend item: a series/category/slice [label], its [color], and whether it is [enabled]
 * (disabled entries render dimmed). Consumed by `PrismChartLegend` and `legendEntriesFor`.
 *
 * @property label   The text label for the series, category, or slice.
 * @property color   The fill color of the legend swatch.
 * @property enabled Whether this entry is currently active. Disabled entries are dimmed
 *                   by [ChartTheme.legendDisabledAlpha] to indicate a hidden series.
 */
data class LegendEntry(val label: String, val color: Color, val enabled: Boolean = true)

/**
 * Returns the swatch+label bounding box for each entry, positioned according to
 * [ChartTheme.legendPosition].
 *
 * This is the single source of legend item geometry consumed by both [drawLegend] and any
 * hit-testing / interaction layer that needs to know where each item is rendered.
 *
 * - [LegendPosition.Top] / [LegendPosition.Bottom]: items are laid out in a wrapping
 *   horizontal row above or below the plot area respectively.
 * - [LegendPosition.Left] / [LegendPosition.Right]: items are stacked vertically in a
 *   band to the left or right of the plot area.
 *
 * @param entries      Legend items to lay out.
 * @param bounds       The inner plot area used to anchor each legend position.
 * @param theme        The chart theme supplying legend style and dimension properties.
 * @param textMeasurer Text measurer used to measure each label's pixel size.
 * @param density      Dp→px conversion environment.
 * @return             List of (itemRect, entry) pairs in the same order as [entries].
 */
internal fun computeLegendItemRects(
    entries: List<LegendEntry>,
    bounds: ChartBounds,
    theme: ChartTheme,
    textMeasurer: TextMeasurer,
    density: Density,
): List<Pair<Rect, LegendEntry>> = with(density) {
    if (entries.isEmpty()) return emptyList()
    val swatch = theme.legendSwatchSize.toPx()
    val swatchGap = theme.legendSwatchLabelGap.toPx()
    val itemGap = theme.legendItemSpacing.toPx()
    val rowGap = theme.axisLabelGap.toPx() * 2
    val out = mutableListOf<Pair<Rect, LegendEntry>>()

    when (theme.legendPosition) {
        LegendPosition.Bottom, LegendPosition.Top -> {
            val startX = bounds.left
            val rightLimit = bounds.right
            val topY = if (theme.legendPosition == LegendPosition.Bottom)
                bounds.bottom + rowGap * 2 else theme.chartPadding.toPx()
            var cursorX = startX
            var cursorY = topY
            entries.forEachIndexed { index, entry ->
                val label = textMeasurer.measure(entry.label, theme.legendLabelStyle)
                val itemW = swatch + swatchGap + label.size.width
                val rowH = maxOf(swatch, label.size.height.toFloat())
                if (index > 0 && cursorX + itemW > rightLimit) {
                    cursorX = startX
                    // Wrap by actual row height (swatch or taller label), not just swatch, so tall labels don't overlap.
                    cursorY += rowH + rowGap
                }
                out += Rect(Offset(cursorX, cursorY), Size(itemW, rowH)) to entry
                cursorX += itemW + itemGap
            }
        }
        LegendPosition.Left, LegendPosition.Right -> {
            val startX = if (theme.legendPosition == LegendPosition.Left)
                theme.chartPadding.toPx() else bounds.right + rowGap
            var cursorY = bounds.top
            entries.forEach { entry ->
                val label = textMeasurer.measure(entry.label, theme.legendLabelStyle)
                val itemW = swatch + swatchGap + label.size.width
                val rowH = maxOf(swatch, label.size.height.toFloat())
                out += Rect(Offset(startX, cursorY), Size(itemW, rowH)) to entry
                cursorY += rowH + rowGap
            }
        }
    }
    return out
}

/**
 * Draws the legend by laying items out via [computeLegendItemRects] and painting each
 * swatch + label. Disabled entries (e.g. hidden series) render at [ChartTheme.legendDisabledAlpha].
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
    textMeasurer: TextMeasurer,
) {
    val items = computeLegendItemRects(entries, bounds, theme, textMeasurer, this)
    if (items.isEmpty()) return
    val swatch = theme.legendSwatchSize.toPx()
    val swatchGap = theme.legendSwatchLabelGap.toPx()
    items.forEach { (rect, entry) ->
        val alpha = if (entry.enabled) 1f else theme.legendDisabledAlpha
        // Re-measure with dimmed color when disabled so label text respects alpha.
        // DrawScope.drawText(TextLayoutResult, alpha=) is available in Compose BOM 2024.12.01
        // but we use the color-copy approach for robustness across all overload sets.
        val labelStyle = if (entry.enabled) theme.legendLabelStyle
            else theme.legendLabelStyle.copy(color = theme.legendLabelStyle.color.copy(alpha = alpha))
        val label = textMeasurer.measure(entry.label, labelStyle)
        val swatchTop = rect.top + (rect.height - swatch) / 2f
        drawRect(
            color = entry.color.copy(alpha = entry.color.alpha * alpha),
            topLeft = Offset(rect.left, swatchTop),
            size = Size(swatch, swatch)
        )
        val labelTop = rect.top + (rect.height - label.size.height) / 2f
        drawText(label, topLeft = Offset(rect.left + swatch + swatchGap, labelTop))
    }
}
