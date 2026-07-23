package dev.seenu.prism.ui.charts.legend

import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.ui.charts.common.LegendEntry
import dev.seenu.prism.ui.charts.contract.ChartTheme

/**
 * Derives legend entries from [data] for the multi-series and per-category/per-slice cases.
 *
 * - Multi-series ([ChartData.series] non-empty): one entry per series, colored by palette index,
 *   `enabled = name !in hiddenSeries`.
 * - Single-series ([ChartData.dataPoints] only): one entry per data point (category for bars,
 *   slice for pie), colored by index, `enabled = label !in hiddenSeries`.
 *
 * The line chart's single-series "one entry = dataset label" case is NOT produced here; the line
 * chart supplies that single entry itself. Returns empty when there is no data.
 */
internal fun legendEntriesFor(
    data: ChartData,
    theme: ChartTheme,
    hiddenSeries: Set<String>,
): List<LegendEntry> {
    val colors = theme.colors
    return if (data.series.isNotEmpty()) {
        data.series.mapIndexed { i, s ->
            LegendEntry(s.name, colors[i % colors.size], enabled = s.name !in hiddenSeries)
        }
    } else {
        data.dataPoints.mapIndexed { i, p ->
            LegendEntry(p.label, colors[i % colors.size], enabled = p.label !in hiddenSeries)
        }
    }
}
