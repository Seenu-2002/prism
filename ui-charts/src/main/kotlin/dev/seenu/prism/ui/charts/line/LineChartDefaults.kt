package dev.seenu.prism.ui.charts.line

/**
 * Compile-time constants for [PrismLineChart] behaviour.
 *
 * Centralised here so that changes to interaction tolerances, default point counts,
 * etc. are made in one place and referenced symbolically throughout the renderer.
 */
internal object LineChartDefaults {
    /** Maximum pixel distance from a data point that still registers as a tap hit. */
    const val POINT_HIT_TOLERANCE_PX = 40f
}
