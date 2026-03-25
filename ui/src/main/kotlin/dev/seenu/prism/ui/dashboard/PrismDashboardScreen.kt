package dev.seenu.prism.ui.dashboard

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.seenu.prism.core.model.ChartConfig
import dev.seenu.prism.core.model.ChartType
import dev.seenu.prism.ui.charts.bar.PrismBarChart
import dev.seenu.prism.ui.charts.line.PrismLineChart
import dev.seenu.prism.ui.charts.pie.PrismPieChart
import dev.seenu.prism.ui.theme.LocalPrismChartTheme

/**
 * Drop-in dashboard screen composable displaying all saved charts.
 *
 * This is the primary entry point for the Prism analytics UI. It displays
 * a grid of saved charts, each rendered as a card with the appropriate
 * chart composable. Users can tap charts for detail view or tap the FAB
 * to create new charts.
 *
 * @param modifier [Modifier] for layout customization.
 * @param onChartClick Callback when a chart card is tapped, receiving the chart ID.
 * @param onCreateChart Callback when the create-chart FAB is tapped.
 * @param viewModel The [DashboardViewModel] instance (defaults to auto-created).
 */
@Composable
fun PrismDashboardScreen(
    modifier: Modifier = Modifier,
    onChartClick: (String) -> Unit = {},
    onCreateChart: () -> Unit = {},
    viewModel: DashboardViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val chartTheme = LocalPrismChartTheme.current

    Scaffold(
        modifier = modifier,
        floatingActionButton = {
            FloatingActionButton(onClick = onCreateChart) {
                Icon(Icons.Default.Add, contentDescription = "Create chart")
            }
        }
    ) { padding ->
        when {
            uiState.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            uiState.chartConfigs.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "No charts yet",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = "Tap + to create your first chart",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 300.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(uiState.chartConfigs, key = { it.id }) { config ->
                        ChartCard(
                            config = config,
                            chartData = uiState.chartDataMap[config.id],
                            onClick = { onChartClick(config.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartCard(
    config: ChartConfig,
    chartData: dev.seenu.prism.core.model.ChartData?,
    onClick: () -> Unit
) {
    val chartTheme = LocalPrismChartTheme.current

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = config.title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            if (chartData != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                ) {
                    when (config.chartType) {
                        ChartType.LINE -> PrismLineChart(data = chartData, theme = chartTheme)
                        ChartType.BAR -> PrismBarChart(data = chartData, theme = chartTheme)
                        ChartType.PIE -> PrismPieChart(data = chartData, theme = chartTheme)
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
        }
    }
}
