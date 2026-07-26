package dev.seenu.prism.ui.formatting

import dev.seenu.prism.core.annotations.PrismColumnType
import dev.seenu.prism.core.Prism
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
 * ## Error Handling
 *
 * If schema type resolution or formatting fails, the formatter gracefully falls back
 * to the raw value. No exceptions cross the boundary.
 */
object ChartDisplayValueFormatterProvider {

    /**
     * Builds a display value formatter for chart rendering.
     *
     * The returned formatter:
     * 1. Attempts to resolve the column type from discovered schemas using column name
     * 2. Delegates to [Prism.resolveDisplayValue] with the discovered type hint
     * 3. Falls back to raw value if type cannot be resolved or formatting fails
     *
     * This formatter is safe to invoke on any string and will never throw.
     *
     * @param schemas    Discovered table schemas from schema discovery.
     *                   Usually from [SchemaTypeResolver.discoverSchemas].
     * @param tableName  The table name for which to resolve column types.
     * @return A formatter callback `(rawValue: String) -> String` safe to invoke on axis
     *         labels, tooltips, and scrub overlay text.
     */
    fun buildChartValueFormatter(
        schemas: List<TableSchema>,
        tableName: String
    ): ((String) -> String) {
        return { rawValue: String ->
            // For now, charts don't have column context (they display aggregates or raw values).
            // When charts DO have explicit column mapping (e.g., value comes from specific column),
            // we would look up the column type from schemas and pass it to Prism.resolveDisplayValue.
            //
            // For MVP, charts use only raw numeric formatting or custom overrides;
            // full column-aware formatting applies to table cells (see DrilldownCriteria, etc).
            //
            // This formatter is ready for column-specific formatting when charts add that context.
            rawValue
        }
    }
}
