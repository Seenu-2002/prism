package dev.seenu.prism.sample.app.data

import dev.seenu.prism.core.annotations.PrismColumnType
import dev.seenu.prism.core.formatting.DefaultUiValueFormatterRegistry
import dev.seenu.prism.core.formatting.UiValueFormatter
import dev.seenu.prism.core.formatting.UiValueFormatterRegistry
import java.text.NumberFormat

/**
 * Sample-app formatter registry that overrides column types that the SQLite schema
 * cannot express (e.g., epoch-millis date columns stored as INTEGER).
 *
 * At runtime [RoomSchemaProvider] discovers column types from `PRAGMA table_info`.
 * A `Long` field stored as `INTEGER` in SQLite is mapped to [PrismColumnType.NUMBER],
 * which would format epoch millis with commas ("1,609,459,200,000") instead of as a
 * human-readable date. This registry corrects that by registering explicit column-level
 * overrides that delegate to the built-in DATE formatter.
 *
 * The `expenses.amount` column is also overridden with a currency formatter so that
 * monetary values display consistently across Y-axis labels, tooltips, the selection
 * bottom sheet, and table cells.
 *
 * All other columns fall through to the [DefaultUiValueFormatterRegistry].
 */
object SampleAppFormatterRegistry : UiValueFormatterRegistry {

    private val default = DefaultUiValueFormatterRegistry()

    /**
     * DATE formatter sourced from the built-in registry.
     * Handles epoch millis, epoch seconds, and ISO-8601 strings.
     */
    private val dateFormatter: UiValueFormatter =
        requireNotNull(default.formatterForType(PrismColumnType.DATE)) {
            "DefaultUiValueFormatterRegistry must provide a DATE formatter"
        }

    /**
     * Currency formatter for monetary columns (e.g. [expenses.amount]).
     * Uses the device's default locale currency format.
     */
    private val currencyFormatter: UiValueFormatter = UiValueFormatter { context ->
        context.rawValue?.let { raw ->
            try {
                NumberFormat.getCurrencyInstance().format(raw.toDouble())
            } catch (e: Exception) {
                raw
            }
        }
    }

    /**
     * Columns that store epoch-millis dates as INTEGER in SQLite.
     * Expressed as (tableName to columnName) pairs.
     */
    private val dateColumnOverrides: Set<Pair<String, String>> = setOf(
        "expenses" to "date",
        "habits" to "date",
        "workout_sessions" to "date"
    )

    /**
     * Columns that should be displayed as currency values.
     */
    private val currencyColumnOverrides: Set<Pair<String, String>> = setOf(
        "expenses" to "amount"
    )

    /**
     * Returns a column-specific formatter when one is registered; delegates to default otherwise.
     */
    override fun formatterFor(tableName: String, columnName: String): UiValueFormatter? {
        if (tableName to columnName in dateColumnOverrides) return dateFormatter
        if (tableName to columnName in currencyColumnOverrides) return currencyFormatter
        return default.formatterFor(tableName, columnName)
    }

    /** Delegates to the default registry — no table-level overrides needed. */
    override fun formatterForTable(tableName: String): UiValueFormatter? =
        default.formatterForTable(tableName)

    /** Delegates to the default registry for all type-level lookups. */
    override fun formatterForType(type: PrismColumnType): UiValueFormatter? =
        default.formatterForType(type)
}
