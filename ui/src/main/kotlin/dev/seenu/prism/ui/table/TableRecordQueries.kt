package dev.seenu.prism.ui.table

import dev.seenu.prism.core.model.ChartConfig
import dev.seenu.prism.core.query.Filter
import dev.seenu.prism.core.query.FilterExpression
import dev.seenu.prism.core.query.RecordQuery
import dev.seenu.prism.core.query.SortOrder
import dev.seenu.prism.core.query.canonicalFilterExpression
import dev.seenu.prism.core.query.effectiveFilters

/**
 * Builds a [RecordQuery] for the raw-record table view of a [ChartConfig].
 *
 * [filtersOverride] and [filterExpressionOverride] both default to this config's own
 * canonical filtering (see [ChartConfig.canonicalFilterExpression] and
 * [ChartConfig.effectiveFilters]); callers such as [dev.seenu.prism.ui.detail.DrilldownCriteria]
 * override both together to compose the saved chart filters with a drilldown selection filter.
 *
 * @param limit Maximum number of rows to return in one page.
 * @param offset Zero-based row offset for pagination.
 * @param filtersOverride Legacy flat filters to apply; defaults to this config's mirrored
 *   flat filters.
 * @param filterExpressionOverride The canonical filter tree to apply; defaults to this
 *   config's own canonical tree. Takes precedence over [filtersOverride] once `:db-room`
 *   translates it (see the chart-filters design spec).
 */
internal fun ChartConfig.toTableRecordQuery(
    limit: Int,
    offset: Int = 0,
    filtersOverride: List<Filter> = effectiveFilters(),
    filterExpressionOverride: FilterExpression? = canonicalFilterExpression()
): RecordQuery {
    val sortByColumn = when (sortOrder) {
        SortOrder.NONE -> null
        SortOrder.ASCENDING, SortOrder.DESCENDING -> xAxisColumn
        SortOrder.VALUE_ASCENDING, SortOrder.VALUE_DESCENDING -> yAxisColumn
    }
    val sortAscending = sortOrder != SortOrder.DESCENDING && sortOrder != SortOrder.VALUE_DESCENDING

    return RecordQuery(
        tableName = tableName,
        selectedColumns = emptyList(),
        filters = filtersOverride,
        sortByColumn = sortByColumn,
        sortAscending = sortAscending,
        limit = limit,
        offset = offset,
        filterExpression = filterExpressionOverride
    )
}

internal fun previewTableRecordQuery(
    tableName: String,
    limit: Int,
    offset: Int = 0
): RecordQuery = RecordQuery(
    tableName = tableName,
    selectedColumns = emptyList(),
    limit = limit,
    offset = offset
)
