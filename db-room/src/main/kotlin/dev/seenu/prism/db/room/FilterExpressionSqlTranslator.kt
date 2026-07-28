package dev.seenu.prism.db.room

import dev.seenu.prism.core.query.ChartQuery
import dev.seenu.prism.core.query.Filter
import dev.seenu.prism.core.query.FilterExpression
import dev.seenu.prism.core.query.FilterGroup
import dev.seenu.prism.core.query.FilterGroupOperator
import dev.seenu.prism.core.query.FilterOperator
import dev.seenu.prism.core.query.RecordQuery

/**
 * SQL fragment produced from a canonical [FilterExpression].
 *
 * [sql] uses positional placeholders; [args] contains the matching bind values.
 */
internal data class SqlFilterFragment(
    val sql: String,
    val args: List<Any>
)

/**
 * Resolves the effective filter tree for a chart query.
 */
internal fun ChartQuery.effectiveFilterExpression(): FilterExpression? =
    filterExpression ?: filters.takeIf { it.isNotEmpty() }?.let { FilterGroup(FilterGroupOperator.AND, it) }

/**
 * Resolves the effective filter tree for a record query.
 */
internal fun RecordQuery.effectiveFilterExpression(): FilterExpression? =
    filterExpression ?: filters.takeIf { it.isNotEmpty() }?.let { FilterGroup(FilterGroupOperator.AND, it) }

/**
 * Builds a parameterized SQL fragment for a canonical [FilterExpression].
 *
 * Nested groups are preserved with parentheses so `AND`/`OR` precedence stays intact.
 *
 * @param quoteIdentifier Function used to quote column names for the target SQL dialect.
 * @throws IllegalArgumentException if the tree contains an empty group.
 */
internal fun FilterExpression.toSqlFilterFragment(
    quoteIdentifier: (String) -> String
): SqlFilterFragment {
    return when (this) {
        is Filter -> SqlFilterFragment(
            sql = buildFilterClause(this, quoteIdentifier),
            args = when (operator) {
                FilterOperator.IS_NULL, FilterOperator.IS_NOT_NULL -> emptyList()
                FilterOperator.CONTAINS, FilterOperator.NOT_CONTAINS ->
                    listOf("%${escapeLikeValue(value)}%")
                else -> listOf(value)
            }
        )

        is FilterGroup -> {
            require(children.isNotEmpty()) { "Filter group must contain at least one child" }
            val childFragments = children.map { it.toSqlFilterFragment(quoteIdentifier) }
            val joinedSql = childFragments.joinToString(" ${operator.sqlKeyword()} ") { it.sql }
            SqlFilterFragment(
                sql = "($joinedSql)",
                args = childFragments.flatMap { it.args }
            )
        }
    }
}

private fun buildFilterClause(filter: Filter, quoteIdentifier: (String) -> String): String {
    val column = quoteIdentifier(filter.column)
    return when (filter.operator) {
        FilterOperator.EQUALS -> "$column = ?"
        FilterOperator.NOT_EQUALS -> "$column != ?"
        FilterOperator.GREATER_THAN -> "$column > ?"
        FilterOperator.GREATER_THAN_OR_EQUAL -> "$column >= ?"
        FilterOperator.LESS_THAN -> "$column < ?"
        FilterOperator.LESS_THAN_OR_EQUAL -> "$column <= ?"
        FilterOperator.CONTAINS -> "$column LIKE ? ESCAPE '\\'"
        FilterOperator.NOT_CONTAINS -> "$column NOT LIKE ? ESCAPE '\\'"
        FilterOperator.IS_NULL -> "$column IS NULL"
        FilterOperator.IS_NOT_NULL -> "$column IS NOT NULL"
    }
}

private fun FilterGroupOperator.sqlKeyword(): String = when (this) {
    FilterGroupOperator.AND -> "AND"
    FilterGroupOperator.OR -> "OR"
}

private fun escapeLikeValue(value: String): String = value
    .replace("\\", "\\\\")
    .replace("%", "\\%")
    .replace("_", "\\_")
