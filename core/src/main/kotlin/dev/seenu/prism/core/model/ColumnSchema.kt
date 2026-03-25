package dev.seenu.prism.core.model

import dev.seenu.prism.core.annotations.PrismColumnType
import kotlinx.serialization.Serializable

/**
 * Represents the schema of a single column within a [TableSchema].
 *
 * [ColumnSchema] carries both the raw database metadata and the Prism-specific
 * analytical type that determines how this column can be used in charts.
 *
 * @property columnName The actual database column name (e.g., "amount").
 * @property displayName The human-readable name shown in the UI (e.g., "Amount").
 * @property type The analytical type of this column, determining valid chart roles.
 * @property nullable Whether this column allows NULL values.
 */
@Serializable
data class ColumnSchema(
    val columnName: String,
    val displayName: String,
    val type: PrismColumnType,
    val nullable: Boolean = false
)
