package dev.seenu.prism.core.model

import kotlinx.serialization.Serializable

/**
 * A single page of raw records for table-chart rendering and drilldown.
 *
 * @property columns Ordered list of column names present in each row.
 * @property rows The current page of row values keyed by column name.
 * @property limit Page size used for this query.
 * @property offset Zero-based row offset used for this query.
 * @property hasMore Whether additional rows are available after this page.
 */
@Serializable
data class RecordTablePage(
    val columns: List<String>,
    val rows: List<Map<String, String?>>,
    val limit: Int,
    val offset: Int,
    val hasMore: Boolean
)
