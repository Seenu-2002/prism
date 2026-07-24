package dev.seenu.prism.db.room

import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import dev.seenu.prism.core.model.RecordTablePage
import dev.seenu.prism.core.query.Filter
import dev.seenu.prism.core.query.FilterOperator
import dev.seenu.prism.core.query.RecordQuery
import dev.seenu.prism.core.result.PrismResult
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class RoomAnalyticsDataSourceRecordsTest {

    private lateinit var openHelper: SupportSQLiteOpenHelper
    private lateinit var dataSource: RoomAnalyticsDataSource

    @Before
    fun setup() {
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
                "note" TEXT
            )
            """.trimIndent()
        )
        seedData(database)

        val schemaProvider = RoomSchemaProvider(
            database = database,
            registeredTables = setOf("expenses")
        )
        dataSource = RoomAnalyticsDataSource(
            database = database,
            schemaProvider = schemaProvider
        )
    }

    @After
    fun teardown() {
        openHelper.close()
    }

    @Test
    fun `queryRecords paginates with limit and offset`() = runTest {
        val result = dataSource.queryRecords(
            RecordQuery(
                tableName = "expenses",
                selectedColumns = listOf("id", "title"),
                sortByColumn = "id",
                sortAscending = true,
                limit = 3,
                offset = 2
            )
        )

        val page = (result as PrismResult.Success).data
        assertEquals(3, page.rows.size)
        assertEquals("3", page.rows[0]["id"])
        assertEquals("Rent", page.rows[0]["title"])
        assertTrue(page.hasMore)
    }

    @Test
    fun `queryRecords sets hasMore false on last page`() = runTest {
        val result = dataSource.queryRecords(
            RecordQuery(
                tableName = "expenses",
                sortByColumn = "id",
                sortAscending = true,
                limit = 50,
                offset = 110
            )
        )

        val page = (result as PrismResult.Success).data
        assertEquals(13, page.rows.size)
        assertFalse(page.hasMore)
    }

    @Test
    fun `queryRecords applies equals and contains filters`() = runTest {
        val result = dataSource.queryRecords(
            RecordQuery(
                tableName = "expenses",
                filters = listOf(
                    Filter(column = "category", operator = FilterOperator.EQUALS, value = "food"),
                    Filter(column = "title", operator = FilterOperator.CONTAINS, value = "special")
                ),
                sortByColumn = "id",
                limit = 20,
                offset = 0
            )
        )

        val page = (result as PrismResult.Success).data
        assertEquals(2, page.rows.size)
        assertEquals("special-lunch", page.rows[0]["title"])
        assertEquals("special-dinner", page.rows[1]["title"])
    }

    @Test
    fun `queryRecords supports ascending and descending sorting`() = runTest {
        val ascending = dataSource.queryRecords(
            RecordQuery(
                tableName = "expenses",
                selectedColumns = listOf("title", "amount"),
                sortByColumn = "amount",
                sortAscending = true,
                limit = 1,
                offset = 0
            )
        )
        val descending = dataSource.queryRecords(
            RecordQuery(
                tableName = "expenses",
                selectedColumns = listOf("title", "amount"),
                sortByColumn = "amount",
                sortAscending = false,
                limit = 1,
                offset = 0
            )
        )

        val ascPage = (ascending as PrismResult.Success).data
        val descPage = (descending as PrismResult.Success).data
        assertEquals("Bus", ascPage.rows.first()["title"])
        assertEquals("Laptop", descPage.rows.first()["title"])
    }

    @Test
    fun `queryRecords projects selected columns`() = runTest {
        val result = dataSource.queryRecords(
            RecordQuery(
                tableName = "expenses",
                selectedColumns = listOf("title", "category"),
                sortByColumn = "id",
                limit = 2,
                offset = 0
            )
        )

        val page = (result as PrismResult.Success).data
        assertEquals(listOf("title", "category"), page.columns)
        assertEquals(setOf("title", "category"), page.rows.first().keys)
    }

    @Test
    fun `queryRecords returns error for non-positive limit`() = runTest {
        val result = dataSource.queryRecords(
            RecordQuery(
                tableName = "expenses",
                limit = 0,
                offset = 0
            )
        )

        assertQueryErrorMessage(result, "Limit must be greater than 0")
    }

    @Test
    fun `queryRecords returns error for negative offset`() = runTest {
        val result = dataSource.queryRecords(
            RecordQuery(
                tableName = "expenses",
                limit = 10,
                offset = -1
            )
        )

        assertQueryErrorMessage(result, "Offset must be greater than or equal to 0")
    }

    @Test
    fun `queryRecords returns error for unknown table`() = runTest {
        val result = dataSource.queryRecords(
            RecordQuery(
                tableName = "unknown_table",
                limit = 10,
                offset = 0
            )
        )

        assertQueryErrorMessage(result, "Table 'unknown_table' is not available")
    }

    @Test
    fun `queryRecords returns error for unknown selected column`() = runTest {
        val result = dataSource.queryRecords(
            RecordQuery(
                tableName = "expenses",
                selectedColumns = listOf("id", "missing_column"),
                limit = 10,
                offset = 0
            )
        )

        assertQueryErrorMessage(result, "Column 'missing_column' does not exist in table 'expenses'")
    }

    @Test
    fun `queryRecords returns error for unknown filter column`() = runTest {
        val result = dataSource.queryRecords(
            RecordQuery(
                tableName = "expenses",
                filters = listOf(Filter("missing_column", FilterOperator.EQUALS, "value")),
                limit = 10,
                offset = 0
            )
        )

        assertQueryErrorMessage(result, "Column 'missing_column' does not exist in table 'expenses'")
    }

    @Test
    fun `queryRecords returns error for unknown sort column`() = runTest {
        val result = dataSource.queryRecords(
            RecordQuery(
                tableName = "expenses",
                sortByColumn = "missing_column",
                limit = 10,
                offset = 0
            )
        )

        assertQueryErrorMessage(result, "Column 'missing_column' does not exist in table 'expenses'")
    }

    @Test
    fun `queryRecords treats percent literally in contains and not contains`() = runTest {
        val containsResult = dataSource.queryRecords(
            RecordQuery(
                tableName = "expenses",
                selectedColumns = listOf("title"),
                filters = listOf(Filter("title", FilterOperator.CONTAINS, "%")),
                sortByColumn = "id",
                limit = 20,
                offset = 0
            )
        )
        val notContainsResult = dataSource.queryRecords(
            RecordQuery(
                tableName = "expenses",
                selectedColumns = listOf("title"),
                filters = listOf(Filter("title", FilterOperator.NOT_CONTAINS, "%")),
                sortByColumn = "id",
                limit = 20,
                offset = 0
            )
        )

        val containsPage = (containsResult as PrismResult.Success).data
        val notContainsPage = (notContainsResult as PrismResult.Success).data
        assertEquals(listOf("percent%value"), containsPage.rows.map { it["title"] })
        assertTrue(notContainsPage.rows.map { it["title"] }.contains("plain title"))
        assertFalse(notContainsPage.rows.map { it["title"] }.contains("percent%value"))
    }

    @Test
    fun `queryRecords treats underscore literally in contains and not contains`() = runTest {
        val containsResult = dataSource.queryRecords(
            RecordQuery(
                tableName = "expenses",
                selectedColumns = listOf("title"),
                filters = listOf(Filter("title", FilterOperator.CONTAINS, "_")),
                sortByColumn = "id",
                limit = 20,
                offset = 0
            )
        )
        val notContainsResult = dataSource.queryRecords(
            RecordQuery(
                tableName = "expenses",
                selectedColumns = listOf("title"),
                filters = listOf(Filter("title", FilterOperator.NOT_CONTAINS, "_")),
                sortByColumn = "id",
                limit = 20,
                offset = 0
            )
        )

        val containsPage = (containsResult as PrismResult.Success).data
        val notContainsPage = (notContainsResult as PrismResult.Success).data
        assertEquals(listOf("under_score"), containsPage.rows.map { it["title"] })
        assertTrue(notContainsPage.rows.map { it["title"] }.contains("plain title"))
        assertFalse(notContainsPage.rows.map { it["title"] }.contains("under_score"))
    }

    @Test
    fun `queryRecords supports is null and is not null filters`() = runTest {
        val isNullResult = dataSource.queryRecords(
            RecordQuery(
                tableName = "expenses",
                selectedColumns = listOf("title", "note"),
                filters = listOf(Filter("note", FilterOperator.IS_NULL, "")),
                sortByColumn = "id",
                limit = 200,
                offset = 0
            )
        )
        val isNotNullResult = dataSource.queryRecords(
            RecordQuery(
                tableName = "expenses",
                selectedColumns = listOf("title", "note"),
                filters = listOf(Filter("note", FilterOperator.IS_NOT_NULL, "")),
                sortByColumn = "id",
                limit = 200,
                offset = 0
            )
        )

        val isNullPage = (isNullResult as PrismResult.Success).data
        val isNotNullPage = (isNotNullResult as PrismResult.Success).data
        assertTrue(isNullPage.rows.isNotEmpty())
        assertTrue(isNotNullPage.rows.isNotEmpty())
        assertTrue(isNullPage.rows.all { it["note"] == null })
        assertTrue(isNotNullPage.rows.all { it["note"] != null })
    }

    @Test
    fun `queryRecords propagates schema discovery errors`() = runTest {
        openHelper.close()

        val result = dataSource.queryRecords(
            RecordQuery(
                tableName = "expenses",
                limit = 10,
                offset = 0
            )
        )

        when (result) {
            is PrismResult.Error -> assertTrue(result.exception is dev.seenu.prism.core.result.PrismException.SchemaException)
            is PrismResult.Success -> fail("Expected error result")
        }
    }

    private fun assertQueryErrorMessage(result: PrismResult<RecordTablePage>, message: String) {
        when (result) {
            is PrismResult.Error -> assertEquals(message, result.exception.message)
            is PrismResult.Success -> fail("Expected error result")
        }
    }

    private fun seedData(database: androidx.sqlite.db.SupportSQLiteDatabase) {
        val staticRows = listOf(
            arrayOf<Any?>(1, "Coffee", "food", 5, null),
            arrayOf<Any?>(2, "Bus", "travel", 3, "bus commute"),
            arrayOf<Any?>(3, "Rent", "housing", 950, null),
            arrayOf<Any?>(4, "special-lunch", "food", 22, "team meal"),
            arrayOf<Any?>(5, "special-dinner", "food", 48, null),
            arrayOf<Any?>(6, "Laptop", "work", 1400, "office setup"),
            arrayOf<Any?>(7, "percent%value", "food", 12, "wildcard percent"),
            arrayOf<Any?>(8, "under_score", "travel", 18, "wildcard underscore"),
            arrayOf<Any?>(9, "plain title", "food", 20, "plain note")
        )
        staticRows.forEach {
            database.execSQL(
                "INSERT INTO \"expenses\"(\"id\", \"title\", \"category\", \"amount\", \"note\") VALUES (?, ?, ?, ?, ?)",
                it
            )
        }

        var id = 10
        repeat(114) { index ->
            database.execSQL(
                "INSERT INTO \"expenses\"(\"id\", \"title\", \"category\", \"amount\", \"note\") VALUES (?, ?, ?, ?, ?)",
                arrayOf<Any?>(id, "bulk-$id", if (index % 2 == 0) "food" else "travel", 10 + index, null)
            )
            id += 1
        }
    }
}
