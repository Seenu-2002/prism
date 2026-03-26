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
import androidx.compose.ui.unit.dp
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
import dev.seenu.prism.ui.charts.contract.ChartTheme

/**
 * Internal drawing logic for [PrismBarChart].
 *
 * The [barRects] list is populated during [draw] with the **final** (non-animated)
 * bar rectangles, used for gesture hit-testing.
 *
 * Drawing order:
 * 1. Background
 * 2. Horizontal grid lines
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
     * @param data              The [ChartData] to render.
     * @param theme             The chart theme.
     * @param textMeasurer      Text measurer from `rememberTextMeasurer()`.
     * @param animationProgress Progress in `[0f, 1f]`.
     * @param selectedDataPoint The currently selected [DataPoint], or `null`.
     * @param barRects          Mutable list populated with `(Rect, DataPoint)` pairs
     *                          for hit-testing. Cleared before each draw.
     * @param skipYAxis         When `true`, skips the Y-axis line and labels (used when
     *                          the Y-axis is rendered in a separate pinned panel canvas).
     */
    fun DrawScope.draw(
        data: ChartData,
        theme: ChartTheme,
        textMeasurer: TextMeasurer,
        animationProgress: Float,
        selectedDataPoint: DataPoint?,
        barRects: MutableList<Pair<Rect, DataPoint>>,
        skipYAxis: Boolean = false
    ) {
        barRects.clear()
        val points = data.dataPoints
        if (points.isEmpty()) return

        val maxValue = points.maxOf { it.value }.let { if (it <= 0.0) 1.0 else it }
        val minValue = 0.0

        // When skipping the Y-axis, suppress the Y-axis label inset so bars fill from paddingPx.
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
            hasLabels = points.isNotEmpty()
        )

        val minBarWidthPx = theme.minBarWidth.toPx()
        val (barWidth, barSpacing) = if (minBarWidthPx > 0f) {
            minBarWidthPx to BarChartDefaults.DEFAULT_BAR_SPACING_DP.dp.toPx()
        } else {
            val total = bounds.width * BarChartDefaults.SPACING_FRACTION
            (bounds.width - total) / points.size to total / (points.size + 1)
        }
        val cornerRadiusPx = theme.barCornerRadius.toPx()

        // 1. Background
        drawRect(color = theme.backgroundColor)

        // 2. Grid
        drawHorizontalGrid(bounds, theme, theme.yAxisTickCount)

        // Pre-compute bar positions for drawing and hit-testing
        val barCenterXList = mutableListOf<Float>()
        val barXList = mutableListOf<Float>()
        val barAnimHeights = mutableListOf<Float>()
        val barFullHeights = mutableListOf<Float>()

        points.forEachIndexed { index, point ->
            val x = bounds.left + barSpacing + index * (barWidth + barSpacing)
            barXList += x
            barCenterXList += x + barWidth / 2f
            val fullBarHeight = ((point.value / maxValue) * bounds.height).toFloat()
            barFullHeights += fullBarHeight
            barAnimHeights += fullBarHeight * animationProgress
            barRects += Rect(
                offset = Offset(x, bounds.bottom - fullBarHeight),
                size = Size(barWidth, fullBarHeight)
            ) to point
        }

        // 3. Bars — drawn BEFORE axes so the X-axis baseline renders on top of bar bottoms
        points.forEachIndexed { index, point ->
            val animatedBarHeight = barAnimHeights[index]
            if (animatedBarHeight > 0f) {
                val color = theme.colors[index % theme.colors.size]
                val isSelected = point.label == selectedDataPoint?.label
                val barColor = if (isSelected) color.copy(alpha = 0.85f) else color
                val barPath = Path().apply {
                    addRoundRect(
                        RoundRect(
                            rect = Rect(
                                offset = Offset(barXList[index], bounds.bottom - animatedBarHeight),
                                size = Size(barWidth, animatedBarHeight)
                            ),
                            topLeft = CornerRadius(cornerRadiusPx),
                            topRight = CornerRadius(cornerRadiusPx),
                            bottomLeft = CornerRadius.Zero,
                            bottomRight = CornerRadius.Zero
                        )
                    )
                }
                drawPath(barPath, barColor)
            }
        }

        // 4. Axes — on top of bar bottoms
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

        // 5. Y-axis labels
        if (theme.showYAxisLabels && !skipYAxis) {
            drawYAxisLabels(bounds, minValue, maxValue, theme.yAxisTickCount, theme, textMeasurer)
        }

        // 6. X-axis labels
        if (theme.showXAxisLabels) {
            drawXAxisLabels(
                bounds = bounds,
                labels = points.map { it.label },
                xPositions = barCenterXList,
                theme = theme,
                textMeasurer = textMeasurer
            )
        }

        // 7. Selection highlight border
        selectedDataPoint?.let { selected ->
            barRects.firstOrNull { (_, point) -> point.label == selected.label }
                ?.let { (rect, _) ->
                    val borderPath = Path().apply {
                        addRoundRect(
                            RoundRect(
                                rect = rect,
                                topLeft = CornerRadius(cornerRadiusPx),
                                topRight = CornerRadius(cornerRadiusPx),
                                bottomLeft = CornerRadius.Zero,
                                bottomRight = CornerRadius.Zero
                            )
                        )
                    }
                    drawPath(
                        path = borderPath,
                        color = theme.highlightColor,
                        style = Stroke(width = theme.highlightStrokeWidth.toPx() * 2)
                    )
                }
        }

        // 8. Tooltip
        if (theme.showSelectionTooltip && selectedDataPoint != null) {
            barRects.firstOrNull { (_, point) -> point.label == selectedDataPoint.label }
                ?.let { (rect, point) ->
                    drawSelectionTooltip(
                        label = point.label,
                        value = formatAxisValue(point.value),
                        anchorX = rect.center.x,
                        anchorY = rect.top,
                        theme = theme,
                        textMeasurer = textMeasurer
                    )
                }
        }

        // 9. Legend
        if (theme.showLegend) {
            val entries = points.mapIndexed { i, point ->
                LegendEntry(point.label, theme.colors[i % theme.colors.size])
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
