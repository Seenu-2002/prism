package dev.seenu.prism.ui.charts.legend

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.seenu.prism.ui.charts.common.LegendEntry
import dev.seenu.prism.ui.charts.contract.LegendOrientation
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Robolectric click tests for [PrismChartLegend].
 *
 * Kept in a separate class from the Paparazzi snapshot tests because Paparazzi and Robolectric both
 * load the native layoutlib and conflict when run in the same JVM process class.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class PrismChartLegendClickTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun clickingItem_firesOnItemClickWithLabel() {
        var clicked: String? = null
        rule.setContent {
            PrismChartLegend(
                entries = listOf(
                    LegendEntry("North", Color.Red),
                    LegendEntry("South", Color.Blue, enabled = false),
                ),
                orientation = LegendOrientation.Horizontal,
                theme = DefaultPrismChartTheme(),
                onItemClick = { clicked = it },
            )
        }
        rule.waitForIdle()
        rule.onNodeWithText("South").performClick()
        rule.waitForIdle()
        assert(clicked == "South") {
            "Expected clicked == \"South\", got: $clicked"
        }
    }
}
