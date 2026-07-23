package dev.seenu.prism.ui.charts.bar

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.unit.Density
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.ui.charts.common.RenderSeries
import dev.seenu.prism.ui.charts.contract.BarGrouping
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTextApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BarChartGeometryTest {

    private val density = Density(1f)
    private val canvas = Size(400f, 300f)

    // A TextMeasurer requires a font/density environment — Robolectric provides it.
    private fun measurer(): TextMeasurer = TextMeasurer(
        defaultFontFamilyResolver = androidx.compose.ui.text.font.createFontFamilyResolver(
            org.robolectric.RuntimeEnvironment.getApplication()
        ),
        defaultDensity = density,
        defaultLayoutDirection = androidx.compose.ui.unit.LayoutDirection.Ltr
    )

    private val twoSeries = listOf(
        RenderSeries("A", Color.Red, listOf(DataPoint("Jan", 10.0), DataPoint("Feb", 20.0)), false),
        RenderSeries("B", Color.Green, listOf(DataPoint("Jan", 5.0), DataPoint("Feb", 15.0)), false)
    )

    @Test
    fun grouped_twoSeriesTwoCategories_producesFourSlots_coloredPerSeries() {
        val theme = DefaultPrismChartTheme(minBarWidth = dpZero(), barGrouping = BarGrouping.Grouped)
        val slots = computeBarLayout(canvas, density, theme, measurer(), twoSeries, multiSeries = true, skipYAxis = false)
        slots shouldHaveSize 4
        // Each series colored consistently; all rounded tops in grouped mode.
        slots.filter { it.point.label == "Jan" }.map { it.color }.toSet() shouldBe setOf(Color.Red, Color.Green)
        slots.all { it.roundedTop } shouldBe true
        slots.all { it.rect.height > 0f } shouldBe true
    }

    @Test
    fun stacked_twoSeries_producesFourSegments_onlyTopRounded_andStacksContiguously() {
        val theme = DefaultPrismChartTheme(minBarWidth = dpZero(), barGrouping = BarGrouping.Stacked)
        val slots = computeBarLayout(canvas, density, theme, measurer(), twoSeries, multiSeries = true, skipYAxis = false)
        slots shouldHaveSize 4
        // For category "Jan": two segments share the same x/width and stack (one's bottom == other's top).
        val jan = slots.filter { it.point.label == "Jan" }.sortedBy { it.rect.top }
        jan shouldHaveSize 2
        jan[0].rect.left shouldBe jan[1].rect.left
        // top segment sits above bottom segment: bottom segment top == top segment bottom
        jan[1].rect.top shouldBe jan[0].rect.bottom
        // exactly one rounded top per category (the topmost segment)
        jan.count { it.roundedTop } shouldBe 1
        jan[0].roundedTop shouldBe true // topmost (smallest top)
    }

    @Test
    fun singleSeries_perCategoryColors_oneSlotPerPoint() {
        val theme = DefaultPrismChartTheme(minBarWidth = dpZero())
        val single = listOf(
            RenderSeries("Sales", theme.colors[0], listOf(DataPoint("Jan", 10.0), DataPoint("Feb", 20.0), DataPoint("Mar", 5.0)), false)
        )
        val slots = computeBarLayout(canvas, density, theme, measurer(), single, multiSeries = false, skipYAxis = false)
        slots shouldHaveSize 3
        // per-category coloring: colors cycle by category index
        slots.map { it.color } shouldBe listOf(theme.colors[0], theme.colors[1], theme.colors[2])
    }

    @Test
    fun empty_returnsEmpty() {
        val theme = DefaultPrismChartTheme()
        computeBarLayout(canvas, density, theme, measurer(), emptyList(), multiSeries = false, skipYAxis = false)
            .shouldHaveSize(0)
    }
}

// helper to express 0.dp without importing dp at call sites above
private fun dpZero() = androidx.compose.ui.unit.Dp(0f)
