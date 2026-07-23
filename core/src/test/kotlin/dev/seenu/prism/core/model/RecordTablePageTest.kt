package dev.seenu.prism.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test

class RecordTablePageTest {

    @Test
    fun `recordTablePage holds ordered columns rows and pagination`() {
        val page = RecordTablePage(
            columns = listOf("id", "category", "amount"),
            rows = listOf(
                mapOf("id" to "1", "category" to "Food", "amount" to "150.0"),
                mapOf("id" to "2", "category" to "Travel", "amount" to "200.0")
            ),
            limit = 50,
            offset = 0,
            hasMore = false
        )

        assertEquals(listOf("id", "category", "amount"), page.columns)
        assertEquals("Food", page.rows[0]["category"])
        assertEquals(50, page.limit)
        assertEquals(0, page.offset)
        assertFalse(page.hasMore)
    }
}
