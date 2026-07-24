package dev.seenu.prism.ui

import dev.seenu.prism.core.annotations.PrismColumnType
import dev.seenu.prism.core.contracts.AnalyticsDataSource
import dev.seenu.prism.core.contracts.ChartConfigStore
import dev.seenu.prism.core.contracts.SchemaProvider
import dev.seenu.prism.core.model.ChartConfig
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.ColumnSchema
import dev.seenu.prism.core.model.DataPointMetadata
import dev.seenu.prism.core.query.RecordQuery
import dev.seenu.prism.core.model.RecordTablePage
import dev.seenu.prism.core.model.TableSchema
import dev.seenu.prism.core.result.PrismResult
import kotlinx.coroutines.flow.flowOf

/**
 * Fake test fixtures for Prism UI screen tests.
 * Provides minimal implementations of data/config/schema contracts for deterministic testing.
 *
 * Usage:
 * ```kotlin
 * Prism.reset()
 * val fixtures = TestPrismFixtures
 * Prism.initialize(
 *     dataSource = fixtures.createFakeAnalyticsDataSource(),
 *     configStore = fixtures.createFakeChartConfigStore(),
 *     schemaProvider = fixtures.createFakeSchemaProvider()
 * )
 * ```
 */
object TestPrismFixtures {

    /**
     * Create a fake AnalyticsDataSource that returns a predefined table structure.
     * Configure it with sample data rows for deterministic screen rendering.
     *
     * @param tableName The table to query (default: "transactions")
     * @param columns Column names (default: transaction_date, payment_status, amount)
     * @param rows Sample data rows as maps of column → value
     * @return A minimal fake AnalyticsDataSource
     */
    fun createFakeAnalyticsDataSource(
        tableName: String = "transactions",
        columns: List<String> = listOf("transaction_date", "payment_status", "amount"),
        rows: List<Map<String, String?>> = listOf(
            mapOf("transaction_date" to "2024-01-15", "payment_status" to "completed", "amount" to "150.00"),
            mapOf("transaction_date" to "2024-01-16", "payment_status" to "pending", "amount" to "200.00")
        )
    ): AnalyticsDataSource {
        return object : AnalyticsDataSource {
            override suspend fun getTables(): PrismResult<List<TableSchema>> {
                return PrismResult.Success(emptyList())
            }

            override suspend fun executeQuery(config: ChartConfig): PrismResult<ChartData> {
                // Minimal implementation for chart queries
                return PrismResult.Success(
                    ChartData(
                        label = config.title,
                        dataPoints = listOf()
                    )
                )
            }

            override suspend fun queryRecords(query: RecordQuery): PrismResult<RecordTablePage> {
                return PrismResult.Success(
                    RecordTablePage(
                        columns = columns,
                        rows = rows,
                        limit = query.limit,
                        offset = 0,
                        hasMore = false
                    )
                )
            }
        }
    }

    /**
     * Create a fake SchemaProvider with predefined table schemas.
     *
     * @param tables List of table schemas to provide
     * @return A minimal fake SchemaProvider
     */
    fun createFakeSchemaProvider(
        tables: List<TableSchema> = listOf(
            TableSchema(
                tableName = "transactions",
                displayName = "Transactions",
                columns = listOf(
                    ColumnSchema("transaction_date", "Date", PrismColumnType.DATE),
                    ColumnSchema("payment_status", "Status", PrismColumnType.TEXT),
                    ColumnSchema("amount", "Amount", PrismColumnType.NUMBER)
                )
            )
        )
    ): SchemaProvider {
        return object : SchemaProvider {
            override suspend fun discoverSchema(): PrismResult<List<TableSchema>> {
                return PrismResult.Success(tables)
            }
        }
    }

    fun createFakeChartConfigStore(): ChartConfigStore {
        val configs = mutableListOf<ChartConfig>()

        return object : ChartConfigStore {
            override fun getChartConfigs() = flowOf(configs)

            override suspend fun saveChartConfig(config: ChartConfig): PrismResult<Unit> {
                configs.add(config)
                return PrismResult.Success(Unit)
            }

            override suspend fun deleteChartConfig(id: String): PrismResult<Unit> {
                configs.removeIf { it.id == id }
                return PrismResult.Success(Unit)
            }
        }
    }
}
