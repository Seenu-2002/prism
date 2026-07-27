package dev.seenu.prism.ui.formatting

import dev.seenu.prism.core.annotations.PrismColumnType
import dev.seenu.prism.core.model.TableSchema

/**
 * Resolves [PrismColumnType] for a table column from a discovered schema list.
 *
 * This helper bridges the gap between table/column names and their schema types,
 * enabling the display value resolver to apply type-specific formatting.
 */
object SchemaTypeResolver {

    /**
     * Resolves the column type for a given table and column name.
     *
     * Searches the [schemas] list for a matching table, then looks up the column type.
     * Returns null if the table or column is not found.
     *
     * @param schemas The list of discovered table schemas.
     * @param tableName The name of the table.
     * @param columnName The name of the column.
     * @return The [PrismColumnType] for the column, or null if unknown or not found.
     */
    fun resolveColumnType(
        schemas: List<TableSchema>,
        tableName: String,
        columnName: String
    ): PrismColumnType? {
        return try {
            val schema = schemas.find { it.tableName == tableName } ?: return null
            schema.columns.find { it.columnName == columnName }?.type
        } catch (e: Exception) {
            // Lookup failed; caller will use fallback behavior
            null
        }
    }
}
