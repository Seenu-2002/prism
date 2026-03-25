package dev.seenu.prism.db.room

import androidx.sqlite.db.SupportSQLiteDatabase
import dev.seenu.prism.core.annotations.PrismColumnType
import dev.seenu.prism.core.contracts.SchemaProvider
import dev.seenu.prism.core.logging.NoOpPrismLogger
import dev.seenu.prism.core.logging.PrismLogger
import dev.seenu.prism.core.model.ColumnSchema
import dev.seenu.prism.core.model.TableSchema
import dev.seenu.prism.core.result.PrismException
import dev.seenu.prism.core.result.PrismResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Room/SQLite implementation of [SchemaProvider].
 *
 * Discovers table schemas at runtime using SQLite `PRAGMA table_info` introspection.
 * Only tables that have been registered with Prism (via annotation scanning or
 * explicit registration) are returned.
 *
 * @param database The host application's SQLite database.
 * @param registeredTables The set of table names registered with Prism.
 * @param logger The [PrismLogger] for diagnostic output.
 */
internal class RoomSchemaProvider(
    private val database: SupportSQLiteDatabase,
    private val registeredTables: Set<String>,
    private val logger: PrismLogger = NoOpPrismLogger
) : SchemaProvider {

    override suspend fun discoverSchema(): PrismResult<List<TableSchema>> {
        return withContext(Dispatchers.IO) {
            try {
                logger.debug(TAG, "Discovering schema for ${registeredTables.size} registered tables")
                val schemas = registeredTables.mapNotNull { tableName ->
                    discoverTableSchema(tableName)
                }
                logger.info(TAG, "Schema discovery complete: ${schemas.size} tables with columns: ${schemas.map { "${it.tableName}(${it.columns.size} cols)" }}")
                PrismResult.Success(schemas)
            } catch (e: Exception) {
                logger.error(TAG, "Schema discovery failed: ${e.message}", e)
                PrismResult.Error(
                    PrismException.SchemaException("Failed to discover schema: ${e.message}")
                )
            }
        }
    }

    /**
     * Discovers the schema of a single table using PRAGMA table_info.
     *
     * @param tableName The name of the table to introspect.
     * @return The [TableSchema] for the table, or null if the table doesn't exist.
     */
    private fun discoverTableSchema(tableName: String): TableSchema? {
        val sql = "PRAGMA table_info(\"$tableName\")"
        logger.debug(TAG, "SQLite query: $sql")
        val cursor = database.query(sql)
        val columns = mutableListOf<ColumnSchema>()

        while (cursor.moveToNext()) {
            val columnName = cursor.getString(cursor.getColumnIndexOrThrow("name"))
            val columnType = cursor.getString(cursor.getColumnIndexOrThrow("type"))
            val notNull = cursor.getInt(cursor.getColumnIndexOrThrow("notnull")) == 1

            columns.add(
                ColumnSchema(
                    columnName = columnName,
                    displayName = camelCaseToTitle(columnName),
                    type = mapSqliteType(columnType),
                    nullable = !notNull
                )
            )
        }

        cursor.close()

        return if (columns.isNotEmpty()) {
            logger.verbose(TAG, "Table '$tableName': ${columns.size} columns discovered [${columns.joinToString { "${it.columnName}:${it.type}" }}]")
            TableSchema(
                tableName = tableName,
                displayName = camelCaseToTitle(tableName),
                columns = columns
            )
        } else {
            logger.warn(TAG, "Table '$tableName' has no columns or does not exist — skipping")
            null
        }
    }

    /**
     * Maps a SQLite column type string to a [PrismColumnType].
     */
    private fun mapSqliteType(sqliteType: String): PrismColumnType {
        val normalized = sqliteType.uppercase().trim()
        return when {
            normalized.contains("INT") -> PrismColumnType.NUMBER
            normalized.contains("REAL") || normalized.contains("FLOAT") || normalized.contains("DOUBLE") -> PrismColumnType.NUMBER
            normalized.contains("TEXT") || normalized.contains("CHAR") || normalized.contains("CLOB") -> PrismColumnType.TEXT
            normalized.contains("BLOB") -> PrismColumnType.TEXT
            normalized.contains("BOOL") -> PrismColumnType.BOOLEAN
            normalized.isEmpty() -> PrismColumnType.TEXT // SQLite allows typeless columns
            else -> PrismColumnType.TEXT
        }
    }

    private fun camelCaseToTitle(name: String): String {
        return name.replace(Regex("([a-z])([A-Z])"), "$1 $2")
            .replace("_", " ")
            .replaceFirstChar { it.uppercase() }
    }

    private companion object {
        const val TAG = "RoomSchemaProvider"
    }
}
