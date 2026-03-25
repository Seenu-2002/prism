package dev.seenu.prism.core.query

import kotlinx.serialization.Serializable

/**
 * Supported aggregation functions for chart queries.
 *
 * Aggregations are applied to the Y-axis column of a [ChartConfig]
 * to reduce multiple rows into a single data point per group.
 */
@Serializable
enum class Aggregation {
    /** No aggregation — use raw values. */
    NONE,
    /** Count the number of rows in each group. */
    COUNT,
    /** Sum the values in each group. */
    SUM,
    /** Calculate the average value in each group. */
    AVG,
    /** Find the minimum value in each group. */
    MIN,
    /** Find the maximum value in each group. */
    MAX
}
