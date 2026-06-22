package dev.seenu.prism.ui.charts.line

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.ui.charts.common.ChartBounds
import dev.seenu.prism.ui.charts.common.LegendEntry
import dev.seenu.prism.ui.charts.common.computeCartesianChartBounds
import dev.seenu.prism.ui.charts.common.resolveRenderSeries
import dev.seenu.prism.ui.charts.common.drawAxes
import dev.seenu.prism.ui.charts.common.drawHorizontalGrid
import dev.seenu.prism.ui.charts.common.drawLegend
import dev.seenu.prism.ui.charts.common.drawSelectionTooltip
import dev.seenu.prism.ui.charts.common.drawXAxisLabels
import dev.seenu.prism.ui.charts.common.drawYAxisLabels
import dev.seenu.prism.ui.charts.common.formatAxisValue
import dev.seenu.prism.ui.charts.contract.ChartTheme

/**
 * Internal drawing logic for [PrismLineChart].
 *
 * Encapsulates all [DrawScope] operations so the public composable stays lean.
 * The [pointPositions] list is populated during [draw] and shared back to the
 * composable for gesture hit-testing.
 *
 * Drawing order:
 * 1. Background rect
 * 2. Horizontal grid lines
 * 2b. Scrub crosshair (optional, when [scrubAnchorX] is non-null and [ChartTheme.showScrubCrosshair])
 * 3. Axis lines (X-axis only when [draw] `skipYAxis = true`)
 * 4. Y-axis labels (skipped when `skipYAxis = true`)
 * 5. X-axis labels
 * 6. Area fill (optional)
 * 7. Line path (straight or smooth Catmull-Rom via [ChartTheme.smoothCurve])
 * 8. Data-point circles
 * 9. Selection highlight ring
 * 10. Tooltip (optional, when [ChartTheme.showSelectionTooltip])
 * 11. Legend (optional)
 */
internal object LineChartRenderer {

    /**
     * Renders the full line chart onto the receiving [DrawScope].
     *
     * @param data              The [ChartData] containing [DataPoint]s to render.
     * @param theme             The chart theme.
     * @param textMeasurer      Text measurer from `rememberTextMeasurer()`.
     * @param animationProgress Progress in `[0f, 1f]` from [rememberChartAnimationProgress].
     * @param selectedDataPoint The currently selected [DataPoint], or `null`.
     * @param pointPositions    Mutable list populated with `(canvasOffset, DataPoint)` pairs
     *                          for hit-testing. Cleared before each draw.
     * @param hiddenSeries      Set of series names to exclude from the plotted data. Hidden series
     *                          still appear in the legend, dimmed at [ChartTheme.legendDisabledAlpha].
     * @param skipYAxis         When `true`, skips the Y-axis line and labels (used when the
     *                          Y-axis is rendered in a separate pinned panel canvas).
     */
    fun DrawScope.draw(
        data: ChartData,
        theme: ChartTheme,
        textMeasurer: TextMeasurer,
        animationProgress: Float,
        selectedDataPoint: DataPoint?,
        pointPositions: MutableList<Pair<Offset, DataPoint>>,
        hiddenSeries: Set<String> = emptySet(),
        scrubAnchorX: Float? = null,
        skipYAxis: Boolean = false
    ) {
        pointPositions.clear()

        // Resolve all series (including hidden ones for the legend); filter visible for drawing.
        val resolved = resolveRenderSeries(data, theme.colors, hiddenSeries)
        val visibleSeries = resolved.filter { !it.hidden && it.dataPoints.isNotEmpty() }

        // All series hidden (but data exists) — draw chrome + legend so the user can re-enable.
        // This is distinct from genuinely empty data, which the composable routes to EmptyChart.
        if (visibleSeries.isEmpty()) {
            val fallbackMaxValue = 1.0
            val boundsThemeAllHidden = if (skipYAxis) {
                object : ChartTheme by theme { override val showYAxisLabels: Boolean get() = false }
            } else theme
            val bounds = computeCartesianChartBounds(
                canvasSize = size,
                theme = boundsThemeAllHidden,
                textMeasurer = textMeasurer,
                maxValue = fallbackMaxValue,
                hasLabels = true
            )
            drawRect(color = theme.backgroundColor)
            drawHorizontalGrid(bounds, theme, theme.yAxisTickCount)
            if (skipYAxis) {
                drawLine(
                    color = theme.axisColor,
                    start = Offset(bounds.left, bounds.bottom),
                    end = Offset(bounds.right, bounds.bottom),
                    strokeWidth = theme.strokeWidth.toPx()
                )
            } else {
                drawAxes(bounds, theme)
            }
            if (theme.showYAxisLabels && !skipYAxis) {
                drawYAxisLabels(bounds, 0.0, fallbackMaxValue, theme.yAxisTickCount, theme, textMeasurer)
            }
            if (theme.showLegend) {
                val entries = if (data.series.isNotEmpty()) {
                    resolved.map { LegendEntry(it.name, it.color, enabled = !it.hidden) }
                } else {
                    listOf(LegendEntry(data.label, resolved.first().color, enabled = false))
                }
                drawLegend(entries = entries, bounds = bounds, theme = theme, textMeasurer = textMeasurer)
            }
            return
        }

        val allValues = visibleSeries.flatMap { s -> s.dataPoints.map { it.value } }
        val minValue = allValues.min()
        val maxValue = allValues.max().let { if (it == minValue) minValue + 1.0 else it }
        val valueRange = maxValue - minValue

        // Category axis is driven by the longest visible series.
        val labelPoints = visibleSeries.maxByOrNull { it.dataPoints.size }!!.dataPoints
        val categoryCount = labelPoints.size

        // When skipping the Y-axis, suppress the Y-axis label inset so lines fill from paddingPx.
        val boundsTheme = if (skipYAxis) {
            object : ChartTheme by theme { override val showYAxisLabels: Boolean get() = false }
        } else {
            theme
        }
        val bounds = computeCartesianChartBounds(
            canvasSize = size,
            theme = boundsTheme,
            textMeasurer = textMeasurer,
            maxValue = maxValue,
            hasLabels = true
        )

        // 1. Background
        drawRect(color = theme.backgroundColor)

        // 2. Grid
        drawHorizontalGrid(bounds, theme, theme.yAxisTickCount)

        // 2b. Scrub crosshair (behind data elements)
        if (scrubAnchorX != null && theme.showScrubCrosshair) {
            drawLine(
                color = theme.crosshairColor,
                start = Offset(scrubAnchorX, bounds.top),
                end = Offset(scrubAnchorX, bounds.bottom),
                strokeWidth = theme.strokeWidth.toPx()
            )
        }

        // 3. Axes — X-axis only when skipYAxis = true
        if (skipYAxis) {
            drawLine(
                color = theme.axisColor,
                start = Offset(bounds.left, bounds.bottom),
                end = Offset(bounds.right, bounds.bottom),
                strokeWidth = theme.strokeWidth.toPx()
            )
        } else {
            drawAxes(bounds, theme)
        }

        // 4. Y-axis labels (skipped when the panel canvas handles them)
        if (theme.showYAxisLabels && !skipYAxis) {
            drawYAxisLabels(bounds, minValue, maxValue, theme.yAxisTickCount, theme, textMeasurer)
        }

        val stepX = if (categoryCount > 1) bounds.width / (categoryCount - 1) else 0f
        fun xForIndex(i: Int): Float =
            if (categoryCount == 1) bounds.left + bounds.width / 2f else bounds.left + i * stepX
        fun yForValue(value: Double): Float =
            bounds.bottom - ((value - minValue) / valueRange).toFloat() * bounds.height * animationProgress

        // 5. X-axis labels (category labels from the longest series)
        if (theme.showXAxisLabels) {
            drawXAxisLabels(
                bounds = bounds,
                labels = labelPoints.map { it.label },
                xPositions = labelPoints.indices.map { xForIndex(it) },
                theme = theme,
                textMeasurer = textMeasurer
            )
        }

        // 6. Area fill — only for a single visible series (overlapping fills would muddy multi-series).
        if (theme.showAreaFill && visibleSeries.size == 1 && visibleSeries[0].dataPoints.size >= 2) {
            val s = visibleSeries[0]
            val positions = s.dataPoints.mapIndexed { i, p -> Offset(xForIndex(i), yForValue(p.value)) }
            val minDrawY = positions.minOf { it.y }
            val fillPath = buildLinePath(positions, theme.smoothCurve)
            fillPath.lineTo(positions.last().x, bounds.bottom)
            fillPath.lineTo(positions.first().x, bounds.bottom)
            fillPath.close()
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(s.color.copy(alpha = theme.areaFillAlpha), Color.Transparent),
                    startY = minDrawY,
                    endY = bounds.bottom
                )
            )
        }

        // 7-9. Per-series line path, point circles, selection highlight; populate pointPositions.
        val radius = theme.pointSize.toPx() / 2f
        visibleSeries.forEach { s ->
            val positions = s.dataPoints.mapIndexed { i, p -> Offset(xForIndex(i), yForValue(p.value)) }
            val linePath = buildLinePath(positions, theme.smoothCurve)
            drawPath(
                path = linePath,
                color = s.color,
                style = Stroke(width = theme.strokeWidth.toPx(), cap = StrokeCap.Round)
            )
            s.dataPoints.forEachIndexed { i, point ->
                val offset = positions[i]
                pointPositions += offset to point
                val isSelected = point.label == selectedDataPoint?.label
                if (isSelected) {
                    drawCircle(
                        color = theme.highlightColor,
                        radius = radius * 2.2f,
                        center = offset,
                        style = Stroke(width = theme.highlightStrokeWidth.toPx())
                    )
                    drawCircle(color = s.color, radius = radius * 1.4f, center = offset)
                } else {
                    drawCircle(color = s.color, radius = radius, center = offset)
                }
            }
        }

        // 10. Tooltip (topmost). Match by label; use the matched point's offset.
        if (theme.showSelectionTooltip && selectedDataPoint != null) {
            pointPositions.firstOrNull { (_, point) -> point.label == selectedDataPoint.label }
                ?.let { (offset, point) ->
                    drawSelectionTooltip(
                        label = point.label,
                        value = formatAxisValue(point.value),
                        anchorX = offset.x,
                        anchorY = offset.y - radius * 2.5f,
                        theme = theme,
                        textMeasurer = textMeasurer
                    )
                }
        }

        // 11. Legend — build from the FULL resolved list so hidden series appear dimmed.
        if (theme.showLegend) {
            val entries = if (data.series.isNotEmpty()) {
                resolved.map { LegendEntry(it.name, it.color, enabled = !it.hidden) }
            } else {
                listOf(LegendEntry(data.label, resolved.first().color))
            }
            drawLegend(
                entries = entries,
                bounds = bounds,
                theme = theme,
                textMeasurer = textMeasurer
            )
        }
    }

    /**
     * Draws the pinned Y-axis panel (background + vertical axis line + Y-axis labels).
     *
     * Called by [PrismLineChart] for the fixed left canvas in the scrollable layout.
     * Axis top/bottom positions mirror [computeCartesianChartBounds] so that labels
     * align with the scrollable chart canvas.
     *
     * @param minValue     Minimum Y-axis value derived from [ChartData].
     * @param maxValue     Maximum Y-axis value derived from [ChartData].
     * @param theme        The chart theme.
     * @param textMeasurer Text measurer from `rememberTextMeasurer()`.
     */
    fun DrawScope.drawYAxisPanel(
        minValue: Double,
        maxValue: Double,
        theme: ChartTheme,
        textMeasurer: TextMeasurer
    ) {
        drawRect(color = theme.backgroundColor)

        // Mirror computeCartesianChartBounds insets for vertical alignment
        val topInset = theme.chartPadding.toPx() + theme.pointSize.toPx()
        val xLabelHeight = textMeasurer.measure("Wg", theme.axisLabelStyle).size.height.toFloat()
        val legendH = if (theme.showLegend) {
            theme.legendSwatchSize.toPx() + theme.axisLabelGap.toPx() * 3
        } else 0f
        val bottomInset = theme.chartPadding.toPx() + xLabelHeight + theme.axisLabelGap.toPx() + legendH
        val axisTop = topInset
        val axisBottom = size.height - bottomInset

        // Vertical axis line at the right edge of the panel
        drawLine(
            color = theme.axisColor,
            start = Offset(size.width, axisTop),
            end = Offset(size.width, axisBottom),
            strokeWidth = theme.strokeWidth.toPx()
        )

        if (theme.showYAxisLabels) {
            val panelBounds = ChartBounds(
                left = size.width,
                top = axisTop,
                right = size.width,
                bottom = axisBottom
            )
            drawYAxisLabels(panelBounds, minValue, maxValue, theme.yAxisTickCount, theme, textMeasurer)
        }
    }

    /**
     * Builds a [Path] through [positions] using either straight `lineTo` segments
     * or smooth Catmull-Rom → cubic Bezier curves.
     *
     * The path starts at `positions[0]` via `moveTo`.
     *
     * @param positions List of canvas coordinates, one per data point.
     * @param smooth    When `true`, applies Catmull-Rom spline interpolation for
     *                  smooth curves; when `false`, uses straight line segments.
     */
    private fun buildLinePath(positions: List<Offset>, smooth: Boolean): Path {
        val path = Path()
        if (positions.isEmpty()) return path
        path.moveTo(positions[0].x, positions[0].y)
        if (!smooth || positions.size < 2) {
            positions.drop(1).forEach { path.lineTo(it.x, it.y) }
            return path
        }
        for (i in 0 until positions.size - 1) {
            val p0 = if (i == 0) positions[0] else positions[i - 1]
            val p1 = positions[i]
            val p2 = positions[i + 1]
            val p3 = if (i + 2 < positions.size) positions[i + 2] else positions[i + 1]
            path.cubicTo(
                p1.x + (p2.x - p0.x) / 6f, p1.y + (p2.y - p0.y) / 6f,
                p2.x - (p3.x - p1.x) / 6f, p2.y - (p3.y - p1.y) / 6f,
                p2.x, p2.y
            )
        }
        return path
    }
}
