package dev.seenu.prism.ui.creator.filter

import dev.seenu.prism.core.annotations.PrismColumnType
import dev.seenu.prism.core.model.ColumnSchema
import dev.seenu.prism.core.query.Filter
import dev.seenu.prism.core.query.FilterExpression
import dev.seenu.prism.core.query.FilterGroup
import dev.seenu.prism.core.query.FilterGroupOperator
import dev.seenu.prism.core.query.FilterOperator
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Draft-only actions applied to the in-progress [FilterExpression] tree edited by
 * `ChartCreatorViewModel` while a chart is being created.
 *
 * Paths address nodes of the draft tree using the `root`, `root/0`, `root/0/1` format
 * described in [FilterDraftPath]. [AddRule] and [AddGroup] treat [FilterDraftAction.AddRule.path]
 * / [FilterDraftAction.AddGroup.path] as the *parent* group to append into (creating the root
 * group when the draft is `null`); every other action addresses its target node directly.
 */
sealed interface FilterDraftAction {
    /** Appends a new, empty [Filter] rule as the last child of the group at [path]. */
    data class AddRule(val path: String) : FilterDraftAction

    /** Appends a new, empty `AND` [FilterGroup] as the last child of the group at [path]. */
    data class AddGroup(val path: String) : FilterDraftAction

    /** Replaces the rule addressed by [path] with [rule]. */
    data class UpdateRule(val path: String, val rule: Filter) : FilterDraftAction

    /** Changes the [FilterGroupOperator] of the group addressed by [path]. */
    data class UpdateGroupOperator(val path: String, val operator: FilterGroupOperator) : FilterDraftAction

    /** Removes the rule or group addressed by [path]. Removing `root` clears the whole draft. */
    data class RemoveNode(val path: String) : FilterDraftAction

    /** Resets the draft to `null` (no filtering). */
    data object Clear : FilterDraftAction
}

/**
 * Result of validating a filter draft tree before it can be used for preview/save.
 */
sealed interface FilterTreeValidationState {
    /** The draft is either `null` or a fully valid [FilterExpression] tree. */
    data object Valid : FilterTreeValidationState

    /** The draft contains one or more [errors] that must be resolved before preview/save. */
    data class Invalid(val errors: List<FilterTreeValidationError>) : FilterTreeValidationState
}

/**
 * A single validation problem found at [path] inside a filter draft tree.
 *
 * [path] is an ephemeral, zero-based address (e.g. `root/0/1`), regenerated on every
 * validation pass; it is only used to target inline errors in the UI and is never persisted.
 */
sealed interface FilterTreeValidationError {
    val path: String

    /** The group at [path] has no children. Empty groups cannot be saved/previewed. */
    data class EmptyGroup(override val path: String) : FilterTreeValidationError

    /** The rule at [path] has no column selected. */
    data class MissingColumn(override val path: String) : FilterTreeValidationError

    /** The rule at [path] requires a value but none was entered. */
    data class MissingValue(override val path: String) : FilterTreeValidationError

    /** The rule at [path] uses [operator], which is not valid for its column's type. */
    data class UnsupportedOperator(
        override val path: String,
        val operator: FilterOperator
    ) : FilterTreeValidationError

    /** The rule at [path] references [column], which no longer exists on the selected table. */
    data class StaleColumn(override val path: String, val column: String) : FilterTreeValidationError

    /** The rule at [path] has a value that cannot be canonicalized for its column type, for [reason]. */
    data class InvalidValue(override val path: String, val reason: String) : FilterTreeValidationError
}

/**
 * Validates a filter draft tree against the [columns] of the currently selected table.
 *
 * An unfiltered chart (`draft == null`) is always [FilterTreeValidationState.Valid]. Every
 * group in the tree must have at least one child, and every rule must reference a known
 * column with an operator allowed for that column's type, plus a canonicalizable value
 * unless the operator is a null-check ([FilterOperator.IS_NULL]/[FilterOperator.IS_NOT_NULL]).
 *
 * @param draft The root of the draft tree, or `null` for no filtering.
 * @param columns The columns of the currently selected table, used to resolve types and
 *   detect stale column references.
 * @return [FilterTreeValidationState.Valid] or [FilterTreeValidationState.Invalid] with every
 *   error found, addressed by path.
 */
internal fun validateFilterDraft(
    draft: FilterExpression?,
    columns: List<ColumnSchema>
): FilterTreeValidationState {
    if (draft == null) return FilterTreeValidationState.Valid

    val columnsByName = columns.associateBy { it.columnName }
    val errors = mutableListOf<FilterTreeValidationError>()

    fun visit(node: FilterExpression, path: String) {
        when (node) {
            is FilterGroup -> {
                if (node.children.isEmpty()) {
                    errors += FilterTreeValidationError.EmptyGroup(path)
                }
                node.children.forEachIndexed { index, child ->
                    visit(child, FilterDraftPath.child(path, index))
                }
            }
            is Filter -> errors += validateRule(node, path, columnsByName)
        }
    }

    visit(draft, FilterDraftPath.ROOT)

    return if (errors.isEmpty()) FilterTreeValidationState.Valid else FilterTreeValidationState.Invalid(errors)
}

private fun validateRule(
    rule: Filter,
    path: String,
    columnsByName: Map<String, ColumnSchema>
): List<FilterTreeValidationError> {
    if (rule.column.isBlank()) {
        return listOf(FilterTreeValidationError.MissingColumn(path))
    }

    val column = columnsByName[rule.column]
        ?: return listOf(FilterTreeValidationError.StaleColumn(path, rule.column))

    val allowedOperators = allowedOperatorsFor(column.type)
    if (rule.operator !in allowedOperators) {
        return listOf(FilterTreeValidationError.UnsupportedOperator(path, rule.operator))
    }

    if (rule.operator == FilterOperator.IS_NULL || rule.operator == FilterOperator.IS_NOT_NULL) {
        return emptyList()
    }

    if (rule.value.isBlank()) {
        return listOf(FilterTreeValidationError.MissingValue(path))
    }

    return if (canonicalRuleValueOrNull(column.type, rule.value) == null) {
        listOf(FilterTreeValidationError.InvalidValue(path, "Value is not a valid ${column.type.name.lowercase()}"))
    } else {
        emptyList()
    }
}

/**
 * Returns the [FilterOperator]s allowed for a column of [type].
 *
 * Falls back to the text-safe operator set (plus null checks) when [type] is `null` or
 * [PrismColumnType.AUTO], matching the creator's stale/unknown-type fallback behavior.
 */
internal fun allowedOperatorsFor(type: PrismColumnType?): Set<FilterOperator> = when (type) {
    PrismColumnType.NUMBER, PrismColumnType.DATE -> NUMERIC_OPERATORS
    PrismColumnType.BOOLEAN -> BOOLEAN_OPERATORS
    PrismColumnType.TEXT, PrismColumnType.AUTO, null -> TEXT_SAFE_OPERATORS
}

private val NUMERIC_OPERATORS = setOf(
    FilterOperator.EQUALS,
    FilterOperator.NOT_EQUALS,
    FilterOperator.GREATER_THAN,
    FilterOperator.GREATER_THAN_OR_EQUAL,
    FilterOperator.LESS_THAN,
    FilterOperator.LESS_THAN_OR_EQUAL,
    FilterOperator.IS_NULL,
    FilterOperator.IS_NOT_NULL
)

private val BOOLEAN_OPERATORS = setOf(
    FilterOperator.EQUALS,
    FilterOperator.NOT_EQUALS,
    FilterOperator.IS_NULL,
    FilterOperator.IS_NOT_NULL
)

private val TEXT_SAFE_OPERATORS = setOf(
    FilterOperator.EQUALS,
    FilterOperator.NOT_EQUALS,
    FilterOperator.CONTAINS,
    FilterOperator.NOT_CONTAINS,
    FilterOperator.IS_NULL,
    FilterOperator.IS_NOT_NULL
)

/**
 * Canonicalizes [rawValue] for a column of [type], returning `null` if it cannot be
 * represented in the canonical wire format for that type (see the chart-filters design spec
 * for the canonical value rules this implements).
 */
internal fun canonicalRuleValueOrNull(type: PrismColumnType?, rawValue: String): String? {
    val trimmed = rawValue.trim()
    if (trimmed.isEmpty()) return null

    return when (type) {
        PrismColumnType.NUMBER -> runCatching {
            BigDecimal(trimmed).stripTrailingZeros().toPlainString()
        }.getOrNull()
        PrismColumnType.DATE -> canonicalDateValueOrNull(trimmed)
        PrismColumnType.BOOLEAN -> when (trimmed.lowercase()) {
            "true", "1" -> "true"
            "false", "0" -> "false"
            else -> null
        }
        PrismColumnType.TEXT, PrismColumnType.AUTO, null -> trimmed
    }
}

/**
 * Parses [trimmed] as either an already-canonical epoch-millis string or a `yyyy-MM-dd`
 * local date (interpreted in the system default timezone), returning the canonical
 * UTC epoch-millis string, or `null` if neither format applies.
 */
private fun canonicalDateValueOrNull(trimmed: String): String? {
    trimmed.toLongOrNull()?.let { return it.toString() }
    runCatching {
        return LocalDate.parse(trimmed)
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
            .toString()
    }
    return runCatching { Instant.parse(trimmed).toEpochMilli().toString() }.getOrNull()
}

/**
 * Produces the canonical, value-normalized [FilterExpression] tree for a validated draft.
 *
 * Must only be called once [validateFilterDraft] has returned
 * [FilterTreeValidationState.Valid] for the same `draft`/[columns] pair. Rule values are
 * canonicalized per column type (see [canonicalRuleValueOrNull]), falling back to the raw
 * value if canonicalization unexpectedly fails so save/preview never throws.
 *
 * @param draft The root of the (validated) draft tree.
 * @param columns The columns of the currently selected table.
 * @return The canonical [FilterExpression] tree ready to attach to `ChartConfig.filterExpression`.
 */
internal fun canonicalizeFilterDraft(draft: FilterExpression, columns: List<ColumnSchema>): FilterExpression {
    val columnsByName = columns.associateBy { it.columnName }

    fun canonicalize(node: FilterExpression): FilterExpression = when (node) {
        is FilterGroup -> node.copy(children = node.children.map(::canonicalize))
        is Filter -> {
            val isNullCheck = node.operator == FilterOperator.IS_NULL || node.operator == FilterOperator.IS_NOT_NULL
            val canonicalValue = if (isNullCheck) {
                ""
            } else {
                val type = columnsByName[node.column]?.type
                canonicalRuleValueOrNull(type, node.value) ?: node.value
            }
            node.copy(value = canonicalValue)
        }
    }

    return canonicalize(draft)
}
