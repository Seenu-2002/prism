package dev.seenu.prism.db.room

import dev.seenu.prism.core.model.ChartConfig
import dev.seenu.prism.core.model.ChartType
import dev.seenu.prism.core.query.Aggregation
import dev.seenu.prism.core.query.Filter
import dev.seenu.prism.core.query.FilterGroup
import dev.seenu.prism.core.query.FilterGroupOperator
import dev.seenu.prism.core.query.FilterOperator
import dev.seenu.prism.db.room.internal.ChartConfigDao
import dev.seenu.prism.db.room.internal.ChartConfigEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Test

class RoomChartConfigStoreTest {

    @Test
    fun saveAndRead_roundTripsNestedFilterExpression() = runTest {
        val dao = FakeChartConfigDao()
        val store = RoomChartConfigStore(dao)
        val config = ChartConfig(
            id = "chart-1",
            title = "Filtered expenses",
            chartType = ChartType.BAR,
            tableName = "expenses",
            xAxisColumn = "category",
            yAxisColumn = "amount",
            aggregation = Aggregation.SUM,
            filterExpression = FilterGroup(
                operator = FilterGroupOperator.AND,
                children = listOf(
                    Filter("category", FilterOperator.NOT_EQUALS, "travel"),
                    FilterGroup(
                        operator = FilterGroupOperator.OR,
                        children = listOf(
                            Filter("amount", FilterOperator.GREATER_THAN, "10"),
                            Filter("amount", FilterOperator.IS_NOT_NULL, "")
                        )
                    )
                )
            )
        )

        val saveResult = store.saveChartConfig(config)
        assertEquals(true, saveResult is dev.seenu.prism.core.result.PrismResult.Success)

        val loaded = store.getChartConfigs().first()
        assertEquals(listOf(config), loaded)
    }

    @Test
    fun getChartConfigs_skipsCorruptEntries() = runTest {
        val dao = FakeChartConfigDao()
        val store = RoomChartConfigStore(dao)
        val validConfig = ChartConfig(
            id = "chart-valid",
            title = "Valid",
            chartType = ChartType.BAR,
            tableName = "expenses",
            xAxisColumn = "category",
            yAxisColumn = "amount"
        )

        dao.state.value = listOf(
            ChartConfigEntity(
                id = validConfig.id,
                configJson = dev.seenu.prism.core.query.FilterTreeJson.json.encodeToString(validConfig),
                updatedAt = 1L
            ),
            ChartConfigEntity(
                id = "broken",
                configJson = """{"id":"broken","title":"Broken"}""",
                updatedAt = 2L
            )
        )

        val loaded = store.getChartConfigs().first()
        assertEquals(listOf(validConfig), loaded)
    }

    private class FakeChartConfigDao : ChartConfigDao {
        val state = MutableStateFlow<List<ChartConfigEntity>>(emptyList())

        override fun observeAll(): Flow<List<ChartConfigEntity>> = state

        override suspend fun upsert(entity: ChartConfigEntity) {
            state.value = state.value.filterNot { it.id == entity.id } + entity
        }

        override suspend fun deleteById(id: String) {
            state.value = state.value.filterNot { it.id == id }
        }
    }
}
