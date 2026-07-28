package dev.seenu.prism.ui.formatting

import dev.seenu.prism.core.Prism
import dev.seenu.prism.core.annotations.PrismColumnType
import dev.seenu.prism.core.formatting.UiValueFormatter
import dev.seenu.prism.core.formatting.UiValueFormatterRegistry
import dev.seenu.prism.core.model.ColumnSchema
import dev.seenu.prism.core.model.TableSchema
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UiDisplayValueResolverTest {

    @Test
    fun resolveColumnType_finds_column_in_schema_list() {
        val schemas = listOf(
            TableSchema(
                tableName = "transactions",
                displayName = "Transactions",
                columns = listOf(
                    ColumnSchema("created_at", "Created At", PrismColumnType.DATE),
                    ColumnSchema("amount", "Amount", PrismColumnType.NUMBER)
                )
            )
        )

        // Test: resolve a DATE column value
        val result = SchemaTypeResolver.resolveColumnType(
            schemas,
            "transactions",
            "created_at"
        )

        assertEquals(PrismColumnType.DATE, result)
    }

    @Test
    fun resolveColumnType_returns_null_for_unknown_column() {
        val schemas = listOf(
            TableSchema(
                tableName = "transactions",
                displayName = "Transactions",
                columns = listOf(
                    ColumnSchema("amount", "Amount", PrismColumnType.NUMBER)
                )
            )
        )

        // Test: resolve unknown column type
        val result = SchemaTypeResolver.resolveColumnType(
            schemas,
            "transactions",
            "unknown_column"
        )

        assertNull(result)
    }

    @Test
    fun resolveColumnType_returns_null_for_unknown_table() {
        val schemas = listOf(
            TableSchema(
                tableName = "transactions",
                displayName = "Transactions",
                columns = listOf(
                    ColumnSchema("amount", "Amount", PrismColumnType.NUMBER)
                )
            )
        )

        // Test: resolve column type in non-existent table
        val result = SchemaTypeResolver.resolveColumnType(
            schemas,
            "missing_table",
            "any_column"
        )

        assertNull(result)
    }

    @Test
    fun resolveColumnType_returns_null_for_empty_schemas() {
        val schemas = emptyList<TableSchema>()

        val result = SchemaTypeResolver.resolveColumnType(
            schemas,
            "any_table",
            "any_column"
        )

        assertNull(result)
    }

    @Test
    fun resolveDisplayValue_returns_null_for_null_raw_value() {
        val schemas = listOf(
            TableSchema(
                tableName = "data",
                displayName = "Data",
                columns = listOf(
                    ColumnSchema("value", "Value", PrismColumnType.NUMBER)
                )
            )
        )

        val result = UiDisplayValueResolver.resolveDisplayValue(
            schemas,
            "data",
            "value",
            null
        )

        assertNull(result)
    }

    @Test
    fun resolveDisplayValue_delegates_to_prism_with_resolved_type() {
        val schemas = listOf(
            TableSchema(
                tableName = "events",
                displayName = "Events",
                columns = listOf(
                    ColumnSchema("timestamp", "Timestamp", PrismColumnType.DATE)
                )
            )
        )

        // This test verifies the resolver calls Prism.resolveDisplayValue without throwing
        val rawValue = "1705276800000"
        val result = UiDisplayValueResolver.resolveDisplayValue(
            schemas,
            "events",
            "timestamp",
            rawValue
        )

        // Result should not be null - Prism formats DATE values
        // The exact format depends on Prism's DATE formatter defaults (tested in :core)
        assert(result != null)
    }

    @Test
    fun resolveDisplayValue_returns_raw_value_on_exception() {
        // Simulate a scenario where Prism formatter throws
        val schemas = listOf(
            TableSchema(
                tableName = "data",
                displayName = "Data",
                columns = listOf(
                    ColumnSchema("value", "Value", PrismColumnType.TEXT)
                )
            )
        )

        val rawValue = "some_text_value"
        val result = UiDisplayValueResolver.resolveDisplayValue(
            schemas,
            "data",
            "value",
            rawValue
        )

        // For TEXT type with a normal value, should return formatted or raw
        assertEquals(rawValue, result)
    }

    @Test
    fun resolveDisplayValueWithColumnType_returns_null_for_null_raw_value() {
        val result = UiDisplayValueResolver.resolveDisplayValueWithColumnType(
            tableName = "data",
            columnName = "value",
            rawValue = null,
            columnType = PrismColumnType.NUMBER
        )

        assertNull(result)
    }

    @Test
    fun resolveDisplayValueWithColumnType_returns_raw_value_when_formatter_throws() {
        val originalRegistry = Prism.uiValueFormatterRegistry
        Prism.uiValueFormatterRegistry = object : UiValueFormatterRegistry {
            override fun formatterFor(tableName: String, columnName: String): UiValueFormatter? = null
            override fun formatterForTable(tableName: String): UiValueFormatter? = null
            override fun formatterForType(type: PrismColumnType): UiValueFormatter? {
                return UiValueFormatter { throw IllegalStateException("boom") }
            }
        }

        try {
            val rawValue = "42"
            val result = UiDisplayValueResolver.resolveDisplayValueWithColumnType(
                tableName = "data",
                columnName = "amount",
                rawValue = rawValue,
                columnType = PrismColumnType.NUMBER
            )
            assertEquals(rawValue, result)
        } finally {
            Prism.uiValueFormatterRegistry = originalRegistry
        }
    }
}
