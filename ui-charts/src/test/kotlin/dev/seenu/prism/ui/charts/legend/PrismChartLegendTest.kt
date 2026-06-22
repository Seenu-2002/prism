package dev.seenu.prism.ui.charts.legend

import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import dev.seenu.prism.ui.charts.common.LegendEntry
import dev.seenu.prism.ui.charts.contract.LegendOrientation
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme
import org.junit.Rule
import org.junit.Test

/**
 * Paparazzi snapshot tests for [PrismChartLegend] — horizontal and vertical orientations.
 *
 * Kept in a separate class from the Robolectric click tests because Paparazzi and Robolectric both
 * load the native layoutlib and conflict when run in the same JVM process class.
 */
class PrismChartLegendTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.NEXUS_5.copy(
            density = Density.MEDIUM,
            xdpi = 160,
            ydpi = 160,
            screenWidth = 400,
            screenHeight = 200,
        )
    )

    private val entries = listOf(
        LegendEntry("North", Color(0xFF6200EE)),
        LegendEntry("South", Color(0xFF03DAC5), enabled = false),
        LegendEntry("East", Color(0xFFFF6D00)),
    )

    @Test
    fun horizontal() {
        paparazzi.snapshot {
            PrismChartLegend(
                entries = entries,
                orientation = LegendOrientation.Horizontal,
                theme = DefaultPrismChartTheme(),
                modifier = Modifier.padding(8.dp),
            )
        }
    }

    @Test
    fun vertical() {
        paparazzi.snapshot {
            PrismChartLegend(
                entries = entries,
                orientation = LegendOrientation.Vertical,
                theme = DefaultPrismChartTheme(),
                modifier = Modifier.padding(8.dp),
            )
        }
    }
}
