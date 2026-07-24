package dev.seenu.prism.ui.detail

import dev.seenu.prism.core.Prism
import dev.seenu.prism.core.model.ChartConfig
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.core.model.DataPointMetadata
import dev.seenu.prism.core.query.Filter
import dev.seenu.prism.core.query.FilterOperator
import dev.seenu.prism.core.query.RecordQuery
import dev.seenu.prism.core.resolveColumnLabel
import dev.seenu.prism.ui.table.toTableRecordQuery

internal data class DrilldownCriteria(
    val xAxisColumn: String,
    val xAxisValue: String,
    val isXAxisNull: Boolean,
    val xAxisColumnLabel: String,
    val filters: List<Filter>
) {
    val summaryText: String
        get() = if (isXAxisNull) {
            "$xAxisColumnLabel is null"
        } else if (xAxisValue.isEmpty()) {
            "$xAxisColumnLabel = \"\""
        } else {
            "$xAxisColumnLabel = $xAxisValue"
        }

    fun toRecordQuery(chartConfig: ChartConfig, limit: Int, offset: Int): RecordQuery {
        return chartConfig.toTableRecordQuery(
            limit = limit,
            offset = offset,
            filtersOverride = filters
        )
    }

    companion object {
        /**
         * Create criteria from a chart data point selection (e.g., clicking a line/bar/pie point).
         * Resolves the x-axis column label using [columnLabel] function.
         *
         * @param chartConfig The chart configuration context
         * @param selectedPoint The selected data point from the chart
         * @param columnLabel Function to resolve column names to display labels (defaults to Prism.resolveColumnLabel)
         */
        fun fromSelection(
            chartConfig: ChartConfig,
            selectedPoint: DataPoint,
            columnLabel: (String) -> String = { Prism.resolveColumnLabel(chartConfig.tableName, it) }
        ): DrilldownCriteria {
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
            return fromXAxisValue(chartConfig, selectedValue, isNullSelection, columnLabel)
        }

        /**
         * Builds drilldown criteria from a raw table row by reading the x-axis column value.
         * Resolves the x-axis column label using [columnLabel] function.
         *
         * @param chartConfig The chart config whose [ChartConfig.xAxisColumn] identifies the filter column.
         * @param row         A row from [RecordTablePage.rows].
         * @param columnLabel Function to resolve column names to display labels (defaults to Prism.resolveColumnLabel)
         */
        fun fromRow(
            chartConfig: ChartConfig,
            row: Map<String, String?>,
            columnLabel: (String) -> String = { Prism.resolveColumnLabel(chartConfig.tableName, it) }
        ): DrilldownCriteria {
            val xAxisValue = row[chartConfig.xAxisColumn]
            val isNull = xAxisValue == null
            return fromXAxisValue(chartConfig, xAxisValue ?: "", isNull, columnLabel)
        }

        /**
         * Create criteria from an x-axis value (for line/bar chart category or manual construction).
         * Resolves the x-axis column label using [columnLabel] function.
         *
         * @param chartConfig The chart configuration context
         * @param xAxisValue The x-axis value (raw data value)
         * @param isXAxisNull Whether the x-axis value represents SQL NULL
         * @param columnLabel Function to resolve column names to display labels (defaults to Prism.resolveColumnLabel)
         */
        fun fromXAxisValue(
            chartConfig: ChartConfig,
            xAxisValue: String,
            isXAxisNull: Boolean = false,
            columnLabel: (String) -> String = { Prism.resolveColumnLabel(chartConfig.tableName, it) }
        ): DrilldownCriteria {
            val resolvedLabel = columnLabel(chartConfig.xAxisColumn)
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
                xAxisColumnLabel = resolvedLabel,
                filters = chartConfig.filters + xAxisFilter
            )
        }
    }
}
