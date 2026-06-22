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
import dev.seenu.prism.ui.charts.contract.LegendPosition
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme
import org.junit.Rule
import org.junit.Test

class PrismLineChartLegendPositionTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.NEXUS_5.copy(
            density = Density.MEDIUM, xdpi = 160, ydpi = 160, screenWidth = 650, screenHeight = 450
        )
    )

    private val data = ChartData(
        label = "Sales",
        series = listOf(
            DataSeries("North", listOf(DataPoint("Jan", 100.0), DataPoint("Feb", 150.0), DataPoint("Mar", 120.0))),
            DataSeries("South", listOf(DataPoint("Jan", 80.0), DataPoint("Feb", 60.0), DataPoint("Mar", 140.0)))
        )
    )

    private fun snap(pos: LegendPosition) {
        paparazzi.snapshot {
            PrismLineChart(
                data = data,
                theme = DefaultPrismChartTheme(showLegend = true, animationEnabled = false, legendPosition = pos),
                modifier = Modifier.size(550.dp, 380.dp)
            )
        }
    }

    @Test fun legend_top() = snap(LegendPosition.Top)
    @Test fun legend_bottom() = snap(LegendPosition.Bottom)
    @Test fun legend_left() = snap(LegendPosition.Left)
    @Test fun legend_right() = snap(LegendPosition.Right)
}
