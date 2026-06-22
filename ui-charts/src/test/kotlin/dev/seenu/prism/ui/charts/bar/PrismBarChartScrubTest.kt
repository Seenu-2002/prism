package dev.seenu.prism.ui.charts.bar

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
class PrismBarChartScrubTest {

    @get:Rule
    val rule = createComposeRule()

    private val data = ChartData(
        label = "Sales",
        dataPoints = listOf(DataPoint("A", 10.0), DataPoint("B", 20.0), DataPoint("C", 15.0))
    )

    @Test
    fun longPress_doesNotFireSelection() {
        var clicked: DataPoint? = null
        rule.setContent {
            PrismBarChart(
                data = data,
                modifier = Modifier.size(300.dp, 200.dp),
                theme = DefaultPrismChartTheme(animationEnabled = false, minBarWidth = 0.dp),
                onDataPointClick = { clicked = it }
            )
        }
        rule.onRoot().performTouchInput { longClick(Offset(150f, 100f)) }
        rule.waitForIdle()
        assert(clicked == null) { "Scrub long-press must not fire onDataPointClick; got $clicked" }
    }
}
