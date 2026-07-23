package dev.seenu.prism.ui.detail

import dev.seenu.prism.core.model.ChartConfig
import dev.seenu.prism.core.model.ChartType
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.core.model.RecordTablePage
import dev.seenu.prism.core.query.Aggregation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DrilldownScreenBehaviorTest {

    @Test
    fun resolveDrilldownContentState_returnsLoading_whenLoadingWithNoPage() {
        val state = resolveDrilldownContentState(
            isLoading = true,
            errorMessage = "failed",
            page = null
        )

        assertEquals(DrilldownContentState.LOADING, state)
    }

    @Test
    fun resolveDrilldownContentState_returnsError_whenErrorAndNoPage() {
        val state = resolveDrilldownContentState(
            isLoading = false,
            errorMessage = "failed",
            page = null
        )

        assertEquals(DrilldownContentState.ERROR, state)
    }

    @Test
    fun resolveDrilldownContentState_returnsData_whenLoadingNextPageWithExistingData() {
        val page = RecordTablePage(
            columns = listOf("id"),
            rows = listOf(mapOf("id" to "1")),
            limit = 50,
            offset = 0,
            hasMore = true
        )
        val state = resolveDrilldownContentState(
            isLoading = true,
            errorMessage = null,
            page = page
        )

        assertEquals(DrilldownContentState.DATA, state)
    }

    @Test
    fun buildDrilldownCriteriaForSelection_returnsNull_forTableCharts() {
        val config = ChartConfig(
            id = "table",
            title = "Table",
            chartType = ChartType.TABLE,
            tableName = "transactions",
            xAxisColumn = "category",
            yAxisColumn = "amount",
            aggregation = Aggregation.NONE
        )
        val criteria = buildDrilldownCriteriaForSelection(config, DataPoint(label = "Food", value = 1.0))

        assertNull(criteria)
    }

    @Test
    fun buildDrilldownCriteriaForSelection_usesRawMetadataValue_whenPresent() {
        val config = ChartConfig(
            id = "line",
            title = "Line",
            chartType = ChartType.LINE,
            tableName = "transactions",
            xAxisColumn = "created_at",
            yAxisColumn = "amount",
            aggregation = Aggregation.SUM
        )
        val point = DataPoint(
            label = "Mar 2026",
            value = 1.0,
            metadata = mapOf("created_at" to "2026-03-01")
        )

        val criteria = buildDrilldownCriteriaForSelection(config, point)

        assertNotNull(criteria)
        assertEquals("2026-03-01", criteria?.xAxisValue)
    }
}
