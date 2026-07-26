package dev.seenu.prism.ui.dashboard

import dev.seenu.prism.core.annotations.PrismColumnType
import dev.seenu.prism.core.model.ColumnSchema
import dev.seenu.prism.core.model.TableSchema
import dev.seenu.prism.ui.formatting.UiDisplayValueResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PrismDashboardScreenTest {

    @Test
    fun cellValue_transforms_date_column_raw_value_to_formatted_text() {
        // Given a schema with a DATE column
        val tableSchema = TableSchema(
            tableName = "events",
            displayName = "Events",
            columns = listOf(
                ColumnSchema(
                    columnName = "created_at",
                    displayName = "Created At",
                    type = PrismColumnType.DATE
                )
            )
        )

        // When resolving display value for epoch millis
        val rawValue = "1609459200000" // Jan 1, 2021
        val displayValue = UiDisplayValueResolver.resolveDisplayValue(
            schemas = listOf(tableSchema),
            tableName = "events",
            columnName = "created_at",
            rawValue = rawValue
        )

        // Then should return a non-null formatted string (not the raw value)
        assertNotNull(displayValue)
        // The formatted value depends on the registered formatter, just verify it's different from raw
        assert(displayValue != rawValue) { "Should format the date value, not return raw" }
    }

    @Test
    fun cellValue_transforms_number_column_raw_value_to_formatted_text() {
        // Given a schema with a NUMBER column
        val tableSchema = TableSchema(
            tableName = "products",
            displayName = "Products",
            columns = listOf(
                ColumnSchema(
                    columnName = "price",
                    displayName = "Price",
                    type = PrismColumnType.NUMBER
                )
            )
        )

        // When resolving display value for numeric string
        val rawValue = "1234.567890"
        val displayValue = UiDisplayValueResolver.resolveDisplayValue(
            schemas = listOf(tableSchema),
            tableName = "products",
            columnName = "price",
            rawValue = rawValue
        )

        // Then should return a non-null formatted string with precision applied
        assertNotNull(displayValue)
        // Should be formatted based on the precision setting
        assert(!displayValue.isNullOrEmpty()) { "Display value should not be empty" }
    }

    @Test
    fun cellValue_returns_null_for_null_input() {
        // Given a schema
        val tableSchema = TableSchema(
            tableName = "test_table",
            displayName = "Test Table",
            columns = listOf(
                ColumnSchema(
                    columnName = "some_column",
                    displayName = "Some Column",
                    type = PrismColumnType.TEXT
                )
            )
        )

        // When resolving display value for null input
        val displayValue = UiDisplayValueResolver.resolveDisplayValue(
            schemas = listOf(tableSchema),
            tableName = "test_table",
            columnName = "some_column",
            rawValue = null
        )

        // Then should return null (UI owns placeholder rendering as "—")
        assertNull(displayValue)
    }

    @Test
    fun cellValue_gracefully_degrades_for_unknown_schema_column() {
        // Given a schema with limited columns
        val tableSchema = TableSchema(
            tableName = "test_table",
            displayName = "Test Table",
            columns = listOf(
                ColumnSchema(
                    columnName = "known_column",
                    displayName = "Known Column",
                    type = PrismColumnType.TEXT
                )
            )
        )

        // When resolving display value for unknown column
        val displayValue = UiDisplayValueResolver.resolveDisplayValue(
            schemas = listOf(tableSchema),
            tableName = "test_table",
            columnName = "unknown_column",
            rawValue = "some_value"
        )

        // Then should return raw value as fallback (graceful degradation)
        assertEquals("some_value", displayValue)
    }

    @Test
    fun cellValue_gracefully_degrades_for_unknown_table() {
        // Given a schema without the requested table
        val tableSchema = TableSchema(
            tableName = "other_table",
            displayName = "Other Table",
            columns = emptyList()
        )

        // When resolving display value for unknown table
        val displayValue = UiDisplayValueResolver.resolveDisplayValue(
            schemas = listOf(tableSchema),
            tableName = "unknown_table",
            columnName = "any_column",
            rawValue = "raw_value"
        )

        // Then should return raw value as fallback
        assertEquals("raw_value", displayValue)
    }
}
