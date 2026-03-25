package dev.seenu.prism.ui.charts.contract

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp

/**
 * Theme contract for Prism chart composables.
 *
 * All chart composables in `:ui-charts` accept a [ChartTheme] for styling.
 * This ensures charts are fully customizable without any Material3 dependency.
 * Implementations provide colors, dimensions, and text styles.
 *
 * @see dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme
 */
interface ChartTheme {
    /** Primary color palette for data series. */
    val colors: List<Color>
    /** Background color for the chart canvas. */
    val backgroundColor: Color
    /** Color for axis lines and grid lines. */
    val axisColor: Color
    /** Color for axis labels and legend text. */
    val labelColor: Color
    /** Text style for axis labels. */
    val labelStyle: TextStyle
    /** Text style for chart titles. */
    val titleStyle: TextStyle
    /** Stroke width for lines and chart borders. */
    val strokeWidth: Dp
    /** Size of data point indicators. */
    val pointSize: Dp
    /** Padding around the chart content area. */
    val chartPadding: Dp
    /** Whether to show grid lines. */
    val showGridLines: Boolean
    /** Grid line color (used when [showGridLines] is true). */
    val gridColor: Color
}
