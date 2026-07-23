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
    val isXAxisNull: Boolean,
    val filters: List<Filter>
) {
    val summaryText: String
        get() = if (isXAxisNull) {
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
            val isNullSelection = selectedPoint.metadata.containsKey(
                DataPointMetadata.nullMarkerKey(chartConfig.xAxisColumn)
            )
            val selectedValue = if (isNullSelection) {
                ""
            } else {
                selectedPoint.metadata[chartConfig.xAxisColumn]
                    ?: selectedPoint.label
                    ?: ""
            }
            return fromXAxisValue(chartConfig, selectedValue, isNullSelection)
        }

        fun fromXAxisValue(
            chartConfig: ChartConfig,
            xAxisValue: String,
            isXAxisNull: Boolean = false
        ): DrilldownCriteria {
            val xAxisFilter = if (isXAxisNull) {
                Filter(
                    column = chartConfig.xAxisColumn,
                    operator = FilterOperator.IS_NULL,
                    value = ""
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
                isXAxisNull = isXAxisNull,
                filters = chartConfig.filters + xAxisFilter
            )
        }
    }
}
