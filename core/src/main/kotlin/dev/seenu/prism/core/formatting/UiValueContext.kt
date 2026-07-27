package dev.seenu.prism.core.formatting

import dev.seenu.prism.core.annotations.PrismColumnType

/**
 * Immutable context containing all information needed for formatting a raw database value
 * into a display-friendly string.
 *
 * This context is passed to [UiValueFormatter] implementations to make formatting decisions
 * based on the table, column, raw value, and optional column type hint.
 *
 * @property tableName The source table name (e.g., "users", "transactions").
 * @property columnName The column name within the table (e.g., "created_at", "amount").
 * @property rawValue The raw database value as a string (nullable; null means no data).
 * @property columnType Optional hint about the semantic type of the column
 *                      (DATE, NUMBER, BOOLEAN, TEXT, or AUTO/null).
 *                      Used for type-based default formatting when no overrides apply.
 */
data class UiValueContext(
    val tableName: String,
    val columnName: String,
    val rawValue: String?,
    val columnType: PrismColumnType?
)
