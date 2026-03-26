package dev.seenu.prism.ui.charts.bar

/**
 * Compile-time constants for [PrismBarChart] behaviour.
 */
internal object BarChartDefaults {
    /**
     * Fraction of the plot-area width allocated to inter-bar spacing.
     * The remaining `1 - SPACING_FRACTION` is split evenly between bars.
     */
    const val SPACING_FRACTION = 0.25f

    /**
     * Fixed inter-bar spacing in dp used when [ChartTheme.minBarWidth] > 0.
     * Applied uniformly between and around each bar.
     */
    const val DEFAULT_BAR_SPACING_DP = 12
}
