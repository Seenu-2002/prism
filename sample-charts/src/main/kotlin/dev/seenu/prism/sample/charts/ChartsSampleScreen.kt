package dev.seenu.prism.sample.charts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.ui.charts.bar.PrismBarChart
import dev.seenu.prism.ui.charts.line.PrismLineChart
import dev.seenu.prism.ui.charts.pie.PrismPieChart
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme

/**
 * Sample screen showcasing all chart composables with various data scenarios.
 */
@Composable
fun ChartsSampleScreen() {
    val defaultTheme = DefaultPrismChartTheme()
    val darkTheme = DefaultPrismChartTheme(
        backgroundColor = Color(0xFF1E1E1E),
        axisColor = Color(0xFFBDBDBD),
        labelColor = Color(0xFFE0E0E0),
        gridColor = Color(0xFF424242),
        colors = listOf(
            Color(0xFFBB86FC),
            Color(0xFF03DAC5),
            Color(0xFFFF7043),
            Color(0xFF42A5F5),
            Color(0xFFEF5350),
            Color(0xFF66BB6A),
        )
    )

    var selectedPoint by remember { mutableStateOf<DataPoint?>(null) }

    // Interactive controls for the tap-tolerance / tooltip test section.
    var tapToleranceDp by remember { mutableStateOf(20f) }
    var tooltipEnabled by remember { mutableStateOf(true) }

    val standardData = ChartData(
        label = "Monthly Expenses",
        dataPoints = listOf(
            DataPoint("Jan", 1200.0),
            DataPoint("Feb", 950.0),
            DataPoint("Mar", 1400.0),
            DataPoint("Apr", 1100.0),
            DataPoint("May", 1600.0),
            DataPoint("Jun", 1350.0),
            DataPoint("Jul", 1500.0),
        )
    )

    val singlePointData = ChartData(
        label = "Single Point",
        dataPoints = listOf(DataPoint("Only", 42.0))
    )

    val largeDataset = ChartData(
        label = "Large Dataset",
        dataPoints = (1..50).map { DataPoint("Item $it", (50 + it * 3).toDouble()) }
    )

    val emptyData = ChartData(label = "Empty", dataPoints = emptyList())

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Text("Prism Charts Sample", style = MaterialTheme.typography.headlineMedium)

        selectedPoint?.let {
            Text("Tapped: ${it.label} = ${it.value}", style = MaterialTheme.typography.bodyLarge)
        }

        // Line Chart — Standard Data
        ChartSection(title = "Line Chart — Standard") {
            PrismLineChart(
                data = standardData,
                theme = defaultTheme,
                onDataPointClick = { selectedPoint = it }
            )
        }

        // Line Chart — Dark Theme
        ChartSection(title = "Line Chart — Dark Theme") {
            PrismLineChart(data = standardData, theme = darkTheme)
        }

        // Bar Chart — Standard Data
        ChartSection(title = "Bar Chart — Standard") {
            PrismBarChart(
                data = standardData,
                theme = defaultTheme,
                onDataPointClick = { selectedPoint = it }
            )
        }

        // Pie Chart — Standard Data
        ChartSection(title = "Pie Chart — Standard") {
            PrismPieChart(
                data = standardData,
                theme = defaultTheme,
                onDataPointClick = { selectedPoint = it }
            )
        }

        // Line Chart — Smooth (Bezier)
        ChartSection(title = "Line Chart — Smooth (Bezier)") {
            PrismLineChart(
                data = standardData,
                theme = DefaultPrismChartTheme(smoothCurve = true),
                onDataPointClick = { selectedPoint = it }
            )
        }

        // Line Chart — Area Gradient
        ChartSection(title = "Line Chart — Area Gradient") {
            PrismLineChart(
                data = standardData,
                theme = DefaultPrismChartTheme(smoothCurve = true, showAreaFill = true),
                onDataPointClick = { selectedPoint = it }
            )
        }

        // Line Chart — Scrub tooltip (long-press, then drag)
        ChartSection(title = "Line Chart — Scrub (long-press + drag)") {
            PrismLineChart(
                data = standardData,
                theme = defaultTheme,
                onDataPointClick = { selectedPoint = it }
            )
        }

        // Bar Chart — Scrub tooltip (long-press, then drag)
        ChartSection(title = "Bar Chart — Scrub (long-press + drag)") {
            PrismBarChart(
                data = standardData,
                theme = defaultTheme,
                onDataPointClick = { selectedPoint = it }
            )
        }

        // Interactive — Tap Tolerance & Tooltip (manual testing of nearby-tap + selection tooltip)
        Text("Interactive — Tap Tolerance & Tooltip", style = MaterialTheme.typography.titleLarge)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    "Tap NEAR (not exactly on) a point or bar to test the nearby-tap area. " +
                        "Increase the tolerance to make hits easier. Long-press + drag for the scrub tooltip.",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    "Tap tolerance: ${tapToleranceDp.roundToInt()} dp",
                    style = MaterialTheme.typography.bodyMedium
                )
                Slider(
                    value = tapToleranceDp,
                    onValueChange = { tapToleranceDp = it },
                    valueRange = 0f..60f
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = tooltipEnabled, onCheckedChange = { tooltipEnabled = it })
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Show selection tooltip", style = MaterialTheme.typography.bodyMedium)
                }

                Text(
                    selectedPoint?.let { "Tapped: ${it.label} = ${it.value}" } ?: "Tapped: (none yet)",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(12.dp))

                val interactiveTheme = DefaultPrismChartTheme(
                    tapHitToleranceDp = tapToleranceDp.roundToInt().dp,
                    showSelectionTooltip = tooltipEnabled
                )

                Text("Line", style = MaterialTheme.typography.labelLarge)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                ) {
                    PrismLineChart(
                        data = standardData,
                        theme = interactiveTheme,
                        selectedDataPoint = selectedPoint,
                        onDataPointClick = { selectedPoint = it }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text("Bar", style = MaterialTheme.typography.labelLarge)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                ) {
                    PrismBarChart(
                        data = standardData,
                        theme = interactiveTheme,
                        selectedDataPoint = selectedPoint,
                        onDataPointClick = { selectedPoint = it }
                    )
                }
            }
        }

        // Edge Cases
        Text("Edge Cases", style = MaterialTheme.typography.titleLarge)

        ChartSection(title = "Line Chart — Single Point") {
            PrismLineChart(data = singlePointData, theme = defaultTheme)
        }

        ChartSection(title = "Bar Chart — Large Dataset") {
            PrismBarChart(data = largeDataset, theme = defaultTheme)
        }

        ChartSection(title = "Line Chart — Empty Data (renders nothing)") {
            PrismLineChart(data = emptyData, theme = defaultTheme)
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}

@Composable
private fun ChartSection(title: String, chart: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
            ) {
                chart()
            }
        }
    }
}
