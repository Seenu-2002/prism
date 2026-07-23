package dev.seenu.prism.ui.charts.theme

import dev.seenu.prism.ui.charts.contract.BarGrouping
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class BarGroupingThemeTest {
    @Test
    fun default_isGrouped() {
        DefaultPrismChartTheme().barGrouping shouldBe BarGrouping.Grouped
    }

    @Test
    fun override_isApplied() {
        DefaultPrismChartTheme(barGrouping = BarGrouping.Stacked).barGrouping shouldBe BarGrouping.Stacked
    }
}
