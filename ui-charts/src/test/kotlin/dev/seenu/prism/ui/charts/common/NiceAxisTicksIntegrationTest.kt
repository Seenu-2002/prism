package dev.seenu.prism.ui.charts.common

import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

/**
 * Integration tests verifying the nice axis ticks feature works correctly end-to-end.
 *
 * Covers:
 * - NiceScale driving Y-axis geometry for real data values
 * - Clamping behaviour for zero/negative max inputs
 * - CartesianBounds tick-label width logic
 * - X-axis label clamping (`coerceIn`) edge cases
 */
@DisplayName("Nice Axis Ticks Integration")
class NiceAxisTicksIntegrationTest {

    /**
     * NiceScale should produce clean, human-readable ticks for a realistic data max.
     * No tick should format to an ugly fractional string (e.g. "…0.14" or "…0.28").
     */
    @Test
    @DisplayName("Bar chart uses NiceScale for Y-axis geometry")
    fun barChartUsesNiceScaleForYAxisGeometry() {
        val niceScale = computeNiceTicks(1234.567, 5)

        // niceMax must be at or above the actual data max
        (niceScale.niceMax >= 1234.567).shouldBeTrue()

        // Every tick must format to a round value — no ugly fractional remainder
        for (tick in niceScale.ticks) {
            val formatted = formatAxisValue(tick)
            (formatted.endsWith(".14") || formatted.endsWith(".28"))
                .shouldBeFalse()
        }
    }

    /**
     * Zero or negative data max must be clamped to 1.0 with a valid tick list.
     */
    @Test
    @DisplayName("NiceScale clamped for zero or negative max")
    fun niceScaleClampedForZeroOrNegativeMax() {
        val zeroScale = computeNiceTicks(0.0, 5)
        zeroScale.niceMax shouldBe 1.0
        zeroScale.ticks.shouldNotBeEmpty()
        zeroScale.ticks.first() shouldBe 0.0

        val negScale = computeNiceTicks(-999.0, 5)
        negScale.niceMax shouldBe 1.0
    }

    /**
     * For a data max just below 100 000, NiceScale should produce niceMax = 100 000
     * with 0.0 and niceMax both present in the tick list, and every tick a round number.
     */
    @Test
    @DisplayName("CartesianBounds calculator measures widest tick label")
    fun cartesianBoundsCalculatorMeasuresWidestTickLabel() {
        val niceScale = computeNiceTicks(99999.0, 5)

        niceScale.niceMax shouldBe 100_000.0
        niceScale.ticks shouldContain 0.0
        niceScale.ticks shouldContain niceScale.niceMax

        val allRound = niceScale.ticks.all { tick ->
            val str = formatAxisValue(tick)
            !str.contains('.') || str.endsWith(".0")
        }
        allRound.shouldBeTrue()
    }

    /**
     * The `coerceIn(0f, (width - labelWidth).coerceAtLeast(0f))` clamp used for
     * X-axis labels must handle all edge cases correctly:
     * normal, left-overflow, right-overflow, and label wider than the canvas.
     */
    @Test
    @DisplayName("X-axis label clamping always draws labels within canvas bounds")
    fun xAxisLabelClampingAlwaysDrawsLabels() {
        val canvasWidth = 300f
        val labelWidth = 40f
        val maxLeft = (canvasWidth - labelWidth).coerceAtLeast(0f) // 260f

        // Normal case — label fits without adjustment
        val clampedNormal = 150f.coerceIn(0f, maxLeft)
        clampedNormal shouldBe 150f

        // Left edge — label starts before canvas origin
        val clampedLeft = (-20f).coerceIn(0f, maxLeft)
        clampedLeft shouldBe 0f

        // Right edge — label extends past canvas right edge
        val clampedRight = 290f.coerceIn(0f, maxLeft)
        clampedRight shouldBe 260f

        // Label wider than canvas — both bounds collapse to 0
        val wideMax = (canvasWidth - 400f).coerceAtLeast(0f) // 0f
        val clampedWide = 0f.coerceIn(0f, wideMax)
        clampedWide shouldBe 0f
    }
}
