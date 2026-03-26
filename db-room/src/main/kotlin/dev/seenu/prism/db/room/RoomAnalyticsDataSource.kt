package dev.seenu.prism.db.room

import android.database.Cursor
import androidx.sqlite.db.SupportSQLiteDatabase
import dev.seenu.prism.core.contracts.AnalyticsDataSource
import dev.seenu.prism.core.logging.NoOpPrismLogger
import dev.seenu.prism.core.logging.PrismLogger
import dev.seenu.prism.core.model.ChartConfig
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.core.model.TableSchema
import dev.seenu.prism.core.query.Aggregation
import dev.seenu.prism.core.query.ChartQuery
import dev.seenu.prism.core.query.Filter
import dev.seenu.prism.core.query.FilterOperator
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

        while (cursor.moveToNext()) {
            val label = cursor.getString(0) ?: ""
            val value = if (cursor.columnCount > 1) {
                cursor.getDouble(1)
            } else {
                1.0 // COUNT-only queries
            }
            dataPoints.add(DataPoint(label = label, value = value))
        }

        logger.verbose(TAG, "Mapped ${dataPoints.size} rows to DataPoints for chart '${config.title}'")

        return ChartData(
            label = config.title,
            dataPoints = dataPoints
        )
    }

    private companion object {
        const val TAG = "RoomAnalyticsDataSource"
    }
}
