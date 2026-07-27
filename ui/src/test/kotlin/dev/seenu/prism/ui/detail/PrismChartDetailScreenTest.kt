package dev.seenu.prism.ui.detail

import dev.seenu.prism.core.annotations.PrismColumnType
import dev.seenu.prism.core.model.ColumnSchema
import dev.seenu.prism.core.model.TableSchema
import dev.seenu.prism.ui.formatting.UiDisplayValueResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PrismChartDetailScreenTest {

    @Test
    fun cellValue_resolver_formats_date_values_in_detail_view() {
        // Given a DATE column in the detail schema
        val schema = TableSchema(
            tableName = "analytics_events",
            displayName = "Analytics Events",
            columns = listOf(
                ColumnSchema(
                    columnName = "event_time",
                    displayName = "Event Time",
                    type = PrismColumnType.DATE
                )
            )
        )

        // When resolving a timestamp in detail view
        val timestamp = "1609459200000"
        val formatted = UiDisplayValueResolver.resolveDisplayValue(
            schemas = listOf(schema),
            tableName = "analytics_events",
            columnName = "event_time",
            rawValue = timestamp
        )

        // Then should format the date (not return raw value)
        assertNotNull(formatted)
        assert(formatted != timestamp) { "Should apply formatting to date column" }
    }

    @Test
    fun cellValue_resolver_handles_boolean_values() {
        // Given a BOOLEAN column
        val schema = TableSchema(
            tableName = "users",
            displayName = "Users",
            columns = listOf(
                ColumnSchema(
                    columnName = "is_active",
                    displayName = "Is Active",
                    type = PrismColumnType.BOOLEAN
                )
            )
        )

        // When resolving boolean values
        val trueValue = UiDisplayValueResolver.resolveDisplayValue(
            schemas = listOf(schema),
            tableName = "users",
            columnName = "is_active",
            rawValue = "1"
        )

        val falseValue = UiDisplayValueResolver.resolveDisplayValue(
            schemas = listOf(schema),
            tableName = "users",
            columnName = "is_active",
            rawValue = "0"
        )

        // Then should format boolean values appropriately
        assertNotNull(trueValue)
        assertNotNull(falseValue)
    }

    @Test
    fun cellValue_resolver_handles_null_values_preserves_null() {
        // Given any column schema
        val schema = TableSchema(
            tableName = "items",
            displayName = "Items",
            columns = listOf(
                ColumnSchema(
                    columnName = "description",
                    displayName = "Description",
                    type = PrismColumnType.TEXT
                )
            )
        )

        // When resolving null value
        val result = UiDisplayValueResolver.resolveDisplayValue(
            schemas = listOf(schema),
            tableName = "items",
            columnName = "description",
            rawValue = null
        )

        // Then should return null (not "—" - UI owns placeholder)
        assertNull(result)
    }

    @Test
    fun cellValue_resolver_falls_back_to_raw_for_unknown_columns() {
        // Given schema with limited columns
        val schema = TableSchema(
            tableName = "records",
            displayName = "Records",
            columns = listOf(
                ColumnSchema(
                    columnName = "id",
                    displayName = "ID",
                    type = PrismColumnType.NUMBER
                )
            )
        )

        // When resolving an unknown column
        val result = UiDisplayValueResolver.resolveDisplayValue(
            schemas = listOf(schema),
            tableName = "records",
            columnName = "unknown_field",
            rawValue = "test_value"
        )

        // Then should return raw value unchanged
        assertEquals("test_value", result)
    }
}
