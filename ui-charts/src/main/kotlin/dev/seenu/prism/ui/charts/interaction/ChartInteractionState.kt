package dev.seenu.prism.ui.charts.interaction

import dev.seenu.prism.core.model.DataPoint

/**
 * Represents the current interaction state of a chart.
 *
 * Used to communicate selection/highlight state between chart composables
 * and their parent containers (e.g., for drilldown detail panels).
 */
data class ChartInteractionState(
    /** The currently selected data point, if any. */
    val selectedPoint: DataPoint? = null,
    /** Whether the chart is in a highlighted/focused state. */
    val isHighlighted: Boolean = false
)
