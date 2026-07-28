package dev.seenu.prism.ui.formatting

import dev.seenu.prism.core.Prism
import dev.seenu.prism.core.resolveDisplayValue
import dev.seenu.prism.core.annotations.PrismColumnType
import dev.seenu.prism.core.model.TableSchema

/**
 * Builds a reusable table-cell display formatter for a specific table.
 *
 * This precomputes a column-type lookup once, then reuses it for each cell to
 * avoid repeated schema scans during table rendering.
 *
 * @param schemas The discovered table schemas.
 * @param tableName The table name whose column types should be cached.
 * @return A formatter lambda that resolves `(columnName, rawValue)` to display text.
 */
fun buildTableCellFormatter(
    schemas: List<TableSchema>,
    tableName: String
): (columnName: String, rawValue: String?) -> String? {
    val columnTypeByName: Map<String, PrismColumnType> = try {
        schemas.firstOrNull { it.tableName == tableName }
            ?.columns
            ?.associate { it.columnName to it.type }
            .orEmpty()
    } catch (e: Exception) {
        emptyMap()
    }

    return { columnName, rawValue ->
        if (rawValue == null) {
            null
        } else {
            try {
                Prism.resolveDisplayValue(
                    tableName = tableName,
                    columnName = columnName,
                    rawValue = rawValue,
                    columnType = columnTypeByName[columnName]
                )
            } catch (e: Exception) {
                rawValue
            }
        }
    }
}
