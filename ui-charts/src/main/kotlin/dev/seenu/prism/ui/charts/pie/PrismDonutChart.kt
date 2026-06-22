package dev.seenu.prism.ui.charts.pie

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.ui.charts.contract.ChartTheme
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme

/**
 * A stateless donut chart composable.
 *
 * Convenience wrapper around [PrismPieChart] with a default [donutFraction] of `0.55f`.
 * All behaviour, interaction, and theming from [PrismPieChart] is inherited — including
 * the interactive legend ([hiddenSeries] + [onLegendItemClick]).
 *
 * Override [theme] to change the hole size:
 * ```kotlin
 * PrismDonutChart(data, theme = DefaultPrismChartTheme(donutFraction = 0.4f))
 * ```
 *
 * @param data              The [ChartData] to render. [DataPoint.value] fields are proportions.
 * @param modifier          [Modifier] for layout customization.
 * @param theme             The [ChartTheme] controlling all visual properties. Defaults to a
 *                          [DefaultPrismChartTheme] with `donutFraction = 0.55f`.
 * @param selectedDataPoint The currently selected [DataPoint], or `null`.
 * @param onDataPointClick  Callback invoked when the user taps a slice. `null` disables tap detection.
 * @param hiddenSeries      Set of slice labels to exclude from the donut. Hoisted — parent manages state.
 * @param onLegendItemClick Callback fired when the user taps a legend item. `null` disables legend taps.
 *
 * @see PrismPieChart
 */
@Composable
fun PrismDonutChart(
    data: ChartData,
    modifier: Modifier = Modifier,
    theme: ChartTheme = DefaultPrismChartTheme(donutFraction = 0.55f),
    selectedDataPoint: DataPoint? = null,
    onDataPointClick: ((DataPoint) -> Unit)? = null,
    hiddenSeries: Set<String> = emptySet(),
    onLegendItemClick: ((String) -> Unit)? = null
) {
    PrismPieChart(data, modifier, theme, selectedDataPoint, onDataPointClick, hiddenSeries, onLegendItemClick)
}
