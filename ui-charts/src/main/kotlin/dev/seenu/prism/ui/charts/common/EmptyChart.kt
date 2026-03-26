package dev.seenu.prism.ui.charts.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import dev.seenu.prism.ui.charts.contract.ChartTheme
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme

/**
 * A stateless placeholder composable rendered when chart data is empty.
 *
 * Draws a centered message on a background-colored canvas using [ChartTheme.labelStyle].
 * No Material3 dependency. Replace by passing a non-empty [ChartData] to remove it.
 *
 * @param modifier Modifier for sizing and positioning.
 * @param theme    Theme controlling [ChartTheme.backgroundColor] and [ChartTheme.labelStyle].
 * @param message  The placeholder message. Defaults to `"No data available"`.
 */
@Composable
internal fun EmptyChart(
    modifier: Modifier = Modifier,
    theme: ChartTheme = DefaultPrismChartTheme(),
    message: String = "No data available"
) {
    val textMeasurer = rememberTextMeasurer()

    Canvas(modifier = modifier.fillMaxSize()) {
        // Background
        drawRect(color = theme.backgroundColor)

        // Centered label
        val result = textMeasurer.measure(message, theme.labelStyle)
        val x = (size.width - result.size.width) / 2f
        val y = (size.height - result.size.height) / 2f
        drawText(result, topLeft = Offset(x, y))
    }
}
