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
     * The returned formatter attempts to apply Prism display value formatting to all
     * strings in chart contexts (axis labels, tooltips, scrub overlays), whether numeric
     * or not. It delegates to [Prism.resolveDisplayValue] which handles type-specific
     * formatting based on available context.
     *
     * For all values, it:
     * 1. Delegates directly to [Prism.resolveDisplayValue] using synthetic "value" column
     * 2. Allows resolver to determine if/how to format based on type hints
     * 3. Falls back to raw value if formatting fails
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
                // Route all chart display text through resolver path
                // For aggregate values in charts, treat as synthetic "value" column
                // and let Prism.resolveDisplayValue determine if/how to format
                Prism.resolveDisplayValue(
                    tableName = tableName,
                    columnName = "value",  // synthetic column hint for aggregates
                    rawValue = rawValue,
                    columnType = null  // Let Prism use type detection or defaults
                ) ?: rawValue  // Null result returns raw value unchanged
            } catch (e: Exception) {
                // Any exception during formatting returns the raw value unchanged
                rawValue
            }
        }
    }
}
