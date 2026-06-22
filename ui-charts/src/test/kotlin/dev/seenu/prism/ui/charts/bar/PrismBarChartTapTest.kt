package dev.seenu.prism.ui.charts.bar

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
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class PrismBarChartTapTest {

    @get:Rule
    val rule = createComposeRule()

    private val data = ChartData(
        label = "Sales",
        dataPoints = listOf(
            DataPoint("A", 10.0),
            DataPoint("B", 20.0),
            DataPoint("C", 15.0)
        )
    )

    @Test
    fun tap_aboveAndBesideABar_stillSelectsNearestBar() {
        var clicked: DataPoint? = null
        rule.setContent {
            PrismBarChart(
                data = data,
                modifier = Modifier.size(300.dp, 200.dp),
                // Proportional (non-scroll) layout so bar centers are deterministic.
                theme = DefaultPrismChartTheme(minBarWidth = 0.dp),
                onDataPointClick = { clicked = it }
            )
        }
        // Tap near the top-center of the chart, above bar "B" but in empty space.
        rule.onRoot().performTouchInput { click(Offset(150f, 20f)) }
        rule.waitForIdle()
        assert(clicked != null) { "Expected nearest-bar fallback to fire, got null" }
    }
}
