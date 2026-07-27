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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import dev.seenu.prism.core.model.DataSeries
import dev.seenu.prism.core.model.RecordTablePage
import dev.seenu.prism.ui.charts.bar.PrismBarChart
import dev.seenu.prism.ui.charts.contract.BarGrouping
import dev.seenu.prism.ui.charts.contract.LegendOrientation
import dev.seenu.prism.ui.charts.contract.LegendPosition
import dev.seenu.prism.ui.charts.line.PrismLineChart
import dev.seenu.prism.ui.charts.pie.PrismPieChart
import dev.seenu.prism.ui.charts.table.PrismTableChart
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

    val multiSeriesData = ChartData(
        label = "Regional Sales",
        series = listOf(
            DataSeries("North", listOf(DataPoint("Q1", 120.0), DataPoint("Q2", 150.0), DataPoint("Q3", 90.0), DataPoint("Q4", 170.0))),
            DataSeries("South", listOf(DataPoint("Q1", 80.0), DataPoint("Q2", 110.0), DataPoint("Q3", 140.0), DataPoint("Q4", 100.0))),
            DataSeries("East", listOf(DataPoint("Q1", 60.0), DataPoint("Q2", 70.0), DataPoint("Q3", 130.0), DataPoint("Q4", 120.0)))
        )
    )
    var grouping by remember { mutableStateOf(BarGrouping.Grouped) }
    var legendPos by remember { mutableStateOf(LegendPosition.Bottom) }
    var legendOrient by remember { mutableStateOf(LegendOrientation.Horizontal) }
    var hidden by remember { mutableStateOf(emptySet<String>()) }
    fun toggleHidden(name: String) { hidden = if (name in hidden) hidden - name else hidden + name }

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
    val niceTicksDemoData = ChartData(
        label = "Nice Ticks Demo",
        dataPoints = listOf(
            DataPoint("P1", 11140.0),
            DataPoint("P2", 8450.0),
            DataPoint("P3", 10220.0),
            DataPoint("P4", 9340.0),
            DataPoint("P5", 12010.0),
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
    val recordsPage = RecordTablePage(
        columns = listOf("transaction_date", "category", "amount", "status"),
        rows = listOf(
            mapOf("transaction_date" to "2026-07-01", "category" to "Rent", "amount" to "1200", "status" to "Paid"),
            mapOf("transaction_date" to "2026-07-04", "category" to "Groceries", "amount" to "148", "status" to "Paid"),
            mapOf("transaction_date" to "2026-07-07", "category" to "Internet", "amount" to "60", "status" to "Pending"),
            mapOf("transaction_date" to "2026-07-12", "category" to "Fuel", "amount" to "45", "status" to "Paid"),
            mapOf("transaction_date" to "2026-07-20", "category" to "Dining", "amount" to null, "status" to "Reconciled")
        ),
        limit = 20,
        offset = 0,
        hasMore = false
    )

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

        // Nice tick demonstration for high/irregular values.
        ChartSection(title = "Line Chart — Nice Ticks Demo") {
            PrismLineChart(
                data = niceTicksDemoData,
                theme = defaultTheme,
                onDataPointClick = { selectedPoint = it }
            )
        }

        ChartSection(title = "Bar Chart — Nice Ticks Demo") {
            PrismBarChart(
                data = niceTicksDemoData,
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

        ChartSection(title = "Table Chart — Raw Records") {
            PrismTableChart(
                page = recordsPage,
                theme = defaultTheme,
                columnLabel = { columnName ->
                    DemoTableLabelProvider.resolveLabel("transactions", columnName)
                }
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

        // Multi-series + Legend (interactive)
        Text("Multi-series + Legend (tap legend to toggle)", style = MaterialTheme.typography.titleLarge)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Bar grouping", style = MaterialTheme.typography.bodyMedium)
                Row {
                    BarGrouping.entries.forEach { g ->
                        if (g == grouping) Button(onClick = { grouping = g }) { Text(g.name) }
                        else OutlinedButton(onClick = { grouping = g }) { Text(g.name) }
                        Spacer(Modifier.width(8.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Legend position", style = MaterialTheme.typography.bodyMedium)
                Row {
                    LegendPosition.entries.forEach { p ->
                        if (p == legendPos) Button(onClick = { legendPos = p }) { Text(p.name) }
                        else OutlinedButton(onClick = { legendPos = p }) { Text(p.name) }
                        Spacer(Modifier.width(8.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Legend orientation", style = MaterialTheme.typography.bodyMedium)
                Row {
                    LegendOrientation.entries.forEach { o ->
                        if (o == legendOrient) Button(onClick = { legendOrient = o }) { Text(o.name) }
                        else OutlinedButton(onClick = { legendOrient = o }) { Text(o.name) }
                        Spacer(Modifier.width(8.dp))
                    }
                }
                if (hidden.isNotEmpty()) Text("Hidden: ${hidden.joinToString()}", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(12.dp))

                val msTheme = DefaultPrismChartTheme(
                    showLegend = true,
                    legendPosition = legendPos,
                    legendOrientation = legendOrient,
                    barGrouping = grouping
                )

                Text("Line", style = MaterialTheme.typography.labelLarge)
                Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
                    PrismLineChart(
                        data = multiSeriesData,
                        theme = msTheme,
                        hiddenSeries = hidden,
                        onLegendItemClick = { toggleHidden(it) }
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text("Bar (${grouping.name})", style = MaterialTheme.typography.labelLarge)
                Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
                    PrismBarChart(
                        data = multiSeriesData,
                        theme = msTheme,
                        hiddenSeries = hidden,
                        onLegendItemClick = { toggleHidden(it) }
                    )
                }
            }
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

        // Legend — Scroll (many series)
        val manySeriesData = ChartData(
            label = "Many Series",
            series = listOf(
                DataSeries("S1", listOf(DataPoint("A", 10.0), DataPoint("B", 20.0), DataPoint("C", 15.0))),
                DataSeries("S2", listOf(DataPoint("A", 12.0), DataPoint("B", 18.0), DataPoint("C", 16.0))),
                DataSeries("S3", listOf(DataPoint("A", 11.0), DataPoint("B", 22.0), DataPoint("C", 14.0))),
                DataSeries("S4", listOf(DataPoint("A", 13.0), DataPoint("B", 19.0), DataPoint("C", 17.0))),
                DataSeries("S5", listOf(DataPoint("A", 9.0), DataPoint("B", 21.0), DataPoint("C", 13.0))),
                DataSeries("S6", listOf(DataPoint("A", 14.0), DataPoint("B", 17.0), DataPoint("C", 18.0))),
                DataSeries("S7", listOf(DataPoint("A", 10.0), DataPoint("B", 23.0), DataPoint("C", 12.0))),
                DataSeries("S8", listOf(DataPoint("A", 15.0), DataPoint("B", 16.0), DataPoint("C", 19.0))),
                DataSeries("S9", listOf(DataPoint("A", 11.0), DataPoint("B", 20.0), DataPoint("C", 11.0))),
                DataSeries("S10", listOf(DataPoint("A", 12.0), DataPoint("B", 18.0), DataPoint("C", 20.0))),
                DataSeries("S11", listOf(DataPoint("A", 13.0), DataPoint("B", 19.0), DataPoint("C", 14.0))),
                DataSeries("S12", listOf(DataPoint("A", 10.0), DataPoint("B", 21.0), DataPoint("C", 16.0)))
            )
        )

        ChartSection(title = "Legend — Scroll (many series)") {
            PrismLineChart(
                data = manySeriesData,
                theme = DefaultPrismChartTheme(
                    showLegend = true,
                    legendPosition = LegendPosition.Bottom,
                    legendOrientation = LegendOrientation.Horizontal
                ),
                onDataPointClick = { selectedPoint = it }
            )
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
