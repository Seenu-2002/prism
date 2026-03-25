package dev.seenu.prism.core.model

import kotlinx.serialization.Serializable

/**
 * The result of executing a chart query — ready to be rendered by a chart composable.
 *
 * [ChartData] is the universal data format consumed by all chart composables
 * in `:ui-charts`. It carries labeled data points and optional series information
 * for multi-series charts.
 *
 * @property label A human-readable label for the entire dataset (e.g., "Monthly Expenses").
 * @property dataPoints The list of [DataPoint] entries to render.
 * @property series For multi-series charts, a list of [DataSeries] entries.
 *   If empty, the chart renders [dataPoints] as a single series.
 */
@Serializable
data class ChartData(
    val label: String,
    val dataPoints: List<DataPoint> = emptyList(),
    val series: List<DataSeries> = emptyList()
)

/**
 * A single data point in a chart.
 *
 * @property label The label for this data point (X-axis value or category name).
 * @property value The numeric value for this data point (Y-axis value or measure).
 * @property metadata Optional key-value pairs for drilldown information.
 */
@Serializable
data class DataPoint(
    val label: String,
    val value: Double,
    val metadata: Map<String, String> = emptyMap()
)

/**
 * A named series of data points for multi-series charts.
 *
 * @property name The name of this series (used in legends).
 * @property dataPoints The list of [DataPoint] entries in this series.
 */
@Serializable
data class DataSeries(
    val name: String,
    val dataPoints: List<DataPoint>
)
