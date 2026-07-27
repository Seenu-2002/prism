package dev.seenu.prism.ui.charts.common

import androidx.compose.ui.unit.Density
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextMeasurer
import dev.seenu.prism.ui.charts.contract.ChartTheme

/**
 * Computes the inner [ChartBounds] for a Cartesian chart (line or bar) by measuring
 * the space required for Y-axis labels, X-axis labels, and padding.
 *
 * This overload is usable outside a [DrawScope] — e.g. during the composition or layout
 * phase — by supplying a [Density] explicitly.
 *
 * @param canvasSize   The full canvas [Size] available to the chart.
 * @param density      The [Density] used to convert Dp to pixels.
 * @param theme        The chart theme governing label styles and padding.
 * @param textMeasurer The [TextMeasurer] from `rememberTextMeasurer()`.
 * @param niceScale    The NiceScale containing all Y-axis ticks and the nice maximum value.
 * @param hasLabels    Whether there are X-axis labels (i.e., data is non-empty).
 * @return             [ChartBounds] with pixel-exact insets applied.
 */
internal fun computeCartesianChartBounds(
    canvasSize: Size,
    density: Density,
    theme: ChartTheme,
    textMeasurer: TextMeasurer,
    niceScale: NiceScale,
    hasLabels: Boolean = true
): ChartBounds = with(density) {
    val paddingPx = theme.chartPadding.toPx()
    val labelGapPx = theme.axisLabelGap.toPx()

    val yLabelInset = if (theme.showYAxisLabels) {
        val widestLabelWidth = niceScale.ticks.maxOf { tick ->
            textMeasurer.measure(formatAxisValue(tick), theme.axisLabelStyle).size.width
        }
        widestLabelWidth.toFloat() + labelGapPx
    } else 0f

    val xLabelInset = if (theme.showXAxisLabels && hasLabels) {
        val measured = textMeasurer.measure("Wg", theme.axisLabelStyle)
        measured.size.height.toFloat() + labelGapPx
    } else 0f

    ChartBounds(
        left = paddingPx + yLabelInset,
        top = paddingPx + theme.pointSize.toPx(),
        right = canvasSize.width - paddingPx,
        bottom = canvasSize.height - paddingPx - xLabelInset
    )
}

/**
 * Computes the inner [ChartBounds] for a Cartesian chart (line or bar) by measuring
 * the space required for Y-axis labels, X-axis labels, and padding.
 *
 * Call this at the top of a [DrawScope] (inside `Canvas { }`) after obtaining a
 * [TextMeasurer] from `rememberTextMeasurer()` at the composable level.
 *
 * @param canvasSize   The full canvas [Size] available to the chart.
 * @param theme        The chart theme governing label styles and padding.
 * @param textMeasurer The [TextMeasurer] from `rememberTextMeasurer()`.
 * @param niceScale    The NiceScale containing all Y-axis ticks and the nice maximum value.
 * @param hasLabels    Whether there are X-axis labels (i.e., data is non-empty).
 * @return             [ChartBounds] with pixel-exact insets applied.
 */
internal fun DrawScope.computeCartesianChartBounds(
    canvasSize: Size,
    theme: ChartTheme,
    textMeasurer: TextMeasurer,
    niceScale: NiceScale,
    hasLabels: Boolean = true
): ChartBounds = computeCartesianChartBounds(canvasSize, this, theme, textMeasurer, niceScale, hasLabels)
