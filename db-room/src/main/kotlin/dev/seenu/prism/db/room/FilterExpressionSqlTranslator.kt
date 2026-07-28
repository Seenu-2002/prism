package dev.seenu.prism.db.room

import dev.seenu.prism.core.annotations.PrismColumnType
import dev.seenu.prism.core.query.ChartQuery
import dev.seenu.prism.core.query.Filter
import dev.seenu.prism.core.query.FilterExpression
import dev.seenu.prism.core.query.FilterGroup
import dev.seenu.prism.core.query.FilterGroupOperator
import dev.seenu.prism.core.query.FilterOperator
import dev.seenu.prism.core.query.RecordQuery
import java.time.Instant
import java.time.ZoneId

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
 * DATE `EQUALS`/`NOT_EQUALS` filters are translated to local day ranges using
 * [ZoneId.systemDefault] so query behavior stays aligned with UI-side DATE canonicalization.
 *
 * @param quoteIdentifier Function used to quote column names for the target SQL dialect.
 * @param columnTypeResolver Resolves Prism column types for filter columns.
 * @throws IllegalArgumentException if the tree contains an empty group.
 * @throws IllegalArgumentException if a DATE `EQUALS`/`NOT_EQUALS` value is not a valid epoch-millis day start.
 */
internal fun FilterExpression.toSqlFilterFragment(
    quoteIdentifier: (String) -> String,
    columnTypeResolver: (String) -> PrismColumnType?
): SqlFilterFragment {
    return when (this) {
        is Filter -> buildFilterFragment(this, quoteIdentifier, columnTypeResolver)

        is FilterGroup -> {
            require(children.isNotEmpty()) { "Filter group must contain at least one child" }
            val childFragments = children.map { it.toSqlFilterFragment(quoteIdentifier, columnTypeResolver) }
            val joinedSql = childFragments.joinToString(" ${operator.sqlKeyword()} ") { it.sql }
            SqlFilterFragment(
                sql = "($joinedSql)",
                args = childFragments.flatMap { it.args }
            )
        }
    }
}

private fun buildFilterFragment(
    filter: Filter,
    quoteIdentifier: (String) -> String,
    columnTypeResolver: (String) -> PrismColumnType?
): SqlFilterFragment {
    val column = quoteIdentifier(filter.column)
    if (columnTypeResolver(filter.column) == PrismColumnType.DATE &&
        (filter.operator == FilterOperator.EQUALS || filter.operator == FilterOperator.NOT_EQUALS)
    ) {
        val dayStartMillis = filter.value.toLongOrNull()
            ?: throw IllegalArgumentException(
                "Invalid DATE filter value for '${filter.column}': expected epoch millis day-start, was '${filter.value}'"
            )
        val canonicalDayStartMillis = dayStartMillis.localDayStartMillis()
            ?: throw IllegalArgumentException(
                "Invalid DATE filter value for '${filter.column}': unable to canonicalize '$dayStartMillis' to local day-start"
            )
        if (dayStartMillis != canonicalDayStartMillis) {
            throw IllegalArgumentException(
                "Invalid DATE filter value for '${filter.column}': expected local day-start epoch millis in system timezone, was '$dayStartMillis'"
            )
        }
        val nextDayStartMillis = dayStartMillis.nextLocalDayStartMillis()
            ?: throw IllegalArgumentException(
                "Invalid DATE filter value for '${filter.column}': unable to compute next day start from '$dayStartMillis'"
            )

        when (filter.operator) {
            FilterOperator.EQUALS -> {
                return SqlFilterFragment(
                    sql = "($column >= ? AND $column < ?)",
                    args = listOf(dayStartMillis, nextDayStartMillis)
                )
            }

            FilterOperator.NOT_EQUALS -> {
                return SqlFilterFragment(
                    sql = "($column < ? OR $column >= ?)",
                    args = listOf(dayStartMillis, nextDayStartMillis)
                )
            }

            else -> Unit
        }
    }

    return when (filter.operator) {
        FilterOperator.EQUALS -> SqlFilterFragment("$column = ?", listOf(filter.value))
        FilterOperator.NOT_EQUALS -> SqlFilterFragment("$column != ?", listOf(filter.value))
        FilterOperator.GREATER_THAN -> SqlFilterFragment("$column > ?", listOf(filter.value))
        FilterOperator.GREATER_THAN_OR_EQUAL -> SqlFilterFragment("$column >= ?", listOf(filter.value))
        FilterOperator.LESS_THAN -> SqlFilterFragment("$column < ?", listOf(filter.value))
        FilterOperator.LESS_THAN_OR_EQUAL -> SqlFilterFragment("$column <= ?", listOf(filter.value))
        FilterOperator.CONTAINS -> SqlFilterFragment(
            "$column LIKE ? ESCAPE '\\'",
            listOf("%${escapeLikeValue(filter.value)}%")
        )
        FilterOperator.NOT_CONTAINS -> SqlFilterFragment(
            "$column NOT LIKE ? ESCAPE '\\'",
            listOf("%${escapeLikeValue(filter.value)}%")
        )
        FilterOperator.IS_NULL -> SqlFilterFragment("$column IS NULL", emptyList())
        FilterOperator.IS_NOT_NULL -> SqlFilterFragment("$column IS NOT NULL", emptyList())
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

/**
 * Computes the start of the next local day for an epoch-millis day-start value.
 *
 * Uses [ZoneId.systemDefault] to keep DATE filter range translation aligned with UI canonicalization.
 */
@Suppress("NewApi")
private fun Long.nextLocalDayStartMillis(): Long? {
    val zoneId = ZoneId.systemDefault()
    return runCatching {
        val localDate = Instant.ofEpochMilli(this).atZone(zoneId).toLocalDate()
        localDate.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
    }.getOrNull()
}

@Suppress("NewApi")
private fun Long.localDayStartMillis(): Long? {
    val zoneId = ZoneId.systemDefault()
    return runCatching {
        Instant.ofEpochMilli(this)
            .atZone(zoneId)
            .toLocalDate()
            .atStartOfDay(zoneId)
            .toInstant()
            .toEpochMilli()
    }.getOrNull()
}
