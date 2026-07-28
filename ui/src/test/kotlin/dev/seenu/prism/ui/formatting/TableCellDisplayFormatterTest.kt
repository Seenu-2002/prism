package dev.seenu.prism.ui.formatting

import dev.seenu.prism.core.annotations.PrismColumnType
import dev.seenu.prism.core.model.ColumnSchema
import dev.seenu.prism.core.model.TableSchema
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TableCellDisplayFormatterTest {

    @Test
    fun buildTableCellFormatter_matches_ui_display_resolver_for_date_number_and_text_columns() {
        val schemas = listOf(
            TableSchema(
                tableName = "transactions",
                displayName = "Transactions",
                columns = listOf(
                    ColumnSchema("created_at", "Created At", PrismColumnType.DATE),
                    ColumnSchema("amount", "Amount", PrismColumnType.NUMBER),
                    ColumnSchema("note", "Note", PrismColumnType.TEXT)
                )
            )
        )

        val formatter = buildTableCellFormatter(schemas, tableName = "transactions")

        val dateRaw = "1705276800000"
        val numberRaw = "12345"
        val textRaw = "Lunch"

        assertEquals(
            UiDisplayValueResolver.resolveDisplayValue(schemas, "transactions", "created_at", dateRaw),
            formatter("created_at", dateRaw)
        )
        assertEquals(
            UiDisplayValueResolver.resolveDisplayValue(schemas, "transactions", "amount", numberRaw),
            formatter("amount", numberRaw)
        )
        assertEquals(
            UiDisplayValueResolver.resolveDisplayValue(schemas, "transactions", "note", textRaw),
            formatter("note", textRaw)
        )
    }

    @Test
    fun buildTableCellFormatter_unknown_column_and_unknown_table_fall_back_to_raw_values() {
        val schemas = listOf(
            TableSchema(
                tableName = "transactions",
                displayName = "Transactions",
                columns = listOf(ColumnSchema("amount", "Amount", PrismColumnType.NUMBER))
            )
        )

        val unknownColumnFormatter = buildTableCellFormatter(schemas, tableName = "transactions")
        val unknownTableFormatter = buildTableCellFormatter(schemas, tableName = "missing_table")

        assertEquals("raw-amount", unknownColumnFormatter("missing_column", "raw-amount"))
        assertEquals("raw-value", unknownTableFormatter("any_column", "raw-value"))
        assertNull(unknownColumnFormatter("missing_column", null))
        assertNull(unknownTableFormatter("any_column", null))
    }

    @Test
    fun buildTableCellFormatter_uses_precomputed_type_lookup_without_schema_scan_per_call() {
        val countingSchemas = CountingSchemaList(
            listOf(
                TableSchema(
                    tableName = "transactions",
                    displayName = "Transactions",
                    columns = listOf(ColumnSchema("amount", "Amount", PrismColumnType.NUMBER))
                )
            )
        )

        val formatter = buildTableCellFormatter(countingSchemas, tableName = "transactions")
        val iteratorCallsAfterBuild = countingSchemas.iteratorCalls

        formatter("amount", "1")
        formatter("amount", "2")
        formatter("amount", "3")

        assertEquals(iteratorCallsAfterBuild, countingSchemas.iteratorCalls)
    }

    private class CountingSchemaList(
        private val backing: List<TableSchema>
    ) : List<TableSchema> by backing {
        var iteratorCalls: Int = 0

        override fun iterator(): Iterator<TableSchema> {
            iteratorCalls += 1
            return backing.iterator()
        }
    }
}
