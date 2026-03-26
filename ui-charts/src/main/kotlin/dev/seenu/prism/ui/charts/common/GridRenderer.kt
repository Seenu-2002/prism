package dev.seenu.prism.ui.charts.common

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import dev.seenu.prism.ui.charts.contract.ChartTheme

/**
 * Draws horizontal grid lines evenly spaced across the plot area.
 *
 * Lines run from [ChartBounds.left] to [ChartBounds.right] at each Y-axis tick
 * position. Grid lines are intentionally drawn at 1-pixel stroke width to remain
 * unobtrusive behind chart data.
 *
 * @param bounds    The inner plot area computed by [computeCartesianChartBounds].
 * @param theme     The chart theme supplying [ChartTheme.gridColor].
 * @param tickCount Number of horizontal grid lines to draw. Pass [ChartTheme.yAxisTickCount].
 */
internal fun DrawScope.drawHorizontalGrid(
    bounds: ChartBounds,
    theme: ChartTheme,
    tickCount: Int
) {
    if (!theme.showGridLines) return
    for (i in 0..tickCount) {
        val y = bounds.bottom - (i.toFloat() / tickCount) * bounds.height
        drawLine(
            color = theme.gridColor,
            start = Offset(bounds.left, y),
            end = Offset(bounds.right, y),
            strokeWidth = 1f
        )
    }
}

/**
 * Draws vertical grid lines centered on each bar/column position.
 *
 * Optional for bar charts. Line color and width are the same as horizontal grid lines.
 *
 * @param bounds      The inner plot area.
 * @param columnCount Number of data columns (one line per column center).
 * @param theme       The chart theme supplying [ChartTheme.gridColor].
 */
internal fun DrawScope.drawVerticalGrid(
    bounds: ChartBounds,
    columnCount: Int,
    theme: ChartTheme
) {
    if (!theme.showGridLines || columnCount <= 0) return
    val step = bounds.width / columnCount.toFloat()
    for (i in 0 until columnCount) {
        val x = bounds.left + (i + 0.5f) * step
        drawLine(
            color = theme.gridColor,
            start = Offset(x, bounds.top),
            end = Offset(x, bounds.bottom),
            strokeWidth = 1f
        )
    }
}
