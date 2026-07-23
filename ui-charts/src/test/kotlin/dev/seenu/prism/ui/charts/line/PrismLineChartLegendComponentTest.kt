package dev.seenu.prism.ui.charts.line

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.core.model.DataSeries
import dev.seenu.prism.ui.charts.contract.LegendOrientation
import dev.seenu.prism.ui.charts.contract.LegendPosition
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme
import org.junit.Rule
import org.junit.Test

/**
 * Paparazzi snapshot tests verifying that [PrismLineChart] renders [PrismChartLegend]
 * **outside** the plot — a Compose component positioned per [LegendPosition], rather
 * than a canvas-drawn row inside the plot bounds.
 *
 * Kept in a separate class from the Robolectric interaction tests because Paparazzi and
 * Robolectric load native layoutlib into separate classloaders and conflict when run in
 * the same JVM process class.
 */
class PrismLineChartLegendComponentTest {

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
        label = "Revenue",
        series = listOf(
            DataSeries(
                "2023",
                listOf(
                    DataPoint("Jan", 100.0),
                    DataPoint("Feb", 150.0),
                    DataPoint("Mar", 120.0),
                    DataPoint("Apr", 170.0),
                )
            ),
            DataSeries(
                "2024",
                listOf(
                    DataPoint("Jan", 130.0),
                    DataPoint("Feb", 90.0),
                    DataPoint("Mar", 180.0),
                    DataPoint("Apr", 110.0),
                )
            ),
        )
    )

    /**
     * Golden: multi-series line chart with the legend placed to the **Right**, flowing
     * [LegendOrientation.Vertical]. The legend sits in a fixed-width band on the right;
     * the plot fills the remaining cell.
     */
    @Test
    fun lineChart_legend_right_vertical() {
        paparazzi.snapshot {
            PrismLineChart(
                data = multiSeries,
                theme = DefaultPrismChartTheme(
                    showLegend = true,
                    animationEnabled = false,
                    legendPosition = LegendPosition.Right,
                    legendOrientation = LegendOrientation.Vertical,
                ),
                modifier = Modifier.size(550.dp, 380.dp),
            )
        }
    }

    /**
     * Golden: multi-series line chart with the legend placed at the **Bottom**, flowing
     * [LegendOrientation.Horizontal]. The legend sits below the plot in a fixed-height band.
     */
    @Test
    fun lineChart_legend_bottom_horizontal() {
        paparazzi.snapshot {
            PrismLineChart(
                data = multiSeries,
                theme = DefaultPrismChartTheme(
                    showLegend = true,
                    animationEnabled = false,
                    legendPosition = LegendPosition.Bottom,
                    legendOrientation = LegendOrientation.Horizontal,
                ),
                modifier = Modifier.size(550.dp, 380.dp),
            )
        }
    }
}
