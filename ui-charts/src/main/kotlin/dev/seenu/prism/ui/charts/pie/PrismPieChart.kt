package dev.seenu.prism.ui.charts.pie

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.ui.charts.contract.ChartTheme
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme
import kotlin.math.atan2
import kotlin.math.min

/**
 * A stateless pie chart composable that renders [ChartData] on a Compose Canvas.
 *
 * Each [DataPoint] is rendered as a proportional slice of the pie. Slice colors
 * cycle through the [ChartTheme.colors] palette.
 *
 * @param data The [ChartData] to render. Values are treated as proportions.
 * @param modifier [Modifier] for layout customization.
 * @param theme The [ChartTheme] controlling colors, dimensions, and text styles.
 * @param onDataPointClick Callback invoked when a slice is tapped, receiving the [DataPoint].
 */
@Composable
fun PrismPieChart(
    data: ChartData,
    modifier: Modifier = Modifier,
    theme: ChartTheme = DefaultPrismChartTheme(),
    onDataPointClick: ((DataPoint) -> Unit)? = null
) {
    val points = data.dataPoints
    if (points.isEmpty()) return

    val total = points.sumOf { it.value }
    if (total == 0.0) return

    val sliceAngles = remember(points) {
        points.map { (it.value / total * 360f).toFloat() }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .padding(theme.chartPadding)
            .then(
                if (onDataPointClick != null) {
                    Modifier.pointerInput(points) {
                        detectTapGestures { tapOffset ->
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val dx = tapOffset.x - center.x
                            val dy = tapOffset.y - center.y
                            val distance = kotlin.math.sqrt((dx * dx + dy * dy).toDouble())
                            val radius = min(size.width, size.height) / 2f

                            if (distance <= radius) {
                                var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble()))
                                if (angle < 0) angle += 360.0
                                // Adjust for start angle (-90 degrees / top)
                                angle = (angle + 90.0) % 360.0

                                var cumulative = 0f
                                for (i in sliceAngles.indices) {
                                    cumulative += sliceAngles[i]
                                    if (angle <= cumulative) {
                                        onDataPointClick(points[i])
                                        break
                                    }
                                }
                            }
                        }
                    }
                } else Modifier
            )
    ) {
        val diameter = min(size.width, size.height)
        val topLeft = Offset(
            (size.width - diameter) / 2f,
            (size.height - diameter) / 2f
        )
        val arcSize = Size(diameter, diameter)

        var startAngle = -90f // Start from top

        sliceAngles.forEachIndexed { index, sweepAngle ->
            val color = theme.colors[index % theme.colors.size]

            drawArc(
                color = color,
                startAngle = startAngle,
                sweepAngle = sweepAngle,
                useCenter = true,
                topLeft = topLeft,
                size = arcSize
            )

            startAngle += sweepAngle
        }
    }
}
