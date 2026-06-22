package dev.seenu.prism.ui.charts.theme

import androidx.compose.ui.unit.dp
import dev.seenu.prism.ui.charts.contract.LegendPosition
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class LegendPositionThemeTest {
    @Test
    fun defaults() {
        val t = DefaultPrismChartTheme()
        t.legendPosition shouldBe LegendPosition.Bottom
        t.legendWidth shouldBe 96.dp
    }

    @Test
    fun overrides() {
        val t = DefaultPrismChartTheme(legendPosition = LegendPosition.Right, legendWidth = 120.dp)
        t.legendPosition shouldBe LegendPosition.Right
        t.legendWidth shouldBe 120.dp
    }
}
