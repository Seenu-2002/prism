package dev.seenu.prism.ui.charts.common

import androidx.compose.ui.graphics.Color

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
