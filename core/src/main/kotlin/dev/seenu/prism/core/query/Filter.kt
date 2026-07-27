package dev.seenu.prism.core.query

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Represents a single filter condition applied to a chart or record query.
 *
 * Filters are evaluated before aggregation and reduce the dataset
 * to only rows matching the specified condition.
 *
 * [Filter] is a leaf node of [FilterExpression]: it can be used standalone
 * (via the legacy `filters: List<Filter>` fields) or nested inside a
 * [FilterGroup] as part of a recursive filter tree. When serialized as part
 * of a [FilterExpression] tree, it is discriminated with the `"rule"` type
 * tag (see [FilterTreeJson]).
 *
 * @property column The column name to filter on.
 * @property operator The [FilterOperator] to apply.
 * @property value The value to compare against (serialized as a string).
 */
@Serializable
@SerialName("rule")
data class Filter(
    val column: String,
    val operator: FilterOperator,
    val value: String
) : FilterExpression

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
