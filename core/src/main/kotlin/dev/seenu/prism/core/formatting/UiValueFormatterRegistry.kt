package dev.seenu.prism.core.formatting

import dev.seenu.prism.core.annotations.PrismColumnType

/**
 * Registry for looking up [UiValueFormatter] implementations based on table, column, or type.
 *
 * The registry applies a fixed precedence order when resolving formatters:
 *
 * 1. Column override: `formatterFor(tableName, columnName)` — exact match on both
 * 2. Table override: `formatterForTable(tableName)` — exact match on table only
 * 3. Schema-type default: `formatterForType(columnType)` — based on semantic type
 * 4. Raw fallback: no formatter found; display the original raw value unchanged
 *
 * This precedence allows apps to define global defaults while optionally overriding
 * specific tables or columns without duplicating code.
 *
 * ## Thread safety
 *
 * Implementations must be thread-safe. The active registry is swapped atomically
 * via [Prism.uiValueFormatterRegistry], and formatters are invoked from multiple
 * render threads. Implementations should avoid mutable state or synchronize appropriately.
 *
 * ## Example
 *
 * A simple registry that maps types to default formatters:
 *
 * ```kotlin
 * class MyRegistry(private val config: UiValueFormattingConfig) : UiValueFormatterRegistry {
 *     override fun formatterFor(tableName: String, columnName: String): UiValueFormatter? {
 *         // Return column-specific formatter if configured
 *         return null
 *     }
 *
 *     override fun formatterForTable(tableName: String): UiValueFormatter? {
 *         // Return table-specific formatter if configured
 *         return null
 *     }
 *
 *     override fun formatterForType(type: PrismColumnType): UiValueFormatter? {
 *         return when (type) {
 *             PrismColumnType.DATE -> DateFormatter(config)
 *             PrismColumnType.NUMBER -> NumberFormatter(config)
 *             else -> null
 *         }
 *     }
 * }
 * ```
 *
 * @see UiValueFormatter
 * @see UiValueContext
 * @see Prism.uiValueFormatterRegistry
 */
interface UiValueFormatterRegistry {

    /**
     * Returns a formatter for a specific column (table + column name).
     *
     * This is the highest-precedence lookup, allowing app code to override
     * formatting for individual columns. Column names are case-sensitive and
     * must match exactly.
     *
     * @param tableName The exact table name (e.g., "users").
     * @param columnName The exact column name (e.g., "created_at").
     * @return A [UiValueFormatter] if a column-specific override exists,
     *         or `null` to fall through to the next precedence level.
     */
    fun formatterFor(tableName: String, columnName: String): UiValueFormatter?

    /**
     * Returns a formatter for a specific table.
     *
     * This is the second-precedence lookup, allowing app code to override
     * formatting for all columns in a table. Table names are case-sensitive
     * and must match exactly.
     *
     * @param tableName The exact table name (e.g., "users").
     * @return A [UiValueFormatter] if a table-specific override exists,
     *         or `null` to fall through to the next precedence level.
     */
    fun formatterForTable(tableName: String): UiValueFormatter?

    /**
     * Returns a default formatter for a schema type.
     *
     * This is the third-precedence lookup, providing sensible defaults based on
     * the semantic type hint (DATE, NUMBER, BOOLEAN, TEXT). If no column or
     * table override exists, the resolver will use the type-default formatter.
     *
     * For unknown or `null` types, this method should return `null`, allowing
     * the resolver to skip type-based formatting and return the raw value.
     *
     * @param type The semantic column type (DATE, NUMBER, BOOLEAN, TEXT, AUTO, etc.).
     * @return A [UiValueFormatter] if a type-default formatter exists,
     *         or `null` to fall back to the raw value.
     */
    fun formatterForType(type: PrismColumnType): UiValueFormatter?
}
