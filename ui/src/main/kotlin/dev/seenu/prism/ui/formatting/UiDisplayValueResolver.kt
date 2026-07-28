package dev.seenu.prism.ui.formatting

import dev.seenu.prism.core.Prism
import dev.seenu.prism.core.resolveDisplayValue
import dev.seenu.prism.core.annotations.PrismColumnType
import dev.seenu.prism.core.model.TableSchema

/**
 * Resolves display values for table cells and drilldown summaries using the Prism formatter.
 *
 * This helper combines schema type discovery with the Prism display value resolver,
 * providing a single UI-layer entry point for all value formatting needs.
 */
object UiDisplayValueResolver {
    private const val TAG = "UiDisplayValueResolver"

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
        val columnType = SchemaTypeResolver.resolveColumnType(
            schemas = schemas,
            tableName = tableName,
            columnName = columnName
        )
        return resolveDisplayValueWithColumnType(
            tableName = tableName,
            columnName = columnName,
            rawValue = rawValue,
            columnType = columnType
        )
    }

    /**
     * Resolves display text when the caller has already resolved the column type.
     *
     * Null raw values return null. If formatting fails, returns the raw value unchanged.
     *
     * @param tableName The name of the table.
     * @param columnName The name of the column.
     * @param rawValue The raw value from the database (may be null).
     * @param columnType The resolved column type hint (may be null).
     * @return The formatted display value, null for null input, or raw value on failures.
     */
    fun resolveDisplayValueWithColumnType(
        tableName: String,
        columnName: String,
        rawValue: String?,
        columnType: PrismColumnType?
    ): String? {
        if (rawValue == null) {
            return null
        }

        return try {
            Prism.resolveDisplayValue(
                tableName = tableName,
                columnName = columnName,
                rawValue = rawValue,
                columnType = columnType
            )
        } catch (e: Exception) {
            Prism.logger.warn(
                TAG,
                "Failed to format value for $tableName.$columnName: ${e.message}",
                e
            )
            rawValue
        }
    }
}
