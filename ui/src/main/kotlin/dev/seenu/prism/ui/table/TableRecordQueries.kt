package dev.seenu.prism.ui.table

import dev.seenu.prism.core.model.ChartConfig
import dev.seenu.prism.core.query.Filter
import dev.seenu.prism.core.query.RecordQuery
import dev.seenu.prism.core.query.SortOrder

internal fun ChartConfig.toTableRecordQuery(
    limit: Int,
    offset: Int = 0,
    filtersOverride: List<Filter> = filters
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
        offset = offset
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
