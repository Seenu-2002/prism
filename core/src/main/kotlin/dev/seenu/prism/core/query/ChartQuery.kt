package dev.seenu.prism.core.query

import dev.seenu.prism.core.model.ChartConfig

/**
 * An intermediate representation of a chart query derived from [ChartConfig].
 *
 * [ChartQuery] is a pure-Kotlin query model that database backends translate
 * into their native query language (e.g., SQL for Room, RealmQuery for Realm).
 * This abstraction keeps the query logic in `:core` while allowing backends
 * to optimize execution.
 *
 * @property tableName The table to query from.
 * @property selectColumns The columns to include in the result set.
 * @property aggregation The [Aggregation] function to apply.
 * @property groupByColumns Columns to group by before aggregation.
 * @property filters The legacy flat list of [Filter] conditions (applied as WHERE clauses).
 *   Mirrors the canonical [filterExpression] only when it is a flat `AND` group of
 *   [Filter] leaves; otherwise it is empty. See [ChartConfigExtensions.legacyFiltersForCompatibility].
 * @property sortOrder The [SortOrder] for results.
 * @property limit Optional maximum number of results.
 * @property filterExpression The canonical [FilterGroup] filter tree resolved from
 *   the source [ChartConfig] (`null` or [FilterGroup] — see [FilterExpression]).
 */
data class ChartQuery(
    val tableName: String,
    val selectColumns: List<String>,
    val aggregation: Aggregation,
    val groupByColumns: List<String>,
    val filters: List<Filter>,
    val sortOrder: SortOrder,
    val limit: Int?,
    val filterExpression: FilterGroup?
) {
    companion object {
        /**
         * Builds a [ChartQuery] from a [ChartConfig].
         *
         * @param config The chart configuration to derive the query from.
         * @return A [ChartQuery] ready for execution by a database backend.
         */
        fun fromConfig(config: ChartConfig): ChartQuery {
            val selectColumns = buildList {
                add(config.xAxisColumn)
                add(config.yAxisColumn)
                config.groupByColumn?.let { add(it) }
            }

            val groupByColumns = buildList {
                if (config.aggregation != Aggregation.NONE) {
                    add(config.xAxisColumn)
                    config.groupByColumn?.let { add(it) }
                }
            }

            val canonicalFilterExpression = config.canonicalFilterExpression()

            return ChartQuery(
                tableName = config.tableName,
                selectColumns = selectColumns,
                aggregation = config.aggregation,
                groupByColumns = groupByColumns,
                filters = canonicalFilterExpression.legacyFiltersForCompatibility(),
                sortOrder = config.sortOrder,
                limit = config.limit,
                filterExpression = canonicalFilterExpression
            )
        }
    }
}
