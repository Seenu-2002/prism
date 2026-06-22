package dev.seenu.prism.ui.charts.bar

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.ui.charts.common.RenderSeries
import dev.seenu.prism.ui.charts.common.computeCartesianChartBounds
import dev.seenu.prism.ui.charts.contract.BarGrouping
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

/**
 * A single rendered bar rect (sub-bar in Grouped mode, segment in Stacked mode).
 *
 * @property rect       Non-animated (full) rect, baseline-anchored for grouped / stacked from below.
 * @property point      The data point this rect represents.
 * @property color      Fill color (per series in multi-series, per category in single-series).
 * @property roundedTop Whether the top corners should be rounded (always in Grouped;
 *                      only the topmost segment in Stacked).
 */
internal data class BarSlot(
    val rect: Rect,
    val point: DataPoint,
    val color: Color,
    val roundedTop: Boolean,
)

/**
 * Single source of truth for multi-series bar geometry. Returns one [BarSlot] per drawn rect.
 *
 * Categories come from the longest series. Slot width/spacing reuse [BarChartDefaults]
 * (proportional when `theme.minBarWidth == 0.dp`, else fixed slot width). In [BarGrouping.Grouped]
 * each category slot is split into one sub-bar per series; in [BarGrouping.Stacked] each category
 * is a single column of stacked segments.
 *
 * Coloring: [multiSeries] `true` → each series uses its own [RenderSeries.color]; `false`
 * (single-series legacy) → bars colored per category via `theme.colors[categoryIndex % size]`.
 *
 * @param series      Visible series (already filtered for hidden/empty).
 * @param multiSeries Whether the source data carried `ChartData.series` (drives coloring rule).
 * @param skipYAxis   Mirrors the renderer's bounds suppression for the pinned-Y-axis layout.
 * @return One [BarSlot] per rect, or empty when canvas/series are empty.
 */
internal fun computeBarLayout(
    canvasSize: Size,
    density: Density,
    theme: ChartTheme,
    textMeasurer: TextMeasurer,
    series: List<RenderSeries>,
    multiSeries: Boolean,
    skipYAxis: Boolean,
): List<BarSlot> {
    if (canvasSize.width <= 0f || canvasSize.height <= 0f) return emptyList()
    val visible = series.filter { it.dataPoints.isNotEmpty() }
    if (visible.isEmpty()) return emptyList()

    val grouping = theme.barGrouping
    val categoryCount = visible.maxOf { it.dataPoints.size }

    // maxValue: grouped → max single value; stacked → max per-category sum.
    val maxValue = when (grouping) {
        BarGrouping.Grouped -> visible.flatMap { it.dataPoints.map { p -> p.value } }.maxOrNull() ?: 1.0
        BarGrouping.Stacked -> (0 until categoryCount).maxOf { i ->
            visible.sumOf { s -> s.dataPoints.getOrNull(i)?.value ?: 0.0 }
        }
    }.let { if (it <= 0.0) 1.0 else it }

    val boundsTheme: ChartTheme = if (skipYAxis) {
        object : ChartTheme by theme { override val showYAxisLabels: Boolean get() = false }
    } else theme

    val bounds = computeCartesianChartBounds(
        canvasSize = canvasSize,
        density = density,
        theme = boundsTheme,
        textMeasurer = textMeasurer,
        maxValue = maxValue,
        hasLabels = true,
    )

    // Slot (category) width + spacing — same formulas as before but per CATEGORY.
    val minBarWidthPx = with(density) { theme.minBarWidth.toPx() }
    val (slotWidth, slotSpacing) = if (minBarWidthPx > 0f) {
        minBarWidthPx to with(density) { BarChartDefaults.DEFAULT_BAR_SPACING_DP.dp.toPx() }
    } else {
        val total = bounds.width * BarChartDefaults.SPACING_FRACTION
        (bounds.width - total) / categoryCount to total / (categoryCount + 1)
    }

    fun heightFor(value: Double): Float = ((value / maxValue) * bounds.height).toFloat()
    fun slotLeft(category: Int): Float = bounds.left + slotSpacing + category * (slotWidth + slotSpacing)

    val slots = mutableListOf<BarSlot>()

    for (category in 0 until categoryCount) {
        val x0 = slotLeft(category)
        when (grouping) {
            BarGrouping.Grouped -> {
                val n = visible.size
                val subW = slotWidth / n
                visible.forEachIndexed { j, s ->
                    val point = s.dataPoints.getOrNull(category) ?: return@forEachIndexed
                    val h = heightFor(point.value)
                    val left = x0 + j * subW
                    val color = if (multiSeries) s.color else theme.colors[category % theme.colors.size]
                    slots += BarSlot(
                        rect = Rect(Offset(left, bounds.bottom - h), Size(subW, h)),
                        point = point,
                        color = color,
                        roundedTop = true,
                    )
                }
            }
            BarGrouping.Stacked -> {
                var top = bounds.bottom
                // Determine the topmost (last non-zero) series index for rounding.
                val lastIdx = visible.indices.lastOrNull { visible[it].dataPoints.getOrNull(category)?.value ?: 0.0 > 0.0 }
                visible.forEachIndexed { j, s ->
                    val point = s.dataPoints.getOrNull(category) ?: return@forEachIndexed
                    val h = heightFor(point.value)
                    if (h <= 0f) return@forEachIndexed
                    val segTop = top - h
                    val color = if (multiSeries) s.color else theme.colors[category % theme.colors.size]
                    slots += BarSlot(
                        rect = Rect(Offset(x0, segTop), Size(slotWidth, h)),
                        point = point,
                        color = color,
                        roundedTop = (j == lastIdx),
                    )
                    top = segTop
                }
            }
        }
    }
    return slots
}
