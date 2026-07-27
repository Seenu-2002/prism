package dev.seenu.prism.ui.dashboard

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.seenu.prism.core.Prism
import dev.seenu.prism.core.resolveColumnLabel
import dev.seenu.prism.core.model.ChartConfig
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.ChartType
import dev.seenu.prism.core.model.RecordTablePage
import dev.seenu.prism.core.result.PrismResult
import dev.seenu.prism.ui.charts.bar.PrismBarChart
import dev.seenu.prism.ui.charts.line.PrismLineChart
import dev.seenu.prism.ui.charts.pie.PrismPieChart
import dev.seenu.prism.ui.charts.table.PrismTableChart
import dev.seenu.prism.ui.formatting.ChartDisplayValueFormatterProvider
import dev.seenu.prism.ui.formatting.UiDisplayValueResolver
import dev.seenu.prism.ui.table.toTableRecordQuery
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
    var schemas by remember { mutableStateOf(emptyList<dev.seenu.prism.core.model.TableSchema>()) }

    LaunchedEffect(Unit) {
        when (val result = Prism.schemaProvider.discoverSchema()) {
            is PrismResult.Success -> {
                schemas = result.data
            }
            is PrismResult.Error -> {
                Prism.logger.warn("PrismDashboardScreen", "Failed to discover schemas: ${result.exception.message}")
            }
        }
    }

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
                            schemas = schemas,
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
    chartData: ChartData?,
    schemas: List<dev.seenu.prism.core.model.TableSchema>,
    onClick: () -> Unit
) {
    val chartTheme = LocalPrismChartTheme.current
    var tablePage by remember(config.id) { mutableStateOf<RecordTablePage?>(null) }
    var tableErrorMessage by remember(config.id) { mutableStateOf<String?>(null) }
    var isTableLoading by remember(config.id) { mutableStateOf(config.chartType == ChartType.TABLE) }

    LaunchedEffect(config) {
        if (config.chartType != ChartType.TABLE) {
            tablePage = null
            tableErrorMessage = null
            isTableLoading = false
            return@LaunchedEffect
        }

        isTableLoading = true
        when (val result = Prism.dataSource.queryRecords(config.toTableRecordQuery(TABLE_CARD_LIMIT))) {
            is PrismResult.Success -> {
                tablePage = result.data
                tableErrorMessage = null
            }

            is PrismResult.Error -> {
                tablePage = null
                tableErrorMessage = result.exception.message ?: "Unable to load table data"
            }
        }
        isTableLoading = false
    }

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

            if (config.chartType == ChartType.TABLE) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                ) {
                    when {
                        isTableLoading -> Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }

                        tableErrorMessage != null -> Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tableErrorMessage ?: "Unable to load table data",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }

                        tablePage != null -> tablePage?.let {
                            PrismTableChart(
                                page = it,
                                modifier = Modifier.fillMaxSize(),
                                theme = chartTheme,
                                columnLabel = { columnName ->
                                    Prism.resolveColumnLabel(config.tableName, columnName)
                                },
                                cellValue = { column, rawValue ->
                                    UiDisplayValueResolver.resolveDisplayValue(
                                        schemas = schemas,
                                        tableName = config.tableName,
                                        columnName = column,
                                        rawValue = rawValue
                                    )
                                }
                            )
                        }

                        else -> Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No table data available",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else if (chartData != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                ) {
                    val chartValueFormatter = ChartDisplayValueFormatterProvider.buildChartValueFormatter(
                        schemas = schemas,
                        tableName = config.tableName,
                        yAxisColumn = config.yAxisColumn
                    )

                    when (config.chartType) {
                        ChartType.LINE -> PrismLineChart(
                            data = chartData,
                            theme = chartTheme,
                            valueFormatter = chartValueFormatter
                        )
                        ChartType.BAR -> PrismBarChart(
                            data = chartData,
                            theme = chartTheme,
                            valueFormatter = chartValueFormatter
                        )
                        ChartType.PIE -> PrismPieChart(
                            data = chartData,
                            theme = chartTheme,
                            valueFormatter = chartValueFormatter
                        )
                        ChartType.TABLE -> Unit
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

private const val TABLE_CARD_LIMIT = 20
