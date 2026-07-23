package dev.seenu.prism.ui.table

import dev.seenu.prism.core.model.ChartConfig
import dev.seenu.prism.core.model.ChartType
import dev.seenu.prism.core.query.Aggregation
import dev.seenu.prism.core.query.Filter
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
        assertEquals("created_at", query.sortByColumn)
        assertEquals(true, query.sortAscending)
        assertEquals(50, query.limit)
        assertEquals(10, query.offset)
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
