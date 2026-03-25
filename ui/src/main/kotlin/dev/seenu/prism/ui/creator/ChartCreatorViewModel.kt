package dev.seenu.prism.ui.creator

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.seenu.prism.core.Prism
import dev.seenu.prism.core.model.ChartConfig
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.ChartType
import dev.seenu.prism.core.model.ColumnSchema
import dev.seenu.prism.core.model.TableSchema
import dev.seenu.prism.core.query.Aggregation
import dev.seenu.prism.core.query.SortOrder
import dev.seenu.prism.core.result.PrismResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * ViewModel for the chart creator screen.
 *
 * Manages the step-by-step chart creation flow: table selection, column mapping,
 * aggregation choice, chart type selection, and preview.
 */
class ChartCreatorViewModel : ViewModel() {

    private val logger = Prism.logger
    private val _uiState = MutableStateFlow(ChartCreatorUiState())
    /** Observable UI state for the chart creator. */
    val uiState: StateFlow<ChartCreatorUiState> = _uiState.asStateFlow()

    init {
        logger.debug(TAG, "Initializing ChartCreatorViewModel")
        loadTables()
    }

    private fun loadTables() {
        viewModelScope.launch {
            logger.debug(TAG, "Loading available tables")
            when (val result = Prism.schemaProvider.discoverSchema()) {
                is PrismResult.Success -> {
                    logger.info(TAG, "Loaded ${result.data.size} tables: ${result.data.map { it.tableName }}")
                    _uiState.value = _uiState.value.copy(
                        availableTables = result.data,
                        isLoading = false
                    )
                }
                is PrismResult.Error -> {
                    logger.error(TAG, "Failed to load tables: ${result.exception.message}")
                    _uiState.value = _uiState.value.copy(
                        error = result.exception.message,
                        isLoading = false
                    )
                }
            }
        }
    }

    /** Selects a table for the chart. */
    fun selectTable(table: TableSchema) {
        logger.debug(TAG, "Table selected: '${table.tableName}' with ${table.columns.size} columns")
        _uiState.value = _uiState.value.copy(
            selectedTable = table,
            selectedXColumn = null,
            selectedYColumn = null,
            previewData = null
        )
    }

    /** Selects the X-axis column. */
    fun selectXColumn(column: ColumnSchema) {
        logger.debug(TAG, "X-axis column selected: '${column.columnName}' (${column.type})")
        _uiState.value = _uiState.value.copy(selectedXColumn = column)
    }

    /** Selects the Y-axis column. */
    fun selectYColumn(column: ColumnSchema) {
        logger.debug(TAG, "Y-axis column selected: '${column.columnName}' (${column.type})")
        _uiState.value = _uiState.value.copy(selectedYColumn = column)
    }

    /** Sets the chart type. */
    fun setChartType(chartType: ChartType) {
        logger.debug(TAG, "Chart type set to $chartType")
        _uiState.value = _uiState.value.copy(chartType = chartType)
    }

    /** Sets the aggregation function. */
    fun setAggregation(aggregation: Aggregation) {
        logger.debug(TAG, "Aggregation set to $aggregation")
        _uiState.value = _uiState.value.copy(aggregation = aggregation)
    }

    /** Sets the chart title. */
    fun setTitle(title: String) {
        _uiState.value = _uiState.value.copy(title = title)
    }

    /** Generates a preview of the chart with current settings. */
    fun preview() {
        val state = _uiState.value
        val config = buildConfig(state) ?: run {
            logger.warn(TAG, "Preview aborted: incomplete configuration (table, X, or Y column not selected)")
            return
        }

        viewModelScope.launch {
            logger.debug(TAG, "Generating preview for '${config.title}' on ${config.tableName}")
            when (val result = Prism.dataSource.executeQuery(config)) {
                is PrismResult.Success -> {
                    logger.info(TAG, "Preview generated: ${result.data.dataPoints.size} data points")
                    _uiState.value = _uiState.value.copy(previewData = result.data)
                }
                is PrismResult.Error -> {
                    logger.error(TAG, "Preview failed: ${result.exception.message}")
                    _uiState.value = _uiState.value.copy(error = result.exception.message)
                }
            }
        }
    }

    /** Saves the current chart configuration. */
    fun save(onSaved: (ChartConfig) -> Unit) {
        val state = _uiState.value
        val config = buildConfig(state) ?: run {
            logger.warn(TAG, "Save aborted: incomplete configuration")
            return
        }

        viewModelScope.launch {
            logger.debug(TAG, "Saving chart config id=${config.id} title='${config.title}'")
            when (Prism.configStore.saveChartConfig(config)) {
                is PrismResult.Success -> {
                    logger.info(TAG, "Chart saved successfully id=${config.id}")
                    onSaved(config)
                }
                is PrismResult.Error -> {
                    logger.error(TAG, "Failed to save chart id=${config.id}")
                    _uiState.value = _uiState.value.copy(error = "Failed to save chart")
                }
            }
        }
    }

    private fun buildConfig(state: ChartCreatorUiState): ChartConfig? {
        val table = state.selectedTable ?: return null
        val xCol = state.selectedXColumn ?: return null
        val yCol = state.selectedYColumn ?: return null

        return ChartConfig(
            id = UUID.randomUUID().toString(),
            title = state.title.ifEmpty { "${state.aggregation.name} of ${yCol.displayName} by ${xCol.displayName}" },
            chartType = state.chartType,
            tableName = table.tableName,
            xAxisColumn = xCol.columnName,
            yAxisColumn = yCol.columnName,
            aggregation = state.aggregation,
            sortOrder = SortOrder.NONE
        )
    }

    private companion object {
        const val TAG = "ChartCreatorViewModel"
    }
}

/**
 * UI state for the chart creator screen.
 */
data class ChartCreatorUiState(
    val isLoading: Boolean = true,
    val availableTables: List<TableSchema> = emptyList(),
    val selectedTable: TableSchema? = null,
    val selectedXColumn: ColumnSchema? = null,
    val selectedYColumn: ColumnSchema? = null,
    val chartType: ChartType = ChartType.BAR,
    val aggregation: Aggregation = Aggregation.COUNT,
    val title: String = "",
    val previewData: ChartData? = null,
    val error: String? = null
)
