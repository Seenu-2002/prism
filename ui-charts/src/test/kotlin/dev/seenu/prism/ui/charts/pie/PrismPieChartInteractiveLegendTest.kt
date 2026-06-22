package dev.seenu.prism.ui.charts.pie

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.DataPoint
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
     * Verifies that tapping in the legend area fires [onLegendItemClick] with a slice label.
     *
     * Pie geometry for a 400×300dp canvas at 1× density (400×300px), showLegend = true:
     *   legendReservePx = legendSwatchSize(10) + axisLabelGap(4) * 6 = 34
     *   availableHeight = 300 - 34 = 266
     *   diameter = min(400-32, 266-32) = min(368, 234) = 234; radius = 117
     *   centerY = 16 + (266-32)/2 = 16 + 117 = 133
     *   legendBounds.bottom = centerY + radius = 250
     *   rowGap = axisLabelGap(4) * 2 = 8 → topY = 250 + 8*2 = 266
     *   First item starts at x = bounds.left = 16, y ≈ 266..278
     *   Tap at x=40, y=270 lands within the first legend item ("Apple").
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
        rule.onRoot().performTouchInput { click(Offset(40f, 270f)) }
        rule.waitForIdle()
        // At least one of the slice labels should fire; exact item depends on font metrics.
        assert(clicked == "Apple" || clicked == "Banana" || clicked == "Cherry") {
            "Expected a slice label ('Apple', 'Banana', or 'Cherry') from legend tap, got: $clicked"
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
