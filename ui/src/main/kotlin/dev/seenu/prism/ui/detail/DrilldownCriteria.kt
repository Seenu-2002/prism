package dev.seenu.prism.ui.detail

import dev.seenu.prism.core.model.ChartConfig
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.core.model.DataPointMetadata
import dev.seenu.prism.core.query.Filter
import dev.seenu.prism.core.query.FilterOperator
import dev.seenu.prism.core.query.RecordQuery
import dev.seenu.prism.ui.table.toTableRecordQuery

internal data class DrilldownCriteria(
    val xAxisColumn: String,
    val xAxisValue: String,
    val filters: List<Filter>
) {
    val summaryText: String
        get() = if (xAxisValue == DataPointMetadata.SQL_NULL_SENTINEL) {
            "$xAxisColumn is null"
        } else if (xAxisValue.isEmpty()) {
            "$xAxisColumn = \"\""
        } else {
            "$xAxisColumn = $xAxisValue"
        }

    fun toRecordQuery(chartConfig: ChartConfig, limit: Int, offset: Int): RecordQuery {
        return chartConfig.toTableRecordQuery(
            limit = limit,
            offset = offset,
            filtersOverride = filters
        )
    }

    companion object {
        fun fromSelection(chartConfig: ChartConfig, selectedPoint: DataPoint): DrilldownCriteria {
            val selectedValue = selectedPoint.metadata[chartConfig.xAxisColumn]
                ?: selectedPoint.label
                ?: ""
            return fromXAxisValue(chartConfig, selectedValue)
        }

        fun fromXAxisValue(chartConfig: ChartConfig, xAxisValue: String): DrilldownCriteria {
            val xAxisFilter = if (xAxisValue == DataPointMetadata.SQL_NULL_SENTINEL) {
                Filter(
                    column = chartConfig.xAxisColumn,
                    operator = FilterOperator.IS_NULL,
                    value = DataPointMetadata.SQL_NULL_SENTINEL
                )
            } else {
                Filter(
                    column = chartConfig.xAxisColumn,
                    operator = FilterOperator.EQUALS,
                    value = xAxisValue
                )
            }
            return DrilldownCriteria(
                xAxisColumn = chartConfig.xAxisColumn,
                xAxisValue = xAxisValue,
                filters = chartConfig.filters + xAxisFilter
            )
        }
    }
}
