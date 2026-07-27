package dev.seenu.prism.ui.formatting

import dev.seenu.prism.core.annotations.PrismColumnType
import dev.seenu.prism.core.Prism
import dev.seenu.prism.core.resolveDisplayValue
import dev.seenu.prism.core.model.TableSchema
import dev.seenu.prism.ui.formatting.SchemaTypeResolver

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
     * When [yAxisColumn] is provided, the formatter resolves column-specific and
     * type-specific formatting using the real column name (enabling currency, number,
     * and other schema-driven formats to propagate to Y-axis labels, tooltips, and
     * the selection bottom sheet).  When omitted, falls back to a synthetic `"value"`
     * column which only applies table-level and type-level overrides.
     *
     * Resolution order (mirrors [Prism.resolveDisplayValue]):
     * 1. Column override — `formatterFor(tableName, yAxisColumn)` (e.g. currency)
     * 2. Table override — `formatterForTable(tableName)`
     * 3. Schema-type default — `formatterForType(columnType)` derived from [schemas]
     * 4. Raw value fallback
     *
     * This formatter is safe to invoke on any string and will never throw.
     *
     * @param schemas     Discovered table schemas from schema discovery.
     * @param tableName   The table name for context when resolving display values.
     * @param yAxisColumn The real y-axis column name from [ChartConfig.yAxisColumn].
     *                    Pass `null` only when no config is available (e.g. preview).
     * @return A formatter callback `(rawValue: String) -> String`.
     */
    fun buildChartValueFormatter(
        schemas: List<TableSchema>,
        tableName: String,
        yAxisColumn: String? = null
    ): ((String) -> String) {
        val effectiveColumnName = yAxisColumn ?: "value"
        val columnType: PrismColumnType? = yAxisColumn?.let {
            SchemaTypeResolver.resolveColumnType(schemas, tableName, it)
        }
        return { rawValue: String ->
            try {
                Prism.resolveDisplayValue(
                    tableName = tableName,
                    columnName = effectiveColumnName,
                    rawValue = rawValue,
                    columnType = columnType
                ) ?: rawValue
            } catch (e: Exception) {
                rawValue
            }
        }
    }
}
