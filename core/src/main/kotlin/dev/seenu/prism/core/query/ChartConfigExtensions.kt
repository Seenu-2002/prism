package dev.seenu.prism.core.query

import dev.seenu.prism.core.model.ChartConfig

/**
 * Resolves the canonical [FilterGroup] root for this [ChartConfig], applying
 * the [resolveFilterExpression] compatibility rules to its legacy [ChartConfig.filters]
 * and modern [ChartConfig.filterExpression] fields.
 *
 * The canonical root is always either `null` (no filtering) or a [FilterGroup]
 * — see [FilterExpression] for the full precedence rules.
 *
 * @receiver The [ChartConfig] to resolve filtering for.
 * @return The canonical [FilterGroup] root, or `null` if there is no filtering.
 */
fun ChartConfig.canonicalFilterExpression(): FilterGroup? =
    resolveFilterExpression(filters, filterExpression)

/**
 * Returns the effective, flattened list of [Filter] leaves for this [ChartConfig],
 * derived from [canonicalFilterExpression]. This is a compatibility bridge for
 * callers that still understand only the legacy flat AND-of-rules shape.
 *
 * Only a root `AND` group made entirely of [Filter] leaves is mirrored. Any
 * nested groups or `OR` branches return an empty list so the newer canonical
 * tree remains the source of truth.
 *
 * @receiver The [ChartConfig] to resolve filtering for.
 * @return The legacy flat filter list, or an empty list if the tree is not a
 *   flat `AND` group of rules.
 */
fun ChartConfig.effectiveFilters(): List<Filter> =
    canonicalFilterExpression().legacyFiltersForCompatibility()

/**
 * Returns the legacy flat filter list for a canonical [FilterGroup].
 *
 * Only a root `AND` group whose children are all [Filter] leaves is mirrored.
 * This preserves backwards compatibility without silently rewriting nested
 * `AND`/`OR` trees into different semantics.
 *
 * @receiver The canonical [FilterGroup] root, or `null`.
 * @return The legacy flat list of [Filter] leaves, or an empty list when the
 *   canonical tree is not a flat `AND` group.
 */
fun FilterGroup?.legacyFiltersForCompatibility(): List<Filter> {
    if (this == null) return emptyList()
    if (operator != FilterGroupOperator.AND) return emptyList()

    val leaves = mutableListOf<Filter>()
    for (child in children) {
        when (child) {
            is Filter -> leaves.add(child)
            is FilterGroup -> return emptyList()
        }
    }
    return leaves
}
