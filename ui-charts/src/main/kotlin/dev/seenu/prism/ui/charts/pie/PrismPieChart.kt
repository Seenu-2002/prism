package dev.seenu.prism.ui.charts.pie

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.toSize
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.ui.charts.common.ChartBounds
import dev.seenu.prism.ui.charts.common.EmptyChart
import dev.seenu.prism.ui.charts.common.LegendEntry
import dev.seenu.prism.ui.charts.common.computeLegendItemRects
import dev.seenu.prism.ui.charts.common.rememberChartAnimationProgress
import dev.seenu.prism.ui.charts.contract.ChartTheme
import dev.seenu.prism.ui.charts.pie.PieChartRenderer.draw
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme
import kotlin.math.atan2
import kotlin.math.min
import kotlin.math.sqrt

/**
 * A stateless pie / donut chart composable that renders [ChartData] on a Compose Canvas.
 *
 * ## Features
 * - **Animated enter:** slices fan out from 0° sweep on first composition.
 * - **Donut mode:** set [ChartTheme.donutFraction] > 0 (e.g., `0.5f`) for a donut chart.
 * - **Selection pop-out:** the selected slice moves outward from the center for visual feedback.
 * - **Slice gap:** a small angular gap between slices for visual clarity.
 * - **Legend:** optional row of slice labels; enabled via [ChartTheme.showLegend].
 * - **Interactive legend:** pass [hiddenSeries] + [onLegendItemClick] to toggle slice
 *   visibility; tapping a legend item fires [onLegendItemClick] before the slice-angle tap.
 *   Hidden slices vanish from the pie (remaining slices re-proportion to fill 360°) but
 *   remain visible and dimmed in the legend so the user can re-enable them.
 *
 * ## Statelessness
 * The parent is responsible for tracking [selectedDataPoint].
 *
 * ## Empty state
 * When [data.dataPoints] is empty or all values are 0, an [EmptyChart] placeholder is shown.
 *
 * @param data              The [ChartData] to render. [DataPoint.value] fields are used as proportions.
 * @param modifier          [Modifier] for layout customization.
 * @param theme             The [ChartTheme] controlling all visual properties.
 * @param selectedDataPoint The currently selected [DataPoint], or `null`.
 * @param onDataPointClick  Callback invoked when the user taps a slice. `null` disables tap detection.
 * @param hiddenSeries      Set of slice labels that should be excluded from the drawn pie.
 *                          Hidden slices still appear in the legend, dimmed by
 *                          [ChartTheme.legendDisabledAlpha]. Hoisted — the parent manages state.
 * @param onLegendItemClick Callback fired when the user taps a legend item. Receives the slice
 *                          label. Legend tap takes precedence over slice-angle tap. `null` disables
 *                          legend tap detection.
 */
@Composable
fun PrismPieChart(
    data: ChartData,
    modifier: Modifier = Modifier,
    theme: ChartTheme = DefaultPrismChartTheme(),
    selectedDataPoint: DataPoint? = null,
    onDataPointClick: ((DataPoint) -> Unit)? = null,
    hiddenSeries: Set<String> = emptySet(),
    onLegendItemClick: ((String) -> Unit)? = null
) {
    val points = data.dataPoints
    val total = points.sumOf { it.value }

    if (points.isEmpty() || total <= 0.0) {
        EmptyChart(modifier = modifier, theme = theme)
        return
    }

    val textMeasurer = rememberTextMeasurer()
    val animationProgress = rememberChartAnimationProgress(
        enabled = theme.animationEnabled,
        durationMs = theme.animationDurationMs
    )

    val density = LocalDensity.current

    // True (non-animated) sweep angles for ALL points — used to find the original slice index.
    val sliceAngles = remember(points) {
        points.map { (it.value / total * 360.0).toFloat() }
    }

    // Visible points (those not hidden) and their re-proportioned sweep angles.
    val visiblePoints = remember(points, hiddenSeries) {
        points.filter { it.label !in hiddenSeries }
    }
    val visibleTotal = remember(visiblePoints) { visiblePoints.sumOf { it.value } }
    val visibleSliceAngles = remember(visiblePoints, visibleTotal) {
        if (visibleTotal <= 0.0) emptyList()
        else visiblePoints.map { (it.value / visibleTotal * 360.0).toFloat() }
    }

    // Legend hit-test rects: populated via onSizeChanged when onLegendItemClick is non-null.
    val legendItemRects = remember(points, hiddenSeries) { mutableListOf<Pair<Rect, String>>() }

    fun recomputeLegendRects(canvasSize: Size) {
        if (!theme.showLegend || onLegendItemClick == null) { legendItemRects.clear(); return }
        val entries = points.mapIndexed { i, point ->
            LegendEntry(point.label, theme.colors[i % theme.colors.size], enabled = point.label !in hiddenSeries)
        }
        val paddingPx = with(density) { theme.chartPadding.toPx() }
        val legendReservePx = with(density) {
            theme.legendSwatchSize.toPx() + theme.axisLabelGap.toPx() * 6
        }
        val availableHeight = canvasSize.height - legendReservePx
        val diameter = min(canvasSize.width - paddingPx * 2, availableHeight - paddingPx * 2)
        val radius = diameter / 2f
        val centerY = paddingPx + (availableHeight - paddingPx * 2) / 2f
        // legendBounds.bottom is used by computeLegendItemRects (LegendPosition.Bottom) as the
        // anchor: items are placed at bottom + rowGap*2.  Set bottom = centerY + radius so
        // items land just below the pie circle inside the reserved legend band.
        val legendBounds = ChartBounds(
            left = paddingPx,
            top = centerY + radius + with(density) { theme.axisLabelGap.toPx() * 2 },
            right = canvasSize.width - paddingPx,
            bottom = centerY + radius
        )
        val rects = computeLegendItemRects(entries, legendBounds, theme, textMeasurer, density)
        legendItemRects.clear()
        legendItemRects.addAll(rects.map { it.first to it.second.label })
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { recomputeLegendRects(it.toSize()) }
            .then(
                if (onDataPointClick != null || onLegendItemClick != null) {
                    Modifier.pointerInput(points, hiddenSeries) {
                        detectTapGestures { tapOffset ->
                            // Legend hit takes precedence over slice-angle tap.
                            val legendHit = legendItemRects.firstOrNull { it.first.contains(tapOffset) }?.second
                            if (legendHit != null && onLegendItemClick != null) {
                                onLegendItemClick(legendHit)
                                return@detectTapGestures
                            }

                            if (onDataPointClick != null) {
                                val centerX = size.width / 2f
                                val centerY = size.height / 2f
                                val outerRadius = min(size.width, size.height) / 2f -
                                    theme.chartPadding.toPx()
                                val innerRadius = outerRadius * theme.donutFraction

                                val dx = tapOffset.x - centerX
                                val dy = tapOffset.y - centerY
                                val distance = sqrt(dx * dx + dy * dy)

                                // Outside outer radius or inside donut hole — ignore
                                if (distance > outerRadius || distance < innerRadius) return@detectTapGestures

                                // Convert tap to angle in [0, 360) starting from 12 o'clock
                                var angleDeg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble()))
                                if (angleDeg < 0) angleDeg += 360.0
                                // Rotate so 0° = top (matching -90° start angle in drawArc)
                                angleDeg = (angleDeg + 90.0) % 360.0

                                // Walk cumulative animated angles of VISIBLE slices to find the tapped one
                                var cumulative = 0.0
                                visibleSliceAngles.forEachIndexed { i, trueSweep ->
                                    cumulative += trueSweep * animationProgress
                                    if (angleDeg <= cumulative) {
                                        onDataPointClick(visiblePoints[i])
                                        return@detectTapGestures
                                    }
                                }
                            }
                        }
                    }
                } else Modifier
            )
    ) {
        draw(
            data = data,
            theme = theme,
            textMeasurer = textMeasurer,
            animationProgress = animationProgress,
            selectedDataPoint = selectedDataPoint,
            sliceAngles = sliceAngles,
            hiddenSeries = hiddenSeries
        )
    }
}
