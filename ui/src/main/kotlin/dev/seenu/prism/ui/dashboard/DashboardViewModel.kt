package dev.seenu.prism.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.seenu.prism.core.Prism
import dev.seenu.prism.core.model.ChartConfig
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.ChartType
import dev.seenu.prism.core.result.PrismResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * ViewModel for the Prism dashboard screen.
 *
 * Manages the list of saved chart configurations and their corresponding
 * data, refreshing automatically when configurations change.
 */
class DashboardViewModel : ViewModel() {

    private val logger = Prism.logger
    private val _uiState = MutableStateFlow(DashboardUiState())
    /** Observable UI state for the dashboard screen. */
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    init {
        logger.debug(TAG, "Initializing DashboardViewModel")
        observeChartConfigs()
    }

    private fun observeChartConfigs() {
        viewModelScope.launch {
            logger.debug(TAG, "Starting chart config observation")
            Prism.configStore.getChartConfigs().collect { configs ->
                logger.info(TAG, "Received ${configs.size} chart configurations")
                _uiState.value = _uiState.value.copy(
                    chartConfigs = configs,
                    isLoading = false
                )
                loadChartData(configs)
            }
        }
    }

    private suspend fun loadChartData(configs: List<ChartConfig>) {
        logger.debug(TAG, "Loading chart data for ${configs.size} configs")
        val dataMap = mutableMapOf<String, ChartData>()
        configs.forEach { config ->
            if (config.chartType == ChartType.TABLE) {
                logger.verbose(TAG, "Skipping aggregate query for table chart '${config.title}'")
                return@forEach
            }
            when (val result = Prism.dataSource.executeQuery(config)) {
                is PrismResult.Success -> {
                    dataMap[config.id] = result.data
                    logger.verbose(TAG, "Loaded data for chart '${config.title}' (${result.data.dataPoints.size} points)")
                }
                is PrismResult.Error -> {
                    logger.error(TAG, "Failed to load data for chart '${config.title}': ${result.exception.message}")
                }
            }
        }
        logger.info(TAG, "Chart data loaded: ${dataMap.size}/${configs.size} charts successful")
        _uiState.value = _uiState.value.copy(chartDataMap = dataMap)
    }

    /**
     * Deletes a chart configuration from the dashboard.
     *
     * @param chartId The ID of the chart to delete.
     */
    fun deleteChart(chartId: String) {
        logger.info(TAG, "Deleting chart id=$chartId")
        viewModelScope.launch {
            when (val result = Prism.configStore.deleteChartConfig(chartId)) {
                is PrismResult.Success -> logger.info(TAG, "Chart deleted successfully id=$chartId")
                is PrismResult.Error -> logger.error(TAG, "Failed to delete chart id=$chartId: ${result.exception.message}")
            }
        }
    }

    private companion object {
        const val TAG = "DashboardViewModel"
    }
}

/**
 * UI state for the dashboard screen.
 *
 * @property isLoading Whether the dashboard is loading initial data.
 * @property chartConfigs The list of saved chart configurations.
 * @property chartDataMap Map of chart ID to its loaded [ChartData].
 * @property error Optional error message to display.
 */
data class DashboardUiState(
    val isLoading: Boolean = true,
    val chartConfigs: List<ChartConfig> = emptyList(),
    val chartDataMap: Map<String, ChartData> = emptyMap(),
    val error: String? = null
)
