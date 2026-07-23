package dev.seenu.prism.core.model

import kotlinx.serialization.Serializable

/**
 * Enumerates the chart types supported by Prism.
 *
 * Each chart type corresponds to a composable in the `:ui-charts` module.
 * When adding a new chart type, register it here first, then implement the
 * composable following the guide in `docs/adding-chart-type.md`.
 */
@Serializable
enum class ChartType {
    /** A line chart connecting data points with straight or curved lines. */
    LINE,
    /** A vertical or horizontal bar chart for categorical comparisons. */
    BAR,
    /** A pie or donut chart for part-to-whole relationships. */
    PIE,
    /** A table chart for rendering raw records in a scalable tabular layout. */
    TABLE
}
