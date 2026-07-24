package dev.seenu.prism.core.query

import kotlinx.serialization.Serializable

/**
 * Query definition for retrieving raw records in a paged tabular form.
 *
 * @property tableName Source table to query.
 * @property selectedColumns Optional explicit columns to return. Empty means all columns.
 * @property filters WHERE conditions applied before paging.
 * @property sortByColumn Optional column name used for ordering.
 * @property sortAscending Whether sort order is ascending when [sortByColumn] is set.
 * @property limit Maximum number of rows to return in one page.
 * @property offset Zero-based row offset for pagination.
 */
@Serializable
data class RecordQuery(
    val tableName: String,
    val selectedColumns: List<String> = emptyList(),
    val filters: List<Filter> = emptyList(),
    val sortByColumn: String? = null,
    val sortAscending: Boolean = true,
    val limit: Int = 100,
    val offset: Int = 0
)
