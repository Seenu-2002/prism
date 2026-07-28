package dev.seenu.prism.ui.creator

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.activity.compose.BackHandler
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.seenu.prism.core.Prism
import dev.seenu.prism.core.model.ChartConfig
import dev.seenu.prism.core.model.ChartType
import dev.seenu.prism.core.model.RecordTablePage
import dev.seenu.prism.core.query.Aggregation
import dev.seenu.prism.core.resolveColumnLabel
import dev.seenu.prism.core.result.PrismResult
import dev.seenu.prism.ui.charts.bar.PrismBarChart
import dev.seenu.prism.ui.charts.line.PrismLineChart
import dev.seenu.prism.ui.charts.pie.PrismPieChart
import dev.seenu.prism.ui.charts.table.PrismTableChart
import dev.seenu.prism.ui.common.SelectableCardSurface
import dev.seenu.prism.ui.creator.filter.FilterTreeValidationState
import dev.seenu.prism.ui.formatting.ChartDisplayValueFormatterProvider
import dev.seenu.prism.ui.formatting.UiDisplayValueResolver
import dev.seenu.prism.ui.table.previewTableRecordQuery
import dev.seenu.prism.ui.theme.LocalPrismChartTheme

/**
 * Chart creator screen composable for building new chart configurations.
 *
 * Guides the user through selecting a table, mapping columns, choosing a
 * chart type and aggregation, previewing the result, and saving.
 *
 * @param modifier [Modifier] for layout customization.
 * @param onSave Callback when the chart is saved, receiving the [ChartConfig].
 * @param onCancel Callback when the user cancels chart creation.
 * @param onEditFilters Callback when the user wants to open the full-screen filter editor.
 * @param viewModel The [ChartCreatorViewModel] instance.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrismChartCreatorScreen(
    modifier: Modifier = Modifier,
    onSave: (ChartConfig) -> Unit = {},
    onCancel: () -> Unit = {},
    onEditFilters: () -> Unit,
    viewModel: ChartCreatorViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val chartTheme = LocalPrismChartTheme.current
    var tablePreviewPage by remember { mutableStateOf<RecordTablePage?>(null) }
    var tablePreviewErrorMessage by remember { mutableStateOf<String?>(null) }
    var isTablePreviewLoading by remember { mutableStateOf(false) }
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

    BackHandler(onBack = onCancel)

    LaunchedEffect(
        uiState.chartType,
        uiState.selectedTable?.tableName
    ) {
        if (uiState.chartType != ChartType.TABLE) {
            tablePreviewPage = null
            tablePreviewErrorMessage = null
            isTablePreviewLoading = false
            return@LaunchedEffect
        }

        val table = uiState.selectedTable ?: run {
            tablePreviewPage = null
            tablePreviewErrorMessage = "Select a table to preview records"
            isTablePreviewLoading = false
            return@LaunchedEffect
        }

        isTablePreviewLoading = true
        when (
            val result = Prism.dataSource.queryRecords(
                previewTableRecordQuery(
                    tableName = table.tableName,
                    limit = TABLE_PREVIEW_LIMIT
                )
            )
        ) {
            is PrismResult.Success -> {
                tablePreviewPage = result.data
                tablePreviewErrorMessage = null
            }

            is PrismResult.Error -> {
                tablePreviewPage = null
                tablePreviewErrorMessage = result.exception.message ?: "Unable to load table preview"
            }
        }

        isTablePreviewLoading = false
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(title = { Text("Create Chart") })
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CreatorSectionCard(
                title = "Basics",
                subtitle = "Name the chart and choose the source table."
            ) {
                OutlinedTextField(
                    value = uiState.title,
                    onValueChange = { viewModel.setTitle(it) },
                    label = { Text("Chart Title") },
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Source table", style = MaterialTheme.typography.titleSmall)
                uiState.availableTables.forEach { table ->
                    val selected = uiState.selectedTable == table
                    SelectableCardSurface(
                        selected = selected,
                        onClick = { viewModel.selectTable(table) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("creator-table-${table.tableName}")
                    ) {
                        Column {
                            Text(
                                text = table.displayName,
                                style = if (selected) {
                                    MaterialTheme.typography.bodyLarge
                                } else {
                                    MaterialTheme.typography.bodyMedium
                                }
                            )
                            Text(
                                text = table.tableName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                CreatorSelectionSummary(
                    label = "Selected table",
                    value = uiState.selectedTable?.displayName
                )
            }

            CreatorSectionCard(
                title = "Axes & Aggregation",
                subtitle = if (uiState.selectedTable == null) {
                    "Pick a table to configure axes and summary behavior."
                } else {
                    "Map the columns and choose how values are summarized."
                }
            ) {
                val selectedTable = uiState.selectedTable
                if (selectedTable == null) {
                    Text(
                        text = "Select a table first to configure axes and aggregation.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    CreatorColumnPickerSection(
                        tableName = selectedTable.tableName,
                        columns = selectedTable.columns,
                        selectedXColumn = uiState.selectedXColumn,
                        selectedYColumn = uiState.selectedYColumn,
                        onXColumnSelected = { col -> viewModel.selectXColumn(col) },
                        onYColumnSelected = { col -> viewModel.selectYColumn(col) },
                        columnLabel = { columnName ->
                            Prism.resolveColumnLabel(selectedTable.tableName, columnName)
                        }
                    )

                    Text("Chart Type", style = MaterialTheme.typography.titleSmall)
                    SelectionCardRow(
                        items = ChartType.entries,
                        selectedItem = uiState.chartType,
                        onItemSelected = { viewModel.setChartType(it) },
                        itemLabel = { chartType ->
                            chartType.name.lowercase().replaceFirstChar { ch -> ch.uppercase() }
                        },
                        itemTag = { chartType -> "creator-chart-type-${chartType.name.lowercase()}" }
                    )

                    Text("Aggregation", style = MaterialTheme.typography.titleSmall)
                    val aggregations = listOf(Aggregation.COUNT, Aggregation.SUM, Aggregation.AVG)
                    SelectionCardRow(
                        items = aggregations,
                        selectedItem = uiState.aggregation,
                        onItemSelected = { viewModel.setAggregation(it) },
                        itemLabel = { aggregation ->
                            aggregation.name.lowercase().replaceFirstChar { ch -> ch.uppercase() }
                        },
                        itemTag = { aggregation -> "creator-aggregation-${aggregation.name.lowercase()}" }
                    )
                }
            }

            CreatorSectionCard(
                title = "Filters",
                subtitle = "Refine the records before previewing the chart."
            ) {
                val selectedTable = uiState.selectedTable
                if (selectedTable == null) {
                    Text(
                        text = "Select a table first to configure filters.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = "Current filters: ${summarizeFilterDraft(uiState.filterDraft)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (uiState.filterValidation != FilterTreeValidationState.Valid) {
                        Text(
                            text = "Fix filter validation issues in the editor before previewing or saving.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    OutlinedButton(
                        onClick = onEditFilters,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (uiState.filterDraft == null) "Add filters" else "Edit filters")
                    }
                }
            }

            CreatorSectionCard(
                title = "Preview",
                subtitle = "See the chart before saving."
            ) {
                if (uiState.chartType == ChartType.TABLE) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                    ) {
                        when {
                            isTablePreviewLoading -> {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator()
                                }
                            }

                            tablePreviewErrorMessage != null -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = tablePreviewErrorMessage
                                            ?: "Unable to load table preview",
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }

                            tablePreviewPage != null -> {
                                tablePreviewPage?.let { page ->
                                    uiState.selectedTable?.let { table ->
                                        PrismTableChart(
                                            page = page,
                                            modifier = Modifier.fillMaxSize(),
                                            theme = chartTheme,
                                            columnLabel = { columnName ->
                                                Prism.resolveColumnLabel(table.tableName, columnName)
                                            },
                                            cellValue = { column, rawValue ->
                                                UiDisplayValueResolver.resolveDisplayValue(
                                                    schemas = schemas,
                                                    tableName = table.tableName,
                                                    columnName = column,
                                                    rawValue = rawValue
                                                )
                                            }
                                        )
                                    }
                                }
                            }

                            else -> {
                                Box(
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
                    }
                } else {
                    uiState.previewData?.let { data ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                        ) {
                            val chartValueFormatter = ChartDisplayValueFormatterProvider.buildChartValueFormatter(
                                schemas = schemas,
                                tableName = uiState.selectedTable?.tableName ?: "",
                                yAxisColumn = uiState.selectedYColumn?.columnName
                            )

                            when (uiState.chartType) {
                                ChartType.LINE -> PrismLineChart(
                                    data = data,
                                    theme = chartTheme,
                                    valueFormatter = chartValueFormatter
                                )

                                ChartType.BAR -> PrismBarChart(
                                    data = data,
                                    theme = chartTheme,
                                    valueFormatter = chartValueFormatter
                                )

                                ChartType.PIE -> PrismPieChart(
                                    data = data,
                                    theme = chartTheme,
                                    valueFormatter = chartValueFormatter
                                )

                                ChartType.TABLE -> Unit
                            }
                        }
                    }
                }
            }

            CreatorSectionCard(
                title = "Actions",
                subtitle = "Preview or save when the configuration looks right."
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val isFilterValid = uiState.filterValidation == FilterTreeValidationState.Valid
                    OutlinedButton(
                        onClick = { viewModel.preview() },
                        enabled = isFilterValid,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Preview")
                    }
                    Button(
                        onClick = { viewModel.save(onSave) },
                        enabled = isFilterValid,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Save")
                    }
                }

                OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                    Text("Cancel")
                }
            }
        }
    }
}

private fun summarizeFilterDraft(draft: dev.seenu.prism.core.query.FilterExpression?): String {
    return when (draft) {
        null -> "None"
        is dev.seenu.prism.core.query.Filter -> "1 condition"
        is dev.seenu.prism.core.query.FilterGroup -> {
            val ruleCount = countFilterRules(draft)
            if (ruleCount == 1) "1 condition" else "$ruleCount conditions"
        }
    }
}

private fun countFilterRules(expression: dev.seenu.prism.core.query.FilterExpression): Int {
    return when (expression) {
        is dev.seenu.prism.core.query.Filter -> 1
        is dev.seenu.prism.core.query.FilterGroup ->
            expression.children.sumOf { child -> countFilterRules(child) }
    }
}

@Composable
private fun <T> SelectionCardRow(
    items: List<T>,
    selectedItem: T,
    onItemSelected: (T) -> Unit,
    itemLabel: (T) -> String,
    itemTag: (T) -> String
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { item ->
            val selected = item == selectedItem
            SelectableCardSurface(
                selected = selected,
                onClick = { onItemSelected(item) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(itemTag(item))
            ) {
                Text(text = itemLabel(item))
            }
        }
    }
}

private const val TABLE_PREVIEW_LIMIT = 20
private const val TAG = "PrismChartCreatorScreen"
