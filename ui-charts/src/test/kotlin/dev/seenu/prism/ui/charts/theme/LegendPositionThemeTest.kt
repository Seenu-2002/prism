package dev.seenu.prism.ui.charts.theme

import dev.seenu.prism.ui.charts.contract.LegendPosition
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class LegendPositionThemeTest {
    @Test
    fun defaults() {
        val t = DefaultPrismChartTheme()
        t.legendPosition shouldBe LegendPosition.Bottom
    }

    @Test
    fun overrides() {
        val t = DefaultPrismChartTheme(legendPosition = LegendPosition.Right)
        t.legendPosition shouldBe LegendPosition.Right
    }
}
