package dev.seenu.prism.ui.charts.common

/**
 * The inner plot rectangle after all axis label insets have been applied.
 *
 * All values are canvas pixels. Data points, grid lines, and axis lines are drawn
 * within these bounds; label text is drawn outside (to the left for Y-axis,
 * below for X-axis, above for title).
 *
 * Created by [computeCartesianChartBounds] for line and bar charts.
 * Pie charts compute their own center/radius from canvas size directly.
 *
 * @property left   Left edge — right of Y-axis tick labels.
 * @property top    Top edge — provides margin for point overflow.
 * @property right  Right edge — provides right-side padding.
 * @property bottom Bottom edge — above X-axis tick labels.
 */
internal data class ChartBounds(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    /** Width of the plot area in pixels. */
    val width: Float get() = right - left

    /** Height of the plot area in pixels. */
    val height: Float get() = bottom - top

    /** Horizontal center of the plot area. */
    val centerX: Float get() = left + width / 2f

    /** Vertical center of the plot area. */
    val centerY: Float get() = top + height / 2f
}
