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
 * 2. Pie/donut slices (animated sweep angles)
 * 3. Donut hole overlay (if [ChartTheme.donutFraction] > 0)
 * 4. Selected slice pop-out redraw
 * 5. Tooltip (optional, when [ChartTheme.showSelectionTooltip])
 * 6. Legend (optional)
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
     * @param sliceAngles       Pre-computed true (non-animated) sweep angles, one per data point.
     */
    fun DrawScope.draw(
        data: ChartData,
        theme: ChartTheme,
        textMeasurer: TextMeasurer,
        animationProgress: Float,
        selectedDataPoint: DataPoint?,
        sliceAngles: List<Float>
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

        // 1. Background
        drawRect(color = theme.backgroundColor)

        // 2. Draw all slices at animated sweep angle
        var startAngle = PieChartDefaults.START_ANGLE_DEG
        sliceAngles.forEachIndexed { index, trueSweep ->
            val animatedSweep = trueSweep * animationProgress
            val isSelected = points[index].label == selectedDataPoint?.label
            val gapAdjustedSweep = (animatedSweep - theme.sliceGapDegrees).coerceAtLeast(0f)
            val color = theme.colors[index % theme.colors.size]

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

        // 4. Selected slice — redraw offset (pop-out) on top of other slices
        selectedDataPoint?.let { selected ->
            val selectedIndex = points.indexOfFirst { it.label == selected.label }
            if (selectedIndex < 0) return@let

            // Compute the midpoint angle of the selected slice (sum of preceding sweeps + half this one)
            var cumulative = PieChartDefaults.START_ANGLE_DEG
            repeat(selectedIndex) { i -> cumulative += sliceAngles[i] * animationProgress }
            val midAngle = cumulative + (sliceAngles[selectedIndex] * animationProgress) / 2f
            val midRad = Math.toRadians(midAngle.toDouble())

            val offsetPx = PieChartDefaults.SELECTED_SLICE_OFFSET_PX
            val offsetX = (cos(midRad) * offsetPx).toFloat()
            val offsetY = (sin(midRad) * offsetPx).toFloat()

            val selectedTopLeft = Offset(topLeft.x + offsetX, topLeft.y + offsetY)
            val trueSweep = sliceAngles[selectedIndex]
            val animatedSweep = trueSweep * animationProgress
            val gapAdjusted = (animatedSweep - theme.sliceGapDegrees).coerceAtLeast(0f)

            // Recompute this slice's start angle at animated progress
            var selStartAngle = PieChartDefaults.START_ANGLE_DEG
            repeat(selectedIndex) { i -> selStartAngle += sliceAngles[i] * animationProgress }

            drawArc(
                color = theme.colors[selectedIndex % theme.colors.size],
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
        }

        // 6. Legend
        if (theme.showLegend) {
            val legendBounds = ChartBounds(
                left = paddingPx,
                top = centerY + radius + theme.axisLabelGap.toPx() * 2,
                right = size.width - paddingPx,
                bottom = size.height - paddingPx
            )
            val entries = points.mapIndexed { i, point ->
                LegendEntry(point.label, theme.colors[i % theme.colors.size])
            }
            drawLegend(entries, legendBounds, theme, textMeasurer)
        }
    }
}
