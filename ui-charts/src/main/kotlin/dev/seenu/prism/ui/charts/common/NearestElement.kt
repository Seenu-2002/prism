package dev.seenu.prism.ui.charts.common

import kotlin.math.abs

/**
 * Returns the payload of the element whose x-coordinate is closest to [targetX].
 *
 * Shared by line-chart point hit-testing, the bar-chart nearest-bar tap fallback,
 * and the scrub gesture. Only the x-axis distance is considered.
 *
 * @param elements    List of `(centerX, payload)` pairs.
 * @param targetX     The x-coordinate to match against (e.g., a tap/drag position).
 * @param tolerancePx When non-null, the nearest element is returned only if its x is
 *                    within this many pixels of [targetX]; otherwise `null`. When
 *                    `null`, the nearest element is always returned (if any exist).
 * @return The nearest payload, or `null` if [elements] is empty or nothing is in range.
 */
internal fun <T> findNearestByX(
    elements: List<Pair<Float, T>>,
    targetX: Float,
    tolerancePx: Float? = null
): T? {
    val nearest = elements.minByOrNull { (x, _) -> abs(x - targetX) } ?: return null
    if (tolerancePx != null && abs(nearest.first - targetX) > tolerancePx) return null
    return nearest.second
}
