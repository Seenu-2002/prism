package dev.seenu.prism.ui.charts.common

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import dev.seenu.prism.ui.charts.contract.LegendPosition
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@OptIn(ExperimentalTextApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LegendGeometryTest {
    @get:Rule
    val rule = org.junit.rules.TestName()

    private val density = Density(1f)
    private fun measurer() = TextMeasurer(
        defaultFontFamilyResolver = createFontFamilyResolver(RuntimeEnvironment.getApplication()),
        defaultDensity = density,
        defaultLayoutDirection = LayoutDirection.Ltr
    )
    private val bounds = ChartBounds(left = 50f, top = 20f, right = 350f, bottom = 250f)
    private val entries = listOf(
        LegendEntry("North", Color.Red),
        LegendEntry("South", Color.Green, enabled = false)
    )

    @Test
    fun bottom_layout_oneRectPerEntry_inReadingOrder() {
        val theme = DefaultPrismChartTheme(legendPosition = LegendPosition.Bottom)
        val rects = computeLegendItemRects(entries, bounds, theme, measurer(), density)
        rects shouldHaveSize 2
        rects.map { it.second.label } shouldBe listOf("North", "South")
        // Bottom row is below the plot:
        rects.all { it.first.top >= bounds.bottom } shouldBe true
    }

    @Test
    fun right_layout_isVerticalStack() {
        val theme = DefaultPrismChartTheme(legendPosition = LegendPosition.Right)
        val rects = computeLegendItemRects(entries, bounds, theme, measurer(), density)
        rects shouldHaveSize 2
        // stacked: second item's top is below the first's
        (rects[1].first.top > rects[0].first.top) shouldBe true
        // to the right of the plot
        rects.all { it.first.left >= bounds.right } shouldBe true
    }
}
