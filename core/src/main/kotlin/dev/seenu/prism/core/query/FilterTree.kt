package dev.seenu.prism.core.query

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A node in a recursive filter tree used to express complex filter logic
 * (e.g. `(a AND b) OR c`) beyond what a flat list of [Filter]s can represent.
 *
 * [FilterExpression] is a sealed, polymorphic hierarchy with exactly two
 * node kinds:
 * - [Filter] — a leaf rule (`column operator value`), discriminated as `"rule"`.
 * - [FilterGroup] — an internal node combining child expressions with a
 *   [FilterGroupOperator], discriminated as `"group"`.
 *
 * The **canonical root** of a filter tree (as produced by
 * `ChartConfig.canonicalFilterExpression()` and similar helpers) is always
 * either `null` (no filtering) or a [FilterGroup] — a bare [Filter] is never
 * used as a tree root, even when only one condition is present. This keeps
 * the shape predictable for consumers (`:db-room`, `:ui`) that walk the tree.
 *
 * Use [FilterTreeJson] for stable, polymorphic JSON (de)serialization of
 * this hierarchy.
 */
@Serializable
sealed interface FilterExpression

/**
 * Logical operators used to combine the children of a [FilterGroup].
 */
@Serializable
enum class FilterGroupOperator {
    AND,
    OR
}

/**
 * An internal node of a [FilterExpression] tree that combines one or more
 * [children] using [operator].
 *
 * @property operator The [FilterGroupOperator] used to combine [children].
 * @property children The nested [FilterExpression] nodes (rules or groups).
 */
@Serializable
@SerialName("group")
data class FilterGroup(
    val operator: FilterGroupOperator,
    val children: List<FilterExpression>
) : FilterExpression

/**
 * Resolves the canonical [FilterExpression] tree for a config-like source
 * that carries both a legacy flat [filters] list and a modern nested
 * [filterExpression].
 *
 * Resolution rules (applied in order):
 * 1. If [filterExpression] is non-null, it takes precedence over [filters].
 *    A bare [Filter] root is wrapped in a single-child [FilterGroupOperator.AND]
 *    group so the canonical root is always `null` or a [FilterGroup].
 * 2. Otherwise, if [filters] is non-empty, it is normalized into an
 *    [FilterGroupOperator.AND] [FilterGroup] (the legacy semantics: every
 *    flat filter must match).
 * 3. Otherwise, there is no filtering and `null` is returned.
 *
 * @param filters The legacy flat filter list (may be empty).
 * @param filterExpression The modern nested filter tree, if any.
 * @return The canonical [FilterGroup] root, or `null` if there is no filtering.
 */
fun resolveFilterExpression(
    filters: List<Filter>,
    filterExpression: FilterExpression?
): FilterGroup? {
    return when {
        filterExpression != null -> when (filterExpression) {
            is FilterGroup -> filterExpression
            is Filter -> FilterGroup(FilterGroupOperator.AND, listOf(filterExpression))
        }
        filters.isNotEmpty() -> FilterGroup(FilterGroupOperator.AND, filters)
        else -> null
    }
}

/**
 * Flattens this [FilterGroup] tree into a legacy flat list of [Filter] leaves.
 *
 * This helper discards `AND`/`OR` semantics and is retained only for tests and
 * temporary compatibility during the filter-tree rollout. Prefer
 * [ChartConfigExtensions.legacyFiltersForCompatibility] for production callers
 * that need to preserve semantics.
 *
 * @receiver The canonical [FilterGroup] root, or `null`.
 * @return The flattened list of [Filter] leaves, or an empty list if the receiver is `null`.
 */
@Deprecated(
    message = "Use legacyFiltersForCompatibility() to avoid discarding AND/OR semantics.",
    replaceWith = ReplaceWith("legacyFiltersForCompatibility()")
)
fun FilterGroup?.flattenFilters(): List<Filter> {
    if (this == null) return emptyList()
    val result = mutableListOf<Filter>()
    fun visit(expression: FilterExpression) {
        when (expression) {
            is Filter -> result.add(expression)
            is FilterGroup -> expression.children.forEach(::visit)
        }
    }
    visit(this)
    return result
}
