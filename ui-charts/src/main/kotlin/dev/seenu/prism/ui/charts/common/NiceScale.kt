package dev.seenu.prism.ui.charts.common

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/**
 * Data class representing nice scale boundaries for chart axes.
 *
 * The nice scale algorithm generates clean tick boundaries that are human-readable
 * (e.g., 0, 25, 50, 75, 100 instead of 0, 22.86, 45.72, ...). This is based on
 * the D3-standard approach for determining axis ticks.
 *
 * @property niceMax The rounded-up maximum value for the axis.
 * @property ticks A list of tick values from 0 to niceMax, evenly spaced.
 */
internal data class NiceScale(
    val niceMax: Double,
    val ticks: List<Double>
)

/**
 * Computes nice scale boundaries for a given data range.
 *
 * Applies the D3-standard nice scale algorithm to generate clean tick boundaries:
 * 1. Clamps dataMax to 1.0 if <= 0, otherwise uses dataMax; clamps targetCount to 1 minimum
 * 2. Computes roughStep = dataMax / targetCount
 * 3. Extracts magnitude = 10^floor(log10(roughStep))
 * 4. Normalizes by dividing roughStep by magnitude
 * 5. Picks the nice fraction from {1.0, 2.0, 2.5, 5.0, 10.0} using threshold selection:
 *    - If normalized < 1.5 → pick 1.0
 *    - If normalized < 3.0 → pick 2.0
 *    - If normalized < 7.0 → pick 5.0
 *    - Otherwise → pick 10.0
 * 6. Calculates step = fraction × magnitude
 * 7. Rounds up niceMax = ceil(dataMax / step) × step
 * 8. Generates ticks from 0 to niceMax by step
 *
 * @param dataMax The maximum value in the dataset (if <= 0, defaults to 1.0).
 * @param targetCount The desired number of ticks (will be clamped to 1 minimum).
 * @return A NiceScale object containing the rounded niceMax and corresponding tick list.
 */
internal fun computeNiceTicks(dataMax: Double, targetCount: Int): NiceScale {
    val epsilon = 1e-9

    // Step 1: Clamp inputs
    val clampedDataMax = if (dataMax <= 0.0) 1.0 else dataMax
    val clampedTargetCount = maxOf(targetCount, 1)

    // Step 2: Compute rough step
    val roughStep = clampedDataMax / clampedTargetCount

    // Step 3: Extract magnitude
    val magnitude = 10.0.pow(floor(log10(roughStep)))

    // Step 4: Normalize
    val normalized = roughStep / magnitude

    // Step 5: Pick nice fraction based on normalized value using threshold-based selection
    val niceFraction = when {
        normalized < 1.5 -> 1.0
        normalized < 3.0 -> 2.0
        normalized < 7.0 -> 5.0
        else -> 10.0
    }

    // Step 6: Calculate step
    val step = niceFraction * magnitude

    // Step 7: Round up niceMax
    val niceMax = ceil(clampedDataMax / step) * step

    // Step 8: Generate ticks from 0 to niceMax by step
    val ticks = mutableListOf<Double>()
    var current = 0.0
    while (current <= niceMax + epsilon) {
        ticks.add(current)
        current += step
    }

    return NiceScale(
        niceMax = niceMax,
        ticks = ticks
    )
}
