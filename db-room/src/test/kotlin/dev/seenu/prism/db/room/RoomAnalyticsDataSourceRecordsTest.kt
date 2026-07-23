package dev.seenu.prism.db.room

import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import dev.seenu.prism.core.query.Filter
import dev.seenu.prism.core.query.FilterOperator
import dev.seenu.prism.core.query.RecordQuery
import dev.seenu.prism.core.result.PrismResult
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
                "amount" INTEGER NOT NULL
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
        assertEquals(10, page.rows.size)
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

    private fun seedData(database: androidx.sqlite.db.SupportSQLiteDatabase) {
        val staticRows = listOf(
            arrayOf<Any>(1, "Coffee", "food", 5),
            arrayOf<Any>(2, "Bus", "travel", 3),
            arrayOf<Any>(3, "Rent", "housing", 950),
            arrayOf<Any>(4, "special-lunch", "food", 22),
            arrayOf<Any>(5, "special-dinner", "food", 48),
            arrayOf<Any>(6, "Laptop", "work", 1400)
        )
        staticRows.forEach {
            database.execSQL(
                "INSERT INTO \"expenses\"(\"id\", \"title\", \"category\", \"amount\") VALUES (?, ?, ?, ?)",
                it
            )
        }

        var id = 7
        repeat(114) { index ->
            database.execSQL(
                "INSERT INTO \"expenses\"(\"id\", \"title\", \"category\", \"amount\") VALUES (?, ?, ?, ?)",
                arrayOf<Any>(id, "bulk-$id", if (index % 2 == 0) "food" else "travel", 10 + index)
            )
            id += 1
        }
    }
}
