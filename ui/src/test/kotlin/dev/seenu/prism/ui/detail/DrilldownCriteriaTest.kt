package dev.seenu.prism.ui.detail

import dev.seenu.prism.core.model.ChartConfig
import dev.seenu.prism.core.model.ChartType
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.core.model.DataPointMetadata
import dev.seenu.prism.core.query.Aggregation
import dev.seenu.prism.core.query.Filter
import dev.seenu.prism.core.query.FilterOperator
import dev.seenu.prism.core.query.SortOrder
import org.junit.Assert.assertEquals
import org.junit.Test

class DrilldownCriteriaTest {

    @Test
    fun fromSelection_appendsXAxisEqualsFilter_afterExistingFilters() {
        val config = ChartConfig(
            id = "chart-1",
            title = "Expenses",
            chartType = ChartType.BAR,
            tableName = "transactions",
            xAxisColumn = "category",
            yAxisColumn = "amount",
            aggregation = Aggregation.SUM,
            filters = listOf(Filter("account_id", FilterOperator.EQUALS, "acc-1"))
        )
        val point = DataPoint(label = "Food", value = 320.0)

        val criteria = DrilldownCriteria.fromSelection(config, point)

        assertEquals("category", criteria.xAxisColumn)
        assertEquals("Food", criteria.xAxisValue)
        assertEquals("category = Food", criteria.summaryText)
        assertEquals(
            listOf(
                Filter("account_id", FilterOperator.EQUALS, "acc-1"),
                Filter("category", FilterOperator.EQUALS, "Food")
            ),
            criteria.filters
        )
    }

    @Test
    fun toRecordQuery_preservesSortAndPaging_withDrilldownFilters() {
        val config = ChartConfig(
            id = "chart-2",
            title = "Expenses",
            chartType = ChartType.LINE,
            tableName = "transactions",
            xAxisColumn = "category",
            yAxisColumn = "amount",
            aggregation = Aggregation.SUM,
            sortOrder = SortOrder.ASCENDING
        )
        val criteria = DrilldownCriteria.fromSelection(
            chartConfig = config,
            selectedPoint = DataPoint(label = "Travel", value = 12.0)
        )

        val query = criteria.toRecordQuery(config, limit = 25, offset = 50)

        assertEquals("transactions", query.tableName)
        assertEquals(emptyList<String>(), query.selectedColumns)
        assertEquals(criteria.filters, query.filters)
        assertEquals("category", query.sortByColumn)
        assertEquals(true, query.sortAscending)
        assertEquals(25, query.limit)
        assertEquals(50, query.offset)
    }

    @Test
    fun fromSelection_prefersMetadataRawXAxisValue_overDisplayedLabel() {
        val config = ChartConfig(
            id = "chart-3",
            title = "Daily Expenses",
            chartType = ChartType.LINE,
            tableName = "transactions",
            xAxisColumn = "created_at",
            yAxisColumn = "amount",
            aggregation = Aggregation.SUM
        )
        val point = DataPoint(
            label = "Mar 2026",
            value = 80.0,
            metadata = mapOf("created_at" to "2026-03-01")
        )

        val criteria = DrilldownCriteria.fromSelection(config, point)

        assertEquals("2026-03-01", criteria.xAxisValue)
        assertEquals("created_at = 2026-03-01", criteria.summaryText)
        assertEquals(
            listOf(Filter("created_at", FilterOperator.EQUALS, "2026-03-01")),
            criteria.filters
        )
    }

    @Test
    fun fromSelection_usesIsNullFilter_whenSelectionValueRepresentsSqlNull() {
        val config = ChartConfig(
            id = "chart-4",
            title = "Expenses",
            chartType = ChartType.BAR,
            tableName = "transactions",
            xAxisColumn = "category",
            yAxisColumn = "amount",
            aggregation = Aggregation.SUM
        )
        val point = DataPoint(
            label = "__prism_internal__null__category",
            value = 40.0,
            metadata = mapOf(DataPointMetadata.nullMarkerKey("category") to "1")
        )

        val criteria = DrilldownCriteria.fromSelection(config, point)

        assertEquals("", criteria.xAxisValue)
        assertEquals(true, criteria.isXAxisNull)
        assertEquals("category is null", criteria.summaryText)
        assertEquals(
            listOf(Filter("category", FilterOperator.IS_NULL, "")),
            criteria.filters
        )
    }

    @Test
    fun fromSelection_usesEqualsFilter_whenSelectionValueIsEmptyString() {
        val config = ChartConfig(
            id = "chart-5",
            title = "Expenses",
            chartType = ChartType.BAR,
            tableName = "transactions",
            xAxisColumn = "category",
            yAxisColumn = "amount",
            aggregation = Aggregation.SUM
        )
        val point = DataPoint(
            label = " ",
            value = 20.0,
            metadata = mapOf("category" to "")
        )

        val criteria = DrilldownCriteria.fromSelection(config, point)

        assertEquals("", criteria.xAxisValue)
        assertEquals("category = \"\"", criteria.summaryText)
        assertEquals(
            listOf(Filter("category", FilterOperator.EQUALS, "")),
            criteria.filters
        )
    }

    @Test
    fun fromXAxisValue_usesIsNullFilter_whenMarkedAsNull() {
        val config = ChartConfig(
            id = "chart-6",
            title = "Expenses",
            chartType = ChartType.BAR,
            tableName = "transactions",
            xAxisColumn = "category",
            yAxisColumn = "amount",
            aggregation = Aggregation.SUM
        )

        val criteria = DrilldownCriteria.fromXAxisValue(config, xAxisValue = "", isXAxisNull = true)

        assertEquals(true, criteria.isXAxisNull)
        assertEquals("category is null", criteria.summaryText)
        assertEquals(
            listOf(Filter("category", FilterOperator.IS_NULL, "")),
            criteria.filters
        )
    }
}
