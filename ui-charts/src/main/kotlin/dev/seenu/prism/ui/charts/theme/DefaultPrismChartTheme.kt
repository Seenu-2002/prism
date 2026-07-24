package dev.seenu.prism.ui.charts.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.seenu.prism.ui.charts.contract.BarGrouping
import dev.seenu.prism.ui.charts.contract.ChartTheme
import dev.seenu.prism.ui.charts.contract.LegendOrientation
import dev.seenu.prism.ui.charts.contract.LegendPosition

/**
 * Default [ChartTheme] implementation for Prism charts.
 *
 * Provides a clean, modern color palette and sensible defaults for all chart
 * dimensions, text styles, and feature flags. Zero Material3 dependency.
 *
 * ## Customization
 *
 * Pass only the parameters you want to change:
 *
 * ```kotlin
 * val darkTheme = DefaultPrismChartTheme(
 *     backgroundColor = Color(0xFF1E1E1E),
 *     colors = listOf(Color(0xFF80CBC4), Color(0xFFFFCC02)),
 *     showAreaFill = true,
 *     animationDurationMs = 400
 * )
 * ```
 *
 * @param colors             Data-series color palette. Cycles when series count > palette size.
 * @param backgroundColor    Canvas background color.
 * @param axisColor          Color for axis lines.
 * @param labelColor         Color for general labels and legend text.
 * @param labelStyle         Text style for the empty-state placeholder.
 * @param titleStyle         Text style for chart title text.
 * @param axisLabelStyle     Text style for axis tick labels.
 * @param strokeWidth        Stroke width for axis lines and the line-chart path.
 * @param pointSize          Diameter of data-point circles on line charts.
 * @param chartPadding       Outer padding around the entire chart.
 * @param showGridLines      Whether to draw horizontal grid lines.
 * @param gridColor          Grid line color.
 * @param showXAxisLabels    Whether to draw X-axis category labels.
 * @param showYAxisLabels    Whether to draw Y-axis value tick labels.
 * @param yAxisTickCount     Number of Y-axis ticks above the baseline.
 * @param axisLabelGap       Gap between an axis line and its label text.
 * @param highlightColor     Color of the selection highlight ring.
 * @param highlightStrokeWidth Stroke width of the selection ring.
 * @param animationEnabled   Whether to animate charts on first render.
 * @param animationDurationMs Duration of the enter animation in ms.
 * @param showLegend         Whether to draw a legend below the chart.
 * @param legendSwatchSize   Side length of the legend color swatch.
 * @param legendSwatchLabelGap Gap between swatch and label.
 * @param legendItemSpacing  Horizontal gap between legend items.
 * @param legendLabelStyle   Text style for legend item labels.
 * @param legendPosition Side of the plot on which the legend is drawn.
 * @param legendDisabledAlpha    Opacity for a disabled (hidden) legend item's swatch and label.
 * @param legendOrientation      Flow direction of legend items.
 * @param legendMaxExtentDp      Max legend region extent before it scrolls.
 * @param showAreaFill           Whether to fill the area under the line.
 * @param areaFillAlpha          Alpha for the area fill.
 * @param smoothCurve            Draw smooth Catmull-Rom bezier curves on line charts.
 * @param minPointSpacing        Minimum spacing between consecutive line chart points; `0.dp` = proportional fill.
 * @param barCornerRadius        Rounded corner radius for bar tops.
 * @param minBarWidth            Minimum bar width; `0.dp` = auto-fill (proportional).
 * @param barGrouping            Multi-series bar layout (Grouped or Stacked).
 * @param donutFraction          Donut hole fraction (0 = pie, 0.5 = half-radius hole).
 * @param sliceGapDegrees        Angular gap between pie slices.
 * @param showSelectionTooltip   Show a value tooltip above the selected element.
 * @param tooltipBackgroundColor Background color of the selection tooltip.
 * @param tooltipTextColor       Text color inside the selection tooltip.
 * @param tooltipCornerRadius    Corner radius of the selection tooltip.
 * @param tableHeaderBackgroundColor Background color for the table header row.
 * @param tableHeaderBorderColor     Color for the thick border below the table header.
 * @param tableCellBorderColor       Color for vertical column separators in the table.
 * @param tableRowAltBackgroundColor Alternate row background for striped table appearance.
 * @param tableSelectedRowBackgroundColor Background of the currently-selected table row.
 * @param tapHitToleranceDp      Max tap/scrub hit distance (by x) on data elements.
 * @param scrubEnabled           Enables long-press-drag scrub tooltip on line/bar.
 * @param showScrubCrosshair     Draw a vertical crosshair at the scrub x.
 * @param crosshairColor         Color of the scrub crosshair line.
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
    override val axisLabelStyle: TextStyle = TextStyle(
        fontSize = 10.sp,
        color = Color(0xFF757575)
    ),
    override val strokeWidth: Dp = 2.dp,
    override val pointSize: Dp = 7.dp,
    override val chartPadding: Dp = 16.dp,
    override val showGridLines: Boolean = true,
    override val gridColor: Color = Color(0xFFE0E0E0),
    override val showXAxisLabels: Boolean = true,
    override val showYAxisLabels: Boolean = true,
    override val yAxisTickCount: Int = 5,
    override val axisLabelGap: Dp = 4.dp,
    override val highlightColor: Color = Color.White,
    override val highlightStrokeWidth: Dp = 2.dp,
    override val animationEnabled: Boolean = true,
    override val animationDurationMs: Int = 600,
    override val showLegend: Boolean = false,
    override val legendSwatchSize: Dp = 10.dp,
    override val legendSwatchLabelGap: Dp = 6.dp,
    override val legendItemSpacing: Dp = 16.dp,
    override val legendLabelStyle: TextStyle = TextStyle(
        fontSize = 11.sp,
        color = Color(0xFF616161)
    ),
    override val legendPosition: LegendPosition = LegendPosition.Bottom,
    override val legendDisabledAlpha: Float = 0.35f,
    override val legendOrientation: LegendOrientation = LegendOrientation.Horizontal,
    override val legendMaxExtentDp: Dp = 160.dp,
    override val showAreaFill: Boolean = false,
    override val areaFillAlpha: Float = 0.25f,
    override val smoothCurve: Boolean = false,
    override val minPointSpacing: Dp = 0.dp,
    override val barCornerRadius: Dp = 4.dp,
    override val minBarWidth: Dp = 12.dp,
    override val barGrouping: BarGrouping = BarGrouping.Grouped,
    override val donutFraction: Float = 0f,
    override val sliceGapDegrees: Float = 1f,
    override val tableHeaderBackgroundColor: Color = Color(0xFFF5F5F5),
    override val tableHeaderBorderColor: Color = Color(0xFF9E9E9E),
    override val tableCellBorderColor: Color = Color(0xFFE0E0E0),
    override val tableRowAltBackgroundColor: Color = Color(0xFFFAFAFA),
    override val tableSelectedRowBackgroundColor: Color = Color(0xFFE8EAF6),
    override val showSelectionTooltip: Boolean = true,
    override val tooltipBackgroundColor: Color = Color(0xFF212121),
    override val tooltipTextColor: Color = Color.White,
    override val tooltipCornerRadius: Dp = 6.dp,
    override val tapHitToleranceDp: Dp = 20.dp,
    override val scrubEnabled: Boolean = true,
    override val showScrubCrosshair: Boolean = true,
    override val crosshairColor: Color = Color(0x99000000)
) : ChartTheme {

    companion object {
        /** Default 8-color accessible palette for data series. */
        val defaultColors: List<Color> = listOf(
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
