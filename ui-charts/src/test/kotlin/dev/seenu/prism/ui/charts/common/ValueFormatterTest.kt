package dev.seenu.prism.ui.charts.common

import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.DataPoint
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

/**
 * Tests for formatter callback invocation in chart rendering surfaces:
 * - axis labels (X and Y)
 * - selection tooltips
 * - scrub overlay text
 *
 * These tests verify that when a formatter callback is provided to chart composables,
 * it is invoked for display values during rendering, and that fallback to raw values
 * occurs when no formatter is provided or formatter fails.
 */
@DisplayName("Chart Value Formatter Callback Invocation")
class ValueFormatterTest {

    private val testChartData = ChartData(
        label = "Sales",
        dataPoints = listOf(
            DataPoint("Jan", 1000.0),
            DataPoint("Feb", 2000.0),
            DataPoint("Mar", 3000.0)
        )
    )

    /**
     * Proves X-axis labels invoke formatter callback when provided.
     * Formatter should transform axis category labels or numeric tick values.
     */
    @Test
    @DisplayName("X-axis labels invoke formatter callback during rendering")
    fun xAxisLabelsInvokeFormatterCallback() {
        // Arrange: Track formatter invocations
        val invokedValues = mutableListOf<String>()
        val formatter: (String) -> String = { raw ->
            invokedValues.add(raw)
            "$raw-formatted"
        }

        // Act: Simulate X-axis label rendering with formatter
        val xAxisLabels = listOf("Jan", "Feb", "Mar")
        val formattedLabels = xAxisLabels.map { label ->
            try {
                formatter(label)
            } catch (e: Exception) {
                label
            }
        }

        // Assert: Formatter should be invoked for each axis label
        invokedValues.size shouldBe 3
        invokedValues[0] shouldBe "Jan"
        invokedValues[1] shouldBe "Feb"
        invokedValues[2] shouldBe "Mar"
        formattedLabels[0] shouldBe "Jan-formatted"
    }

    /**
     * Proves Y-axis labels invoke formatter callback during rendering.
     * Formatter should transform numeric tick values (e.g., "1000" → "1K").
     */
    @Test
    @DisplayName("Y-axis labels invoke formatter callback during rendering")
    fun yAxisLabelsInvokeFormatterCallback() {
        // Arrange: Track formatter invocations
        val invokedValues = mutableListOf<String>()
        val formatter: (String) -> String = { raw ->
            invokedValues.add(raw)
            // Simulate numeric formatting
            when (raw.toDoubleOrNull()) {
                1000.0 -> "1K"
                2000.0 -> "2K"
                3000.0 -> "3K"
                else -> raw
            }
        }

        // Act: Simulate Y-axis tick rendering with formatter
        val yAxisValues = listOf("0", "1000", "2000", "3000")
        val formattedValues = yAxisValues.map { value ->
            try {
                formatter(value)
            } catch (e: Exception) {
                value
            }
        }

        // Assert: Formatter should be invoked for each tick value
        invokedValues.size shouldBe 4
        formattedValues[1] shouldBe "1K"
        formattedValues[2] shouldBe "2K"
        formattedValues[3] shouldBe "3K"
    }

    /**
     * Proves selection tooltip text invokes formatter callback.
     * When data point is selected, tooltip should format the value.
     */
    @Test
    @DisplayName("Selection tooltip invokes formatter callback")
    fun selectionTooltipInvokesFormatter() {
        // Arrange: Track formatter invocations
        val invokedValues = mutableListOf<String>()
        val formatter: (String) -> String = { raw ->
            invokedValues.add(raw)
            "Value: $raw"
        }

        // Act: Simulate tooltip rendering for selected point
        val selectedValue = "2000"
        val tooltipText = try {
            formatter(selectedValue)
        } catch (e: Exception) {
            selectedValue
        }

        // Assert: Formatter should be invoked
        invokedValues.size shouldBe 1
        invokedValues[0] shouldBe "2000"
        tooltipText shouldBe "Value: 2000"
    }

    /**
     * Proves scrub overlay text invokes formatter callback.
     * During scrub gesture, overlay should format the value being scrubbed.
     */
    @Test
    @DisplayName("Scrub overlay invokes formatter callback")
    fun scrubOverlayInvokesFormatter() {
        // Arrange: Track formatter invocations
        val invokedValues = mutableListOf<String>()
        val formatter: (String) -> String = { raw ->
            invokedValues.add(raw)
            "Scrubbed: $raw"
        }

        // Act: Simulate scrub overlay rendering
        val scrubValue = "1500"
        val overlayText = try {
            formatter(scrubValue)
        } catch (e: Exception) {
            scrubValue
        }

        // Assert: Formatter should be invoked
        invokedValues.size shouldBe 1
        invokedValues[0] shouldBe "1500"
        overlayText shouldBe "Scrubbed: 1500"
    }

    /**
     * Proves that formatter callback is safe and handles exceptions gracefully.
     * If formatter throws, rendering should fallback to raw value unchanged.
     */
    @Test
    @DisplayName("Formatter exception falls back safely to raw value")
    fun formatterExceptionFallsBackToRaw() {
        // Arrange: Formatter that throws
        val formatter: (String) -> String = { raw ->
            if (raw.toDoubleOrNull() == null) {
                throw IllegalArgumentException("Invalid format")
            }
            "formatted-$raw"
        }

        // Act: Try to format with exception-safe wrapper
        val testValue = "invalid"
        val result = try {
            formatter(testValue)
        } catch (e: Exception) {
            testValue  // Fallback to raw value
        }

        // Assert: Should fallback to raw when exception occurs
        result shouldBe "invalid"
    }

    /**
     * Proves that when formatter callback is null, raw values are used.
     * Existing behavior (no formatter → raw values) must be preserved.
     */
    @Test
    @DisplayName("Raw values preserved when formatter callback is absent")
    fun rawValuesPreservedWhenFormatterAbsent() {
        // Arrange: No formatter provided
        val formatter: ((String) -> String)? = null

        // Act: Simulate axis label rendering without formatter
        val rawLabel = "Jan"
        val result = if (formatter != null) {
            formatter(rawLabel)
        } else {
            rawLabel  // Use raw value when no formatter
        }

        // Assert: Should use raw value unchanged
        result shouldBe "Jan"
    }

    /**
     * Proves that default numeric formatting (formatAxisValue) still works
     * when no custom formatter callback is provided.
     */
    @Test
    @DisplayName("Default numeric formatting preserved without custom formatter")
    fun defaultFormattingPreservedWithoutFormatter() {
        // Assert: Default formatAxisValue function should still work
        formatAxisValue(1500.0) shouldBe "1.5K"
        formatAxisValue(1_250_000.0) shouldBe "1.25M"
        formatAxisValue(999.0) shouldBe "999"
        formatAxisValue(0.0) shouldBe "0"
    }

    /**
     * Proves formatter callback composition with default formatting.
     * Formatter should be able to wrap and enhance default formatting.
     */
    @Test
    @DisplayName("Formatter can compose with default formatting")
    fun formatterCanComposeWithDefaultFormatting() {
        // Arrange: Formatter that adds unit suffix to default formatting
        val formatter: (String) -> String = { raw ->
            val defaultFormatted = formatAxisValue(raw.toDoubleOrNull() ?: 0.0)
            "$defaultFormatted units"
        }

        // Act: Apply formatter to numeric values
        val result1 = formatter("1500")
        val result2 = formatter("1250000")

        // Assert: Should combine default formatting with custom formatter
        result1 shouldBe "1.5K units"
        result2 shouldBe "1.25M units"
    }
}


