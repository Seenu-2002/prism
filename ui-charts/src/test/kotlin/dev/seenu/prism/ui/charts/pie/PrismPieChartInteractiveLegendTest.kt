package dev.seenu.prism.ui.charts.pie

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.ui.charts.contract.LegendOrientation
import dev.seenu.prism.ui.charts.contract.LegendPosition
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Robolectric tap tests for the interactive legend on [PrismPieChart].
 *
 * The legend is rendered as a [PrismChartLegend] Compose component outside the plot.
 * Items carry [BasicText] semantics, so they are found and clicked via [onNodeWithText].
 *
 * Kept in a separate class from Paparazzi snapshot tests because Paparazzi and Robolectric both
 * load the native layoutlib and conflict when run in the same JVM process class.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class PrismPieChartInteractiveLegendTest {

    @get:Rule
    val rule = createComposeRule()

    private val data = ChartData(
        label = "Fruit",
        dataPoints = listOf(
            DataPoint("Apple", 40.0),
            DataPoint("Banana", 30.0),
            DataPoint("Cherry", 30.0)
        )
    )

    /**
     * Verifies that tapping a [PrismChartLegend] item in [PrismPieChart] fires
     * [onLegendItemClick] with the correct slice label.
     *
     * The legend is a Compose component outside the canvas; items are discovered by their
     * [BasicText] content via [onNodeWithText].
     */
    @Test
    fun tapOnLegendItem_firesOnLegendItemClickWithSliceLabel() {
        var clicked: String? = null
        rule.setContent {
            PrismPieChart(
                data = data,
                modifier = Modifier.size(400.dp, 300.dp),
                theme = DefaultPrismChartTheme(showLegend = true, animationEnabled = false),
                onLegendItemClick = { clicked = it }
            )
        }
        rule.waitForIdle()
        rule.onNodeWithText("Apple").performClick()
        rule.waitForIdle()
        assert(clicked == "Apple") {
            "Expected 'Apple' from legend click, got $clicked"
        }
    }

    /**
     * Verifies that tapping the second legend item also fires [onLegendItemClick] correctly.
     */
    @Test
    fun tapOnSecondLegendItem_firesOnLegendItemClickWithSliceLabel() {
        var clicked: String? = null
        rule.setContent {
            PrismPieChart(
                data = data,
                modifier = Modifier.size(400.dp, 300.dp),
                theme = DefaultPrismChartTheme(showLegend = true, animationEnabled = false),
                onLegendItemClick = { clicked = it }
            )
        }
        rule.waitForIdle()
        rule.onNodeWithText("Banana").performClick()
        rule.waitForIdle()
        assert(clicked == "Banana") {
            "Expected 'Banana' from legend click, got $clicked"
        }
    }
}

/**
 * Paparazzi snapshot tests for [PrismPieChart] hidden-series / interactive legend rendering.
 *
 * Kept in a separate class from Robolectric tap tests because Paparazzi and Robolectric both
 * load the native layoutlib and conflict when run in the same JVM process class.
 */
class PrismPieChartInteractiveLegendSnapshotTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.NEXUS_5.copy(
            density = Density.MEDIUM,
            xdpi = 160,
            ydpi = 160,
            screenWidth = 600,
            screenHeight = 400
        )
    )

    private val data = ChartData(
        label = "Fruit",
        dataPoints = listOf(
            DataPoint("Apple", 40.0),
            DataPoint("Banana", 30.0),
            DataPoint("Cherry", 30.0)
        )
    )

    /**
     * Golden: "Banana" slice is hidden — it is absent from the pie (Apple and Cherry
     * re-proportion to fill 360°), but its legend entry appears dimmed at
     * [DefaultPrismChartTheme.legendDisabledAlpha] so the user can re-enable it.
     */
    @Test
    fun pieChart_hiddenSlice_bananaDimmedInLegend() {
        paparazzi.snapshot {
            PrismPieChart(
                data = data,
                modifier = Modifier.size(500.dp, 350.dp),
                theme = DefaultPrismChartTheme(showLegend = true, animationEnabled = false),
                hiddenSeries = setOf("Banana"),
                onLegendItemClick = {}
            )
        }
    }
}

/**
 * Paparazzi snapshot tests verifying that [PrismPieChart] renders [PrismChartLegend]
 * **outside** the plot — a Compose component positioned per [LegendPosition], rather than
 * a canvas-drawn row inside the plot bounds.
 *
 * Kept in a separate class from Robolectric interaction tests because Paparazzi and
 * Robolectric load native layoutlib into separate classloaders and conflict when run in the
 * same JVM process class.
 */
class PrismPieChartLegendComponentTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.NEXUS_5.copy(
            density = Density.MEDIUM,
            xdpi = 160,
            ydpi = 160,
            screenWidth = 600,
            screenHeight = 400,
        )
    )

    private val data = ChartData(
        label = "Fruit",
        dataPoints = listOf(
            DataPoint("Apple", 40.0),
            DataPoint("Banana", 30.0),
            DataPoint("Cherry", 30.0)
        )
    )

    /**
     * Golden: pie chart with the legend placed to the **Right**, flowing
     * [LegendOrientation.Vertical]. The legend sits in a fixed-width band on the right;
     * the pie circle fills the remaining cell.
     */
    @Test
    fun pieChart_legend_right_vertical() {
        paparazzi.snapshot {
            PrismPieChart(
                data = data,
                modifier = Modifier.size(550.dp, 380.dp),
                theme = DefaultPrismChartTheme(
                    showLegend = true,
                    animationEnabled = false,
                    legendPosition = LegendPosition.Right,
                    legendOrientation = LegendOrientation.Vertical,
                ),
            )
        }
    }

    /**
     * Golden: pie chart with the legend placed at the **Bottom**, flowing
     * [LegendOrientation.Horizontal]. The legend sits in a fixed-height band below the pie.
     */
    @Test
    fun pieChart_legend_bottom_horizontal() {
        paparazzi.snapshot {
            PrismPieChart(
                data = data,
                modifier = Modifier.size(550.dp, 380.dp),
                theme = DefaultPrismChartTheme(
                    showLegend = true,
                    animationEnabled = false,
                    legendPosition = LegendPosition.Bottom,
                    legendOrientation = LegendOrientation.Horizontal,
                ),
            )
        }
    }
}
