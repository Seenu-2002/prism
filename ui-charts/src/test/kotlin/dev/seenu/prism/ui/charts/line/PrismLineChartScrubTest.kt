package dev.seenu.prism.ui.charts.line

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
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
class PrismLineChartScrubTest {

    @get:Rule
    val rule = createComposeRule()

    private val data = ChartData(
        label = "Sales",
        dataPoints = (1..6).map { DataPoint("M$it", (it * 10).toDouble()) }
    )

    @Test
    fun longPress_doesNotCrash_andLeavesSelectionUntouched() {
        var selected: DataPoint? = null
        rule.setContent {
            PrismLineChart(
                data = data,
                modifier = Modifier.size(300.dp, 200.dp),
                theme = DefaultPrismChartTheme(animationEnabled = false),
                selectedDataPoint = null,
                onDataPointClick = { selected = it }
            )
        }
        // Long-press (enters scrub) then release; scrub must not alter selection.
        rule.onRoot().performTouchInput { longClick(Offset(150f, 100f)) }
        rule.waitForIdle()
        assert(selected == null) { "Scrub must not fire onDataPointClick; got $selected" }
    }
}
