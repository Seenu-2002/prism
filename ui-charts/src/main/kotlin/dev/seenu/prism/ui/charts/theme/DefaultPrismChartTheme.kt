package dev.seenu.prism.ui.charts.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.seenu.prism.ui.charts.contract.ChartTheme

/**
 * Default [ChartTheme] implementation for Prism charts.
 *
 * Provides a clean, modern color palette and sensible defaults for all
 * chart dimensions and text styles. This theme has zero Material3 dependency.
 *
 * @param colors Custom color palette for data series. Defaults to a curated set.
 * @param backgroundColor Chart background color. Defaults to white.
 * @param axisColor Axis line color. Defaults to dark gray.
 * @param labelColor Label text color. Defaults to dark gray.
 * @param showGridLines Whether to show grid lines. Defaults to true.
 */
data class DefaultPrismChartTheme(
    override val colors: List<Color> = defaultColors,
    override val backgroundColor: Color = Color.White,
    override val axisColor: Color = Color(0xFF424242),
    override val labelColor: Color = Color(0xFF616161),
    override val labelStyle: TextStyle = TextStyle(
        fontSize = 12.sp,
        color = Color(0xFF616161)
    ),
    override val titleStyle: TextStyle = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        color = Color(0xFF212121)
    ),
    override val strokeWidth: Dp = 2.dp,
    override val pointSize: Dp = 6.dp,
    override val chartPadding: Dp = 16.dp,
    override val showGridLines: Boolean = true,
    override val gridColor: Color = Color(0xFFE0E0E0)
) : ChartTheme {
    companion object {
        /** Default color palette — 8 distinct, accessible colors for data series. */
        val defaultColors = listOf(
            Color(0xFF6200EE), // Purple
            Color(0xFF03DAC5), // Teal
            Color(0xFFFF6D00), // Orange
            Color(0xFF2962FF), // Blue
            Color(0xFFDD2C00), // Red
            Color(0xFF00C853), // Green
            Color(0xFFAA00FF), // Violet
            Color(0xFFFFAB00), // Amber
        )
    }
}
