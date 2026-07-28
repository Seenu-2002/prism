package dev.seenu.prism.db.room

import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import dev.seenu.prism.core.model.ChartConfig
import dev.seenu.prism.core.model.ChartType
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

@RunWith(RobolectricTestRunner::class)
class RoomAnalyticsDataSourceFilterExpressionTest {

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
