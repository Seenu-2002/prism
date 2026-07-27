package dev.seenu.prism.ui.detail

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import dev.seenu.prism.core.resolveColumnLabel
import dev.seenu.prism.core.model.ChartConfig
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.ChartType
import dev.seenu.prism.core.model.DataPoint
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
import kotlinx.coroutines.flow.first

/**
 * Full-screen chart detail screen with drilldown support.
 *
 * Loads the [ChartConfig] for [chartId] from [Prism.configStore], then fetches
 * and displays the chart data in full-screen mode. When a user taps a data point,
 * its metadata is shown in the drilldown section below the chart.
 *
 * @param chartId   The ID of the chart to display.
 * @param onBack    Callback invoked when the user presses the back navigation icon.
 * @param onShowDrilldown Callback invoked when user requests drilldown records for selection.
 * @param modifier  [Modifier] for layout customization.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrismChartDetailScreen(
    chartId: String,
    onBack: () -> Unit,
    onShowDrilldown: (chartId: String, selectedXAxisValue: String, selectedXAxisIsNull: Boolean) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val chartTheme = LocalPrismChartTheme.current
    var config by remember { mutableStateOf<ChartConfig?>(null) }
    var chartData by remember { mutableStateOf<ChartData?>(null) }
    var tablePage by remember { mutableStateOf<RecordTablePage?>(null) }
    var selectedPoint by remember { mutableStateOf<DataPoint?>(null) }
    var selectedRow by remember { mutableStateOf<Map<String, String?>?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var schemas by remember { mutableStateOf(emptyList<dev.seenu.prism.core.model.TableSchema>()) }

    LaunchedEffect(chartId) {
        val logger = Prism.logger
        logger.debug(TAG, "Loading chart detail for id='$chartId'")

        val foundConfig = Prism.configStore.getChartConfigs().first()
            .firstOrNull { it.id == chartId }

        if (foundConfig == null) {
            logger.error(TAG, "Chart not found for id='$chartId'")
            errorMessage = "Chart not found"
            isLoading = false
            return@LaunchedEffect
        }
        config = foundConfig
        logger.debug(TAG, "Config resolved: '${foundConfig.title}' (type=${foundConfig.chartType})")

        if (foundConfig.chartType == ChartType.TABLE) {
            when (val result = Prism.dataSource.queryRecords(foundConfig.toTableRecordQuery(TABLE_DETAIL_LIMIT))) {
                is PrismResult.Success -> {
                    logger.info(TAG, "Table detail loaded: ${result.data.rows.size} rows for '${foundConfig.title}'")
                    tablePage = result.data
                    errorMessage = null
                }

                is PrismResult.Error -> {
                    logger.error(
                        TAG,
                        "Failed to load table detail for '${foundConfig.title}': ${result.exception.message}"
                    )
                    errorMessage = result.exception.message ?: "Unable to load table data"
                }
            }
        } else {
            when (val result = Prism.dataSource.executeQuery(foundConfig)) {
                is PrismResult.Success -> {
                    logger.info(
                        TAG,
                        "Chart detail loaded: ${result.data.dataPoints.size} data points for '${foundConfig.title}'"
                    )
                    chartData = result.data
                    errorMessage = null
                }

                is PrismResult.Error -> {
                    logger.error(
                        TAG,
                        "Failed to load chart detail for '${foundConfig.title}': ${result.exception.message}"
                    )
                    errorMessage = result.exception.message ?: "Unable to load chart data"
                }
            }
        }
        
        // Discover schemas for formatting
        when (val schemaResult = Prism.schemaProvider.discoverSchema()) {
            is PrismResult.Success -> {
                schemas = schemaResult.data
            }
            is PrismResult.Error -> {
                Prism.logger.warn(TAG, "Failed to discover schemas: ${schemaResult.exception.message}")
            }
        }
        
        isLoading = false
    }

    val onPointClick: (DataPoint) -> Unit = { point ->
        Prism.logger.debug(TAG, "Data point selected: label='${point.label}' value=${point.value}")
        selectedPoint = if (selectedPoint == point) null else point
    }

    val drilldownDisplayValueFormatter = config?.let {
        ChartDisplayValueFormatterProvider.buildChartValueFormatter(
            schemas = schemas,
            tableName = it.tableName,
            yAxisColumn = it.yAxisColumn
        )
    }
    val drilldownCriteria = buildDrilldownCriteriaForSelection(
        chartConfig = config,
        selectedPoint = selectedPoint,
        displayValueFormatter = drilldownDisplayValueFormatter
    )

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(config?.title ?: "") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            when {
                isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                errorMessage != null -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = errorMessage ?: "Unknown error",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                else -> {
                    val currentConfig = config
                    val currentData = chartData
                    val currentTablePage = tablePage
                    if (currentConfig != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            when (currentConfig.chartType) {
                                ChartType.LINE -> currentData?.let {
                                    PrismLineChart(
                                        data = it,
                                        theme = chartTheme,
                                        selectedDataPoint = selectedPoint,
                                        onDataPointClick = onPointClick,
                                        valueFormatter = drilldownDisplayValueFormatter
                                    )
                                }

                                ChartType.BAR -> currentData?.let {
                                    PrismBarChart(
                                        data = it,
                                        theme = chartTheme,
                                        selectedDataPoint = selectedPoint,
                                        onDataPointClick = onPointClick,
                                        valueFormatter = drilldownDisplayValueFormatter
                                    )
                                }

                                ChartType.PIE -> currentData?.let {
                                    PrismPieChart(
                                        data = it,
                                        theme = chartTheme,
                                        selectedDataPoint = selectedPoint,
                                        onDataPointClick = onPointClick,
                                        valueFormatter = drilldownDisplayValueFormatter
                                    )
                                }

                                ChartType.TABLE -> {
                                    if (currentTablePage != null) {
                                        PrismTableChart(
                                            page = currentTablePage,
                                            modifier = Modifier.fillMaxSize(),
                                            theme = chartTheme,
                                            selectedRow = selectedRow,
                                            onRowClick = { row -> selectedRow = row },
                                            columnLabel = { columnName ->
                                                Prism.resolveColumnLabel(currentConfig.tableName, columnName)
                                            },
                                            cellValue = { column, rawValue ->
                                                UiDisplayValueResolver.resolveDisplayValue(
                                                    schemas = schemas,
                                                    tableName = currentConfig.tableName,
                                                    columnName = column,
                                                    rawValue = rawValue
                                                )
                                            }
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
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
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        if (currentConfig.chartType != ChartType.TABLE) {
                            drilldownCriteria?.let { criteria ->
                                val point = selectedPoint ?: return@let
                                val formattedXValue = criteria.displayValue ?: point.label
                                val formattedYValue = drilldownDisplayValueFormatter
                                    ?.invoke(point.value.toString()) ?: point.value.toString()
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Text(
                                            text = "${criteria.xAxisColumnLabel}: $formattedXValue",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = "Value: $formattedYValue",
                                            style = MaterialTheme.typography.bodyLarge
                                        )
                                        point.metadata.forEach { (key, value) ->
                                            Text(
                                                text = "${Prism.resolveColumnLabel(currentConfig.tableName, key)}: $value",
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Button(
                                            onClick = {
                                                onShowDrilldown(chartId, criteria.xAxisValue, criteria.isXAxisNull)
                                            }
                                        ) {
                                            Text(text = "Show drilldown")
                                        }
                                    }
                                }
                            }
                        } else {
                            selectedRow?.let { row ->
                                val rowCriteria = DrilldownCriteria.fromRow(
                                    chartConfig = currentConfig,
                                    row = row,
                                    displayValueFormatter = drilldownDisplayValueFormatter
                                )
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Text(
                                            text = "Selected: ${rowCriteria.summaryText}",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Button(
                                            onClick = {
                                                onShowDrilldown(chartId, rowCriteria.xAxisValue, rowCriteria.isXAxisNull)
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(text = "Show drilldown (${rowCriteria.summaryText})")
                                        }
                                    }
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
private const val TABLE_DETAIL_LIMIT = 100

internal fun buildDrilldownCriteriaForSelection(
    chartConfig: ChartConfig?,
    selectedPoint: DataPoint?,
    displayValueFormatter: ((String) -> String)? = null
): DrilldownCriteria? {
    if (chartConfig == null || chartConfig.chartType == ChartType.TABLE || selectedPoint == null) {
        return null
    }
    return DrilldownCriteria.fromSelection(
        chartConfig = chartConfig,
        selectedPoint = selectedPoint,
        displayValueFormatter = displayValueFormatter
    )
}
