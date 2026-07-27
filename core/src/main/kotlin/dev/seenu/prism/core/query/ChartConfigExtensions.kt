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
 * derived from [canonicalFilterExpression]. This is a convenience for callers
 * that only need a flat filter list (e.g. legacy query builders) and do not
 * need to reason about AND/OR grouping.
 *
 * @receiver The [ChartConfig] to resolve filtering for.
 * @return The flattened list of [Filter] leaves, or an empty list if there is no filtering.
 */
fun ChartConfig.effectiveFilters(): List<Filter> =
    canonicalFilterExpression().flattenFilters()
