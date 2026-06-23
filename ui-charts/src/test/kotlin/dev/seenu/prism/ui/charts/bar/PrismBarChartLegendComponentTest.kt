package dev.seenu.prism.ui.charts.bar

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.core.model.DataSeries
import dev.seenu.prism.ui.charts.contract.BarGrouping
import dev.seenu.prism.ui.charts.contract.LegendOrientation
import dev.seenu.prism.ui.charts.contract.LegendPosition
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme
import org.junit.Rule
import org.junit.Test

/**
 * Paparazzi snapshot tests verifying that [PrismBarChart] renders [PrismChartLegend]
 * **outside** the plot — a Compose component positioned per [LegendPosition], rather than
 * a canvas-drawn row inside the plot bounds.
 *
 * Kept in a separate class from Robolectric interaction tests because Paparazzi and
 * Robolectric load native layoutlib into separate classloaders and conflict when run in the
 * same JVM process class.
 */
class PrismBarChartLegendComponentTest {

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

    private val multiSeries = ChartData(
        label = "Sales",
        series = listOf(
            DataSeries(
                "Series A",
                listOf(
                    DataPoint("Jan", 100.0),
                    DataPoint("Feb", 150.0),
                    DataPoint("Mar", 120.0),
                )
            ),
            DataSeries(
                "Series B",
                listOf(
                    DataPoint("Jan", 80.0),
                    DataPoint("Feb", 60.0),
                    DataPoint("Mar", 140.0),
                )
            ),
        )
    )

    /**
     * Golden: grouped multi-series bar chart with the legend placed at the **Bottom**,
     * flowing [LegendOrientation.Horizontal]. The legend sits below the plot in a
     * fixed-height band; bars and axes are unaffected.
     */
    @Test
    fun barChart_legend_bottom_horizontal_grouped() {
        paparazzi.snapshot {
            PrismBarChart(
                data = multiSeries,
                theme = DefaultPrismChartTheme(
                    showLegend = true,
                    animationEnabled = false,
                    minBarWidth = 0.dp,
                    barGrouping = BarGrouping.Grouped,
                    legendPosition = LegendPosition.Bottom,
                    legendOrientation = LegendOrientation.Horizontal,
                ),
                modifier = Modifier.size(550.dp, 380.dp),
            )
        }
    }

    /**
     * Golden: stacked multi-series bar chart with the legend placed to the **Right**,
     * flowing [LegendOrientation.Vertical]. The legend sits in a fixed-width band on the
     * right; the plot fills the remaining cell; bars and axes are unaffected.
     */
    @Test
    fun barChart_legend_right_vertical_stacked() {
        paparazzi.snapshot {
            PrismBarChart(
                data = multiSeries,
                theme = DefaultPrismChartTheme(
                    showLegend = true,
                    animationEnabled = false,
                    minBarWidth = 0.dp,
                    barGrouping = BarGrouping.Stacked,
                    legendPosition = LegendPosition.Right,
                    legendOrientation = LegendOrientation.Vertical,
                ),
                modifier = Modifier.size(550.dp, 380.dp),
            )
        }
    }
}
