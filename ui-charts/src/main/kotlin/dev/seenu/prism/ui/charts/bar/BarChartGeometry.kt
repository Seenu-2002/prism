package dev.seenu.prism.ui.charts.bar

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.ui.charts.common.computeCartesianChartBounds
import dev.seenu.prism.ui.charts.contract.ChartTheme

/**
 * Single source of truth for bar-rect geometry in [PrismBarChart].
 *
 * Computes the **non-animated** (full-height) [Rect] for each bar and pairs it with its
 * [DataPoint]. Both the hit-test path (via `onSizeChanged`) and the renderer use this
 * function so the two can never diverge.
 *
 * The function applies the same `boundsTheme` override that the renderer uses:
 * when [skipYAxis] is `true`, `showYAxisLabels` is suppressed so that `bounds.left`
 * excludes the Y-axis label inset — matching the scrollable-canvas draw path exactly.
 *
 * @param canvasSize  The full canvas size in pixels.
 * @param density     The [Density] used to convert Dp to pixels.
 * @param theme       The chart theme (may include [ChartTheme.minBarWidth]).
 * @param textMeasurer The text measurer used to compute chart bounds.
 * @param points      The ordered list of [DataPoint]s to position.
 * @param skipYAxis   `true` when the Y-axis is rendered in a separate pinned panel;
 *                    `false` for the standard single-canvas layout. Must mirror the
 *                    value passed to `BarChartRenderer.draw` for the same canvas.
 * @return            A list of `(Rect, DataPoint)` pairs in the same order as [points].
 *                    Returns an empty list when [canvasSize] has zero area or [points]
 *                    is empty.
 */
internal fun computeBarRects(
    canvasSize: Size,
    density: Density,
    theme: ChartTheme,
    textMeasurer: TextMeasurer,
    points: List<DataPoint>,
    skipYAxis: Boolean
): List<Pair<Rect, DataPoint>> {
    if (canvasSize.width <= 0f || canvasSize.height <= 0f || points.isEmpty()) return emptyList()

    val maxValue = points.maxOf { it.value }.let { if (it <= 0.0) 1.0 else it }

    // Mirror the renderer: suppress Y-axis label inset when the Y-axis is pinned separately.
    val boundsTheme: ChartTheme = if (skipYAxis) {
        object : ChartTheme by theme { override val showYAxisLabels: Boolean get() = false }
    } else {
        theme
    }

    val bounds = computeCartesianChartBounds(
        canvasSize = canvasSize,
        density = density,
        theme = boundsTheme,
        textMeasurer = textMeasurer,
        maxValue = maxValue,
        hasLabels = points.isNotEmpty()
    )

    val minBarWidthPx = with(density) { theme.minBarWidth.toPx() }
    val (barWidth, barSpacing) = if (minBarWidthPx > 0f) {
        minBarWidthPx to with(density) { BarChartDefaults.DEFAULT_BAR_SPACING_DP.dp.toPx() }
    } else {
        val total = bounds.width * BarChartDefaults.SPACING_FRACTION
        (bounds.width - total) / points.size to total / (points.size + 1)
    }

    return points.mapIndexed { index, point ->
        val x = bounds.left + barSpacing + index * (barWidth + barSpacing)
        val fullBarHeight = ((point.value / maxValue) * bounds.height).toFloat()
        Rect(
            offset = Offset(x, bounds.bottom - fullBarHeight),
            size = Size(barWidth, fullBarHeight)
        ) to point
    }
}
