package dev.seenu.prism.ui.charts.contract

/**
 * Flow direction of legend items, independent of [ChartTheme.legendPosition].
 *
 * - [Horizontal]: items in a row that scrolls horizontally when they overflow.
 * - [Vertical]: items in a column that scrolls vertically when they overflow.
 */
enum class LegendOrientation { Horizontal, Vertical }
