package dev.seenu.prism.ui.charts.common

import androidx.compose.ui.graphics.Color
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.DataPoint

/**
 * A single renderable series after normalizing [ChartData].
 *
 * @property name       Series name (used in legends). For single-series data this is the dataset label.
 * @property color      Color assigned by cycling the theme palette.
 * @property dataPoints The points belonging to this series.
 * @property hidden     `true` when the series name is in the caller's hidden set; the series is
 *                      retained (so the legend can show it dimmed) but should not be drawn.
 */
internal data class RenderSeries(
    val name: String,
    val color: Color,
    val dataPoints: List<DataPoint>,
    val hidden: Boolean,
)

/**
 * Normalizes [data] into a list of [RenderSeries], assigning a palette color to each.
 *
 * - When [ChartData.series] is non-empty, produces one [RenderSeries] per series, with
 *   `color = colors[index % colors.size]`.
 * - Otherwise falls back to a single series built from [ChartData.dataPoints], named
 *   [ChartData.label] and colored `colors[0]`.
 *
 * A series whose name is in [hiddenSeries] is flagged `hidden = true` but kept in the list.
 *
 * @param data        The chart data to normalize.
 * @param colors      The theme color palette (must be non-empty).
 * @param hiddenSeries Names of series the caller has hidden.
 * @return One [RenderSeries] per series (or a single fallback series), in source order.
 */
internal fun resolveRenderSeries(
    data: ChartData,
    colors: List<Color>,
    hiddenSeries: Set<String>,
): List<RenderSeries> {
    require(colors.isNotEmpty()) { "colors must not be empty" }
    return if (data.series.isNotEmpty()) {
        data.series.mapIndexed { index, s ->
            RenderSeries(
                name = s.name,
                color = colors[index % colors.size],
                dataPoints = s.dataPoints,
                hidden = s.name in hiddenSeries,
            )
        }
    } else {
        listOf(
            RenderSeries(
                name = data.label,
                color = colors[0],
                dataPoints = data.dataPoints,
                hidden = data.label in hiddenSeries,
            )
        )
    }
}
