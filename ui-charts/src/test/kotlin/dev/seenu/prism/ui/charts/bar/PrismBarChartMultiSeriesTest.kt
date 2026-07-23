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
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme
import org.junit.Rule
import org.junit.Test

class PrismBarChartMultiSeriesTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.NEXUS_5.copy(
            density = Density.MEDIUM, xdpi = 160, ydpi = 160, screenWidth = 600, screenHeight = 400
        )
    )

    private val multi = ChartData(
        label = "Sales",
        series = listOf(
            DataSeries("A", listOf(DataPoint("Jan", 100.0), DataPoint("Feb", 150.0), DataPoint("Mar", 120.0))),
            DataSeries("B", listOf(DataPoint("Jan", 80.0), DataPoint("Feb", 60.0), DataPoint("Mar", 140.0)))
        )
    )
    private val single = ChartData(
        label = "Categories",
        dataPoints = listOf(DataPoint("Elec", 250.0), DataPoint("Food", 320.0), DataPoint("Books", 95.0))
    )

    @Test
    fun bar_grouped_multiSeries() {
        paparazzi.snapshot {
            PrismBarChart(
                data = multi,
                theme = DefaultPrismChartTheme(showLegend = true, animationEnabled = false, minBarWidth = 0.dp, barGrouping = BarGrouping.Grouped),
                modifier = Modifier.size(500.dp, 350.dp)
            )
        }
    }

    @Test
    fun bar_stacked_multiSeries() {
        paparazzi.snapshot {
            PrismBarChart(
                data = multi,
                theme = DefaultPrismChartTheme(showLegend = true, animationEnabled = false, minBarWidth = 0.dp, barGrouping = BarGrouping.Stacked),
                modifier = Modifier.size(500.dp, 350.dp)
            )
        }
    }

    @Test
    fun bar_singleSeries_unchanged() {
        paparazzi.snapshot {
            PrismBarChart(
                data = single,
                theme = DefaultPrismChartTheme(showLegend = true, animationEnabled = false, minBarWidth = 0.dp),
                modifier = Modifier.size(500.dp, 350.dp)
            )
        }
    }
}
