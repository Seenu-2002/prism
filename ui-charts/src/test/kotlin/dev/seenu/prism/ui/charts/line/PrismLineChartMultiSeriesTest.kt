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
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme
import org.junit.Rule
import org.junit.Test

class PrismLineChartMultiSeriesTest {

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

    private val multiSeries = ChartData(
        label = "Sales",
        series = listOf(
            DataSeries("2023", listOf(DataPoint("Jan", 100.0), DataPoint("Feb", 150.0), DataPoint("Mar", 120.0), DataPoint("Apr", 170.0))),
            DataSeries("2024", listOf(DataPoint("Jan", 130.0), DataPoint("Feb", 90.0), DataPoint("Mar", 180.0), DataPoint("Apr", 110.0)))
        )
    )

    private val singleSeries = ChartData(
        label = "Expenses",
        dataPoints = listOf(DataPoint("Jan", 100.0), DataPoint("Feb", 150.0), DataPoint("Mar", 120.0))
    )

    @Test
    fun lineChart_multiSeries_withLegend() {
        paparazzi.snapshot {
            PrismLineChart(
                data = multiSeries,
                theme = DefaultPrismChartTheme(showLegend = true, animationEnabled = false),
                modifier = Modifier.size(500.dp, 350.dp)
            )
        }
    }

    @Test
    fun lineChart_singleSeries_unchanged() {
        paparazzi.snapshot {
            PrismLineChart(
                data = singleSeries,
                theme = DefaultPrismChartTheme(showLegend = true, animationEnabled = false),
                modifier = Modifier.size(500.dp, 350.dp)
            )
        }
    }
}
