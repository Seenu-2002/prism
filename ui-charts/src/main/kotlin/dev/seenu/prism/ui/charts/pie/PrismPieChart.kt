package dev.seenu.prism.ui.charts.pie

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.ui.charts.common.EmptyChart
import dev.seenu.prism.ui.charts.common.rememberChartAnimationProgress
import dev.seenu.prism.ui.charts.contract.ChartTheme
import dev.seenu.prism.ui.charts.contract.LegendPosition
import dev.seenu.prism.ui.charts.legend.PrismChartLegend
import dev.seenu.prism.ui.charts.legend.legendEntriesFor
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
 * - **Legend:** when [ChartTheme.showLegend] is `true`, a scrollable [PrismChartLegend] is
 *   drawn **outside** the plot area, positioned according to [ChartTheme.legendPosition]
 *   (Top / Bottom / Left / Right) and flowing per [ChartTheme.legendOrientation]. Each slice
 *   gets one legend entry. The canvas renderer does not draw a legend. Tapping a legend item
 *   fires [onLegendItemClick].
 * - **Interactive legend:** pass [hiddenSeries] + [onLegendItemClick] to toggle slice
 *   visibility; tapping a legend item fires [onLegendItemClick].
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
 *                          label. `null` disables legend tap detection.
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

    @Suppress("UNUSED_VARIABLE")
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

    // Pass showLegend=false to the renderer so it skips the canvas legend reserve + draw.
    val plotTheme: ChartTheme = if (theme.showLegend) {
        object : ChartTheme by theme { override val showLegend: Boolean get() = false }
    } else theme

    // Factor the tap gesture into a named val so the plot lambda stays readable.
    val pointerInputModifier: Modifier = if (onDataPointClick != null) {
        Modifier.pointerInput(points, hiddenSeries) {
            detectTapGestures { tapOffset ->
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
    } else Modifier

    val plot: @Composable () -> Unit = {
        Canvas(modifier = Modifier.fillMaxSize().then(pointerInputModifier)) {
            draw(
                data = data,
                theme = plotTheme,
                textMeasurer = textMeasurer,
                animationProgress = animationProgress,
                selectedDataPoint = selectedDataPoint,
                sliceAngles = sliceAngles,
                hiddenSeries = hiddenSeries
            )
        }
    }

    if (theme.showLegend) {
        val entries = legendEntriesFor(data, theme, hiddenSeries)
        val legend: @Composable () -> Unit = {
            PrismChartLegend(
                entries = entries,
                orientation = theme.legendOrientation,
                theme = theme,
                onItemClick = onLegendItemClick,
                modifier = legendCellModifier(theme.legendPosition, theme.legendMaxExtentDp),
            )
        }
        when (theme.legendPosition) {
            LegendPosition.Bottom -> Column(modifier) {
                Box(Modifier.weight(1f).fillMaxWidth()) { plot() }
                legend()
            }
            LegendPosition.Top -> Column(modifier) {
                legend()
                Box(Modifier.weight(1f).fillMaxWidth()) { plot() }
            }
            LegendPosition.Right -> Row(modifier) {
                Box(Modifier.weight(1f).fillMaxHeight()) { plot() }
                legend()
            }
            LegendPosition.Left -> Row(modifier) {
                legend()
                Box(Modifier.weight(1f).fillMaxHeight()) { plot() }
            }
        }
    } else {
        Box(modifier.fillMaxSize()) { plot() }
    }
}

@Composable
private fun legendCellModifier(position: LegendPosition, maxExtent: Dp): Modifier = when (position) {
    LegendPosition.Top, LegendPosition.Bottom -> Modifier.fillMaxWidth().heightIn(max = maxExtent)
    LegendPosition.Left, LegendPosition.Right -> Modifier.fillMaxHeight().widthIn(max = maxExtent)
}
