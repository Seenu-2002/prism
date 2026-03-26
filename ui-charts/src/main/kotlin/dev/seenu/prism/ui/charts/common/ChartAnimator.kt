package dev.seenu.prism.ui.charts.common

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * Returns a [Float] in `[0f, 1f]` that animates from `0f` to `1f` on first composition.
 *
 * When [enabled] is `false`, returns `1f` immediately with zero overhead.
 * The animation runs once per composition lifecycle; it does not restart when
 * [data] changes. To restart animation on data change, hoist this call with a
 * key-change via `key(data) { PrismLineChart(...) }` in the parent composable.
 *
 * ## Per-chart usage
 * - **Line chart:** multiply each point's `Y` offset from the baseline by `progress`.
 * - **Bar chart:** multiply each bar's height by `progress`.
 * - **Pie chart:** multiply each slice's sweep angle by `progress`.
 *
 * @param enabled    Whether to animate. Pass [ChartTheme.animationEnabled].
 * @param durationMs Total duration in milliseconds. Pass [ChartTheme.animationDurationMs].
 * @return           Animation progress in `[0f, 1f]`.
 */
@Composable
internal fun rememberChartAnimationProgress(
    enabled: Boolean,
    durationMs: Int
): Float {
    if (!enabled) return 1f

    var targetProgress by remember { mutableFloatStateOf(0f) }
    val progress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing),
        label = "chartProgress"
    )
    LaunchedEffect(Unit) {
        targetProgress = 1f
    }
    return progress
}
