package dev.seenu.prism.db.room

import android.database.Cursor
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteQuery
import androidx.sqlite.db.SimpleSQLiteQuery
import dev.seenu.prism.core.contracts.AnalyticsDataSource
import dev.seenu.prism.core.logging.NoOpPrismLogger
import dev.seenu.prism.core.logging.PrismLogger
import dev.seenu.prism.core.model.ChartConfig
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.core.model.DataPointMetadata
import dev.seenu.prism.core.model.RecordTablePage
import dev.seenu.prism.core.model.TableSchema
import dev.seenu.prism.core.query.Aggregation
import dev.seenu.prism.core.query.ChartQuery
import dev.seenu.prism.core.query.Filter
import dev.seenu.prism.core.query.FilterOperator
import dev.seenu.prism.core.query.RecordQuery
import dev.seenu.prism.core.query.SortOrder
import dev.seenu.prism.core.result.PrismException
import dev.seenu.prism.core.result.PrismResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Room/SQLite implementation of [AnalyticsDataSource].
 *
 * Executes raw SQL queries against the host application's Room database
 * to produce [ChartData] from [ChartConfig] specifications. All database
 * access is read-only — this class never modifies user data.
 *
 * @param database The host application's SQLite database (obtained from Room).
 * @param schemaProvider The schema provider for table metadata lookups.
 * @param logger The [PrismLogger] for diagnostic output.
 */
internal class RoomAnalyticsDataSource(
    private val database: SupportSQLiteDatabase,
    private val schemaProvider: RoomSchemaProvider,
    private val logger: PrismLogger = NoOpPrismLogger
) : AnalyticsDataSource {

    override suspend fun getTables(): PrismResult<List<TableSchema>> {
        logger.debug(TAG, "Fetching available tables")
        return schemaProvider.discoverSchema()
    }

    override suspend fun executeQuery(config: ChartConfig): PrismResult<ChartData> {
        return withContext(Dispatchers.IO) {
            try {
                logger.debug(TAG, "Executing query for chart '${config.title}' on table '${config.tableName}'")
                val query = ChartQuery.fromConfig(config)
                val sql = buildSql(query)
                logger.debug(TAG, "SQLite query: $sql")
                val cursor = database.query(sql)
                val chartData = mapCursorToChartData(cursor, config)
                cursor.close()
                logger.info(TAG, "Query returned ${chartData.dataPoints.size} data points for chart '${config.title}'")
                PrismResult.Success(chartData)
            } catch (e: Exception) {
                logger.error(TAG, "Failed to execute chart query for '${config.title}': ${e.message}", e)
                PrismResult.Error(
                    PrismException.QueryException("Failed to execute chart query: ${e.message}")
                )
            }
        }
    }

    override suspend fun queryRecords(query: RecordQuery): PrismResult<RecordTablePage> {
        return withContext(Dispatchers.IO) {
            try {
                if (query.limit <= 0) {
                    return@withContext PrismResult.Error(
                        PrismException.QueryException("Limit must be greater than 0")
                    )
                }
                if (query.offset < 0) {
                    return@withContext PrismResult.Error(
                        PrismException.QueryException("Offset must be greater than or equal to 0")
                    )
                }

                val tableSchemaResult = resolveTableSchema(query.tableName)
                val tableSchema = when (tableSchemaResult) {
                    is PrismResult.Success -> tableSchemaResult.data
                    is PrismResult.Error -> return@withContext tableSchemaResult
                } ?: return@withContext PrismResult.Error(
                    PrismException.QueryException("Table '${query.tableName}' is not available")
                )
                val availableColumns = tableSchema.columns.map { it.columnName }.toSet()

                query.selectedColumns.forEach { column ->
                    if (column !in availableColumns) {
                        return@withContext PrismResult.Error(
                            PrismException.QueryException("Column '$column' does not exist in table '${query.tableName}'")
                        )
                    }
                }
                query.filters.forEach { filter ->
                    if (filter.column !in availableColumns) {
                        return@withContext PrismResult.Error(
                            PrismException.QueryException("Column '${filter.column}' does not exist in table '${query.tableName}'")
                        )
                    }
                }
                query.sortByColumn?.let { sortColumn ->
                    if (sortColumn !in availableColumns) {
                        return@withContext PrismResult.Error(
                            PrismException.QueryException("Column '$sortColumn' does not exist in table '${query.tableName}'")
                        )
                    }
                }

                val sqliteQuery = buildRecordQuery(query)
                logger.debug(TAG, "SQLite records query: ${sqliteQuery.sql}")
                val page = database.query(sqliteQuery).use { cursor ->
                    mapCursorToRecordTablePage(cursor, query.limit, query.offset)
                }
                PrismResult.Success(page)
            } catch (e: Exception) {
                logger.error(TAG, "Failed to execute records query for table '${query.tableName}': ${e.message}", e)
                PrismResult.Error(
                    PrismException.QueryException("Failed to execute records query: ${e.message}")
                )
            }
        }
    }

    /**
     * Builds a raw SQL string from a [ChartQuery].
     */
    private fun buildSql(query: ChartQuery): String {
        val sb = StringBuilder("SELECT ")

        // SELECT clause
        if (query.aggregation != Aggregation.NONE && query.groupByColumns.isNotEmpty()) {
            val groupCols = query.groupByColumns.joinToString(", ") { "\"$it\"" }
            val aggFunc = query.aggregation.name
            val measureCol = query.selectColumns.lastOrNull { it !in query.groupByColumns }
                ?: query.selectColumns.last()
            sb.append("$groupCols, $aggFunc(\"$measureCol\") AS value")
        } else {
            sb.append(query.selectColumns.joinToString(", ") { "\"$it\"" })
        }

        // FROM clause
        sb.append(" FROM \"${query.tableName}\"")

        // WHERE clause
        if (query.filters.isNotEmpty()) {
            sb.append(" WHERE ")
            sb.append(query.filters.joinToString(" AND ") { buildFilterClause(it) })
        }

        // GROUP BY clause
        if (query.groupByColumns.isNotEmpty() && query.aggregation != Aggregation.NONE) {
            sb.append(" GROUP BY ")
            sb.append(query.groupByColumns.joinToString(", ") { "\"$it\"" })
        }

        // ORDER BY clause
        when (query.sortOrder) {
            SortOrder.ASCENDING -> sb.append(" ORDER BY \"${query.selectColumns.first()}\" ASC")
            SortOrder.DESCENDING -> sb.append(" ORDER BY \"${query.selectColumns.first()}\" DESC")
            SortOrder.VALUE_ASCENDING -> sb.append(" ORDER BY value ASC")
            SortOrder.VALUE_DESCENDING -> sb.append(" ORDER BY value DESC")
            SortOrder.NONE -> { /* no ordering */ }
        }

        // LIMIT clause
        query.limit?.let { sb.append(" LIMIT $it") }

        return sb.toString()
    }

    /**
     * Builds a SQL WHERE clause fragment from a [Filter].
     */
    private fun buildFilterClause(filter: Filter): String {
        val column = "\"${filter.column}\""
        return when (filter.operator) {
            FilterOperator.EQUALS -> "$column = '${filter.value}'"
            FilterOperator.NOT_EQUALS -> "$column != '${filter.value}'"
            FilterOperator.GREATER_THAN -> "$column > '${filter.value}'"
            FilterOperator.GREATER_THAN_OR_EQUAL -> "$column >= '${filter.value}'"
            FilterOperator.LESS_THAN -> "$column < '${filter.value}'"
            FilterOperator.LESS_THAN_OR_EQUAL -> "$column <= '${filter.value}'"
            FilterOperator.CONTAINS -> "$column LIKE '%${filter.value}%'"
            FilterOperator.NOT_CONTAINS -> "$column NOT LIKE '%${filter.value}%'"
            FilterOperator.IS_NULL -> "$column IS NULL"
            FilterOperator.IS_NOT_NULL -> "$column IS NOT NULL"
        }
    }

    /**
     * Maps a database cursor to [ChartData].
     */
    private fun mapCursorToChartData(cursor: Cursor, config: ChartConfig): ChartData {
        val dataPoints = mutableListOf<DataPoint>()
        val xAxisColumnIndex = cursor.getColumnIndex(config.xAxisColumn).takeIf { it >= 0 } ?: 0

        while (cursor.moveToNext()) {
            val label = cursor.getString(0) ?: ""
            val value = if (cursor.columnCount > 1) {
                cursor.getDouble(1)
            } else {
                1.0 // COUNT-only queries
            }
            val metadata = if (cursor.isNull(xAxisColumnIndex)) {
                mapOf(
                    DataPointMetadata.nullMarkerKey(config.xAxisColumn) to DataPointMetadata.NULL_MARKER_VALUE
                )
            } else {
                mapOf(config.xAxisColumn to (cursor.getString(xAxisColumnIndex) ?: ""))
            }
            dataPoints.add(
                DataPoint(
                    label = label,
                    value = value,
                    metadata = metadata
                )
            )
        }

        logger.verbose(TAG, "Mapped ${dataPoints.size} rows to DataPoints for chart '${config.title}'")

        return ChartData(
            label = config.title,
            dataPoints = dataPoints
        )
    }

    private fun buildRecordQuery(query: RecordQuery): SupportSQLiteQuery {
        val args = mutableListOf<Any>()
        val sql = StringBuilder()

        val selectClause = if (query.selectedColumns.isEmpty()) {
            "*"
        } else {
            query.selectedColumns.joinToString(", ") { quoteIdentifier(it) }
        }

        sql.append("SELECT $selectClause FROM ${quoteIdentifier(query.tableName)}")

        if (query.filters.isNotEmpty()) {
            val whereClauses = query.filters.map { buildParameterizedFilterClause(it, args) }
            sql.append(" WHERE ")
            sql.append(whereClauses.joinToString(" AND "))
        }

        query.sortByColumn?.let { sortByColumn ->
            val direction = if (query.sortAscending) "ASC" else "DESC"
            sql.append(" ORDER BY ${quoteIdentifier(sortByColumn)} $direction")
        }

        sql.append(" LIMIT ? OFFSET ?")
        args.add(query.limit + 1)
        args.add(query.offset)

        return SimpleSQLiteQuery(sql.toString(), args.toTypedArray())
    }

    private fun buildParameterizedFilterClause(filter: Filter, args: MutableList<Any>): String {
        val column = quoteIdentifier(filter.column)
        return when (filter.operator) {
            FilterOperator.EQUALS -> {
                args.add(filter.value)
                "$column = ?"
            }
            FilterOperator.NOT_EQUALS -> {
                args.add(filter.value)
                "$column != ?"
            }
            FilterOperator.GREATER_THAN -> {
                args.add(filter.value)
                "$column > ?"
            }
            FilterOperator.GREATER_THAN_OR_EQUAL -> {
                args.add(filter.value)
                "$column >= ?"
            }
            FilterOperator.LESS_THAN -> {
                args.add(filter.value)
                "$column < ?"
            }
            FilterOperator.LESS_THAN_OR_EQUAL -> {
                args.add(filter.value)
                "$column <= ?"
            }
            FilterOperator.CONTAINS -> {
                args.add("%${escapeLikeValue(filter.value)}%")
                "$column LIKE ? ESCAPE '\\'"
            }
            FilterOperator.NOT_CONTAINS -> {
                args.add("%${escapeLikeValue(filter.value)}%")
                "$column NOT LIKE ? ESCAPE '\\'"
            }
            FilterOperator.IS_NULL -> "$column IS NULL"
            FilterOperator.IS_NOT_NULL -> "$column IS NOT NULL"
        }
    }

    private fun escapeLikeValue(value: String): String {
        return value
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")
    }

    private suspend fun resolveTableSchema(tableName: String): PrismResult<TableSchema?> {
        return when (val schemaResult = schemaProvider.discoverSchema()) {
            is PrismResult.Success -> PrismResult.Success(
                schemaResult.data.firstOrNull { it.tableName == tableName }
            )
            is PrismResult.Error -> schemaResult
        }
    }

    private fun mapCursorToRecordTablePage(cursor: Cursor, limit: Int, offset: Int): RecordTablePage {
        val columns = cursor.columnNames.toList()
        val rows = mutableListOf<Map<String, String?>>()

        while (cursor.moveToNext()) {
            rows.add(mapRecordRow(cursor, columns))
        }

        val hasMore = rows.size > limit
        if (hasMore) {
            rows.removeLast()
        }

        return RecordTablePage(
            columns = columns,
            rows = rows,
            limit = limit,
            offset = offset,
            hasMore = hasMore
        )
    }

    private fun mapRecordRow(cursor: Cursor, columns: List<String>): Map<String, String?> {
        return buildMap(columns.size) {
            columns.forEachIndexed { index, column ->
                val value = when (cursor.getType(index)) {
                    Cursor.FIELD_TYPE_NULL -> null
                    Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(index).toString()
                    Cursor.FIELD_TYPE_FLOAT -> cursor.getDouble(index).toString()
                    Cursor.FIELD_TYPE_STRING -> cursor.getString(index)
                    Cursor.FIELD_TYPE_BLOB -> cursor.getBlob(index).contentToString()
                    else -> cursor.getString(index)
                }
                put(column, value)
            }
        }
    }

    private fun quoteIdentifier(name: String): String = "\"${name.replace("\"", "\"\"")}\""

    private companion object {
        const val TAG = "RoomAnalyticsDataSource"
    }
}
