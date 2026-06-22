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

    /**
     * Regression test for C1 (geometry divergence in scrollable+scrolling mode).
     *
     * Renders [PrismBarChart] in scrollable mode (minBarWidth = 40.dp) on a canvas
     * that is narrow enough to force horizontal scrolling.  The Y-axis is pinned in a
     * separate panel, so [computeBarRects] must suppress the Y-axis label inset
     * (skipYAxis = true) to match the renderer's bounds.  Without the fix, every hit-test
     * rect would be shifted right by the label-width and taps near the first bar would miss.
     */
    @Test
    fun scrollable_tap_nearFirstBar_selectsNearestBar() {
        var clicked: DataPoint? = null
        rule.setContent {
            PrismBarChart(
                data = data,
                // 160 dp wide: with 3 bars × 40 dp + spacing, content overflows → scroll path.
                modifier = Modifier.size(160.dp, 200.dp),
                theme = DefaultPrismChartTheme(minBarWidth = 40.dp),
                onDataPointClick = { clicked = it }
            )
        }
        rule.waitForIdle()
        // Tap somewhere in the left portion of the scrollable canvas (near bar "A").
        // The Y-axis panel occupies ~50 px; bars start just after it.
        // A tap at x=80 should land near the first bar and trigger the nearest-bar fallback.
        rule.onRoot().performTouchInput { click(Offset(80f, 100f)) }
        rule.waitForIdle()
        assert(clicked != null) {
            "Expected scrollable nearest-bar fallback to fire, got null. " +
                "C1 fix: recomputeBarRects must pass skipYAxis=true in scroll mode."
        }
    }
}
