package dev.seenu.prism.ui.detail

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.seenu.prism.core.Prism
import dev.seenu.prism.core.model.ChartConfig
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.ChartType
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.core.result.PrismResult
import dev.seenu.prism.ui.charts.bar.PrismBarChart
import dev.seenu.prism.ui.charts.line.PrismLineChart
import dev.seenu.prism.ui.charts.pie.PrismPieChart
import dev.seenu.prism.ui.theme.LocalPrismChartTheme

/**
 * Full-screen chart detail screen with drilldown support.
 *
 * Displays a chart in full-screen mode with an interactive data point
 * detail panel. When a user taps a data point, its metadata is shown
 * in the drilldown section below the chart.
 *
 * @param config The [ChartConfig] for the chart to display.
 * @param modifier [Modifier] for layout customization.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrismChartDetailScreen(
    config: ChartConfig,
    modifier: Modifier = Modifier
) {
    val chartTheme = LocalPrismChartTheme.current
    var chartData by remember { mutableStateOf<ChartData?>(null) }
    var selectedPoint by remember { mutableStateOf<DataPoint?>(null) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(config) {
        val logger = Prism.logger
        logger.debug(TAG, "Loading chart detail for '${config.title}' (type=${config.chartType})")
        when (val result = Prism.dataSource.executeQuery(config)) {
            is PrismResult.Success -> {
                logger.info(TAG, "Chart detail loaded: ${result.data.dataPoints.size} data points for '${config.title}'")
                chartData = result.data
                isLoading = false
            }
            is PrismResult.Error -> {
                logger.error(TAG, "Failed to load chart detail for '${config.title}': ${result.exception.message}")
                isLoading = false
            }
        }
    }

    val onPointClick: (DataPoint) -> Unit = { point ->
        Prism.logger.debug(TAG, "Data point selected: label='${point.label}' value=${point.value}")
        selectedPoint = point
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(title = { Text(config.title) })
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            if (isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else {
                chartData?.let { data ->
                    // Chart
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        when (config.chartType) {
                            ChartType.LINE -> PrismLineChart(
                                data = data,
                                theme = chartTheme,
                                onDataPointClick = onPointClick
                            )
                            ChartType.BAR -> PrismBarChart(
                                data = data,
                                theme = chartTheme,
                                onDataPointClick = onPointClick
                            )
                            ChartType.PIE -> PrismPieChart(
                                data = data,
                                theme = chartTheme,
                                onDataPointClick = onPointClick
                            )
                        }
                    }

                    // Drilldown detail panel
                    Spacer(modifier = Modifier.height(16.dp))

                    selectedPoint?.let { point ->
                        Card(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "Selected: ${point.label}",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Value: ${point.value}",
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                point.metadata.forEach { (key, value) ->
                                    Text(
                                        text = "$key: $value",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val TAG = "ChartDetailScreen"
