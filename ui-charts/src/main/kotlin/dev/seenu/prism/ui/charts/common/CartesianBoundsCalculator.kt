package dev.seenu.prism.ui.charts.common

import androidx.compose.ui.unit.Density
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextMeasurer
import dev.seenu.prism.ui.charts.contract.ChartTheme
import dev.seenu.prism.ui.charts.contract.LegendPosition

/**
 * Computes the inner [ChartBounds] for a Cartesian chart (line or bar) by measuring
 * the space required for Y-axis labels, X-axis labels, optional legend, and padding.
 *
 * This overload is usable outside a [DrawScope] — e.g. during the composition or layout
 * phase — by supplying a [Density] explicitly.
 *
 * @param canvasSize   The full canvas [Size] available to the chart.
 * @param density      The [Density] used to convert Dp to pixels.
 * @param theme        The chart theme governing label styles and padding.
 * @param textMeasurer The [TextMeasurer] from `rememberTextMeasurer()`.
 * @param maxValue     The maximum Y-axis value, used to determine the widest label.
 * @param hasLabels    Whether there are X-axis labels (i.e., data is non-empty).
 * @return             [ChartBounds] with pixel-exact insets applied.
 */
internal fun computeCartesianChartBounds(
    canvasSize: Size,
    density: Density,
    theme: ChartTheme,
    textMeasurer: TextMeasurer,
    maxValue: Double,
    hasLabels: Boolean = true
): ChartBounds = with(density) {
    val paddingPx = theme.chartPadding.toPx()
    val labelGapPx = theme.axisLabelGap.toPx()
    val pos = theme.legendPosition

    // Legend reserve: vertical thickness for Top/Bottom, fixed width band for Left/Right.
    val legendThicknessPx = if (theme.showLegend) theme.legendSwatchSize.toPx() + labelGapPx * 3 else 0f
    val legendWidthPx = if (theme.showLegend) theme.legendWidth.toPx() else 0f
    val legendTop = if (theme.showLegend && pos == LegendPosition.Top) legendThicknessPx else 0f
    val legendBottom = if (theme.showLegend && pos == LegendPosition.Bottom) legendThicknessPx else 0f
    val legendLeft = if (theme.showLegend && pos == LegendPosition.Left) legendWidthPx else 0f
    val legendRight = if (theme.showLegend && pos == LegendPosition.Right) legendWidthPx else 0f

    val yLabelInset = if (theme.showYAxisLabels) {
        val measured = textMeasurer.measure(formatAxisValue(maxValue), theme.axisLabelStyle)
        measured.size.width.toFloat() + labelGapPx
    } else 0f

    val xLabelInset = if (theme.showXAxisLabels && hasLabels) {
        val measured = textMeasurer.measure("Wg", theme.axisLabelStyle)
        measured.size.height.toFloat() + labelGapPx
    } else 0f

    ChartBounds(
        left = paddingPx + yLabelInset + legendLeft,
        top = paddingPx + theme.pointSize.toPx() + legendTop,
        right = canvasSize.width - paddingPx - legendRight,
        bottom = canvasSize.height - paddingPx - xLabelInset - legendBottom
    )
}

/**
 * Computes the inner [ChartBounds] for a Cartesian chart (line or bar) by measuring
 * the space required for Y-axis labels, X-axis labels, optional legend, and padding.
 *
 * Call this at the top of a [DrawScope] (inside `Canvas { }`) after obtaining a
 * [TextMeasurer] from `rememberTextMeasurer()` at the composable level.
 *
 * @param canvasSize   The full canvas [Size] available to the chart.
 * @param theme        The chart theme governing label styles and padding.
 * @param textMeasurer The [TextMeasurer] from `rememberTextMeasurer()`.
 * @param maxValue     The maximum Y-axis value, used to determine the widest label.
 * @param hasLabels    Whether there are X-axis labels (i.e., data is non-empty).
 * @return             [ChartBounds] with pixel-exact insets applied.
 */
internal fun DrawScope.computeCartesianChartBounds(
    canvasSize: Size,
    theme: ChartTheme,
    textMeasurer: TextMeasurer,
    maxValue: Double,
    hasLabels: Boolean = true
): ChartBounds = computeCartesianChartBounds(canvasSize, this, theme, textMeasurer, maxValue, hasLabels)
