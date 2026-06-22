package dev.seenu.prism.ui.charts.common

import androidx.compose.ui.unit.Density
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextMeasurer
import dev.seenu.prism.ui.charts.contract.ChartTheme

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

    // Left inset: measure the widest possible Y-axis label
    val leftInset = if (theme.showYAxisLabels) {
        val widestLabel = formatAxisValue(maxValue)
        val measured = textMeasurer.measure(widestLabel, theme.axisLabelStyle)
        paddingPx + measured.size.width.toFloat() + labelGapPx
    } else {
        paddingPx
    }

    // Bottom inset: measure a sample X-axis label for height
    val legendHeightPx = if (theme.showLegend) {
        theme.legendSwatchSize.toPx() + labelGapPx * 3
    } else 0f

    val bottomInset = if (theme.showXAxisLabels && hasLabels) {
        val measured = textMeasurer.measure("Wg", theme.axisLabelStyle)
        paddingPx + measured.size.height.toFloat() + labelGapPx + legendHeightPx
    } else {
        paddingPx + legendHeightPx
    }

    // Top inset: extra room so top data points aren't clipped
    val topInset = paddingPx + theme.pointSize.toPx()

    ChartBounds(
        left = leftInset,
        top = topInset,
        right = canvasSize.width - paddingPx,
        bottom = canvasSize.height - bottomInset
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
