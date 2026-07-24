package dev.seenu.prism.db.room

import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import dev.seenu.prism.core.model.ChartConfig
import dev.seenu.prism.core.model.ChartType
import dev.seenu.prism.core.model.DataPointMetadata
import dev.seenu.prism.core.query.Aggregation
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
class RoomAnalyticsDataSourceChartMappingTest {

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
                "category" TEXT,
                "amount" INTEGER NOT NULL
            )
            """.trimIndent()
        )
        database.execSQL(
            "INSERT INTO \"expenses\"(\"id\", \"category\", \"amount\") VALUES (?, ?, ?)",
            arrayOf<Any?>(1, null, 10)
        )
        database.execSQL(
            "INSERT INTO \"expenses\"(\"id\", \"category\", \"amount\") VALUES (?, ?, ?)",
            arrayOf<Any?>(2, null, 20)
        )
        database.execSQL(
            "INSERT INTO \"expenses\"(\"id\", \"category\", \"amount\") VALUES (?, ?, ?)",
            arrayOf<Any?>(3, "", 30)
        )
        database.execSQL(
            "INSERT INTO \"expenses\"(\"id\", \"category\", \"amount\") VALUES (?, ?, ?)",
            arrayOf<Any?>(4, "food", 40)
        )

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
    fun executeQuery_mapsStableRawXAxisMetadata_andDistinguishesSqlNullFromEmptyString() = runTest {
        val config = ChartConfig(
            id = "chart-1",
            title = "By Category",
            chartType = ChartType.BAR,
            tableName = "expenses",
            xAxisColumn = "category",
            yAxisColumn = "id",
            aggregation = Aggregation.COUNT
        )

        val result = dataSource.executeQuery(config)

        val chartData = (result as PrismResult.Success).data
        val nullMarkerKey = DataPointMetadata.nullMarkerKey("category")
        val nullPoint = chartData.dataPoints.first { it.metadata.containsKey(nullMarkerKey) }
        assertTrue(nullPoint.metadata.containsKey(nullMarkerKey))
        assertTrue(!nullPoint.metadata.containsKey("category"))
        assertEquals(2.0, nullPoint.value, 0.0)

        val nonNullPoints = chartData.dataPoints.filter { !it.metadata.containsKey(nullMarkerKey) }
            .associateBy { it.metadata.getValue("category") }
        assertEquals(1.0, nonNullPoints.getValue("").value, 0.0)
        assertEquals(1.0, nonNullPoints.getValue("food").value, 0.0)
    }
}
