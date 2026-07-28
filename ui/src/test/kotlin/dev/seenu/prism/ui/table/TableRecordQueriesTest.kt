package dev.seenu.prism.ui.table

import dev.seenu.prism.core.model.ChartConfig
import dev.seenu.prism.core.model.ChartType
import dev.seenu.prism.core.query.Aggregation
import dev.seenu.prism.core.query.Filter
import dev.seenu.prism.core.query.FilterGroup
import dev.seenu.prism.core.query.FilterGroupOperator
import dev.seenu.prism.core.query.FilterOperator
import dev.seenu.prism.core.query.SortOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TableRecordQueriesTest {

    @Test
    fun toTableRecordQuery_requests_full_record_columns() {
        val config = ChartConfig(
            id = "chart-1",
            title = "Orders",
            chartType = ChartType.TABLE,
            tableName = "orders",
            xAxisColumn = "created_at",
            yAxisColumn = "amount",
            aggregation = Aggregation.COUNT,
            filters = listOf(Filter("status", FilterOperator.EQUALS, "paid")),
            sortOrder = SortOrder.ASCENDING,
            limit = null
        )

        val query = config.toTableRecordQuery(limit = 50, offset = 10)

        assertEquals("orders", query.tableName)
        assertEquals(emptyList<String>(), query.selectedColumns)
        assertEquals(listOf(Filter("status", FilterOperator.EQUALS, "paid")), query.filters)
        assertEquals(
            FilterGroup(FilterGroupOperator.AND, listOf(Filter("status", FilterOperator.EQUALS, "paid"))),
            query.filterExpression
        )
        assertEquals("created_at", query.sortByColumn)
        assertEquals(true, query.sortAscending)
        assertEquals(50, query.limit)
        assertEquals(10, query.offset)
    }

    @Test
    fun toTableRecordQuery_defaultsFilterExpression_toConfigsCanonicalTree() {
        val savedTree = FilterGroup(
            FilterGroupOperator.OR,
            listOf(
                Filter("status", FilterOperator.EQUALS, "paid"),
                Filter("status", FilterOperator.EQUALS, "pending")
            )
        )
        val config = ChartConfig(
            id = "chart-3",
            title = "Orders",
            chartType = ChartType.TABLE,
            tableName = "orders",
            xAxisColumn = "created_at",
            yAxisColumn = "amount",
            filterExpression = savedTree
        )

        val query = config.toTableRecordQuery(limit = 50)

        // A nested OR tree cannot be flattened, so legacy `filters` stays empty while the
        // canonical tree is still carried forward on `filterExpression`.
        assertEquals(emptyList<Filter>(), query.filters)
        assertEquals(savedTree, query.filterExpression)
    }

    @Test
    fun toTableRecordQuery_appliesFilterExpressionOverride_whenProvided() {
        val config = ChartConfig(
            id = "chart-4",
            title = "Orders",
            chartType = ChartType.TABLE,
            tableName = "orders",
            xAxisColumn = "created_at",
            yAxisColumn = "amount",
            filters = listOf(Filter("status", FilterOperator.EQUALS, "paid"))
        )
        val override = FilterGroup(
            FilterGroupOperator.AND,
            listOf(
                Filter("status", FilterOperator.EQUALS, "paid"),
                Filter("created_at", FilterOperator.EQUALS, "2026-01-01")
            )
        )

        val query = config.toTableRecordQuery(
            limit = 50,
            filtersOverride = listOf(Filter("created_at", FilterOperator.EQUALS, "2026-01-01")),
            filterExpressionOverride = override
        )

        assertEquals(listOf(Filter("created_at", FilterOperator.EQUALS, "2026-01-01")), query.filters)
        assertEquals(override, query.filterExpression)
    }

    @Test
    fun toTableRecordQuery_maps_value_sort_to_y_axis_column() {
        val config = ChartConfig(
            id = "chart-2",
            title = "Orders",
            chartType = ChartType.TABLE,
            tableName = "orders",
            xAxisColumn = "created_at",
            yAxisColumn = "amount",
            sortOrder = SortOrder.VALUE_DESCENDING,
            aggregation = Aggregation.NONE
        )

        val query = config.toTableRecordQuery(limit = 20)

        assertEquals("amount", query.sortByColumn)
        assertEquals(false, query.sortAscending)
    }

    @Test
    fun previewTableRecordQuery_requests_full_records_without_sort() {
        val query = previewTableRecordQuery(
            tableName = "events",
            limit = 15,
            offset = 5
        )

        assertEquals("events", query.tableName)
        assertEquals(emptyList<String>(), query.selectedColumns)
        assertNull(query.sortByColumn)
        assertEquals(true, query.sortAscending)
        assertEquals(15, query.limit)
        assertEquals(5, query.offset)
    }
}

