package dev.seenu.prism.core.query

import kotlinx.serialization.Serializable

/**
 * Represents a filter condition applied to a chart query.
 *
 * Filters are evaluated before aggregation and reduce the dataset
 * to only rows matching the specified condition.
 *
 * @property column The column name to filter on.
 * @property operator The [FilterOperator] to apply.
 * @property value The value to compare against (serialized as a string).
 */
@Serializable
data class Filter(
    val column: String,
    val operator: FilterOperator,
    val value: String
)

/**
 * Comparison operators supported by Prism filters.
 */
@Serializable
enum class FilterOperator {
    EQUALS,
    NOT_EQUALS,
    GREATER_THAN,
    GREATER_THAN_OR_EQUAL,
    LESS_THAN,
    LESS_THAN_OR_EQUAL,
    CONTAINS,
    NOT_CONTAINS,
    IS_NULL,
    IS_NOT_NULL
}
