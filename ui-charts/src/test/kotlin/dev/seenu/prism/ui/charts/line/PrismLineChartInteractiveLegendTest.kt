package dev.seenu.prism.ui.charts.line

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.core.model.DataSeries
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Robolectric tap tests for the interactive legend on [PrismLineChart].
 *
 * Kept in a separate class from Paparazzi tests because Paparazzi and Robolectric load
 * the native layoutlib into separate classloaders, which conflicts when run in the same JVM
 * process class.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class PrismLineChartInteractiveLegendTest {

    @get:Rule
    val rule = createComposeRule()

    private val data = ChartData(
        label = "Sales",
        series = listOf(
            DataSeries("North", listOf(DataPoint("Jan", 100.0), DataPoint("Feb", 150.0))),
            DataSeries("South", listOf(DataPoint("Jan", 80.0), DataPoint("Feb", 60.0)))
        )
    )

    /**
     * Verifies that tapping in the legend area fires [onLegendItemClick] with a series name.
     *
     * The legend row is positioned just below the plot bottom inset. For a 400×300dp canvas at
     * 1× density, the legend sits ~10–20 px above the bottom edge. We tap at y≈280 which lands
     * on the legend row, and at x=60 which covers the first legend item ("North").
     */
    @Test
    fun tapOnLegendItem_firesOnLegendItemClickWithSeriesName() {
        var clicked: String? = null
        rule.setContent {
            PrismLineChart(
                data = data,
                modifier = Modifier.size(400.dp, 300.dp),
                theme = DefaultPrismChartTheme(showLegend = true, animationEnabled = false),
                onLegendItemClick = { clicked = it }
            )
        }
        rule.waitForIdle()
        // Bottom legend row geometry (400×300dp at 1× density):
        //   chartPadding=16, pointSize=7, xLabelHeight≈12, axisLabelGap=4, legendH≈22
        //   bounds.bottom ≈ 300 - 16 - 12 - 4 - 22 = 246
        //   legend topY = bounds.bottom + rowGap*2 = 246 + 8*2 = 262
        //   legend itemH = max(swatch=10, labelH≈12) ≈ 12  → rows: 262..274
        //   bounds.left ≈ 16 + yLabelWidth(~25) = ~41
        //   "North" item starts at x≈41, width ≈ swatch(10) + gap(6) + "North"(~30) = 46 → item rect 41..87
        //   tap at x=60, y=266 should land well within the first legend item.
        rule.onRoot().performTouchInput { click(Offset(60f, 266f)) }
        rule.waitForIdle()
        // Either series name is acceptable depending on exact hit; must be non-null.
        assert(clicked == "North" || clicked == "South") {
            "Expected a legend series name ('North' or 'South'), got $clicked"
        }
    }
}
