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
import dev.seenu.prism.core.query.Filter
import dev.seenu.prism.core.query.FilterExpression
import dev.seenu.prism.core.query.FilterGroup
import dev.seenu.prism.core.query.FilterOperator
import dev.seenu.prism.core.query.SortOrder
import dev.seenu.prism.core.query.legacyFiltersForCompatibility
import dev.seenu.prism.core.result.PrismResult
import dev.seenu.prism.ui.creator.filter.FilterDraftAction
import dev.seenu.prism.ui.creator.filter.FilterTreeValidationState
import dev.seenu.prism.ui.creator.filter.addGroup
import dev.seenu.prism.ui.creator.filter.addRule
import dev.seenu.prism.ui.creator.filter.canonicalizeFilterDraft
import dev.seenu.prism.ui.creator.filter.collapseIfEmpty
import dev.seenu.prism.ui.creator.filter.removeNode
import dev.seenu.prism.ui.creator.filter.updateGroupOperator
import dev.seenu.prism.ui.creator.filter.updateRule
import dev.seenu.prism.ui.creator.filter.validateFilterDraft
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
        refreshSchema()
    }

    /**
     * Reloads the available tables and revalidates the current creator draft.
     *
     * If the previously selected table disappears, the creator flow is cleared back to its
     * initial state. If the table still exists but its columns changed, the draft is kept and
     * revalidated against the refreshed schema.
     */
    fun refreshSchema() {
        viewModelScope.launch {
            logger.debug(TAG, "Loading available tables")
            when (val result = Prism.schemaProvider.discoverSchema()) {
                is PrismResult.Success -> {
                    logger.info(TAG, "Loaded ${result.data.size} tables: ${result.data.map { it.tableName }}")
                    val current = _uiState.value
                    // A schema refresh does not clear an in-progress filter draft; it revalidates
                    // the existing tree against the (possibly changed) columns of the same table.
                    val refreshedTable = current.selectedTable?.let { selected ->
                        result.data.find { it.tableName == selected.tableName }
                    }
                    val isSelectedTableMissing = current.selectedTable != null && refreshedTable == null
                    _uiState.value = current.copy(
                        availableTables = result.data,
                        isLoading = false,
                        selectedTable = when {
                            isSelectedTableMissing -> null
                            refreshedTable != null -> refreshedTable
                            else -> current.selectedTable
                        },
                        selectedXColumn = if (isSelectedTableMissing) null else current.selectedXColumn,
                        selectedYColumn = if (isSelectedTableMissing) null else current.selectedYColumn,
                        previewData = if (isSelectedTableMissing) null else current.previewData,
                        error = if (isSelectedTableMissing) null else current.error,
                        filterDraft = if (isSelectedTableMissing) null else current.filterDraft,
                        filterValidation = if (isSelectedTableMissing) {
                            FilterTreeValidationState.Valid
                        } else {
                            validateFilterDraft(
                                current.filterDraft,
                                refreshedTable?.columns ?: current.selectedTable?.columns.orEmpty()
                            )
                        }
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
        // Filters are table-specific, so switching tables resets the filter draft.
        _uiState.value = _uiState.value.copy(
            selectedTable = table,
            selectedXColumn = null,
            selectedYColumn = null,
            previewData = null,
            filterDraft = null,
            filterValidation = FilterTreeValidationState.Valid
        )
    }

    /**
     * Applies a [FilterDraftAction] to the in-progress filter draft, then revalidates it
     * against the columns of the currently selected table.
     *
     * Deleting the last rule or group collapses the draft back to `null` instead of
     * leaving an empty tree behind (see [collapseIfEmpty]).
     */
    fun onFilterAction(action: FilterDraftAction) {
        val state = _uiState.value
        val columns = state.selectedTable?.columns.orEmpty()

        val updatedDraft = when (action) {
            is FilterDraftAction.AddRule ->
                state.filterDraft.addRule(action.path, Filter("", FilterOperator.EQUALS, ""))
            is FilterDraftAction.AddGroup -> state.filterDraft.addGroup(action.path)
            is FilterDraftAction.UpdateRule -> state.filterDraft.updateRule(action.path, action.rule)
            is FilterDraftAction.UpdateGroupOperator ->
                state.filterDraft.updateGroupOperator(action.path, action.operator)
            is FilterDraftAction.RemoveNode -> state.filterDraft.removeNode(action.path)
            FilterDraftAction.Clear -> null
        }.collapseIfEmpty()

        logger.debug(TAG, "Filter draft action applied: $action")
        _uiState.value = state.copy(
            filterDraft = updatedDraft,
            filterValidation = validateFilterDraft(updatedDraft, columns)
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

    /**
     * Resets the full creator session back to its initial state while preserving loaded tables.
     */
    fun reset() {
        val current = _uiState.value
        _uiState.value = current.copy(
            isLoading = false,
            selectedTable = null,
            selectedXColumn = null,
            selectedYColumn = null,
            chartType = ChartType.BAR,
            aggregation = Aggregation.COUNT,
            title = "",
            previewData = null,
            error = null,
            filterDraft = null,
            filterValidation = FilterTreeValidationState.Valid
        )
    }

    /** Generates a preview of the chart with current settings. */
    fun preview() {
        val state = _uiState.value
        val config = buildConfig(state) ?: run {
            logger.warn(
                TAG,
                "Preview aborted: incomplete configuration (table, X, or Y column not selected) " +
                    "or invalid filter draft (${state.filterValidation})"
            )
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
            logger.warn(TAG, "Save aborted: incomplete configuration or invalid filter draft (${state.filterValidation})")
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
        if (state.filterValidation != FilterTreeValidationState.Valid) return null

        // The draft is the single source of truth for filtering; canonicalize it into the
        // ChartConfig.filterExpression tree and mirror it into the legacy `filters` field
        // only when it is a flat AND-of-rules, so older readers can still understand it.
        val canonicalFilterExpression = state.filterDraft?.let {
            canonicalizeFilterDraft(it, table.columns)
        }
        val legacyFilters = (canonicalFilterExpression as? FilterGroup).legacyFiltersForCompatibility()

        return ChartConfig(
            id = UUID.randomUUID().toString(),
            title = state.title.ifEmpty { "${state.aggregation.name} of ${yCol.displayName} by ${xCol.displayName}" },
            chartType = state.chartType,
            tableName = table.tableName,
            xAxisColumn = xCol.columnName,
            yAxisColumn = yCol.columnName,
            aggregation = state.aggregation,
            filters = legacyFilters,
            sortOrder = SortOrder.NONE,
            filterExpression = canonicalFilterExpression
        )
    }

    private companion object {
        const val TAG = "ChartCreatorViewModel"
    }
}

/**
 * UI state for the chart creator screen.
 *
 * @property filterDraft The in-progress filter tree edited via [ChartCreatorViewModel.onFilterAction],
 *   or `null` when no filters have been configured. Only normalized/canonicalized into
 *   `ChartConfig.filterExpression` at preview/save time.
 * @property filterValidation The current [FilterTreeValidationState] for [filterDraft]. Preview
 *   and save are both blocked while this is [FilterTreeValidationState.Invalid].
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
    val error: String? = null,
    val filterDraft: FilterExpression? = null,
    val filterValidation: FilterTreeValidationState = FilterTreeValidationState.Valid
)
