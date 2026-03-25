package dev.seenu.prism.core.model

import kotlinx.serialization.Serializable

/**
 * Represents the schema of a single database table discovered by Prism.
 *
 * [TableSchema] is the core metadata type that drives the chart creation UI.
 * It describes which columns are available, their types, and their display names.
 *
 * @property tableName The actual database table name (e.g., "expenses").
 * @property displayName The human-readable name shown in the UI (e.g., "Expenses").
 * @property columns The list of [ColumnSchema] entries for this table.
 */
@Serializable
data class TableSchema(
    val tableName: String,
    val displayName: String,
    val columns: List<ColumnSchema>
)
