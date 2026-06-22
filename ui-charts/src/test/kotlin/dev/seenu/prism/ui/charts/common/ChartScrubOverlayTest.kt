package dev.seenu.prism.ui.charts.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.Paparazzi
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme
import org.junit.Rule
import org.junit.Test

class ChartScrubOverlayTest {

    @get:Rule
    val paparazzi = Paparazzi()

    // The brief's `with(paparazzi) { 400f }` does not compile — Paparazzi is not a
    // Density receiver.  The Box is 400.dp wide and Paparazzi renders at 1x density by
    // default, so 400f px is correct.  Using a literal avoids the compile error.
    @Composable
    private fun Harness(target: ScrubTarget) {
        Canvas(Modifier.fillMaxSize()) { drawRect(Color(0xFFEFEFEF)) }
        ChartScrubOverlay(
            target = target,
            theme = DefaultPrismChartTheme(),
            canvasWidthPx = 400f
        )
    }

    @Test
    fun overlay_rendersAboveAnchor() {
        paparazzi.snapshot {
            Box(Modifier.size(400.dp, 300.dp)) {
                Harness(ScrubTarget(Offset(200f, 150f), DataPoint("Mar", 1234.0)))
            }
        }
    }

    @Test
    fun overlay_clampsNearTopAndRightEdge() {
        paparazzi.snapshot {
            Box(Modifier.size(400.dp, 300.dp)) {
                Harness(ScrubTarget(Offset(395f, 5f), DataPoint("Dec", 99.0)))
            }
        }
    }
}
