package dev.seenu.prism.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.seenu.prism.core.Prism
import dev.seenu.prism.core.resolveColumnLabel
import dev.seenu.prism.core.model.ChartConfig
import dev.seenu.prism.core.model.RecordTablePage
import dev.seenu.prism.core.result.PrismResult
import dev.seenu.prism.ui.charts.table.PrismTableChart
import dev.seenu.prism.ui.formatting.ChartDisplayValueFormatterProvider
import dev.seenu.prism.ui.formatting.UiDisplayValueResolver
import dev.seenu.prism.ui.theme.LocalPrismChartTheme
import kotlinx.coroutines.flow.first

/**
 * Screen that renders raw records matching drilldown criteria from chart detail selection.
 *
 * @param chartId The source chart ID for retrieving chart configuration.
 * @param selectedXAxisValue The selected x-axis value used to build drilldown filters.
 * @param onBack Callback invoked when user taps navigation back.
 * @param modifier [Modifier] for layout customization.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrismDrilldownRecordsScreen(
    chartId: String,
    selectedXAxisValue: String,
    selectedXAxisIsNull: Boolean = false,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val chartTheme = LocalPrismChartTheme.current
    var chartConfig by remember { mutableStateOf<ChartConfig?>(null) }
    var criteria by remember { mutableStateOf<DrilldownCriteria?>(null) }
    var page by remember { mutableStateOf<RecordTablePage?>(null) }
    var offset by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var schemas by remember { mutableStateOf(emptyList<dev.seenu.prism.core.model.TableSchema>()) }

    LaunchedEffect(Unit) {
        when (val schemaResult = Prism.schemaProvider.discoverSchema()) {
            is PrismResult.Success -> {
                schemas = schemaResult.data
            }
            is PrismResult.Error -> {
                Prism.logger.warn(TAG, "Failed to discover schemas: ${schemaResult.exception.message}")
            }
        }
    }

    LaunchedEffect(chartId, selectedXAxisValue, selectedXAxisIsNull) {
        isLoading = true
        page = null
        val foundConfig = Prism.configStore.getChartConfigs().first().firstOrNull { it.id == chartId }
        if (foundConfig == null) {
            chartConfig = null
            criteria = null
            page = null
            errorMessage = "Chart not found"
            isLoading = false
            return@LaunchedEffect
        }

        chartConfig = foundConfig
        val displayValueFormatter = ChartDisplayValueFormatterProvider.buildChartValueFormatter(
            schemas = schemas,
            tableName = foundConfig.tableName,
            yAxisColumn = foundConfig.yAxisColumn
        )
        criteria = DrilldownCriteria.fromXAxisValue(
            chartConfig = foundConfig,
            xAxisValue = selectedXAxisValue,
            isXAxisNull = selectedXAxisIsNull,
            displayValueFormatter = displayValueFormatter
        )
        offset = 0
        errorMessage = null
    }

    LaunchedEffect(chartConfig, criteria, offset) {
        val currentConfig = chartConfig ?: return@LaunchedEffect
        val currentCriteria = criteria ?: return@LaunchedEffect
        val hasExistingPage = page != null
        if (!hasExistingPage) {
            isLoading = true
        }
        when (val result = Prism.dataSource.queryRecords(currentCriteria.toRecordQuery(currentConfig, PAGE_SIZE, offset))) {
            is PrismResult.Success -> {
                page = result.data
                errorMessage = null
            }

            is PrismResult.Error -> {
                if (!hasExistingPage) {
                    page = null
                    errorMessage = result.exception.message ?: "Unable to load drilldown records"
                }
            }
        }
        isLoading = false
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(text = criteria?.summaryText ?: "Drilldown")
                },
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
            val contentState = resolveDrilldownContentState(isLoading, errorMessage, page)
            when (contentState) {
                DrilldownContentState.LOADING -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                DrilldownContentState.ERROR -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = errorMessage ?: "Unknown error",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                DrilldownContentState.NO_DATA -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No drilldown records available",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                DrilldownContentState.EMPTY_DATA,
                DrilldownContentState.DATA -> {
                    val currentPage = page ?: return@Column
                    val currentConfig = chartConfig ?: return@Column
                    if (contentState == DrilldownContentState.EMPTY_DATA) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No records found for this drilldown",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        PrismTableChart(
                            page = currentPage,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            theme = chartTheme,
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
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { offset = (offset - PAGE_SIZE).coerceAtLeast(0) },
                            enabled = offset > 0,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Previous")
                        }
                        Button(
                            onClick = { offset += PAGE_SIZE },
                            enabled = currentPage.hasMore,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Next")
                        }
                    }
                }
            }
        }
    }
}

private const val PAGE_SIZE = 50

internal enum class DrilldownContentState {
    LOADING,
    ERROR,
    NO_DATA,
    EMPTY_DATA,
    DATA
}

internal fun resolveDrilldownContentState(
    isLoading: Boolean,
    errorMessage: String?,
    page: RecordTablePage?
): DrilldownContentState {
    if (isLoading && page == null) {
        return DrilldownContentState.LOADING
    }
    if (errorMessage != null && page == null) {
        return DrilldownContentState.ERROR
    }
    if (page == null) {
        return DrilldownContentState.NO_DATA
    }
    if (page.rows.isEmpty()) {
        return DrilldownContentState.EMPTY_DATA
    }
    return DrilldownContentState.DATA
}

private const val TAG = "PrismDrilldownRecordsScreen"
