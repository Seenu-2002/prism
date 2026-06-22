package dev.seenu.prism.ui.charts.theme

import androidx.compose.ui.unit.dp
import dev.seenu.prism.ui.charts.contract.LegendOrientation
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class LegendOrientationThemeTest {
    @Test
    fun defaults() {
        val t = DefaultPrismChartTheme()
        t.legendOrientation shouldBe LegendOrientation.Horizontal
        t.legendMaxExtentDp shouldBe 160.dp
    }

    @Test
    fun overrides() {
        val t = DefaultPrismChartTheme(legendOrientation = LegendOrientation.Vertical, legendMaxExtentDp = 200.dp)
        t.legendOrientation shouldBe LegendOrientation.Vertical
        t.legendMaxExtentDp shouldBe 200.dp
    }
}
