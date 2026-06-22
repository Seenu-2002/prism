package dev.seenu.prism.ui.charts.contract

/**
 * Layout strategy for multi-series bar charts.
 *
 * - [Grouped]: series render side-by-side within each category slot (clustered columns).
 * - [Stacked]: series stack vertically into a single bar per category.
 *
 * Has no effect on single-series data (one bar per category either way).
 */
enum class BarGrouping { Grouped, Stacked }
