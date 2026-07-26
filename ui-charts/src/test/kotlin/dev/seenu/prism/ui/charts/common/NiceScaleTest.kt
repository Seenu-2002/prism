package dev.seenu.prism.ui.charts.common

import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import kotlin.math.abs

class NiceScaleTest {

    @Test
    fun testSimplePowerOf10() {
        // Classic: 100.0 produces clean ticks (threshold-based fraction selection)
        // roughStep = 100/4 = 25, magnitude = 10, normalized = 2.5
        // Since 1.5 <= 2.5 < 3.0, we pick fraction = 2.0
        // So ticks are [0, 20, 40, 60, 80, 100]
        val result = computeNiceTicks(dataMax = 100.0, targetCount = 4)
        result.ticks shouldBe listOf(0.0, 20.0, 40.0, 60.0, 80.0, 100.0)
        result.niceMax shouldBe 100.0
    }

    @Test
    fun testSmallValues() {
        // Small values should still produce valid ticks in range [0, niceMax]
        val result = computeNiceTicks(dataMax = 0.5, targetCount = 5)
        result.ticks.shouldNotBeEmpty()
        result.ticks.first() shouldBe 0.0
        result.ticks.last() shouldBe result.niceMax
        (result.niceMax >= 0.5) shouldBe true
        result.ticks.all { it >= 0.0 && it <= result.niceMax } shouldBe true
    }

    @Test
    fun testZeroDataMax() {
        // Zero should be clamped to niceMax = 1.0
        val result = computeNiceTicks(dataMax = 0.0, targetCount = 5)
        result.niceMax shouldBe 1.0
        result.ticks.shouldNotBeEmpty()
        result.ticks.last() shouldBe 1.0
    }

    @Test
    fun testNegativeDataMax() {
        // Negative should be clamped to niceMax = 1.0
        val result = computeNiceTicks(dataMax = -100.0, targetCount = 5)
        result.niceMax shouldBe 1.0
        result.ticks.shouldNotBeEmpty()
        result.ticks.last() shouldBe 1.0
    }

    @Test
    fun testInvalidTargetCount() {
        // targetCount = 0 should be coerced to at least 1, producing valid ticks
        val result = computeNiceTicks(dataMax = 100.0, targetCount = 0)
        result.ticks.shouldNotBeEmpty()
        result.ticks.first() shouldBe 0.0
        result.ticks.last() shouldBe result.niceMax
    }

    @Test
    fun testLargeNumbers() {
        // Large numbers like 123456.789 should produce monotonic ticks
        val result = computeNiceTicks(dataMax = 123456.789, targetCount = 5)
        result.ticks.shouldNotBeEmpty()
        result.ticks.first() shouldBe 0.0
        result.ticks.last() shouldBe result.niceMax
        // Verify all ticks are monotonically increasing
        for (i in 0 until result.ticks.size - 1) {
            (result.ticks[i] < result.ticks[i + 1]) shouldBe true
        }
    }

    @Test
    fun testTicksAreMonotonic() {
        // For various inputs, ticks should always be strictly monotonically increasing
        val testCases = listOf(
            100.0, 0.5, 1.0, 1000.0, 12345.6, 999.999, 0.00001
        )
        for (dataMax in testCases) {
            val result = computeNiceTicks(dataMax = dataMax, targetCount = 5)
            for (i in 0 until result.ticks.size - 1) {
                (result.ticks[i] < result.ticks[i + 1]) shouldBe true
            }
        }
    }

    @Test
    fun testTickCountReasonable() {
        // For targetCount = 5, tick count should be in reasonable range [4, 7]
        val result = computeNiceTicks(dataMax = 100.0, targetCount = 5)
        (result.ticks.size in 4..7) shouldBe true
    }

    @Test
    fun testFirstTickIsZero() {
        // Ticks should always start at 0.0
        val testCases = listOf(100.0, 0.5, 1000.0, 0.001, 999999.9)
        for (dataMax in testCases) {
            val result = computeNiceTicks(dataMax = dataMax, targetCount = 5)
            result.ticks.first() shouldBe 0.0
        }
    }

    @Test
    fun testLastTickEqualsNiceMax() {
        // Last tick should always equal niceMax
        val testCases = listOf(100.0, 0.5, 1000.0, 0.001, 999999.9)
        for (dataMax in testCases) {
            val result = computeNiceTicks(dataMax = dataMax, targetCount = 5)
            // Use approximate comparison to handle floating-point rounding
            val lastTick = result.ticks.last()
            (abs(lastTick - result.niceMax) < 1e-9) shouldBe true
        }
    }

    @Test
    fun testDeterministic() {
        // Same inputs should always produce same outputs
        val dataMax = 123.456
        val targetCount = 5
        val result1 = computeNiceTicks(dataMax = dataMax, targetCount = targetCount)
        val result2 = computeNiceTicks(dataMax = dataMax, targetCount = targetCount)
        result1.niceMax shouldBe result2.niceMax
        result1.ticks shouldBe result2.ticks
    }
}
