package dev.seenu.prism.ui.detail

import dev.seenu.prism.core.annotations.PrismColumnType
import dev.seenu.prism.core.model.ColumnSchema
import dev.seenu.prism.core.model.TableSchema
import dev.seenu.prism.ui.formatting.UiDisplayValueResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PrismDrilldownRecordsScreenTest {

    @Test
    fun cellValue_resolver_formats_date_in_drilldown_records() {
        // Given a drilldown schema with DATE column
        val schema = TableSchema(
            tableName = "transactions",
            displayName = "Transactions",
            columns = listOf(
                ColumnSchema(
                    columnName = "transaction_date",
                    displayName = "Transaction Date",
                    type = PrismColumnType.DATE
                )
            )
        )

        // When resolving a timestamp in drilldown context
        val timestamp = "1640995200000"
        val formatted = UiDisplayValueResolver.resolveDisplayValue(
            schemas = listOf(schema),
            tableName = "transactions",
            columnName = "transaction_date",
            rawValue = timestamp
        )

        // Then should return formatted date (not raw timestamp)
        assertNotNull(formatted)
        assert(formatted != timestamp) { "Should format timestamp to readable date" }
    }

    @Test
    fun cellValue_resolver_formats_currency_number_in_drilldown() {
        // Given a NUMBER column representing currency
        val schema = TableSchema(
            tableName = "transactions",
            displayName = "Transactions",
            columns = listOf(
                ColumnSchema(
                    columnName = "amount",
                    displayName = "Amount",
                    type = PrismColumnType.NUMBER
                )
            )
        )

        // When resolving a raw currency value
        val rawAmount = "9999.99999"
        val formatted = UiDisplayValueResolver.resolveDisplayValue(
            schemas = listOf(schema),
            tableName = "transactions",
            columnName = "amount",
            rawValue = rawAmount
        )

        // Then should format with correct precision
        assertNotNull(formatted)
        assert(!formatted.isNullOrEmpty()) { "Should return formatted currency value" }
    }

    @Test
    fun cellValue_resolver_preserves_null_in_drilldown_records() {
        // Given any column in drilldown context
        val schema = TableSchema(
            tableName = "transactions",
            displayName = "Transactions",
            columns = listOf(
                ColumnSchema(
                    columnName = "notes",
                    displayName = "Notes",
                    type = PrismColumnType.TEXT
                )
            )
        )

        // When resolving null value
        val result = UiDisplayValueResolver.resolveDisplayValue(
            schemas = listOf(schema),
            tableName = "transactions",
            columnName = "notes",
            rawValue = null
        )

        // Then should return null (UI renders placeholder)
        assertNull(result)
    }

    @Test
    fun cellValue_resolver_handles_missing_schema_gracefully_in_drilldown() {
        // Given drilldown with incomplete schema info
        val partialSchema = TableSchema(
            tableName = "transactions",
            displayName = "Transactions",
            columns = listOf(
                ColumnSchema(
                    columnName = "id",
                    displayName = "ID",
                    type = PrismColumnType.NUMBER
                )
            )
        )

        // When resolving unknown column
        val result = UiDisplayValueResolver.resolveDisplayValue(
            schemas = listOf(partialSchema),
            tableName = "transactions",
            columnName = "unknown_field",
            rawValue = "some_value"
        )

        // Then should fall back to raw value
        assertEquals("some_value", result)
    }

    @Test
    fun cellValue_resolver_handles_empty_schema_list() {
        // Given no schemas available
        val schemas = emptyList<TableSchema>()

        // When resolving any value
        val result = UiDisplayValueResolver.resolveDisplayValue(
            schemas = schemas,
            tableName = "any_table",
            columnName = "any_column",
            rawValue = "raw_value"
        )

        // Then should return raw value as fallback
        assertEquals("raw_value", result)
    }
}
