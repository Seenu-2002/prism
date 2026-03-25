package dev.seenu.prism.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.seenu.prism.core.Prism
import dev.seenu.prism.core.model.ChartConfig
import dev.seenu.prism.core.model.ChartData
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

    private val _uiState = MutableStateFlow(DashboardUiState())
    /** Observable UI state for the dashboard screen. */
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    init {
        observeChartConfigs()
    }

    private fun observeChartConfigs() {
        viewModelScope.launch {
            Prism.configStore.getChartConfigs().collect { configs ->
                _uiState.value = _uiState.value.copy(
                    chartConfigs = configs,
                    isLoading = false
                )
                loadChartData(configs)
            }
        }
    }

    private suspend fun loadChartData(configs: List<ChartConfig>) {
        val dataMap = mutableMapOf<String, ChartData>()
        configs.forEach { config ->
            when (val result = Prism.dataSource.executeQuery(config)) {
                is PrismResult.Success -> dataMap[config.id] = result.data
                is PrismResult.Error -> { /* Log error, skip this chart */ }
            }
        }
        _uiState.value = _uiState.value.copy(chartDataMap = dataMap)
    }

    /**
     * Deletes a chart configuration from the dashboard.
     *
     * @param chartId The ID of the chart to delete.
     */
    fun deleteChart(chartId: String) {
        viewModelScope.launch {
            Prism.configStore.deleteChartConfig(chartId)
        }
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
