package dev.seenu.prism.ui.charts.bar

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
 * Robolectric tap tests for the interactive legend on [PrismBarChart].
 *
 * The legend is rendered as a [PrismChartLegend] Compose component outside the plot.
 * Items carry [BasicText] semantics, so they are found and clicked via [onNodeWithText].
 *
 * Kept in a separate class from Paparazzi snapshot tests because Paparazzi and Robolectric
 * load the native layoutlib into separate classloaders, which conflicts when run in the same
 * JVM process class.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class PrismBarChartInteractiveLegendTest {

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
     * Verifies that tapping a [PrismChartLegend] item in [PrismBarChart] fires
     * [onLegendItemClick] with the correct series name.
     *
     * The legend is a Compose component; items are discovered by their [BasicText] content.
     */
    @Test
    fun tapOnLegendItem_firesOnLegendItemClickWithSeriesName() {
        var clicked: String? = null
        rule.setContent {
            PrismBarChart(
                data = data,
                modifier = Modifier.size(400.dp, 300.dp),
                theme = DefaultPrismChartTheme(showLegend = true, animationEnabled = false, minBarWidth = 0.dp),
                onLegendItemClick = { clicked = it }
            )
        }
        rule.waitForIdle()
        rule.onNodeWithText("North").performClick()
        rule.waitForIdle()
        assert(clicked == "North") {
            "Expected 'North' from legend click, got $clicked"
        }
    }

    /**
     * Verifies that tapping the second legend item also fires [onLegendItemClick] correctly.
     */
    @Test
    fun tapOnSecondLegendItem_firesOnLegendItemClickWithSeriesName() {
        var clicked: String? = null
        rule.setContent {
            PrismBarChart(
                data = data,
                modifier = Modifier.size(400.dp, 300.dp),
                theme = DefaultPrismChartTheme(showLegend = true, animationEnabled = false, minBarWidth = 0.dp),
                onLegendItemClick = { clicked = it }
            )
        }
        rule.waitForIdle()
        rule.onNodeWithText("South").performClick()
        rule.waitForIdle()
        assert(clicked == "South") {
            "Expected 'South' from legend click, got $clicked"
        }
    }
}
