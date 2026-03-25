package dev.seenu.prism.db.room

import dev.seenu.prism.core.contracts.ChartConfigStore
import dev.seenu.prism.core.logging.NoOpPrismLogger
import dev.seenu.prism.core.logging.PrismLogger
import dev.seenu.prism.core.model.ChartConfig
import dev.seenu.prism.core.result.PrismException
import dev.seenu.prism.core.result.PrismResult
import dev.seenu.prism.db.room.internal.ChartConfigDao
import dev.seenu.prism.db.room.internal.ChartConfigEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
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
 * @param logger The [PrismLogger] for diagnostic output.
 */
internal class RoomChartConfigStore(
    private val dao: ChartConfigDao,
    private val logger: PrismLogger = NoOpPrismLogger
) : ChartConfigStore {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override fun getChartConfigs(): Flow<List<ChartConfig>> {
        logger.debug(TAG, "Observing chart configurations")
        return dao.observeAll().map { entities ->
            entities.mapNotNull { entity ->
                try {
                    json.decodeFromString<ChartConfig>(entity.configJson)
                } catch (e: Exception) {
                    logger.warn(TAG, "Skipping corrupt chart config entry id=${entity.id}", e)
                    null
                }
            }
        }.onEach { configs ->
            logger.verbose(TAG, "Emitted ${configs.size} chart configurations")
        }
    }

    override suspend fun saveChartConfig(config: ChartConfig): PrismResult<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                logger.debug(TAG, "Saving chart config id=${config.id} title='${config.title}'")
                val entity = ChartConfigEntity(
                    id = config.id,
                    configJson = json.encodeToString(config),
                    updatedAt = System.currentTimeMillis()
                )
                dao.upsert(entity)
                logger.info(TAG, "Chart config saved successfully id=${config.id}")
                PrismResult.Success(Unit)
            } catch (e: Exception) {
                logger.error(TAG, "Failed to save chart config id=${config.id}: ${e.message}", e)
                PrismResult.Error(
                    PrismException.ConfigException("Failed to save chart config: ${e.message}")
                )
            }
        }
    }

    override suspend fun deleteChartConfig(id: String): PrismResult<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                logger.debug(TAG, "Deleting chart config id=$id")
                dao.deleteById(id)
                logger.info(TAG, "Chart config deleted successfully id=$id")
                PrismResult.Success(Unit)
            } catch (e: Exception) {
                logger.error(TAG, "Failed to delete chart config id=$id: ${e.message}", e)
                PrismResult.Error(
                    PrismException.ConfigException("Failed to delete chart config: ${e.message}")
                )
            }
        }
    }

    private companion object {
        const val TAG = "RoomChartConfigStore"
    }
}
