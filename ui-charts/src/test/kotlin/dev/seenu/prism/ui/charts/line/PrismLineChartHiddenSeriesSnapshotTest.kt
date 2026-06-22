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

/**
 * Paparazzi snapshot tests for [PrismLineChart] hidden-series / interactive legend rendering.
 *
 * Kept in a separate class from Robolectric tap tests because Paparazzi and Robolectric both
 * load the native layoutlib and conflict when run in the same class.
 */
class PrismLineChartHiddenSeriesSnapshotTest {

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
            DataSeries("North", listOf(DataPoint("Jan", 100.0), DataPoint("Feb", 150.0), DataPoint("Mar", 120.0))),
            DataSeries("South", listOf(DataPoint("Jan", 80.0), DataPoint("Feb", 60.0), DataPoint("Mar", 90.0)))
        )
    )

    /**
     * Golden: "South" series is hidden — its legend entry appears dimmed and its line is absent.
     * "North" renders at full opacity with its normal line.
     */
    @Test
    fun lineChart_hiddenSeries_southDimmedInLegend() {
        paparazzi.snapshot {
            PrismLineChart(
                data = multiSeries,
                modifier = Modifier.size(500.dp, 350.dp),
                theme = DefaultPrismChartTheme(showLegend = true, animationEnabled = false),
                hiddenSeries = setOf("South"),
                onLegendItemClick = {}
            )
        }
    }

    /**
     * Golden: ALL series hidden — plot area shows axes + grid only (no lines), but BOTH legend
     * entries ("North" and "South") remain visible and dimmed so the user can re-enable them.
     * Verifies the dead-end fix: previously this rendered blank with no legend.
     */
    @Test
    fun lineChart_allSeriesHidden_legendStillVisible() {
        paparazzi.snapshot {
            PrismLineChart(
                data = multiSeries,
                modifier = Modifier.size(500.dp, 350.dp),
                theme = DefaultPrismChartTheme(showLegend = true, animationEnabled = false),
                hiddenSeries = setOf("North", "South"),
                onLegendItemClick = {}
            )
        }
    }
}
