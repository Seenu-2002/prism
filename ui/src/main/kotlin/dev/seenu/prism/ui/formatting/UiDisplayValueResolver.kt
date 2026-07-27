package dev.seenu.prism.ui.formatting

import dev.seenu.prism.core.Prism
import dev.seenu.prism.core.resolveDisplayValue
import dev.seenu.prism.core.model.TableSchema

/**
 * Resolves display values for table cells and drilldown summaries using the Prism formatter.
 *
 * This helper combines schema type discovery with the Prism display value resolver,
 * providing a single UI-layer entry point for all value formatting needs.
 */
object UiDisplayValueResolver {

    /**
     * Resolves the display text for a raw database value.
     *
     * Uses [SchemaTypeResolver] to discover the column's type from the provided schemas,
     * then delegates to [Prism.resolveDisplayValue] to apply type-specific formatting.
     * If the column type is not found or schema lookup fails, the resolver still applies
     * any configured column/table overrides, then falls back to raw value.
     *
     * Null raw values return null; the UI surface decides placeholder text.
     *
     * Exception-safe: if any step fails, returns the raw value unchanged.
     *
     * @param schemas The list of discovered table schemas.
     * @param tableName The name of the table.
     * @param columnName The name of the column.
     * @param rawValue The raw value from the database (may be null).
     * @return The formatted display value, or null if raw value is null, or the raw value
     *         if formatting fails.
     */
    fun resolveDisplayValue(
        schemas: List<TableSchema>,
        tableName: String,
        columnName: String,
        rawValue: String?
    ): String? {
        // Null raw values return null; UI owns placeholder text
        if (rawValue == null) {
            return null
        }

        return try {
            // Resolve the column type from schema
            val columnType = SchemaTypeResolver.resolveColumnType(
                schemas,
                tableName,
                columnName
            )

            // Delegate to Prism's formatter resolver
            Prism.resolveDisplayValue(
                tableName = tableName,
                columnName = columnName,
                rawValue = rawValue,
                columnType = columnType
            )
        } catch (e: Exception) {
            // If any exception occurs, return the raw value unchanged
            // This preserves the safe-fallback behavior from the spec
            rawValue
        }
    }
}
