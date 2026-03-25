package dev.seenu.prism.ui.charts.line

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.ui.charts.contract.ChartTheme
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme

/**
 * A stateless line chart composable that renders [ChartData] on a Compose Canvas.
 *
 * This composable is fully stateless — it receives data and callbacks but manages
 * no internal state. Theming is controlled entirely through [ChartTheme].
 *
 * @param data The [ChartData] to render. Each [DataPoint] becomes a point on the line.
 * @param modifier [Modifier] for layout customization.
 * @param theme The [ChartTheme] controlling colors, dimensions, and text styles.
 * @param onDataPointClick Callback invoked when a data point is tapped, receiving the [DataPoint].
 */
@Composable
fun PrismLineChart(
    data: ChartData,
    modifier: Modifier = Modifier,
    theme: ChartTheme = DefaultPrismChartTheme(),
    onDataPointClick: ((DataPoint) -> Unit)? = null
) {
    val points = data.dataPoints
    if (points.isEmpty()) return

    val pointPositions = remember(points) { mutableListOf<Pair<Offset, DataPoint>>() }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .padding(theme.chartPadding)
            .then(
                if (onDataPointClick != null) {
                    Modifier.pointerInput(points) {
                        detectTapGestures { tapOffset ->
                            pointPositions
                                .minByOrNull { (offset, _) ->
                                    (offset - tapOffset).getDistance()
                                }
                                ?.let { (_, dataPoint) ->
                                    onDataPointClick(dataPoint)
                                }
                        }
                    }
                } else Modifier
            )
    ) {
        pointPositions.clear()

        val maxValue = points.maxOf { it.value }
        val minValue = points.minOf { it.value }
        val valueRange = (maxValue - minValue).takeIf { it > 0.0 } ?: 1.0

        val chartWidth = size.width
        val chartHeight = size.height
        val stepX = if (points.size > 1) chartWidth / (points.size - 1) else chartWidth / 2

        // Draw grid lines
        if (theme.showGridLines) {
            drawGridLines(theme, chartHeight, chartWidth)
        }

        // Draw axes
        drawLine(
            color = theme.axisColor,
            start = Offset(0f, chartHeight),
            end = Offset(chartWidth, chartHeight),
            strokeWidth = theme.strokeWidth.toPx()
        )
        drawLine(
            color = theme.axisColor,
            start = Offset(0f, 0f),
            end = Offset(0f, chartHeight),
            strokeWidth = theme.strokeWidth.toPx()
        )

        // Draw line path
        val path = Path()
        val color = theme.colors.first()

        points.forEachIndexed { index, point ->
            val x = index * stepX
            val y = chartHeight - ((point.value - minValue) / valueRange * chartHeight).toFloat()
            val offset = Offset(x, y)

            pointPositions.add(offset to point)

            if (index == 0) {
                path.moveTo(x, y)
            } else {
                path.lineTo(x, y)
            }
        }

        drawPath(
            path = path,
            color = color,
            style = Stroke(
                width = theme.strokeWidth.toPx(),
                cap = StrokeCap.Round
            )
        )

        // Draw data points
        pointPositions.forEach { (offset, _) ->
            drawCircle(
                color = color,
                radius = theme.pointSize.toPx() / 2,
                center = offset
            )
        }
    }
}

private fun DrawScope.drawGridLines(theme: ChartTheme, chartHeight: Float, chartWidth: Float) {
    val gridCount = 5
    for (i in 0..gridCount) {
        val y = chartHeight * i / gridCount
        drawLine(
            color = theme.gridColor,
            start = Offset(0f, y),
            end = Offset(chartWidth, y),
            strokeWidth = 1f
        )
    }
}
