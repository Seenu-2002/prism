package dev.seenu.prism.ui.charts.legend

import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.core.model.DataSeries
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class LegendEntriesTest {
    private val theme = DefaultPrismChartTheme()

    @Test
    fun multiSeries_oneEntryPerSeries_hiddenFlagged() {
        val data = ChartData(
            label = "X",
            series = listOf(
                DataSeries("A", listOf(DataPoint("Jan", 1.0))),
                DataSeries("B", listOf(DataPoint("Jan", 2.0)))
            )
        )
        val entries = legendEntriesFor(data, theme, hiddenSeries = setOf("B"))
        entries.map { it.label } shouldBe listOf("A", "B")
        entries.map { it.enabled } shouldBe listOf(true, false)
        entries[0].color shouldBe theme.colors[0]
        entries[1].color shouldBe theme.colors[1]
    }

    @Test
    fun singleSeries_perCategory_forBarLikeData() {
        // Single-series (no data.series): entry per data point (category), colors cycle by index.
        val data = ChartData(
            label = "Sales",
            dataPoints = listOf(DataPoint("Elec", 10.0), DataPoint("Food", 20.0))
        )
        val entries = legendEntriesFor(data, theme, hiddenSeries = setOf("Food"))
        entries.map { it.label } shouldBe listOf("Elec", "Food")
        entries.map { it.enabled } shouldBe listOf(true, false)
        entries.map { it.color } shouldBe listOf(theme.colors[0], theme.colors[1])
    }

    @Test
    fun empty_returnsEmpty() {
        legendEntriesFor(ChartData(label = "E"), theme, emptySet()) shouldBe emptyList()
    }
}
