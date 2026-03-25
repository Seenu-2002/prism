package dev.seenu.prism.db.room

import dev.seenu.prism.core.contracts.ChartConfigStore
import dev.seenu.prism.core.model.ChartConfig
import dev.seenu.prism.core.result.PrismException
import dev.seenu.prism.core.result.PrismResult
import dev.seenu.prism.db.room.internal.ChartConfigDao
import dev.seenu.prism.db.room.internal.ChartConfigEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Room implementation of [ChartConfigStore].
 *
 * Persists chart configurations in Prism's internal Room database (separate
 * from the host application's database). Configurations are serialized to
 * JSON for storage and deserialized on retrieval.
 *
 * @param dao The internal DAO for chart config CRUD operations.
 */
internal class RoomChartConfigStore(
    private val dao: ChartConfigDao
) : ChartConfigStore {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override fun getChartConfigs(): Flow<List<ChartConfig>> {
        return dao.observeAll().map { entities ->
            entities.mapNotNull { entity ->
                try {
                    json.decodeFromString<ChartConfig>(entity.configJson)
                } catch (e: Exception) {
                    null // Skip corrupt entries
                }
            }
        }
    }

    override suspend fun saveChartConfig(config: ChartConfig): PrismResult<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                val entity = ChartConfigEntity(
                    id = config.id,
                    configJson = json.encodeToString(config),
                    updatedAt = System.currentTimeMillis()
                )
                dao.upsert(entity)
                PrismResult.Success(Unit)
            } catch (e: Exception) {
                PrismResult.Error(
                    PrismException.ConfigException("Failed to save chart config: ${e.message}")
                )
            }
        }
    }

    override suspend fun deleteChartConfig(id: String): PrismResult<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                dao.deleteById(id)
                PrismResult.Success(Unit)
            } catch (e: Exception) {
                PrismResult.Error(
                    PrismException.ConfigException("Failed to delete chart config: ${e.message}")
                )
            }
        }
    }
}
