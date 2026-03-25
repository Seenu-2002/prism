package dev.seenu.prism.ui.charts.contract

import dev.seenu.prism.core.model.ChartType

/**
 * Factory contract for resolving chart renderers by [ChartType].
 *
 * Used internally by the `:ui` module to dynamically render the correct
 * chart composable based on a [ChartConfig]'s chart type.
 */
interface ChartRendererFactory {
    /**
     * Returns whether this factory can render the given [chartType].
     */
    fun supports(chartType: ChartType): Boolean
}
