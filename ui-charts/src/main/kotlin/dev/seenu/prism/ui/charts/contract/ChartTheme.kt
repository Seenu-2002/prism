package dev.seenu.prism.ui.charts.contract

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Theme contract for all Prism chart composables.
 *
 * Every visual property — colors, dimensions, text styles, and feature flags — is
 * sourced from this interface. Charts have zero hard-coded values; everything is
 * driven through [ChartTheme]. This ensures charts work without any Material3
 * dependency and remain fully customizable.
 *
 * ## Implementing a custom theme
 *
 * ```kotlin
 * val darkTheme = object : ChartTheme {
 *     override val colors = listOf(Color(0xFF80CBC4), Color(0xFFFF8A65))
 *     override val backgroundColor = Color(0xFF121212)
 *     // remaining properties pick up interface defaults
 * }
 * ```
 *
 * For most use cases, prefer copying [dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme]
 * and changing only the properties you need.
 *
 * @see dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme
 */
interface ChartTheme {

    // ── Data series ───────────────────────────────────────────────────────────

    /** Primary color palette for data series. Cycles when series count exceeds palette size. */
    val colors: List<Color>

    // ── Canvas ────────────────────────────────────────────────────────────────

    /** Background color for the chart canvas. */
    val backgroundColor: Color

    /** Outer padding around the entire chart canvas. */
    val chartPadding: Dp

    // ── Axes ──────────────────────────────────────────────────────────────────

    /** Color for axis lines. */
    val axisColor: Color

    /** Stroke width for axis lines and the line-chart path. */
    val strokeWidth: Dp

    /** Whether to draw X-axis category labels below the plot area. Default: `true`. */
    val showXAxisLabels: Boolean get() = true

    /** Whether to draw Y-axis value labels to the left of the plot area. Default: `true`. */
    val showYAxisLabels: Boolean get() = true

    /** Number of Y-axis tick lines (and labels) above the baseline. Default: `5`. */
    val yAxisTickCount: Int get() = 5

    /** Gap between an axis line and its nearest label text. Default: `4.dp`. */
    val axisLabelGap: Dp get() = 4.dp

    /** Text style for both X and Y axis tick labels. */
    val axisLabelStyle: TextStyle get() = TextStyle(fontSize = 10.sp, color = labelColor)

    // ── Grid ──────────────────────────────────────────────────────────────────

    /** Whether to draw horizontal grid lines across the plot area. */
    val showGridLines: Boolean

    /** Color for grid lines. */
    val gridColor: Color

    // ── Labels ────────────────────────────────────────────────────────────────

    /** Color for general label and legend text. */
    val labelColor: Color

    /** Text style used by the empty-state placeholder. */
    val labelStyle: TextStyle

    /** Text style for chart title text. */
    val titleStyle: TextStyle

    // ── Data points ───────────────────────────────────────────────────────────

    /** Diameter of data-point circle indicators on line charts. */
    val pointSize: Dp

    // ── Selection / highlight ─────────────────────────────────────────────────

    /**
     * Color of the outer ring drawn around a selected data point or bar border.
     * Default: `Color.White`, which contrasts well on any palette color.
     */
    val highlightColor: Color get() = Color.White

    /** Stroke width of the selection highlight ring. Default: `2.dp`. */
    val highlightStrokeWidth: Dp get() = 2.dp

    // ── Animation ─────────────────────────────────────────────────────────────

    /** Whether to animate the chart on first render. Default: `true`. */
    val animationEnabled: Boolean get() = true

    /** Duration of the enter animation in milliseconds. Default: `600`. */
    val animationDurationMs: Int get() = 600

    // ── Legend ────────────────────────────────────────────────────────────────

    /** Whether to draw a legend row below the plot area. Default: `false`. */
    val showLegend: Boolean get() = false

    /** Side length of the color-swatch square in the legend. Default: `10.dp`. */
    val legendSwatchSize: Dp get() = 10.dp

    /** Gap between a legend swatch and its label text. Default: `6.dp`. */
    val legendSwatchLabelGap: Dp get() = 6.dp

    /** Horizontal gap between adjacent legend items. Default: `16.dp`. */
    val legendItemSpacing: Dp get() = 16.dp

    /** Text style for legend item labels. */
    val legendLabelStyle: TextStyle get() = TextStyle(fontSize = 11.sp, color = labelColor)

    /** Side of the plot area on which to draw the legend. Default: [LegendPosition.Bottom]. */
    val legendPosition: LegendPosition get() = LegendPosition.Bottom

    /** Opacity applied to a disabled (hidden) legend item's swatch and label. Default: `0.35f`. */
    val legendDisabledAlpha: Float get() = 0.35f

    /** Flow direction of legend items, independent of [legendPosition]. Default: [LegendOrientation.Horizontal]. */
    val legendOrientation: LegendOrientation get() = LegendOrientation.Horizontal

    /**
     * Maximum extent of the legend region along the axis perpendicular to the plot
     * (height for Top/Bottom, width for Left/Right). The legend scrolls beyond this so it
     * never starves the plot. Default: `160.dp`.
     */
    val legendMaxExtentDp: Dp get() = 160.dp

    // ── Line chart extras ─────────────────────────────────────────────────────

    /** Whether to fill the area under the line with a semi-transparent gradient. Default: `false`. */
    val showAreaFill: Boolean get() = false

    /** Alpha applied to the line-chart area fill (0f = transparent, 1f = opaque). Default: `0.25f`. */
    val areaFillAlpha: Float get() = 0.25f

    /** Draw smooth Catmull-Rom bezier curves instead of straight line segments. Default: `false`. */
    val smoothCurve: Boolean get() = false

    /**
     * Minimum spacing between consecutive data points on the line chart. `0.dp` = proportional
     * fill (current behaviour). When > `0.dp`, the chart becomes horizontally scrollable with the
     * Y-axis pinned on the left, ensuring points never appear closer than this distance.
     * Supports pinch-to-zoom. Default: `0.dp`.
     */
    val minPointSpacing: Dp get() = 0.dp

    // ── Bar chart extras ──────────────────────────────────────────────────────

    /** Rounded corner radius applied to bar tops. Default: `4.dp`. */
    val barCornerRadius: Dp get() = 4.dp

    /**
     * Minimum bar width. `0.dp` = auto-fill (proportional, current behaviour).
     * When > `0.dp`, bars use this fixed width and the chart becomes horizontally scrollable.
     * Default: `0.dp`.
     */
    val minBarWidth: Dp get() = 0.dp

    /**
     * Multi-series bar layout: [BarGrouping.Grouped] (side-by-side) or
     * [BarGrouping.Stacked]. No effect on single-series data. Default: [BarGrouping.Grouped].
     */
    val barGrouping: BarGrouping get() = BarGrouping.Grouped

    // ── Pie / donut chart extras ──────────────────────────────────────────────

    /**
     * Fraction of the outer radius to cut out for a donut hole.
     * - `0f` = full pie (default)
     * - `0.5f` = donut with a hole of 50% of the outer radius
     */
    val donutFraction: Float get() = 0f

    /** Angular gap between adjacent pie slices in degrees. Default: `1f`. */
    val sliceGapDegrees: Float get() = 1f

    // ── Table chart ───────────────────────────────────────────────────────────

    /** Background color for the table header row. Default: `Color(0xFFF5F5F5)`. */
    val tableHeaderBackgroundColor: Color get() = Color(0xFFF5F5F5)

    /** Color for the thick bottom border beneath the table header. Default: `Color(0xFF9E9E9E)`. */
    val tableHeaderBorderColor: Color get() = Color(0xFF9E9E9E)

    /** Color for vertical column-separator lines inside the table. Default: `Color(0xFFE0E0E0)`. */
    val tableCellBorderColor: Color get() = Color(0xFFE0E0E0)

    /** Alternate (odd-row) background color for table row striping. Default: `Color(0xFFFAFAFA)`. */
    val tableRowAltBackgroundColor: Color get() = Color(0xFFFAFAFA)

    /** Background color applied to the currently-selected table row. Default: `Color(0xFFE8EAF6)`. */
    val tableSelectedRowBackgroundColor: Color get() = Color(0xFFE8EAF6)

    // ── Interaction ───────────────────────────────────────────────────────────

    /**
     * Maximum tap/scrub distance (by x) that still registers a hit on a data
     * element. Used by line-chart point hit-testing and the bar-chart
     * nearest-bar tap fallback. Default: `20.dp`.
     */
    val tapHitToleranceDp: Dp get() = 20.dp

    /**
     * Enables the long-press-then-drag "scrub" tooltip on line and bar charts.
     * When `true`, holding then dragging shows a floating tooltip that snaps to
     * the nearest element under the finger. Default: `true`.
     */
    val scrubEnabled: Boolean get() = true

    /**
     * Whether to draw a vertical crosshair line at the scrubbed x position while
     * scrubbing. Default: `true`.
     */
    val showScrubCrosshair: Boolean get() = true

    /** Color of the scrub crosshair line. Default: `Color(0x99000000)` (≈60% black). */
    val crosshairColor: Color get() = Color(0x99000000)

    // ── Tooltip ───────────────────────────────────────────────────────────────

    /** Show a label + value tooltip above the selected element. Default: `true`. */
    val showSelectionTooltip: Boolean get() = true

    /** Background fill color of the selection tooltip. Default: `Color(0xFF212121)`. */
    val tooltipBackgroundColor: Color get() = Color(0xFF212121)

    /** Text color used inside the selection tooltip. Default: `Color.White`. */
    val tooltipTextColor: Color get() = Color.White

    /** Corner radius of the selection tooltip background. Default: `6.dp`. */
    val tooltipCornerRadius: Dp get() = 6.dp
}
