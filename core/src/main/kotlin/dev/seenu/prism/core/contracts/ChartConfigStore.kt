package dev.seenu.prism.core.contracts

import dev.seenu.prism.core.model.ChartConfig
import dev.seenu.prism.core.result.PrismResult
import kotlinx.coroutines.flow.Flow

/**
 * Contract for persisting and retrieving chart configurations.
 *
 * Chart configurations are the user's saved charts — each one represents
 * a chart tile on the dashboard. This store manages their lifecycle.
 *
 * Implementations must emit updates reactively via [Flow] to support
 * real-time dashboard updates when charts are added or removed.
 *
 * @see dev.seenu.prism.db.room.RoomChartConfigStore for the Room implementation
 */
interface ChartConfigStore {

    /**
     * Observes all saved chart configurations as a reactive [Flow].
     *
     * The Flow emits a new list whenever the underlying data changes
     * (chart added, updated, or deleted).
     *
     * @return A [Flow] emitting the current list of [ChartConfig] entries.
     */
    fun getChartConfigs(): Flow<List<ChartConfig>>

    /**
     * Persists a new chart configuration or updates an existing one.
     *
     * If a configuration with the same [ChartConfig.id] already exists,
     * it is replaced entirely.
     *
     * @param config The chart configuration to save.
     * @return A [PrismResult] indicating success or describing the failure.
     */
    suspend fun saveChartConfig(config: ChartConfig): PrismResult<Unit>

    /**
     * Deletes a chart configuration by its unique identifier.
     *
     * @param id The unique identifier of the chart configuration to delete.
     * @return A [PrismResult] indicating success or describing the failure.
     */
    suspend fun deleteChartConfig(id: String): PrismResult<Unit>
}
