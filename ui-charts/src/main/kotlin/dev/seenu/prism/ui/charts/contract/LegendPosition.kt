package dev.seenu.prism.ui.charts.contract

/**
 * Placement of the chart legend relative to the plot area.
 *
 * [Top] and [Bottom] lay items out in a wrapping horizontal row; [Left] and [Right]
 * stack items vertically within a fixed-width band ([ChartTheme.legendWidth]).
 */
enum class LegendPosition { Top, Bottom, Left, Right }
