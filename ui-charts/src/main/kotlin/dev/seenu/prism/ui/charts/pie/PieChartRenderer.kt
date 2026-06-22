package dev.seenu.prism.ui.charts.pie

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextMeasurer
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.ui.charts.common.ChartBounds
import dev.seenu.prism.ui.charts.common.LegendEntry
import dev.seenu.prism.ui.charts.common.drawLegend
import dev.seenu.prism.ui.charts.common.drawSelectionTooltip
import dev.seenu.prism.ui.charts.common.formatAxisValue
import dev.seenu.prism.ui.charts.contract.ChartTheme
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Internal drawing logic for [PrismPieChart].
 *
 * Drawing order:
 * 1. Background
 * 2. Pie/donut slices (animated sweep angles; hidden slices are excluded)
 * 3. Donut hole overlay (if [ChartTheme.donutFraction] > 0)
 * 4. Selected slice pop-out redraw
 * 5. Tooltip (optional, when [ChartTheme.showSelectionTooltip])
 * 6. Legend (optional; hidden slices appear dimmed)
 */
internal object PieChartRenderer {

    /**
     * Renders the full pie / donut chart onto the receiving [DrawScope].
     *
     * @param data              The [ChartData] to render. Values are proportions.
     * @param theme             The chart theme.
     * @param textMeasurer      Text measurer from `rememberTextMeasurer()`.
     * @param animationProgress Progress in `[0f, 1f]`.
     * @param selectedDataPoint The currently selected [DataPoint], or `null`.
     * @param sliceAngles       Pre-computed true (non-animated) sweep angles for ALL data points
     *                          (used for the selected-slice pop-out and is indexed by the full
     *                          [DataPoint] list including hidden ones).
     * @param hiddenSeries      Set of slice labels to exclude from the pie drawing. These slices
     *                          are still shown in the legend, dimmed at [ChartTheme.legendDisabledAlpha].
     *                          Remaining visible slices are re-proportioned to fill 360°.
     */
    fun DrawScope.draw(
        data: ChartData,
        theme: ChartTheme,
        textMeasurer: TextMeasurer,
        animationProgress: Float,
        selectedDataPoint: DataPoint?,
        sliceAngles: List<Float>,
        hiddenSeries: Set<String> = emptySet()
    ) {
        val points = data.dataPoints
        if (points.isEmpty() || sliceAngles.size != points.size) return

        val paddingPx = theme.chartPadding.toPx()

        // Reserve bottom space for legend
        val legendReservePx = if (theme.showLegend) {
            theme.legendSwatchSize.toPx() + theme.axisLabelGap.toPx() * 6
        } else 0f

        val availableHeight = size.height - legendReservePx
        val diameter = min(size.width - paddingPx * 2, availableHeight - paddingPx * 2)
        val radius = diameter / 2f
        val centerX = size.width / 2f
        val centerY = paddingPx + (availableHeight - paddingPx * 2) / 2f

        val topLeft = Offset(centerX - radius, centerY - radius)
        val arcSize = Size(diameter, diameter)

        // Visible points only (those not hidden), re-proportioned to fill 360°.
        val visiblePoints = points.filter { it.label !in hiddenSeries }
        val visibleTotal = visiblePoints.sumOf { it.value }
        val visibleSliceAngles: List<Pair<Int, Float>> = if (visibleTotal > 0.0) {
            visiblePoints.map { point ->
                val originalIndex = points.indexOf(point)
                val sweep = (point.value / visibleTotal * 360.0).toFloat()
                originalIndex to sweep
            }
        } else emptyList()

        // 1. Background
        drawRect(color = theme.backgroundColor)

        // 2. Draw visible slices at animated sweep angle
        var startAngle = PieChartDefaults.START_ANGLE_DEG
        visibleSliceAngles.forEach { (originalIndex, trueSweep) ->
            val animatedSweep = trueSweep * animationProgress
            val isSelected = points[originalIndex].label == selectedDataPoint?.label
            val gapAdjustedSweep = (animatedSweep - theme.sliceGapDegrees).coerceAtLeast(0f)
            val color = theme.colors[originalIndex % theme.colors.size]

            if (!isSelected) {
                drawArc(
                    color = color,
                    startAngle = startAngle + theme.sliceGapDegrees / 2f,
                    sweepAngle = gapAdjustedSweep,
                    useCenter = theme.donutFraction == 0f,
                    topLeft = topLeft,
                    size = arcSize
                )
            }
            startAngle += animatedSweep
        }

        // 3. Donut hole overlay
        if (theme.donutFraction > 0f) {
            drawCircle(
                color = theme.backgroundColor,
                radius = radius * theme.donutFraction,
                center = Offset(centerX, centerY)
            )
        }

        // 4. Selected slice — redraw offset (pop-out) on top of other slices.
        // We find the selected slice in the VISIBLE list so the pop-out uses re-proportioned angles.
        selectedDataPoint?.let { selected ->
            val visibleEntry = visibleSliceAngles.firstOrNull { (i, _) -> points[i].label == selected.label }
                ?: return@let

            // Compute the midpoint angle of the selected slice within the visible sweep
            var cumulative = PieChartDefaults.START_ANGLE_DEG
            for ((i, trueSweep) in visibleSliceAngles) {
                if (points[i].label == selected.label) {
                    val midAngle = cumulative + (trueSweep * animationProgress) / 2f
                    val midRad = Math.toRadians(midAngle.toDouble())

                    val offsetPx = PieChartDefaults.SELECTED_SLICE_OFFSET_PX
                    val offsetX = (cos(midRad) * offsetPx).toFloat()
                    val offsetY = (sin(midRad) * offsetPx).toFloat()

                    val selectedTopLeft = Offset(topLeft.x + offsetX, topLeft.y + offsetY)
                    val animatedSweep = visibleEntry.second * animationProgress
                    val gapAdjusted = (animatedSweep - theme.sliceGapDegrees).coerceAtLeast(0f)

                    // Recompute this slice's start angle at animated progress (within visible slices)
                    var selStartAngle = PieChartDefaults.START_ANGLE_DEG
                    for ((j, sweep) in visibleSliceAngles) {
                        if (points[j].label == selected.label) break
                        selStartAngle += sweep * animationProgress
                    }

                    drawArc(
                        color = theme.colors[visibleEntry.first % theme.colors.size],
                        startAngle = selStartAngle + theme.sliceGapDegrees / 2f,
                        sweepAngle = gapAdjusted,
                        useCenter = theme.donutFraction == 0f,
                        topLeft = selectedTopLeft,
                        size = arcSize
                    )

                    // Re-punch donut hole over the offset slice
                    if (theme.donutFraction > 0f) {
                        drawCircle(
                            color = theme.backgroundColor,
                            radius = radius * theme.donutFraction,
                            center = Offset(centerX, centerY)
                        )
                    }

                    // 5. Tooltip — anchored above the pop-out position
                    if (theme.showSelectionTooltip) {
                        drawSelectionTooltip(
                            label = selected.label,
                            value = formatAxisValue(selected.value),
                            anchorX = centerX + offsetX,
                            anchorY = centerY + offsetY - radius * 0.3f,
                            theme = theme,
                            textMeasurer = textMeasurer
                        )
                    }
                    break
                }
                cumulative += trueSweep * animationProgress
            }
        }

        // 6. Legend — all points shown; hidden ones are dimmed via LegendEntry.enabled = false
        if (theme.showLegend) {
            // legendBounds.bottom is used by computeLegendItemRects (LegendPosition.Bottom) as the
            // anchor: items are placed at bottom + rowGap*2.  Set bottom = centerY + radius so
            // items land just below the pie circle inside the reserved legend band.
            val legendBounds = ChartBounds(
                left = paddingPx,
                top = centerY + radius + theme.axisLabelGap.toPx() * 2,
                right = size.width - paddingPx,
                bottom = centerY + radius
            )
            val entries = points.mapIndexed { i, point ->
                LegendEntry(point.label, theme.colors[i % theme.colors.size], enabled = point.label !in hiddenSeries)
            }
            drawLegend(entries, legendBounds, theme, textMeasurer)
        }
    }
}
