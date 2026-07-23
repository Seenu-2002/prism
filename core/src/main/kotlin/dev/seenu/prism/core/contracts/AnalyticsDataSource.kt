package dev.seenu.prism.core.contracts

import dev.seenu.prism.core.model.ChartConfig
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.RecordTablePage
import dev.seenu.prism.core.model.TableSchema
import dev.seenu.prism.core.query.RecordQuery
import dev.seenu.prism.core.result.PrismResult

/**
 * Primary data access contract for Prism analytics.
 *
 * This is the core interface that database backend modules must implement.
 * It provides access to table schemas and the ability to execute chart queries
 * against the host application's database.
 *
 * Implementations must:
 * - Access the host database read-only
 * - Never modify user data
 * - Return [PrismResult.Error] rather than throwing exceptions
 *
 * @see dev.seenu.prism.db.room.RoomAnalyticsDataSource for the Room implementation
 */
interface AnalyticsDataSource {

    /**
     * Retrieves all tables available for analytics.
     *
     * Returns the schemas of all tables that have been registered with Prism,
     * either through [PrismEntity] annotation scanning or explicit registration.
     *
     * @return A [PrismResult] containing the list of [TableSchema] on success,
     *   or a [PrismResult.Error] if schema discovery fails.
     */
    suspend fun getTables(): PrismResult<List<TableSchema>>

    /**
     * Executes a chart query based on the given [ChartConfig] and returns renderable data.
     *
     * The implementation is responsible for translating the [ChartConfig] into
     * a native database query, executing it, and mapping results to [ChartData].
     *
     * @param config The chart configuration describing what data to retrieve.
     * @return A [PrismResult] containing the [ChartData] on success,
     *   or a [PrismResult.Error] if the query fails.
     */
    suspend fun executeQuery(config: ChartConfig): PrismResult<ChartData>

    /**
     * Executes a paged raw-record query and returns tabular results.
     *
     * This method is used by table charts and drilldown flows where callers need
     * record-level data rather than aggregated chart points.
     *
     * @param query The [RecordQuery] describing filters, paging, and optional sorting.
     * @return A [PrismResult] containing [RecordTablePage] on success,
     *   or a [PrismResult.Error] if the query fails.
     */
    suspend fun queryRecords(query: RecordQuery): PrismResult<RecordTablePage>
}
