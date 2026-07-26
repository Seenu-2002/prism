package dev.seenu.prism.sample.app.data

import dev.seenu.prism.core.annotations.PrismColumnType
import dev.seenu.prism.core.formatting.DefaultUiValueFormatterRegistry
import dev.seenu.prism.core.formatting.UiValueFormatter
import dev.seenu.prism.core.formatting.UiValueFormatterRegistry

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
     * Columns that store epoch-millis dates as INTEGER in SQLite.
     * Expressed as (tableName to columnName) pairs.
     */
    private val dateColumnOverrides: Set<Pair<String, String>> = setOf(
        "expenses" to "date",
        "habits" to "date",
        "workout_sessions" to "date"
    )

    /**
     * Returns a DATE formatter for known date columns; delegates to default for all others.
     */
    override fun formatterFor(tableName: String, columnName: String): UiValueFormatter? {
        if (tableName to columnName in dateColumnOverrides) return dateFormatter
        return default.formatterFor(tableName, columnName)
    }

    /** Delegates to the default registry — no table-level overrides needed. */
    override fun formatterForTable(tableName: String): UiValueFormatter? =
        default.formatterForTable(tableName)

    /** Delegates to the default registry for all type-level lookups. */
    override fun formatterForType(type: PrismColumnType): UiValueFormatter? =
        default.formatterForType(type)
}
