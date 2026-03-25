package dev.seenu.prism.db.room.internal

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * Internal Room DAO for chart configuration CRUD operations.
 */
@Dao
internal interface ChartConfigDao {

    /**
     * Observes all chart configurations, ordered by most recently updated first.
     */
    @Query("SELECT * FROM prism_chart_configs ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ChartConfigEntity>>

    /**
     * Inserts or updates a chart configuration.
     */
    @Upsert
    suspend fun upsert(entity: ChartConfigEntity)

    /**
     * Deletes a chart configuration by its ID.
     */
    @Query("DELETE FROM prism_chart_configs WHERE id = :id")
    suspend fun deleteById(id: String)
}
