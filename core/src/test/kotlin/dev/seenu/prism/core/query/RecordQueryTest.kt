package dev.seenu.prism.core.query

import org.junit.jupiter.api.Assertions.assertEquals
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
    }
}
