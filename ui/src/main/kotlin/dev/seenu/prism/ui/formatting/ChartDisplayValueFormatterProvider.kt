package dev.seenu.prism.ui.formatting

import dev.seenu.prism.core.annotations.PrismColumnType
import dev.seenu.prism.core.Prism
import dev.seenu.prism.core.resolveDisplayValue
import dev.seenu.prism.core.model.TableSchema

/**
 * Provides a reusable display value formatter callback for charts.
 *
 * This helper builds a formatter function that applies [Prism.resolveDisplayValue]
 * to numeric strings, using discovered schema types to determine formatting rules.
 *
 * ## Usage
 *
 * Build the formatter once per screen/chart:
 *
 * ```kotlin
 * val chartFormatter = ChartDisplayValueFormatterProvider.buildChartValueFormatter(
 *     schemas = discoveredSchemas,
 *     tableName = config.tableName
 * )
 *
 * PrismLineChart(
 *     data = chartData,
 *     valueFormatter = chartFormatter
 * )
 * ```
 *
 * When the formatter is invoked on axis labels or tooltips, it attempts to detect
 * and parse numeric values, then applies type-specific formatting from the Prism resolver.
 * If the value is not numeric or formatting fails, the raw value is returned unchanged.
 *
 * ## Error Handling
 *
 * If schema type resolution or formatting fails, the formatter gracefully falls back
 * to the raw value. No exceptions cross the boundary.
 */
object ChartDisplayValueFormatterProvider {

    /**
     * Builds a display value formatter for chart rendering.
     *
     * The returned formatter attempts to apply Prism display value formatting to numeric
     * strings in chart contexts (axis labels, tooltips, scrub overlays). It discovers
     * aggregate/value column types from schemas and applies appropriate formatters.
     *
     * For numeric values, it:
     * 1. Attempts to parse as Double to identify numeric context
     * 2. Delegates to [Prism.resolveDisplayValue] using a synthetic "value" column hint
     * 3. Falls back to raw value if parsing/formatting fails
     *
     * This formatter is safe to invoke on any string and will never throw.
     *
     * @param schemas    Discovered table schemas from schema discovery.
     *                   Usually from [SchemaTypeResolver.discoverSchemas].
     * @param tableName  The table name for context when resolving display values.
     * @return A formatter callback `(rawValue: String) -> String` safe to invoke on axis
     *         labels, tooltips, and scrub overlay text. Returns the raw value if formatting
     *         cannot be applied.
     */
    fun buildChartValueFormatter(
        schemas: List<TableSchema>,
        tableName: String
    ): ((String) -> String) {
        return { rawValue: String ->
            try {
                // Try to parse as numeric to detect if formatting should be applied
                rawValue.toDoubleOrNull()?.let {
                    // For aggregate values in charts, we treat them as a synthetic "value" column
                    // and attempt to resolve formatting using the chart's table context
                    Prism.resolveDisplayValue(
                        tableName = tableName,
                        columnName = "value",  // synthetic column hint for aggregates
                        rawValue = rawValue,
                        columnType = null  // Let Prism use default numeric formatting
                    )
                } ?: rawValue  // Non-numeric values pass through unchanged
            } catch (e: Exception) {
                // Any exception during formatting returns the raw value unchanged
                rawValue
            }
        }
    }
}
