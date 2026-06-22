package dev.seenu.prism.ui.charts.line

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.unit.toSize
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.ui.charts.common.ChartScrubOverlay
import dev.seenu.prism.ui.charts.common.EmptyChart
import dev.seenu.prism.ui.charts.common.LegendEntry
import dev.seenu.prism.ui.charts.common.ScrubTarget
import dev.seenu.prism.ui.charts.common.computeCartesianChartBounds
import dev.seenu.prism.ui.charts.common.computeLegendItemRects
import dev.seenu.prism.ui.charts.common.findNearestByX
import dev.seenu.prism.ui.charts.common.formatAxisValue
import dev.seenu.prism.ui.charts.common.rememberChartAnimationProgress
import dev.seenu.prism.ui.charts.common.resolveRenderSeries
import dev.seenu.prism.ui.charts.contract.ChartTheme
import dev.seenu.prism.ui.charts.line.LineChartRenderer.draw
import dev.seenu.prism.ui.charts.line.LineChartRenderer.drawYAxisPanel
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme

/**
 * A stateless line chart composable that renders [ChartData] on a Compose Canvas.
 *
 * ## Features
 * - **Animated enter:** all points rise from the X-axis baseline on first composition.
 * - **Axis labels:** Y-axis value ticks (left) and X-axis category labels (bottom).
 * - **Grid lines:** horizontal reference lines across the plot area.
 * - **Area fill:** optional semi-transparent gradient under the line.
 * - **Smooth curves:** optional Catmull-Rom bezier curves via [ChartTheme.smoothCurve].
 * - **Selection highlight:** tapping a point highlights it with an outer ring;
 *   pass the selected point back via [selectedDataPoint] to persist the highlight
 *   across recompositions.
 * - **Tooltip:** a floating label + value tooltip above the selected point when
 *   [ChartTheme.showSelectionTooltip] is `true`.
 * - **Legend:** optional row below the chart; enabled via [ChartTheme.showLegend].
 * - **Interactive legend:** pass [hiddenSeries] + [onLegendItemClick] to toggle series
 *   visibility; tapping a legend item fires [onLegendItemClick] before the data-point tap.
 * - **Multi-series:** when [ChartData.series] is non-empty, each series renders as its own
 *   line in a distinct palette color with a per-series legend entry. With only
 *   [ChartData.dataPoints], renders a single line (unchanged).
 * - **Scrollable mode:** when [ChartTheme.minPointSpacing] `> 0.dp`, the chart becomes
 *   horizontally scrollable with the Y-axis pinned on the left, ensuring points never
 *   appear closer than the specified distance. Stretches to fill when data is sparse.
 * - **Pinch-to-zoom:** in scrollable mode, pinching with two fingers adjusts point spacing
 *   between `[minPointSpacing, minPointSpacing × 8]`. Single-finger scroll is unaffected.
 * - **Scrub tooltip:** long-press then drag shows a floating tooltip that snaps to the nearest point;
 *   controlled by [ChartTheme.scrubEnabled].
 *
 * ## Statelessness
 * This composable owns no business state. The parent is responsible for
 * tracking [selectedDataPoint] (e.g., with `remember { mutableStateOf<DataPoint?>(null) }`).
 *
 * ## Empty state
 * When [data.dataPoints] is empty and all [ChartData.series] are also empty, an [EmptyChart]
 * placeholder is shown automatically.
 *
 * @param data                The [ChartData] to render. Each [DataPoint] becomes a point on the line.
 * @param modifier            [Modifier] for layout customization.
 * @param theme               The [ChartTheme] controlling all visual properties.
 * @param selectedDataPoint   The currently selected [DataPoint], or `null`. Pass the value
 *                            returned by [onDataPointClick] to keep the highlight in sync.
 * @param onDataPointClick    Callback invoked when the user taps near a data point.
 *                            The nearest point within [ChartTheme.tapHitToleranceDp]
 *                            is passed. `null` disables tap detection.
 * @param hiddenSeries        Set of series names that should be excluded from the plotted data.
 *                            Hidden series still appear in the legend, dimmed by
 *                            [ChartTheme.legendDisabledAlpha]. Hoisted — the parent manages state.
 * @param onLegendItemClick   Callback fired when the user taps a legend item. Receives the series
 *                            name. Legend tap takes precedence over data-point tap. `null` disables
 *                            legend tap detection.
 */
@Composable
fun PrismLineChart(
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

    // Shared between gesture handler and draw block — both on the main thread.
    val pointPositions = remember(data) { mutableListOf<Pair<Offset, DataPoint>>() }

    val density = LocalDensity.current
    val tapTolerancePx = with(density) { theme.tapHitToleranceDp.toPx() }

    // Legend hit-test rects: populated via onSizeChanged when onLegendItemClick is non-null.
    val legendItemRects = remember(data, hiddenSeries) { mutableListOf<Pair<Rect, String>>() }

    fun recomputeLegendRects(canvasSize: Size) {
        if (!theme.showLegend || onLegendItemClick == null) { legendItemRects.clear(); return }
        val series = resolveRenderSeries(data, theme.colors, hiddenSeries)
        val entries = if (data.series.isNotEmpty()) {
            series.map { LegendEntry(it.name, it.color, enabled = !it.hidden) }
        } else {
            listOf(LegendEntry(data.label, theme.colors[0]))
        }
        val visibleForBounds = series.filter { !it.hidden && it.dataPoints.isNotEmpty() }
        val maxValue = visibleForBounds.flatMap { it.dataPoints.map { p -> p.value } }
            .maxOrNull() ?: 1.0
        val bounds = computeCartesianChartBounds(
            canvasSize = canvasSize,
            density = density,
            theme = theme,
            textMeasurer = textMeasurer,
            maxValue = maxValue
        )
        val rects = computeLegendItemRects(entries, bounds, theme, textMeasurer, density)
        legendItemRects.clear()
        legendItemRects.addAll(rects.map { it.first to it.second.label })
    }

    val pointerInputModifier: Modifier = if (onDataPointClick != null || onLegendItemClick != null) {
        Modifier.pointerInput(data, hiddenSeries) {
            detectTapGestures { tapOffset ->
                // Legend hit takes precedence over data-point tap.
                val legendHit = legendItemRects.firstOrNull { it.first.contains(tapOffset) }?.second
                if (legendHit != null && onLegendItemClick != null) {
                    onLegendItemClick(legendHit)
                    return@detectTapGestures
                }
                if (onDataPointClick != null) {
                    val nearest = pointPositions.minByOrNull { (pos, _) ->
                        (pos - tapOffset).getDistance()
                    }
                    if (nearest != null &&
                        (nearest.first - tapOffset).getDistance() <= tapTolerancePx
                    ) {
                        onDataPointClick(nearest.second)
                    }
                }
            }
        }
    } else Modifier

    var scrubbed by remember(data) { mutableStateOf<ScrubTarget?>(null) }

    fun resolveScrub(x: Float): ScrubTarget? = findNearestByX(
        elements = pointPositions.map { (offset, _) -> offset.x to offset },
        targetX = x
    )?.let { offset ->
        val point = pointPositions.first { it.first == offset }.second
        ScrubTarget(anchor = offset, point = point)
    }

    val scrubModifier: Modifier = if (theme.scrubEnabled) {
        Modifier.pointerInput(data) {
            detectDragGesturesAfterLongPress(
                onDragStart = { off -> scrubbed = resolveScrub(off.x) },
                onDrag = { change, _ -> change.consume(); scrubbed = resolveScrub(change.position.x) },
                onDragEnd = { scrubbed = null },
                onDragCancel = { scrubbed = null }
            )
        }
    } else Modifier

    val minPointSpacingPx = with(density) { theme.minPointSpacing.toPx() }
    val scrollable = minPointSpacingPx > 0f && data.dataPoints.size > 1

    if (scrollable) {
        val minValue = data.dataPoints.minOf { it.value }
        val maxValue = data.dataPoints.maxOf { it.value }
            .let { if (it == minValue) minValue + 1.0 else it }

        // zoomFactor is clamped to [1, 8]: can zoom in up to 8×, but never shrink below minPointSpacing.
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

        val effectiveSpacingPx = minPointSpacingPx * zoomFactor

        // Y-axis panel width — mirrors computeCartesianChartBounds left inset
        val yAxisWidthDp: Dp = with(density) {
            val sample = textMeasurer.measure(formatAxisValue(maxValue), theme.axisLabelStyle)
            (theme.chartPadding.toPx() + sample.size.width + theme.axisLabelGap.toPx()).toDp()
        }

        // Minimum scrollable content width: padding + (n-1) spacings + padding
        val n = data.dataPoints.size
        val contentWidthDp: Dp = with(density) {
            (theme.chartPadding.toPx() * 2 + (n - 1) * effectiveSpacingPx).toDp()
        }

        val scrollState = rememberScrollState()

        Row(
            modifier = modifier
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
                    minValue = minValue,
                    maxValue = maxValue,
                    theme = theme,
                    textMeasurer = textMeasurer
                )
            }

            // Scrollable line canvas — expands to fill container when content is narrow
            BoxWithConstraints(Modifier.weight(1f)) {
                val availableWidth = maxWidth
                val canvasWidth = maxOf(contentWidthDp, availableWidth)
                val scrollEnabled = contentWidthDp > availableWidth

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
                                .onSizeChanged { recomputeLegendRects(it.toSize()) }
                                .then(pointerInputModifier)
                                .then(scrubModifier)
                        ) {
                            draw(
                                data = data,
                                theme = theme,
                                textMeasurer = textMeasurer,
                                animationProgress = animationProgress,
                                selectedDataPoint = selectedDataPoint,
                                pointPositions = pointPositions,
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
        BoxWithConstraints(modifier = modifier.fillMaxSize()) {
            val canvasWidthPx = constraints.maxWidth.toFloat()
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { recomputeLegendRects(it.toSize()) }
                    .then(pointerInputModifier)
                    .then(scrubModifier)
            ) {
                draw(
                    data = data,
                    theme = theme,
                    textMeasurer = textMeasurer,
                    animationProgress = animationProgress,
                    selectedDataPoint = selectedDataPoint,
                    pointPositions = pointPositions,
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
