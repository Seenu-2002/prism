package dev.seenu.prism.ui.charts.bar

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.ui.charts.contract.ChartTheme
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme

/**
 * A stateless bar chart composable that renders [ChartData] on a Compose Canvas.
 *
 * Each [DataPoint] is rendered as a vertical bar. The bar width is automatically
 * calculated based on the number of data points and available canvas width.
 *
 * @param data The [ChartData] to render.
 * @param modifier [Modifier] for layout customization.
 * @param theme The [ChartTheme] controlling colors, dimensions, and text styles.
 * @param onDataPointClick Callback invoked when a bar is tapped, receiving the [DataPoint].
 */
@Composable
fun PrismBarChart(
    data: ChartData,
    modifier: Modifier = Modifier,
    theme: ChartTheme = DefaultPrismChartTheme(),
    onDataPointClick: ((DataPoint) -> Unit)? = null
) {
    val points = data.dataPoints
    if (points.isEmpty()) return

    val barRects = remember(points) { mutableListOf<Pair<Rect, DataPoint>>() }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .padding(theme.chartPadding)
            .then(
                if (onDataPointClick != null) {
                    Modifier.pointerInput(points) {
                        detectTapGestures { tapOffset ->
                            barRects
                                .firstOrNull { (rect, _) -> rect.contains(tapOffset) }
                                ?.let { (_, dataPoint) ->
                                    onDataPointClick(dataPoint)
                                }
                        }
                    }
                } else Modifier
            )
    ) {
        barRects.clear()

        val maxValue = points.maxOf { it.value }.takeIf { it > 0.0 } ?: 1.0
        val chartWidth = size.width
        val chartHeight = size.height
        val barSpacing = chartWidth * 0.1f / points.size
        val barWidth = (chartWidth - barSpacing * (points.size + 1)) / points.size

        // Draw axes
        drawLine(
            color = theme.axisColor,
            start = Offset(0f, chartHeight),
            end = Offset(chartWidth, chartHeight),
            strokeWidth = theme.strokeWidth.toPx()
        )

        points.forEachIndexed { index, point ->
            val barHeight = (point.value / maxValue * chartHeight).toFloat()
            val x = barSpacing + index * (barWidth + barSpacing)
            val y = chartHeight - barHeight
            val color = theme.colors[index % theme.colors.size]

            val rect = Rect(
                offset = Offset(x, y),
                size = Size(barWidth, barHeight)
            )
            barRects.add(rect to point)

            drawRect(
                color = color,
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight)
            )
        }
    }
}
