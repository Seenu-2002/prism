package dev.seenu.prism.ui

import dev.seenu.prism.core.contracts.AnalyticsDataSource
import dev.seenu.prism.core.contracts.ChartConfigStore
import dev.seenu.prism.core.contracts.SchemaProvider
import dev.seenu.prism.core.model.ChartConfig
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.ColumnSchema
import dev.seenu.prism.core.model.DataPointMetadata
import dev.seenu.prism.core.model.RecordQuery
import dev.seenu.prism.core.model.RecordTablePage
import dev.seenu.prism.core.model.TableSchema
import dev.seenu.prism.core.result.PrismResult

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
            override suspend fun queryTableRecords(
                tableName: String,
                columns: List<String>?,
                query: RecordQuery
            ): PrismResult<RecordTablePage> {
                return PrismResult.Success(
                    RecordTablePage(
                        columns = columns ?: this@createFakeAnalyticsDataSource.columns,
                        rows = rows,
                        limit = query.limit,
                        offset = 0,
                        hasMore = false
                    )
                )
            }

            override suspend fun queryChartData(
                chartConfig: ChartConfig
            ): PrismResult<ChartData> {
                // Minimal implementation for chart queries
                return PrismResult.Success(
                    ChartData(
                        axes = listOf(),
                        points = listOf(),
                        dataByCategory = emptyMap(),
                        metadata = DataPointMetadata()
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
                columns = listOf(
                    ColumnSchema("transaction_date", "TEXT"),
                    ColumnSchema("payment_status", "TEXT"),
                    ColumnSchema("amount", "REAL")
                )
            )
        )
    ): SchemaProvider {
        return object : SchemaProvider {
            override suspend fun getTables(): PrismResult<List<TableSchema>> {
                return PrismResult.Success(tables)
            }

            override suspend fun getTableSchema(tableName: String): PrismResult<TableSchema?> {
                return PrismResult.Success(tables.find { it.tableName == tableName })
            }
        }
    }

    /**
     * Create a fake ChartConfigStore.
     *
     * Stores configs in memory; all operations succeed.
     *
     * @return A minimal fake ChartConfigStore
     */
    fun createFakeChartConfigStore(): ChartConfigStore {
        val configs = mutableListOf<ChartConfig>()

        return object : ChartConfigStore {
            override suspend fun saveChartConfig(chartConfig: ChartConfig): PrismResult<String> {
                configs.add(chartConfig)
                return PrismResult.Success(chartConfig.id)
            }

            override suspend fun getChartConfig(id: String): PrismResult<ChartConfig?> {
                return PrismResult.Success(configs.find { it.id == id })
            }

            override suspend fun listChartConfigs(): PrismResult<List<ChartConfig>> {
                return PrismResult.Success(configs)
            }

            override suspend fun deleteChartConfig(id: String): PrismResult<Unit> {
                configs.removeIf { it.id == id }
                return PrismResult.Success(Unit)
            }
        }
    }
}
