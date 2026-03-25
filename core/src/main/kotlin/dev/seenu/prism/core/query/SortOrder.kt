package dev.seenu.prism.core.query

import kotlinx.serialization.Serializable

/**
 * Sort order for chart query results.
 */
@Serializable
enum class SortOrder {
    /** No explicit sorting — use database default order. */
    NONE,
    /** Sort ascending by the X-axis column. */
    ASCENDING,
    /** Sort descending by the X-axis column. */
    DESCENDING,
    /** Sort ascending by the Y-axis (value) column. */
    VALUE_ASCENDING,
    /** Sort descending by the Y-axis (value) column. */
    VALUE_DESCENDING
}
