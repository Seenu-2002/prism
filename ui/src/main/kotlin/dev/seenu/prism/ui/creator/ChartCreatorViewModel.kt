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

    private val _uiState = MutableStateFlow(ChartCreatorUiState())
    /** Observable UI state for the chart creator. */
    val uiState: StateFlow<ChartCreatorUiState> = _uiState.asStateFlow()

    init {
        loadTables()
    }

    private fun loadTables() {
        viewModelScope.launch {
            when (val result = Prism.schemaProvider.discoverSchema()) {
                is PrismResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        availableTables = result.data,
                        isLoading = false
                    )
                }
                is PrismResult.Error -> {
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
        _uiState.value = _uiState.value.copy(
            selectedTable = table,
            selectedXColumn = null,
            selectedYColumn = null,
            previewData = null
        )
    }

    /** Selects the X-axis column. */
    fun selectXColumn(column: ColumnSchema) {
        _uiState.value = _uiState.value.copy(selectedXColumn = column)
    }

    /** Selects the Y-axis column. */
    fun selectYColumn(column: ColumnSchema) {
        _uiState.value = _uiState.value.copy(selectedYColumn = column)
    }

    /** Sets the chart type. */
    fun setChartType(chartType: ChartType) {
        _uiState.value = _uiState.value.copy(chartType = chartType)
    }

    /** Sets the aggregation function. */
    fun setAggregation(aggregation: Aggregation) {
        _uiState.value = _uiState.value.copy(aggregation = aggregation)
    }

    /** Sets the chart title. */
    fun setTitle(title: String) {
        _uiState.value = _uiState.value.copy(title = title)
    }

    /** Generates a preview of the chart with current settings. */
    fun preview() {
        val state = _uiState.value
        val config = buildConfig(state) ?: return

        viewModelScope.launch {
            when (val result = Prism.dataSource.executeQuery(config)) {
                is PrismResult.Success -> {
                    _uiState.value = _uiState.value.copy(previewData = result.data)
                }
                is PrismResult.Error -> {
                    _uiState.value = _uiState.value.copy(error = result.exception.message)
                }
            }
        }
    }

    /** Saves the current chart configuration. */
    fun save(onSaved: (ChartConfig) -> Unit) {
        val state = _uiState.value
        val config = buildConfig(state) ?: return

        viewModelScope.launch {
            when (Prism.configStore.saveChartConfig(config)) {
                is PrismResult.Success -> onSaved(config)
                is PrismResult.Error -> {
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
