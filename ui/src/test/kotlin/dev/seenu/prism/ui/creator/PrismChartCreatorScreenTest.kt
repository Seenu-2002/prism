package dev.seenu.prism.ui.creator

import dev.seenu.prism.core.annotations.PrismColumnType
import dev.seenu.prism.core.model.ColumnSchema
import dev.seenu.prism.core.model.TableSchema
import dev.seenu.prism.ui.formatting.UiDisplayValueResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PrismChartCreatorScreenTest {

    @Test
    fun cellValue_resolver_formats_preview_date_columns() {
        // Given a preview table with DATE column
        val schema = TableSchema(
            tableName = "events",
            displayName = "Events",
            columns = listOf(
                ColumnSchema(
                    columnName = "created_date",
                    displayName = "Created Date",
                    type = PrismColumnType.DATE
                )
            )
        )

        // When resolving date value in preview
        val timestamp = "1704067200000"
        val formatted = UiDisplayValueResolver.resolveDisplayValue(
            schemas = listOf(schema),
            tableName = "events",
            columnName = "created_date",
            rawValue = timestamp
        )

        // Then should format the date for preview display
        assertNotNull(formatted)
        assert(formatted != timestamp) { "Preview should show formatted date, not raw timestamp" }
    }

    @Test
    fun cellValue_resolver_formats_preview_number_columns() {
        // Given a preview table with NUMBER column
        val schema = TableSchema(
            tableName = "metrics",
            displayName = "Metrics",
            columns = listOf(
                ColumnSchema(
                    columnName = "count",
                    displayName = "Count",
                    type = PrismColumnType.NUMBER
                )
            )
        )

        // When resolving number value in preview
        val rawNumber = "1234567"
        val formatted = UiDisplayValueResolver.resolveDisplayValue(
            schemas = listOf(schema),
            tableName = "metrics",
            columnName = "count",
            rawValue = rawNumber
        )

        // Then should format the number
        assertNotNull(formatted)
        assert(!formatted.isNullOrEmpty()) { "Should format numeric value for preview" }
    }

    @Test
    fun cellValue_resolver_preserves_null_in_preview() {
        // Given any column in creator preview
        val schema = TableSchema(
            tableName = "data",
            displayName = "Data",
            columns = listOf(
                ColumnSchema(
                    columnName = "optional_field",
                    displayName = "Optional Field",
                    type = PrismColumnType.TEXT
                )
            )
        )

        // When resolving null in preview
        val result = UiDisplayValueResolver.resolveDisplayValue(
            schemas = listOf(schema),
            tableName = "data",
            columnName = "optional_field",
            rawValue = null
        )

        // Then should return null (UI owns "—" placeholder)
        assertNull(result)
    }

    @Test
    fun cellValue_resolver_handles_missing_column_in_preview_schema() {
        // Given preview with partial schema
        val schema = TableSchema(
            tableName = "data",
            displayName = "Data",
            columns = listOf(
                ColumnSchema(
                    columnName = "id",
                    displayName = "ID",
                    type = PrismColumnType.NUMBER
                )
            )
        )

        // When resolving unmapped column
        val result = UiDisplayValueResolver.resolveDisplayValue(
            schemas = listOf(schema),
            tableName = "data",
            columnName = "unmapped_column",
            rawValue = "raw_text"
        )

        // Then should return raw value for preview display
        assertEquals("raw_text", result)
    }

    @Test
    fun cellValue_resolver_handles_empty_schemas_in_preview() {
        // Given creator with no schemas available
        val schemas = emptyList<TableSchema>()

        // When resolving any value
        val result = UiDisplayValueResolver.resolveDisplayValue(
            schemas = schemas,
            tableName = "preview_table",
            columnName = "any_column",
            rawValue = "preview_value"
        )

        // Then should show raw value as fallback
        assertEquals("preview_value", result)
    }
}
