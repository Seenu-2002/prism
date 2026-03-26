package dev.seenu.prism.ui.charts.pie

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.rememberTextMeasurer
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.ui.charts.common.EmptyChart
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
 */
@Composable
fun PrismPieChart(
    data: ChartData,
    modifier: Modifier = Modifier,
    theme: ChartTheme = DefaultPrismChartTheme(),
    selectedDataPoint: DataPoint? = null,
    onDataPointClick: ((DataPoint) -> Unit)? = null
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

    // True (non-animated) sweep angles computed once per data change.
    val sliceAngles = remember(points) {
        points.map { (it.value / total * 360.0).toFloat() }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (onDataPointClick != null) {
                    Modifier.pointerInput(points) {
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

                            // Walk cumulative animated angles to find the tapped slice
                            var cumulative = 0.0
                            sliceAngles.forEachIndexed { i, trueSweep ->
                                cumulative += trueSweep * animationProgress
                                if (angleDeg <= cumulative) {
                                    onDataPointClick(points[i])
                                    return@detectTapGestures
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
            sliceAngles = sliceAngles
        )
    }
}
