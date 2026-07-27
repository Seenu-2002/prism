package dev.seenu.prism.core.model

import dev.seenu.prism.core.query.Aggregation
import dev.seenu.prism.core.query.Filter
import dev.seenu.prism.core.query.FilterExpression
import dev.seenu.prism.core.query.SortOrder
import kotlinx.serialization.Serializable

/**
 * Persisted configuration for a single chart on the dashboard.
 *
 * [ChartConfig] is the central domain model that connects user intent
 * (what chart to display) with the data layer (which table/columns to query)
 * and the UI layer (which chart type and options to render).
 *
 * This class is fully serializable to support persistence in the chart config
 * store and future LLM-driven chart generation.
 *
 * @property id Unique identifier for this chart configuration (UUID string).
 * @property title Human-readable title displayed above the chart.
 * @property chartType The [ChartType] to render.
 * @property tableName The source table to query data from.
 * @property xAxisColumn The column used for the X-axis or label dimension.
 * @property yAxisColumn The column used for the Y-axis or measure.
 * @property aggregation The [Aggregation] to apply to [yAxisColumn].
 * @property filters Legacy flat list of [Filter] conditions to apply before aggregation.
 *   Kept for source compatibility; when [filterExpression] is also set, [filterExpression]
 *   takes precedence. Use `canonicalFilterExpression()` (see `ChartConfigExtensions.kt`)
 *   to resolve the effective filter tree rather than reading this property directly.
 * @property groupByColumn Optional column to group data by (for stacked/grouped charts).
 * @property sortOrder The [SortOrder] for the resulting data.
 * @property limit Optional maximum number of data points to display.
 * @property filterExpression Optional nested [FilterExpression] tree supporting
 *   arbitrary AND/OR combinations of conditions. When present, it is the source
 *   of truth for filtering and takes precedence over [filters]. When absent,
 *   [filters] (if non-empty) is normalized into an `AND` tree — see
 *   `canonicalFilterExpression()` in `ChartConfigExtensions.kt`.
 */
@Serializable
data class ChartConfig(
    val id: String,
    val title: String,
    val chartType: ChartType,
    val tableName: String,
    val xAxisColumn: String,
    val yAxisColumn: String,
    val aggregation: Aggregation = Aggregation.NONE,
    val filters: List<Filter> = emptyList(),
    val groupByColumn: String? = null,
    val sortOrder: SortOrder = SortOrder.NONE,
    val limit: Int? = null,
    val filterExpression: FilterExpression? = null
)
