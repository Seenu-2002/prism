# Axis Label Mapper — Design Spec

**Date:** 2026-07-24  
**Branch:** `feat/axis-label-mapper` (to be created)  
**Status:** Approved

---

## Problem

Raw database column names (e.g. `transaction_date`, `total_amount`) are currently surfaced directly in the UI — as table chart column headers, in the chart creator's column pickers, and in the drilldown CTA summary text. These names are not user-friendly and must be replaced with human-readable labels (e.g. "Transaction Date", "Total Amount").

---

## Goals

- Map column names → human-readable display labels across all surfaces.
- Zero Android imports in `:core`; `:ui-charts` stays Material3-free.
- Default out-of-the-box behaviour (title-case) with no host-app setup required.
- Full host-app override via a single interface.
- Disabling (raw names) is a first-class option.

## Non-Goals

- Mapping `DataPoint.label` values (these are raw DB data values, not column names).
- Localisation/i18n infrastructure — the host app resolves its own string resources.

---

## Architecture

### `:core` — New types

#### `ColumnLabelProvider` (interface)

```kotlin
package dev.seenu.prism.core.labels

/**
 * Resolves a human-readable display label for a database column name.
 *
 * Register an implementation via [dev.seenu.prism.core.Prism.columnLabelProvider].
 * The default implementation is [TitleCaseColumnLabelProvider].
 * Set to `null` to display raw column names.
 *
 * @see TitleCaseColumnLabelProvider
 */
interface ColumnLabelProvider {
    /**
     * Returns a display label for [column] in [tableName].
     *
     * @param tableName The source DB table name.
     * @param column    The raw column name to resolve.
     * @return The display label string.
     */
    fun resolve(tableName: String, column: String): String
}
```

#### `TitleCaseColumnLabelProvider` (default implementation)

```kotlin
package dev.seenu.prism.core.labels

/**
 * Default [ColumnLabelProvider] that converts snake_case column names to Title Case.
 *
 * Examples:
 * - `transaction_date` → `Transaction Date`
 * - `total_amount`     → `Total Amount`
 * - `_private`         → `Private` (leading underscores stripped)
 * - `col__name`        → `Col Name` (consecutive underscores collapsed)
 * - `id`               → `Id`
 */
class TitleCaseColumnLabelProvider : ColumnLabelProvider {
    override fun resolve(tableName: String, column: String): String =
        column.split("_")
              .filter { it.isNotEmpty() }
              .joinToString(" ") { it.replaceFirstChar(Char::uppercase) }
              .ifEmpty { column }  // fallback for all-underscore edge case
}
```

#### `Prism` singleton — new property

```kotlin
// in dev.seenu.prism.core.Prism
/**
 * Resolves display labels for raw column names.
 * Defaults to [TitleCaseColumnLabelProvider].
 * Set to `null` to display raw column names unchanged.
 *
 * Marked @Volatile as it may be written from the main thread and
 * read from Compose rendering or ViewModel coroutine threads.
 */
@Volatile
var columnLabelProvider: ColumnLabelProvider? = TitleCaseColumnLabelProvider()
```

`Prism.reset()` also resets `columnLabelProvider` to a fresh `TitleCaseColumnLabelProvider()`.

A convenience extension is added to `:core` that centralises exception handling so all callers are protected:

```kotlin
fun Prism.resolveColumnLabel(tableName: String, column: String): String =
    try {
        columnLabelProvider?.resolve(tableName, column) ?: column
    } catch (e: Exception) {
        logger.warn("ColumnLabelProvider", "resolve($tableName, $column) threw: ${e.message}")
        column  // safe fallback to raw column name
    }
```

---

### Host-app registration

```kotlin
// Minimal — use default TitleCase (no setup needed)
Prism.init(db)

// Custom mapping
Prism.init(db)
Prism.columnLabelProvider = object : ColumnLabelProvider {
    override fun resolve(tableName: String, column: String): String =
        when ("$tableName.$column") {
            "transactions.transaction_date" -> context.getString(R.string.col_date)
            "transactions.total_amount"     -> context.getString(R.string.col_amount)
            else -> column.replace("_", " ")
                          .split(" ")
                          .joinToString(" ") { it.replaceFirstChar(Char::uppercase) }
        }
}

// Disable — show raw column names
Prism.columnLabelProvider = null
```

---

## Integration Surfaces

### 1. Table chart column headers (`:ui-charts` + `:ui`)

`PrismTableChart` receives a `columnLabel: (column: String) -> String` parameter (default: `{ it }` — identity). Callers in `:ui` bind `Prism.resolveColumnLabel(tableName, col)`.

```kotlin
// PrismTableChart signature addition
fun PrismTableChart(
    page: RecordTablePage,
    // ...existing params...
    columnLabel: (column: String) -> String = { it },
)
```

Column header text uses `columnLabel(column)` instead of the raw column name.

The calling screen passes:
```kotlin
PrismTableChart(
    page = page,
    columnLabel = { col -> Prism.resolveColumnLabel(config.tableName, col) }
)
```

### 2. Creator screen — column pickers (`:ui`)

`PrismChartCreatorScreen` already shows column names in X/Y axis dropdowns. These are mapped via `Prism.resolveColumnLabel(tableName, col)` when rendering picker items. The underlying `ChartConfig` still stores raw column names (single source of truth — the label is purely presentational).

### 3. Drilldown CTA summary text (`:ui`)

`DrilldownCriteria.summaryText` currently renders `"transaction_date = 2024-01"`. A new `resolvedLabel` field is passed at construction time:

```kotlin
data class DrilldownCriteria(
    val xAxisColumn: String,
    val xAxisColumnLabel: String,   // ← new: resolved display label
    val xAxisValue: String,
    val isXAxisNull: Boolean,
    val filters: List<Filter>
) {
    val summaryText: String get() = when {
        isXAxisNull     -> "$xAxisColumnLabel is null"
        xAxisValue.isEmpty() -> "$xAxisColumnLabel = \"\""
        else            -> "$xAxisColumnLabel = $xAxisValue"
    }
}
```

`DrilldownCriteria.fromSelection()`, `fromXAxisValue()`, and `fromRow()` all accept `chartConfig: ChartConfig` (already present) and derive `tableName` from `chartConfig.tableName` — no new parameter needed.

### 4. Chart axis title — line/bar charts (`:ui-charts`)

Currently line and bar charts do not render a named axis title (only tick labels from data point values). **This surface is out of scope for this feature** — adding axis titles is a separate chart enhancement. Column names are not currently shown on the canvas.

---

## Data Flow

```
Host App
  └─ Prism.columnLabelProvider = MyProvider

:ui screens / ViewModels
  └─ Prism.resolveColumnLabel(tableName, column) → String
        └─ Flows into:
             ├─ PrismTableChart(columnLabel = ...)
             ├─ Creator column pickers
             └─ DrilldownCriteria.xAxisColumnLabel
```

---

## Error Handling

- `ColumnLabelProvider.resolve()` must never throw. If it does, the UI layer catches the exception and falls back to the raw column name.
- `null` provider → raw column name shown (explicit opt-out is safe).

---

## Testing

| Module | Test type | What to test |
|---|---|---|
| `:core` | Unit (JUnit5) | `TitleCaseColumnLabelProvider` — snake_case, single word, empty string, leading underscore (`_private`), double underscore (`col__name`), all-underscores |
| `:core` | Unit (JUnit5) | `Prism.resolveColumnLabel` — with provider, with null provider, provider throws → raw name returned, state after `reset()` |
| `:ui-charts` | Compose UI test | `PrismTableChart` — headers show mapped labels when `columnLabel` lambda supplied |
| `:ui` | Unit (JUnit5 + MockK) | `DrilldownCriteria.summaryText` — reflects resolved label |
| `:ui` | Unit | Creator screen column picker — displays mapped label |

---

## Implementation Chunks

1. **Chunk 1 — Core contracts**
   - Add `ColumnLabelProvider` interface and `TitleCaseColumnLabelProvider`
   - Add `columnLabelProvider` property to `Prism`
   - Add `resolveColumnLabel` extension
   - Unit tests

2. **Chunk 2 — Table chart integration**
   - Add `columnLabel` param to `PrismTableChart`
   - Wire in `PrismDrilldownRecordsScreen`, `PrismChartDetailScreen`, `DashboardViewModel`
   - Update `PrismTableChartRenderingTest`

3. **Chunk 3 — Drilldown summary + creator**
   - Add `xAxisColumnLabel` to `DrilldownCriteria`, update all factory methods
   - Map column names in creator column pickers
   - Tests

---

## Files Affected

| File | Change |
|---|---|
| `core/.../labels/ColumnLabelProvider.kt` | NEW |
| `core/.../labels/TitleCaseColumnLabelProvider.kt` | NEW |
| `core/.../Prism.kt` | Add `columnLabelProvider`, `resolveColumnLabel` extension |
| `core/…/TitleCaseColumnLabelProviderTest.kt` | NEW |
| `ui-charts/.../table/PrismTableChart.kt` | Add `columnLabel` param |
| `ui-charts/.../table/PrismTableChartRenderingTest.kt` | Update tests |
| `ui/.../detail/DrilldownCriteria.kt` | Add `xAxisColumnLabel`, update factory methods |
| `ui/.../detail/PrismChartDetailScreen.kt` | Pass `columnLabel` lambda to `PrismTableChart` |
| `ui/.../detail/PrismDrilldownRecordsScreen.kt` | Pass `columnLabel` lambda to `PrismTableChart` |
| `ui/.../dashboard/PrismDashboardScreen.kt` | Pass `columnLabel` lambda to `PrismTableChart` |
| `ui/.../creator/PrismChartCreatorScreen.kt` | Map column names in pickers |
| `ui/.../DrilldownCriteriaTest.kt` | Update tests |
