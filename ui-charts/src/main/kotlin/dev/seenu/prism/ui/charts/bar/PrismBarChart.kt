package dev.seenu.prism.ui.charts.bar

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.ui.charts.bar.BarChartRenderer.draw
import dev.seenu.prism.ui.charts.bar.BarChartRenderer.drawYAxisPanel
import dev.seenu.prism.ui.charts.common.EmptyChart
import dev.seenu.prism.ui.charts.common.formatAxisValue
import dev.seenu.prism.ui.charts.common.rememberChartAnimationProgress
import dev.seenu.prism.ui.charts.contract.ChartTheme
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
 * - **Legend:** optional row of all category labels; enabled via [ChartTheme.showLegend].
 * - **Scrollable mode:** when [ChartTheme.minBarWidth] `> 0.dp`, bars use a fixed width and
 *   the chart becomes horizontally scrollable with the Y-axis pinned on the left.
 *   When bar count is low, the chart stretches to fill the available width rather than
 *   shrinking to the minimum bar size.
 * - **Pinch-to-zoom:** in scrollable mode, pinching with two fingers adjusts bar width
 *   between `[minBarWidth, minBarWidth × 8]`. Single-finger scroll is unaffected.
 *
 * ## Statelessness
 * The parent is responsible for tracking [selectedDataPoint].
 *
 * ## Empty state
 * When [data.dataPoints] is empty, an [EmptyChart] placeholder is shown.
 *
 * @param data              The [ChartData] to render. Each [DataPoint] becomes one bar.
 * @param modifier          [Modifier] for layout customization.
 * @param theme             The [ChartTheme] controlling all visual properties.
 * @param selectedDataPoint The currently selected [DataPoint], or `null`.
 * @param onDataPointClick  Callback invoked when the user taps a bar. `null` disables tap detection.
 */
@Composable
fun PrismBarChart(
    data: ChartData,
    modifier: Modifier = Modifier,
    theme: ChartTheme = DefaultPrismChartTheme(),
    selectedDataPoint: DataPoint? = null,
    onDataPointClick: ((DataPoint) -> Unit)? = null
) {
    if (data.dataPoints.isEmpty()) {
        EmptyChart(modifier = modifier, theme = theme)
        return
    }

    val textMeasurer = rememberTextMeasurer()
    val animationProgress = rememberChartAnimationProgress(
        enabled = theme.animationEnabled,
        durationMs = theme.animationDurationMs
    )

    // Final (non-animated) bar rects for hit testing.
    val barRects = remember(data.dataPoints) { mutableListOf<Pair<Rect, DataPoint>>() }

    val pointerInputModifier: Modifier = if (onDataPointClick != null) {
        Modifier.pointerInput(data.dataPoints) {
            detectTapGestures { tapOffset ->
                barRects
                    .firstOrNull { (rect, _) -> rect.contains(tapOffset) }
                    ?.let { (_, point) -> onDataPointClick(point) }
            }
        }
    } else Modifier

    val density = LocalDensity.current
    val scrollState = rememberScrollState()
    val minBarWidthPx = with(density) { theme.minBarWidth.toPx() }
    val scrollable = minBarWidthPx > 0f

    if (scrollable) {
        val maxValue = data.dataPoints.maxOf { it.value }.let { if (it <= 0.0) 1.0 else it }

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
        val scaledTheme: ChartTheme = object : ChartTheme by theme {
            override val minBarWidth: Dp get() = with(density) { effectiveBarWidthPx.toDp() }
        }

        // Y-axis panel width — mirrors computeCartesianChartBounds left inset
        val yAxisWidthDp: Dp = with(density) {
            val sample = textMeasurer.measure(formatAxisValue(maxValue), theme.axisLabelStyle)
            (theme.chartPadding.toPx() + sample.size.width + theme.axisLabelGap.toPx()).toDp()
        }

        val barSpacingPx = with(density) { BarChartDefaults.DEFAULT_BAR_SPACING_DP.dp.toPx() }
        val n = data.dataPoints.size
        val contentWidthDp: Dp = with(density) {
            (theme.chartPadding.toPx() + n * effectiveBarWidthPx + (n + 1) * barSpacingPx).toDp()
        }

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
                    minValue = 0.0,
                    maxValue = maxValue,
                    theme = theme,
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
                    object : ChartTheme by theme { override val minBarWidth: Dp get() = 0.dp }
                }

                Box(
                    Modifier
                        .fillMaxSize()
                        .then(if (scrollEnabled) Modifier.horizontalScroll(scrollState) else Modifier)
                ) {
                    Canvas(
                        modifier = Modifier
                            .width(canvasWidth)
                            .fillMaxHeight()
                            .then(pointerInputModifier)
                    ) {
                        draw(
                            data = data,
                            theme = drawTheme,
                            textMeasurer = textMeasurer,
                            animationProgress = animationProgress,
                            selectedDataPoint = selectedDataPoint,
                            barRects = barRects,
                            skipYAxis = true
                        )
                    }
                }
            }
        }
    } else {
        Canvas(
            modifier = modifier
                .fillMaxSize()
                .then(pointerInputModifier)
        ) {
            draw(
                data = data,
                theme = theme,
                textMeasurer = textMeasurer,
                animationProgress = animationProgress,
                selectedDataPoint = selectedDataPoint,
                barRects = barRects
            )
        }
    }
}
