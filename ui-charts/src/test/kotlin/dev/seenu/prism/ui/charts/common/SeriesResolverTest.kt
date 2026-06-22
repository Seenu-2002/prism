package dev.seenu.prism.ui.charts.common

import androidx.compose.ui.graphics.Color
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.core.model.DataSeries
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class SeriesResolverTest {

    private val colors = listOf(Color.Red, Color.Green)

    @Test
    fun multiSeries_oneRenderSeriesPerDataSeries_withCyclingColors() {
        val data = ChartData(
            label = "Sales",
            series = listOf(
                DataSeries("A", listOf(DataPoint("Jan", 1.0))),
                DataSeries("B", listOf(DataPoint("Jan", 2.0))),
                DataSeries("C", listOf(DataPoint("Jan", 3.0)))
            )
        )
        val result = resolveRenderSeries(data, colors, emptySet())
        result.map { it.name } shouldBe listOf("A", "B", "C")
        result.map { it.color } shouldBe listOf(Color.Red, Color.Green, Color.Red) // cycles
        result.all { !it.hidden } shouldBe true
    }

    @Test
    fun singleSeries_fallsBackToDataPoints_withLabelName() {
        val data = ChartData(
            label = "Expenses",
            dataPoints = listOf(DataPoint("Jan", 10.0), DataPoint("Feb", 20.0))
        )
        val result = resolveRenderSeries(data, colors, emptySet())
        result.size shouldBe 1
        result[0].name shouldBe "Expenses"
        result[0].color shouldBe Color.Red
        result[0].dataPoints.size shouldBe 2
        result[0].hidden shouldBe false
    }

    @Test
    fun hiddenSeries_areFlaggedButRetained() {
        val data = ChartData(
            label = "Sales",
            series = listOf(
                DataSeries("A", listOf(DataPoint("Jan", 1.0))),
                DataSeries("B", listOf(DataPoint("Jan", 2.0)))
            )
        )
        val result = resolveRenderSeries(data, colors, setOf("B"))
        result.map { it.name } shouldBe listOf("A", "B")
        result.map { it.hidden } shouldBe listOf(false, true)
    }

    @Test
    fun emptyColors_throws() {
        shouldThrow<IllegalArgumentException> {
            resolveRenderSeries(
                ChartData(label = "X", dataPoints = listOf(DataPoint("a", 1.0))),
                colors = emptyList(),
                hiddenSeries = emptySet()
            )
        }
    }
}
