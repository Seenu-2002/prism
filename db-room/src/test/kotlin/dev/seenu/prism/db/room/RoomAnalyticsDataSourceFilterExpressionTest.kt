package dev.seenu.prism.db.room

import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import dev.seenu.prism.core.annotations.PrismColumnType
import dev.seenu.prism.core.contracts.SchemaProvider
import dev.seenu.prism.core.model.ChartConfig
import dev.seenu.prism.core.model.ChartType
import dev.seenu.prism.core.model.ColumnSchema
import dev.seenu.prism.core.model.TableSchema
import dev.seenu.prism.core.query.Aggregation
import dev.seenu.prism.core.query.Filter
import dev.seenu.prism.core.query.FilterGroup
import dev.seenu.prism.core.query.FilterGroupOperator
import dev.seenu.prism.core.query.FilterOperator
import dev.seenu.prism.core.query.RecordQuery
import dev.seenu.prism.core.result.PrismResult
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.time.LocalDate
import java.time.ZoneId
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
class RoomAnalyticsDataSourceFilterExpressionTest {

    private lateinit var openHelper: SupportSQLiteOpenHelper
    private lateinit var dataSource: RoomAnalyticsDataSource
    private lateinit var originalTimeZone: TimeZone

    @Before
    fun setup() {
        originalTimeZone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone(TEST_ZONE_ID))
        val callback = object : SupportSQLiteOpenHelper.Callback(1) {
            override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) = Unit
            override fun onUpgrade(
                db: androidx.sqlite.db.SupportSQLiteDatabase,
                oldVersion: Int,
                newVersion: Int
            ) = Unit
        }

        val context = RuntimeEnvironment.getApplication()
        openHelper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(null)
                .callback(callback)
                .build()
        )
        val database = openHelper.writableDatabase
        database.execSQL(
            """
            CREATE TABLE "expenses"(
                "id" INTEGER PRIMARY KEY,
                "title" TEXT NOT NULL,
                "category" TEXT NOT NULL,
                "amount" INTEGER NOT NULL,
                "note" TEXT,
                "created_at" INTEGER
            )
            """.trimIndent()
        )
        seedData(database)

        val schemaProvider = createTestSchemaProvider()
        dataSource = RoomAnalyticsDataSource(
            database = database,
            schemaProvider = schemaProvider
        )
    }

    @After
    fun teardown() {
        openHelper.close()
        TimeZone.setDefault(originalTimeZone)
    }

    @Test
    fun executeQuery_appliesNestedOrFilterExpression() = runTest {
        val config = ChartConfig(
            id = "chart-or",
            title = "Filtered Expenses",
            chartType = ChartType.BAR,
            tableName = "expenses",
            xAxisColumn = "category",
            yAxisColumn = "amount",
            aggregation = Aggregation.COUNT,
            filterExpression = FilterGroup(
                operator = FilterGroupOperator.OR,
                children = listOf(
                    Filter("category", FilterOperator.EQUALS, "food"),
                    Filter("category", FilterOperator.EQUALS, "travel")
                )
            )
        )

        val result = dataSource.executeQuery(config)
        val chartData = (result as PrismResult.Success).data

        assertEquals(setOf("food", "travel"), chartData.dataPoints.map { it.label }.toSet())
        assertTrue(chartData.dataPoints.all { it.label == "food" || it.label == "travel" })
    }

    @Test
    fun queryRecords_appliesNestedOrFilterExpression() = runTest {
        val query = RecordQuery(
            tableName = "expenses",
            selectedColumns = listOf("id", "category"),
            filterExpression = FilterGroup(
                operator = FilterGroupOperator.OR,
                children = listOf(
                    Filter("category", FilterOperator.EQUALS, "food"),
                    Filter("category", FilterOperator.EQUALS, "travel")
                )
            ),
            sortByColumn = "id",
            sortAscending = true,
            limit = 20,
            offset = 0
        )

        val result = dataSource.queryRecords(query)
        val page = (result as PrismResult.Success).data

        assertEquals(20, page.rows.size)
        assertTrue(page.rows.all { row -> row["category"] == "food" || row["category"] == "travel" })
        assertEquals("1", page.rows.first()["id"])
    }

    @Test
    fun queryRecords_dateEquals_matchesRowsAcrossWholeDay() = runTest {
        val query = RecordQuery(
            tableName = "expenses",
            selectedColumns = listOf("id", "created_at"),
            filters = listOf(Filter("created_at", FilterOperator.EQUALS, dayStartMillis().toString())),
            sortByColumn = "id",
            sortAscending = true,
            limit = 20,
            offset = 0
        )

        val result = dataSource.queryRecords(query)
        val page = (result as PrismResult.Success).data

        assertEquals(listOf("1001", "1002", "1003"), page.rows.map { it["id"] })
    }

    @Test
    fun queryRecords_dateNotEquals_excludesRowsAcrossWholeDay() = runTest {
        val query = RecordQuery(
            tableName = "expenses",
            selectedColumns = listOf("id", "created_at"),
            filters = listOf(Filter("created_at", FilterOperator.NOT_EQUALS, dayStartMillis().toString())),
            sortByColumn = "id",
            sortAscending = true,
            limit = 20,
            offset = 0
        )

        val result = dataSource.queryRecords(query)
        val page = (result as PrismResult.Success).data

        assertEquals(
            listOf("1000", "1004", "1005"),
            page.rows.filter { it["id"]?.startsWith("100") == true }.map { it["id"] }
        )
    }

    @Test
    fun queryRecords_dateEquals_withInvalidEpochMillis_returnsError() = runTest {
        val query = RecordQuery(
            tableName = "expenses",
            selectedColumns = listOf("id", "created_at"),
            filters = listOf(Filter("created_at", FilterOperator.EQUALS, "not-a-millis")),
            sortByColumn = "id",
            sortAscending = true,
            limit = 20,
            offset = 0
        )

        val result = dataSource.queryRecords(query)

        assertTrue(result is PrismResult.Error)
        assertTrue(
            (result as PrismResult.Error).exception.message?.contains("Invalid DATE filter value") == true
        )
    }

    @Test
    fun queryRecords_dateEquals_withNonCanonicalEpochMillis_returnsError() = runTest {
        val query = RecordQuery(
            tableName = "expenses",
            selectedColumns = listOf("id", "created_at"),
            filters = listOf(
                Filter("created_at", FilterOperator.EQUALS, (dayStartMillis() + 1).toString())
            ),
            sortByColumn = "id",
            sortAscending = true,
            limit = 20,
            offset = 0
        )

        val result = dataSource.queryRecords(query)

        assertTrue(result is PrismResult.Error)
        assertTrue(
            (result as PrismResult.Error).exception.message?.contains("expected local day-start epoch millis") == true
        )
    }

    @Test
    fun queryRecords_dateNotEquals_withNonCanonicalEpochMillis_returnsError() = runTest {
        val query = RecordQuery(
            tableName = "expenses",
            selectedColumns = listOf("id", "created_at"),
            filters = listOf(
                Filter("created_at", FilterOperator.NOT_EQUALS, (dayStartMillis() + 1).toString())
            ),
            sortByColumn = "id",
            sortAscending = true,
            limit = 20,
            offset = 0
        )

        val result = dataSource.queryRecords(query)

        assertTrue(result is PrismResult.Error)
        assertTrue(
            (result as PrismResult.Error).exception.message?.contains("expected local day-start epoch millis") == true
        )
    }

    @Test
    fun executeQuery_dateEquals_matchesRowsAcrossWholeLocalDay() = runTest {
        val config = ChartConfig(
            id = "chart-date-equals",
            title = "Date Equals",
            chartType = ChartType.BAR,
            tableName = "expenses",
            xAxisColumn = "category",
            yAxisColumn = "amount",
            aggregation = Aggregation.COUNT,
            filters = listOf(
                Filter("category", FilterOperator.EQUALS, "date-test"),
                Filter("created_at", FilterOperator.EQUALS, dayStartMillis().toString())
            )
        )

        val result = dataSource.executeQuery(config)
        val chartData = (result as PrismResult.Success).data

        assertEquals(1, chartData.dataPoints.size)
        assertEquals("date-test", chartData.dataPoints.first().label)
        assertEquals(3.0, chartData.dataPoints.first().value, 0.0)
    }

    @Test
    fun executeQuery_dateEquals_withNonCanonicalEpochMillis_returnsError() = runTest {
        val config = ChartConfig(
            id = "chart-date-equals-invalid-canonical",
            title = "Date Equals Invalid Canonical",
            chartType = ChartType.BAR,
            tableName = "expenses",
            xAxisColumn = "category",
            yAxisColumn = "amount",
            aggregation = Aggregation.COUNT,
            filters = listOf(
                Filter("category", FilterOperator.EQUALS, "date-test"),
                Filter("created_at", FilterOperator.EQUALS, (dayStartMillis() + 1).toString())
            )
        )

        val result = dataSource.executeQuery(config)

        assertTrue(result is PrismResult.Error)
        assertTrue(
            (result as PrismResult.Error).exception.message?.contains("expected local day-start epoch millis") == true
        )
    }

    @Test
    fun executeQuery_dateNotEquals_excludesRowsAcrossWholeLocalDay() = runTest {
        val config = ChartConfig(
            id = "chart-date-not-equals",
            title = "Date Not Equals",
            chartType = ChartType.BAR,
            tableName = "expenses",
            xAxisColumn = "category",
            yAxisColumn = "amount",
            aggregation = Aggregation.COUNT,
            filters = listOf(
                Filter("category", FilterOperator.EQUALS, "date-test"),
                Filter("created_at", FilterOperator.NOT_EQUALS, dayStartMillis().toString())
            )
        )

        val result = dataSource.executeQuery(config)
        val chartData = (result as PrismResult.Success).data

        assertEquals(1, chartData.dataPoints.size)
        assertEquals("date-test", chartData.dataPoints.first().label)
        assertEquals(3.0, chartData.dataPoints.first().value, 0.0)
    }

    private fun createTestSchemaProvider(): SchemaProvider = object : SchemaProvider {
        override suspend fun discoverSchema() = PrismResult.Success(
            listOf(
                TableSchema(
                    tableName = "expenses",
                    displayName = "Expenses",
                    columns = listOf(
                        ColumnSchema("id", "Id", PrismColumnType.NUMBER),
                        ColumnSchema("title", "Title", PrismColumnType.TEXT),
                        ColumnSchema("category", "Category", PrismColumnType.TEXT),
                        ColumnSchema("amount", "Amount", PrismColumnType.NUMBER),
                        ColumnSchema("note", "Note", PrismColumnType.TEXT, nullable = true),
                        ColumnSchema("created_at", "Created At", PrismColumnType.DATE, nullable = true)
                    )
                )
            )
        )
    }

    private fun seedData(database: androidx.sqlite.db.SupportSQLiteDatabase) {
        val staticRows = listOf(
            arrayOf<Any?>(1, "Coffee", "food", 5, null, null),
            arrayOf<Any?>(2, "Bus", "travel", 3, "bus commute", null),
            arrayOf<Any?>(3, "Rent", "housing", 950, null, null),
            arrayOf<Any?>(4, "special-lunch", "food", 22, "team meal", null),
            arrayOf<Any?>(5, "special-dinner", "food", 48, null, null),
            arrayOf<Any?>(6, "Laptop", "work", 1400, "office setup", null),
            arrayOf<Any?>(7, "percent%value", "food", 12, "wildcard percent", null),
            arrayOf<Any?>(8, "under_score", "travel", 18, "wildcard underscore", null),
            arrayOf<Any?>(9, "plain title", "food", 20, "plain note", null)
        )
        staticRows.forEach {
            database.execSQL(
                "INSERT INTO \"expenses\"(\"id\", \"title\", \"category\", \"amount\", \"note\", \"created_at\") VALUES (?, ?, ?, ?, ?, ?)",
                it
            )
        }

        var id = 10
        repeat(114) { index ->
            database.execSQL(
                "INSERT INTO \"expenses\"(\"id\", \"title\", \"category\", \"amount\", \"note\", \"created_at\") VALUES (?, ?, ?, ?, ?, ?)",
                arrayOf<Any?>(id, "bulk-$id", if (index % 2 == 0) "food" else "travel", 10 + index, null, null)
            )
            id += 1
        }

        val dayStartMillis = dayStartMillis()
        val nextDayStartMillis = nextDayStartMillis()
        val dateRows = listOf(
            arrayOf<Any?>(1000, "before-day", "date-test", 1, null, dayStartMillis - 1),
            arrayOf<Any?>(1001, "day-start", "date-test", 1, null, dayStartMillis),
            arrayOf<Any?>(1002, "mid-day", "date-test", 1, null, dayStartMillis + 12 * 60 * 60 * 1000L),
            arrayOf<Any?>(1003, "day-end-minus-one", "date-test", 1, null, nextDayStartMillis - 1),
            arrayOf<Any?>(1004, "next-day-start", "date-test", 1, null, nextDayStartMillis),
            arrayOf<Any?>(1005, "next-day-plus-thirty-minutes", "date-test", 1, null, nextDayStartMillis + 30 * 60 * 1000L)
        )
        dateRows.forEach {
            database.execSQL(
                "INSERT INTO \"expenses\"(\"id\", \"title\", \"category\", \"amount\", \"note\", \"created_at\") VALUES (?, ?, ?, ?, ?, ?)",
                it
            )
        }
    }

    private fun dayStartMillis(): Long {
        return TEST_LOCAL_DATE
            .atStartOfDay(TEST_ZONE_ID)
            .toInstant()
            .toEpochMilli()
    }

    private fun nextDayStartMillis(): Long {
        return TEST_LOCAL_DATE
            .plusDays(1)
            .atStartOfDay(TEST_ZONE_ID)
            .toInstant()
            .toEpochMilli()
    }

    private companion object {
        val TEST_ZONE_ID: ZoneId = ZoneId.of("America/New_York")
        val TEST_LOCAL_DATE: LocalDate = LocalDate.of(2025, 3, 9)
    }
}
