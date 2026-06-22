package dev.seenu.prism.ui.charts.bar

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.ui.charts.common.ChartBounds
import dev.seenu.prism.ui.charts.common.LegendEntry
import dev.seenu.prism.ui.charts.common.computeCartesianChartBounds
import dev.seenu.prism.ui.charts.common.drawAxes
import dev.seenu.prism.ui.charts.common.drawHorizontalGrid
import dev.seenu.prism.ui.charts.common.drawLegend
import dev.seenu.prism.ui.charts.common.drawSelectionTooltip
import dev.seenu.prism.ui.charts.common.drawXAxisLabels
import dev.seenu.prism.ui.charts.common.drawYAxisLabels
import dev.seenu.prism.ui.charts.common.formatAxisValue
import dev.seenu.prism.ui.charts.common.resolveRenderSeries
import dev.seenu.prism.ui.charts.contract.BarGrouping
import dev.seenu.prism.ui.charts.contract.ChartTheme

/**
 * Internal drawing logic for [PrismBarChart].
 *
 * Bar-rect geometry is derived from [computeBarLayout] (single source of truth shared with
 * the hit-test path). The renderer maintains its own local slot list for drawing purposes
 * and does **not** mutate the caller's hit-test state.
 *
 * Drawing order:
 * 1. Background
 * 2. Horizontal grid lines
 * 2b. Scrub crosshair (optional, when [scrubAnchorX] is non-null and [ChartTheme.showScrubCrosshair])
 * 3. Bars (animated height) — drawn before axes so the X-axis renders on top
 * 4. Axes — X-axis (and Y-axis unless [skipYAxis] is true)
 * 5. Y-axis labels
 * 6. X-axis labels
 * 7. Selection highlight border
 * 8. Tooltip (optional, when [ChartTheme.showSelectionTooltip])
 * 9. Legend (optional)
 */
internal object BarChartRenderer {

    /**
     * Renders the full bar chart onto the receiving [DrawScope].
     *
     * Bar-rect geometry is computed via [computeBarLayout] — the same function used by
     * `onSizeChanged` for hit-testing — so drawing and hit-testing can never diverge.
     * This function does **not** mutate any external hit-test list; hit-testing is owned
     * exclusively by the layout path ([PrismBarChart]'s `onSizeChanged` callback).
     *
     * @param data              The [ChartData] to render.
     * @param theme             The chart theme.
     * @param textMeasurer      Text measurer from `rememberTextMeasurer()`.
     * @param animationProgress Progress in `[0f, 1f]`.
     * @param selectedDataPoint The currently selected [DataPoint], or `null`.
     * @param hiddenSeries      Set of series names to exclude from the plotted data. Hidden series
     *                          still appear in the legend, dimmed at [ChartTheme.legendDisabledAlpha].
     * @param skipYAxis         When `true`, skips the Y-axis line and labels (used when
     *                          the Y-axis is rendered in a separate pinned panel canvas).
     *                          Must match the value used in [computeBarLayout] for the same
     *                          canvas so that bounds are computed identically.
     */
    fun DrawScope.draw(
        data: ChartData,
        theme: ChartTheme,
        textMeasurer: TextMeasurer,
        animationProgress: Float,
        selectedDataPoint: DataPoint?,
        hiddenSeries: Set<String> = emptySet(),
        scrubAnchorX: Float? = null,
        skipYAxis: Boolean = false
    ) {
        // Resolve all series (including hidden ones for the legend); filter visible for drawing.
        val resolved = resolveRenderSeries(data, theme.colors, hiddenSeries)
        val visibleSeries = resolved.filter { !it.hidden && it.dataPoints.isNotEmpty() }
        val multiSeries = data.series.isNotEmpty()

        // All series hidden (but data exists) — draw chrome + legend so the user can re-enable.
        // This is distinct from genuinely empty data, which the composable routes to EmptyChart.
        if (visibleSeries.isEmpty()) {
            val fallbackMaxValue = 1.0
            val boundsThemeAllHidden: ChartTheme = if (skipYAxis) {
                object : ChartTheme by theme { override val showYAxisLabels: Boolean get() = false }
            } else theme
            val bounds = computeCartesianChartBounds(
                canvasSize = size, theme = boundsThemeAllHidden, textMeasurer = textMeasurer,
                maxValue = fallbackMaxValue, hasLabels = true
            )
            drawRect(color = theme.backgroundColor)
            drawHorizontalGrid(bounds, theme, theme.yAxisTickCount)
            if (skipYAxis) {
                drawLine(theme.axisColor, Offset(bounds.left, bounds.bottom), Offset(bounds.right, bounds.bottom), strokeWidth = theme.strokeWidth.toPx())
            } else drawAxes(bounds, theme)
            if (theme.showYAxisLabels && !skipYAxis) drawYAxisLabels(bounds, 0.0, fallbackMaxValue, theme.yAxisTickCount, theme, textMeasurer)
            if (theme.showLegend) {
                val entries = if (multiSeries) {
                    resolved.map { LegendEntry(it.name, it.color, enabled = !it.hidden) }
                } else {
                    // Single-series all-hidden: show a single dimmed entry.
                    listOf(LegendEntry(data.label, resolved.firstOrNull()?.color ?: theme.colors.first(), enabled = false))
                }
                drawLegend(entries, bounds, theme, textMeasurer)
            }
            return
        }

        // Y-axis max mirrors computeBarLayout (grouped: max value; stacked: max per-category sum).
        val categoryCount = visibleSeries.maxOf { it.dataPoints.size }
        val maxValue = when (theme.barGrouping) {
            BarGrouping.Grouped ->
                visibleSeries.flatMap { it.dataPoints.map { p -> p.value } }.maxOrNull() ?: 1.0
            BarGrouping.Stacked ->
                (0 until categoryCount).maxOf { i -> visibleSeries.sumOf { s -> s.dataPoints.getOrNull(i)?.value ?: 0.0 } }
        }.let { if (it <= 0.0) 1.0 else it }

        val boundsTheme: ChartTheme = if (skipYAxis) {
            object : ChartTheme by theme { override val showYAxisLabels: Boolean get() = false }
        } else theme
        val bounds = computeCartesianChartBounds(
            canvasSize = size, theme = boundsTheme, textMeasurer = textMeasurer,
            maxValue = maxValue, hasLabels = true
        )

        val slots = computeBarLayout(
            canvasSize = size, density = this, theme = theme, textMeasurer = textMeasurer,
            series = visibleSeries, multiSeries = multiSeries, skipYAxis = skipYAxis
        )
        val cornerRadiusPx = theme.barCornerRadius.toPx()

        // 1. Background
        drawRect(color = theme.backgroundColor)
        // 2. Grid
        drawHorizontalGrid(bounds, theme, theme.yAxisTickCount)
        // 2b. Scrub crosshair
        if (scrubAnchorX != null && theme.showScrubCrosshair) {
            drawLine(theme.crosshairColor, Offset(scrubAnchorX, bounds.top), Offset(scrubAnchorX, bounds.bottom), strokeWidth = theme.strokeWidth.toPx())
        }

        // 3. Bars — animate each rect uniformly toward the baseline (works for grouped + stacked).
        slots.forEach { slot ->
            val animTop = bounds.bottom - (bounds.bottom - slot.rect.top) * animationProgress
            val animBottom = bounds.bottom - (bounds.bottom - slot.rect.bottom) * animationProgress
            val h = animBottom - animTop
            if (h > 0f) {
                val tl = if (slot.roundedTop) CornerRadius(cornerRadiusPx) else CornerRadius.Zero
                val barPath = Path().apply {
                    addRoundRect(
                        RoundRect(
                            rect = Rect(Offset(slot.rect.left, animTop), Size(slot.rect.width, h)),
                            topLeft = tl, topRight = tl, bottomLeft = CornerRadius.Zero, bottomRight = CornerRadius.Zero
                        )
                    )
                }
                val isSelected = slot.point.label == selectedDataPoint?.label
                drawPath(barPath, if (isSelected) slot.color.copy(alpha = 0.85f) else slot.color)
            }
        }

        // 4. Axes
        if (skipYAxis) {
            drawLine(theme.axisColor, Offset(bounds.left, bounds.bottom), Offset(bounds.right, bounds.bottom), strokeWidth = theme.strokeWidth.toPx())
        } else drawAxes(bounds, theme)

        // 5. Y-axis labels
        if (theme.showYAxisLabels && !skipYAxis) drawYAxisLabels(bounds, 0.0, maxValue, theme.yAxisTickCount, theme, textMeasurer)

        // 6. X-axis labels — one per category, centered under the category slot.
        if (theme.showXAxisLabels) {
            val labelPoints = visibleSeries.maxByOrNull { it.dataPoints.size }!!.dataPoints
            // category center x = midpoint of that category's slots
            val centers = (0 until categoryCount).map { c ->
                val catSlots = slots.filter { s -> labelPoints.getOrNull(c)?.let { it.label == s.point.label } == true }
                if (catSlots.isEmpty()) bounds.left else (catSlots.minOf { it.rect.left } + catSlots.maxOf { it.rect.right }) / 2f
            }
            drawXAxisLabels(bounds, labelPoints.map { it.label }, centers, theme, textMeasurer)
        }

        // 7. Selection highlight border (first matching slot)
        // TODO(Phase 4): multi-series selection matches by label only, so it highlights/tooltips the
        // first matching slot across series. Series-aware selection lands with the interactive legend.
        selectedDataPoint?.let { sel ->
            slots.firstOrNull { it.point.label == sel.label }?.let { slot ->
                val tl = if (slot.roundedTop) CornerRadius(cornerRadiusPx) else CornerRadius.Zero
                val borderPath = Path().apply {
                    addRoundRect(RoundRect(rect = slot.rect, topLeft = tl, topRight = tl, bottomLeft = CornerRadius.Zero, bottomRight = CornerRadius.Zero))
                }
                drawPath(borderPath, theme.highlightColor, style = Stroke(width = theme.highlightStrokeWidth.toPx() * 2))
            }
        }

        // 8. Tooltip
        // TODO(Phase 4): multi-series selection matches by label only, so it highlights/tooltips the
        // first matching slot across series. Series-aware selection lands with the interactive legend.
        if (theme.showSelectionTooltip && selectedDataPoint != null) {
            slots.firstOrNull { it.point.label == selectedDataPoint.label }?.let { slot ->
                drawSelectionTooltip(slot.point.label, formatAxisValue(slot.point.value), slot.rect.center.x, slot.rect.top, theme, textMeasurer)
            }
        }

        // 9. Legend — build from the FULL resolved list so hidden series appear dimmed.
        if (theme.showLegend) {
            val entries = if (multiSeries) {
                resolved.map { LegendEntry(it.name, it.color, enabled = !it.hidden) }
            } else {
                // Single-series: per-category labels (visibility dimming n/a here).
                visibleSeries.first().dataPoints.mapIndexed { i, p -> LegendEntry(p.label, theme.colors[i % theme.colors.size]) }
            }
            drawLegend(entries, bounds, theme, textMeasurer)
        }
    }

    /**
     * Draws the pinned Y-axis panel (background + vertical axis line + Y-axis labels).
     *
     * Called by [PrismBarChart] when rendering the fixed left canvas in the scrollable layout.
     * Axis top/bottom positions match those computed by [computeCartesianChartBounds] so that
     * the panel aligns with the scrollable chart canvas.
     *
     * @param minValue     Minimum Y-axis value (always `0.0` for bar charts).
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

        // Vertical axis line at the right edge of the panel (aligns with scrollable content)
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
}
