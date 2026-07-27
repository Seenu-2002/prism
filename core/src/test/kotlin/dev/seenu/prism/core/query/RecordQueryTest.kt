package dev.seenu.prism.core.query

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RecordQueryTest {

    @Test
    fun `recordQuery defaults are pagination-friendly`() {
        val query = RecordQuery(tableName = "expenses")

        assertEquals("expenses", query.tableName)
        assertTrue(query.selectedColumns.isEmpty())
        assertTrue(query.filters.isEmpty())
        assertEquals(null, query.sortByColumn)
        assertTrue(query.sortAscending)
        assertEquals(100, query.limit)
        assertEquals(0, query.offset)
        assertNull(query.filterExpression)
    }

    @Test
    fun `recordQuery legacy filters only normalizes to an AND tree`() {
        val filters = listOf(Filter("category", FilterOperator.EQUALS, "Food"))
        val query = RecordQuery(tableName = "expenses", filters = filters)

        assertEquals(FilterGroup(FilterGroupOperator.AND, filters), query.canonicalFilterExpression())
    }

    @Test
    fun `recordQuery mixed filters and filterExpression prefers filterExpression`() {
        val legacyFilters = listOf(Filter("category", FilterOperator.EQUALS, "Food"))
        val nested = FilterGroup(
            operator = FilterGroupOperator.OR,
            children = listOf(Filter("category", FilterOperator.EQUALS, "Travel"))
        )
        val query = RecordQuery(
            tableName = "expenses",
            filters = legacyFilters,
            filterExpression = nested
        )

        assertEquals(nested, query.canonicalFilterExpression())
    }
}
