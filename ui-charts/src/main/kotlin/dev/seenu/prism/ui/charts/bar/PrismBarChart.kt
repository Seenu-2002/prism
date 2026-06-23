package dev.seenu.prism.ui.charts.bar

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.ui.charts.bar.BarChartRenderer.draw
import dev.seenu.prism.ui.charts.bar.BarChartRenderer.drawYAxisPanel
import dev.seenu.prism.ui.charts.common.ChartScrubOverlay
import dev.seenu.prism.ui.charts.common.EmptyChart
import dev.seenu.prism.ui.charts.common.ScrubTarget
import dev.seenu.prism.ui.charts.common.findNearestByX
import dev.seenu.prism.ui.charts.common.formatAxisValue
import dev.seenu.prism.ui.charts.common.rememberChartAnimationProgress
import dev.seenu.prism.ui.charts.common.resolveRenderSeries
import dev.seenu.prism.ui.charts.contract.BarGrouping
import dev.seenu.prism.ui.charts.contract.ChartTheme
import dev.seenu.prism.ui.charts.contract.LegendPosition
import dev.seenu.prism.ui.charts.legend.PrismChartLegend
import dev.seenu.prism.ui.charts.legend.legendEntriesFor
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme

/**
 * A stateless bar chart composable that renders [ChartData] on a Compose Canvas.
 *
 * ## Features
 * - **Animated enter:** bars grow upward from the baseline on first composition.
 * - **Rounded corners:** bar tops are rounded via [ChartTheme.barCornerRadius].
 * - **Axis labels:** Y-axis value ticks and X-axis category labels.
 * - **Per-bar colors:** colors cycle through [ChartTheme.colors].
 * - **Selection highlight:** the selected bar receives a white border ring.
 * - **Tooltip:** a floating label + value tooltip appears above the selected bar
 *   when [ChartTheme.showSelectionTooltip] is `true`.
 * - **Legend:** when [ChartTheme.showLegend] is `true`, a scrollable [PrismChartLegend] is drawn
 *   **outside** the plot area, positioned per [ChartTheme.legendPosition] and flowing per
 *   [ChartTheme.legendOrientation]. Legend tap fires [onLegendItemClick].
 * - **Scrollable mode:** when [ChartTheme.minBarWidth] `> 0.dp`, bars use a fixed width and
 *   the chart becomes horizontally scrollable with the Y-axis pinned on the left.
 *   When bar count is low, the chart stretches to fill the available width rather than
 *   shrinking to the minimum bar size.
 * - **Pinch-to-zoom:** in scrollable mode, pinching with two fingers adjusts bar width
 *   between `[minBarWidth, minBarWidth × 8]`. Single-finger scroll is unaffected.
 * - **Scrub tooltip:** long-press then drag shows a floating tooltip that snaps to the
 *   nearest bar; controlled by [ChartTheme.scrubEnabled].
 * - **Multi-series:** when [ChartData.series] is non-empty, series render as grouped or stacked
 *   bars per [ChartTheme.barGrouping], each series in a distinct color with a per-series legend.
 *   With only [ChartData.dataPoints], renders one per-category bar (unchanged).
 * - **Interactive legend:** pass [hiddenSeries] + [onLegendItemClick] to toggle series
 *   visibility; tapping a [PrismChartLegend] item fires [onLegendItemClick] with the series name.
 *
 * ## Statelessness
 * The parent is responsible for tracking [selectedDataPoint].
 *
 * ## Empty state
 * An [EmptyChart] placeholder is shown only when [data.dataPoints] is empty **and** every
 * [data.series] entry also has empty dataPoints (i.e. the chart has no renderable data at all).
 *
 * @param data                The [ChartData] to render. Each [DataPoint] becomes one bar.
 * @param modifier            [Modifier] for layout customization.
 * @param theme               The [ChartTheme] controlling all visual properties.
 * @param selectedDataPoint   The currently selected [DataPoint], or `null`.
 * @param onDataPointClick    Callback invoked when the user taps a bar. `null` disables tap detection.
 * @param hiddenSeries        Set of series names that should be excluded from the plotted data.
 *                            Hidden series still appear in the legend, dimmed by
 *                            [ChartTheme.legendDisabledAlpha]. Hoisted — the parent manages state.
 * @param onLegendItemClick   Callback fired when the user taps a [PrismChartLegend] item.
 *                            Receives the series name. `null` disables legend tap detection.
 */
@Composable
fun PrismBarChart(
    data: ChartData,
    modifier: Modifier = Modifier,
    theme: ChartTheme = DefaultPrismChartTheme(),
    selectedDataPoint: DataPoint? = null,
    onDataPointClick: ((DataPoint) -> Unit)? = null,
    hiddenSeries: Set<String> = emptySet(),
    onLegendItemClick: ((String) -> Unit)? = null
) {
    if (data.dataPoints.isEmpty() && data.series.all { it.dataPoints.isEmpty() }) {
        EmptyChart(modifier = modifier, theme = theme)
        return
    }

    val textMeasurer = rememberTextMeasurer()
    val animationProgress = rememberChartAnimationProgress(
        enabled = theme.animationEnabled,
        durationMs = theme.animationDurationMs
    )

    // Hit-test rects, keyed on data points and populated exclusively from the layout phase
    // (onSizeChanged). The renderer computes its own local slots via computeBarLayout and does
    // not mutate this list, eliminating any cross-phase write hazard.
    val barRects = remember(data.dataPoints, data.series) { mutableListOf<Pair<Rect, DataPoint>>() }

    val density = LocalDensity.current
    val tapTolerancePx = with(density) { theme.tapHitToleranceDp.toPx() }

    // The Compose legend (below) renders the legend outside the plot. Tell the Canvas to skip its
    // own canvas legend + bounds reserve so the plot fills its cell.
    val plotTheme: ChartTheme = if (theme.showLegend) {
        object : ChartTheme by theme { override val showLegend: Boolean get() = false }
    } else theme

    /**
     * Populates [barRects] with hit-test geometry during the layout phase so that tap
     * hit-testing works without a draw pass (e.g. in Compose unit tests under Robolectric).
     *
     * Uses [computeBarLayout] — the single source of truth for bar geometry — with the correct
     * [skipYAxis] flag for the current layout branch, so rects always match drawn bar positions.
     */
    fun recomputeBarRects(canvasSize: Size, effectiveTheme: ChartTheme, skipYAxis: Boolean) {
        val series = resolveRenderSeries(data, effectiveTheme.colors, hiddenSeries)
            .filter { !it.hidden && it.dataPoints.isNotEmpty() }
        val rects = computeBarLayout(
            canvasSize = canvasSize, density = density, theme = effectiveTheme,
            textMeasurer = textMeasurer, series = series,
            multiSeries = data.series.isNotEmpty(), skipYAxis = skipYAxis
        ).map { it.rect to it.point }
        barRects.clear()
        barRects.addAll(rects)
    }

    val pointerInputModifier: Modifier = if (onDataPointClick != null) {
        Modifier.pointerInput(data.dataPoints, data.series, hiddenSeries) {
            detectTapGestures { tapOffset ->
                val exact = barRects.firstOrNull { (rect, _) -> rect.contains(tapOffset) }?.second
                val hit = exact ?: findNearestByX(
                    elements = barRects.map { (rect, point) -> rect.center.x to point },
                    targetX = tapOffset.x,
                    tolerancePx = tapTolerancePx
                )
                hit?.let(onDataPointClick)
            }
        }
    } else Modifier

    var scrubbed by remember(data.dataPoints, data.series) { mutableStateOf<ScrubTarget?>(null) }

    fun resolveScrub(x: Float): ScrubTarget? = findNearestByX(
        elements = barRects.map { (rect, _) -> rect.center.x to rect },
        targetX = x
    )?.let { rect ->
        val point = barRects.first { it.first == rect }.second
        ScrubTarget(anchor = Offset(rect.center.x, rect.top), point = point)
    }

    val scrubModifier: Modifier = if (theme.scrubEnabled) {
        Modifier.pointerInput(data.dataPoints, data.series) {
            detectDragGesturesAfterLongPress(
                onDragStart = { off -> scrubbed = resolveScrub(off.x) },
                onDrag = { change, _ -> change.consume(); scrubbed = resolveScrub(change.position.x) },
                onDragEnd = { scrubbed = null },
                onDragCancel = { scrubbed = null }
            )
        }
    } else Modifier

    val minBarWidthPx = with(density) { theme.minBarWidth.toPx() }
    val scrollable = minBarWidthPx > 0f

    // Extract the plot content into a lambda; the outer modifier now belongs to the
    // Column/Row legend wrapper (or the plain Box when showLegend = false).
    val plot: @Composable () -> Unit = {
        if (scrollable) {
            val scrollState = rememberScrollState()

            val visibleSeries = resolveRenderSeries(data, plotTheme.colors, hiddenSeries)
                .filter { !it.hidden && it.dataPoints.isNotEmpty() }
            val categoryCount = if (visibleSeries.isEmpty()) 0 else visibleSeries.maxOf { it.dataPoints.size }
            val maxValue = if (visibleSeries.isEmpty()) 1.0 else when (plotTheme.barGrouping) {
                BarGrouping.Grouped ->
                    visibleSeries.flatMap { it.dataPoints.map { p -> p.value } }.maxOrNull() ?: 1.0
                BarGrouping.Stacked ->
                    (0 until categoryCount).maxOf { i -> visibleSeries.sumOf { r -> r.dataPoints.getOrNull(i)?.value ?: 0.0 } }
            }.let { if (it <= 0.0) 1.0 else it }

            // zoomFactor is clamped to [1, 8]: can zoom in up to 8×, but never shrink below minBarWidth.
            var zoomFactor by remember { mutableStateOf(1f) }

            // Two-finger pinch handled here; single-finger scroll handled by horizontalScroll below.
            // Consuming 2-finger events prevents horizontalScroll from interpreting them as drags.
            val pinchZoomModifier = Modifier.pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        if (event.changes.size >= 2) {
                            val zoom = event.calculateZoom()
                            if (zoom != 1f) {
                                zoomFactor = (zoomFactor * zoom).coerceIn(1f, 8f)
                                event.changes.forEach { it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }

            val effectiveBarWidthPx = minBarWidthPx * zoomFactor

            // Pass zoom-adjusted bar width to the renderer via a theme override.
            val scaledTheme: ChartTheme = object : ChartTheme by plotTheme {
                override val minBarWidth: Dp get() = with(density) { effectiveBarWidthPx.toDp() }
            }

            // Y-axis panel width — mirrors computeCartesianChartBounds left inset
            val yAxisWidthDp: Dp = with(density) {
                val sample = textMeasurer.measure(formatAxisValue(maxValue), plotTheme.axisLabelStyle)
                (plotTheme.chartPadding.toPx() + sample.size.width + plotTheme.axisLabelGap.toPx()).toDp()
            }

            val barSpacingPx = with(density) { BarChartDefaults.DEFAULT_BAR_SPACING_DP.dp.toPx() }
            val contentWidthDp: Dp = with(density) {
                (plotTheme.chartPadding.toPx() + categoryCount * effectiveBarWidthPx + (categoryCount + 1) * barSpacingPx).toDp()
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .then(pinchZoomModifier)
            ) {
                // Fixed Y-axis panel
                Canvas(
                    modifier = Modifier
                        .width(yAxisWidthDp)
                        .fillMaxHeight()
                ) {
                    drawYAxisPanel(
                        minValue = 0.0,
                        maxValue = maxValue,
                        theme = plotTheme,
                        textMeasurer = textMeasurer
                    )
                }

                // Scrollable bar canvas — spreads bars proportionally when content is narrow,
                // scrolls with fixed bar width when content overflows.
                BoxWithConstraints(Modifier.weight(1f)) {
                    val availableWidth = maxWidth
                    val canvasWidth = maxOf(contentWidthDp, availableWidth)
                    val scrollEnabled = contentWidthDp > availableWidth

                    // When bars fit without scrolling, override minBarWidth = 0 so the renderer
                    // distributes bars proportionally across the full available width.
                    // When scrolling, use the zoom-adjusted fixed bar width.
                    val drawTheme: ChartTheme = if (scrollEnabled) scaledTheme else {
                        object : ChartTheme by plotTheme { override val minBarWidth: Dp get() = 0.dp }
                    }

                    Box(
                        Modifier
                            .fillMaxSize()
                            .then(if (scrollEnabled) Modifier.horizontalScroll(scrollState) else Modifier)
                    ) {
                        Box(
                            Modifier
                                .width(canvasWidth)
                                .fillMaxHeight()
                        ) {
                            Canvas(
                                modifier = Modifier
                                    .fillMaxSize()
                                    // skipYAxis = true mirrors the draw() call below — required so that
                                    // computeBarLayout suppresses the Y-axis inset in bounds.left, matching
                                    // the renderer's boundsTheme override for this canvas.
                                    .onSizeChanged {
                                        recomputeBarRects(it.toSize(), drawTheme, skipYAxis = true)
                                    }
                                    .then(pointerInputModifier)
                                    .then(scrubModifier)
                            ) {
                                draw(
                                    data = data,
                                    theme = drawTheme,
                                    textMeasurer = textMeasurer,
                                    animationProgress = animationProgress,
                                    selectedDataPoint = selectedDataPoint,
                                    hiddenSeries = hiddenSeries,
                                    scrubAnchorX = scrubbed?.anchor?.x,
                                    skipYAxis = true
                                )
                            }
                            ChartScrubOverlay(
                                target = scrubbed,
                                theme = theme,
                                canvasWidthPx = with(density) { canvasWidth.toPx() }
                            )
                        }
                    }
                }
            }
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val canvasWidthPx = constraints.maxWidth.toFloat()
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        // skipYAxis = false mirrors the draw() call below.
                        .onSizeChanged {
                            recomputeBarRects(it.toSize(), plotTheme, skipYAxis = false)
                        }
                        .then(pointerInputModifier)
                        .then(scrubModifier)
                ) {
                    draw(
                        data = data,
                        theme = plotTheme,
                        textMeasurer = textMeasurer,
                        animationProgress = animationProgress,
                        selectedDataPoint = selectedDataPoint,
                        hiddenSeries = hiddenSeries,
                        scrubAnchorX = scrubbed?.anchor?.x
                    )
                }
                ChartScrubOverlay(
                    target = scrubbed,
                    theme = theme,
                    canvasWidthPx = canvasWidthPx
                )
            }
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
