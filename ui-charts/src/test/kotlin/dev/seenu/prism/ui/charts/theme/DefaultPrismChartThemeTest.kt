package dev.seenu.prism.ui.charts.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class DefaultPrismChartThemeTest {

    @Test
    fun defaults_forNewInteractionProperties() {
        val theme = DefaultPrismChartTheme()
        theme.tapHitToleranceDp shouldBe 20.dp
        theme.scrubEnabled shouldBe true
        theme.showScrubCrosshair shouldBe true
        theme.crosshairColor shouldBe Color(0x99000000)
    }

    @Test
    fun overrides_areApplied() {
        val theme = DefaultPrismChartTheme(
            tapHitToleranceDp = 32.dp,
            scrubEnabled = false,
            showScrubCrosshair = false,
            crosshairColor = Color.Red
        )
        theme.tapHitToleranceDp shouldBe 32.dp
        theme.scrubEnabled shouldBe false
        theme.showScrubCrosshair shouldBe false
        theme.crosshairColor shouldBe Color.Red
    }
}
