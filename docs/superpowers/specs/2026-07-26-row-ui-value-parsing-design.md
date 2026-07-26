# Row Raw-Value → UI Display-Value Parsing Design

## Goal

Introduce a single Prism formatting layer that maps raw database values into UI display strings across all display surfaces (table cells, chart axis labels/tooltips, creator preview, and drilldown summaries), with:

1. schema-type defaults,
2. configurable date/time behavior (device-locale by default),
3. optional app overrides,
4. safe fallback to raw value on parsing/formatting failure.

---

## Scope

### In scope

- Add a core-level display formatting contract and registry.
- Add a Prism-level resolver API used uniformly by UI surfaces.
- Apply formatting to:
  - table record values,
  - chart x-axis labels and interactive tooltip text where value text is shown,
  - creator preview display values,
  - drilldown summary text.
- Provide precedence rules for override/default fallback.
- Ensure errors never cross module boundaries and formatting failures degrade to raw values.

### Out of scope

- Changing query semantics or persistence shape in `:db-room`.
- Locale management policy beyond formatting config (host app owns locale/timezone decisions).
- New chart types or non-formatting UI redesign.

---

## Architecture

### Layer placement

- **`:core`** owns the formatting contract, registry, config model, and public resolver entry point.
- **`:db-room`** remains source-of-truth for raw values and schema metadata; no UI formatting logic moves there.
- **`:ui` + `:ui-charts`** become consumers of a single resolver API rather than adding independent formatting logic.

This preserves contract-first layering and backend portability.

### New core concepts

1. **Display value context**
   - table name
   - column name
   - raw value (`String?`)
   - optional schema type hint (`PrismColumnType?`)

2. **Formatter contract**
   - interface resolving one display value from context.
   - preserves `null` as `null` (placeholder text is owned by UI surface).
   - must be exception-safe from caller perspective (callers protect with fallback).

3. **Formatter registry/config**
   - optional per-column override: `(table, column) -> formatter`
   - optional per-table override: `(table) -> formatter`
   - default per-schema-type formatter set (DATE/NUMBER/BOOLEAN/TEXT)
   - global fallback behavior.

4. **Prism resolver**
   - single helper invoked by UI modules.
   - applies precedence and fallback policy.

---

## Formatting Behavior

## Precedence

1. Column override `(table, column)`
2. Table override `(table)`
3. Schema-type default formatter
4. Raw value fallback

### Unknown / missing schema type behavior

- If schema type is `null`, unknown, or absent for a value, resolver skips type-default formatting and uses:
  - column/table override if present,
  - otherwise raw fallback.

## Date behavior

- Default date output: **device-locale date/time**.
- Date formatting must be configurable (style/timezone/formatter strategy), but default remains locale-friendly.
- Accepted DATE raw formats for built-in parser (in order):
  1. epoch milliseconds (integer string),
  2. epoch seconds (integer string, converted to millis),
  3. ISO-8601 strings:
     - `OffsetDateTime` / `Instant`: use encoded offset/UTC instant, then display in configured `zoneId`.
     - `LocalDateTime`: interpret in configured `zoneId`.
     - `LocalDate`: interpret as start-of-day in configured `zoneId`.
- If no date parser matches, return raw value unchanged.

## Failure behavior

- If parsing or formatting fails for any reason, display the original raw value unchanged.
- No exceptions are thrown across module boundaries due to formatting.

### Null behavior

- Resolver returns `null` when raw value is `null`.
- UI surface decides placeholder text (`—`, empty, etc.) exactly as it does today.
- Non-null values that fail formatting return original non-null raw text.

### Primitive parse contract

- NUMBER:
  - accepts standard decimal/scientific strings parseable by `toDoubleOrNull()`.
  - `NaN`/`Infinity` values are treated as parse-failure and fall back to raw value.
- BOOLEAN:
  - accepted truthy tokens: `true`, `1`, `yes`, `y` (case-insensitive).
  - accepted falsy tokens: `false`, `0`, `no`, `n` (case-insensitive).
  - unknown tokens fall back to raw value.
- TEXT:
  - identity mapping.
- Empty/blank strings:
  - preserved as-is unless a custom override handles them differently.

---

## Data Flow

1. `:db-room` returns raw record values and schema metadata as it does today.
2. UI surface determines rendering field (table cell / axis label / tooltip / drilldown summary).
3. UI calls `Prism.resolveDisplayValue(...)`.
4. Resolver applies precedence and returns a display string.
5. UI renders resolved string.

This ensures one policy, many consumers.

---

## API Design (Conceptual)

## Prism-level configuration

- Add a Prism property for formatting registry/config, similar lifecycle semantics to existing configurable providers.
- Concrete shape:
  - `Prism.uiValueFormatterRegistry: UiValueFormatterRegistry`
  - default is a built-in registry with schema-type defaults enabled.
  - app may replace this registry or wrap it with override behavior.
- Add formatting config value object owned by `:core`:
  - `UiValueFormattingConfig`
  - defaulted from `Locale.getDefault()` and `ZoneId.systemDefault()`
  - controls date-time style + boolean labels + number formatting behavior.
- Lifecycle/thread-safety:
  - `Prism.uiValueFormatterRegistry` and `Prism.uiValueFormattingConfig` are process-wide and `@Volatile`.
  - runtime swaps are atomic by assignment; subsequent render passes observe new values.
  - `Prism.reset()` restores built-in defaults atomically.

## Prism-level resolution helper

- Add a single public resolver used by UI modules:
  - input: table, column, raw value, optional type hint
  - output: nullable display string
  - safe fallback guaranteed.
- Concrete shape:
  - `Prism.resolveDisplayValue(tableName: String, columnName: String, rawValue: String?, columnType: PrismColumnType?): String?`

## Concrete contracts

```kotlin
data class UiValueContext(
    val tableName: String,
    val columnName: String,
    val rawValue: String?,
    val columnType: PrismColumnType?
)

fun interface UiValueFormatter {
    fun format(context: UiValueContext): String?
}

interface UiValueFormatterRegistry {
    fun formatterFor(tableName: String, columnName: String): UiValueFormatter?
    fun formatterForTable(tableName: String): UiValueFormatter?
    fun formatterForType(type: PrismColumnType): UiValueFormatter?
}
```

Key matching rules:
- table/column matching is exact, case-sensitive, using discovered schema names.
- if no matcher is found, resolver falls through precedence to raw fallback.

### Config contract (concrete)

```kotlin
data class UiValueFormattingConfig(
    val locale: Locale = Locale.getDefault(),
    val zoneId: ZoneId = ZoneId.systemDefault(),
    val dateStyle: FormatStyle = FormatStyle.MEDIUM,
    val timeStyle: FormatStyle = FormatStyle.SHORT,
    val useGroupingForNumbers: Boolean = true,
    val maxFractionDigits: Int = 2,
    val trueLabel: String = "True",
    val falseLabel: String = "False"
)
```

## Type defaults

- DATE: locale-aware date/time formatter (configurable)
- NUMBER: human-readable numeric formatting (conservative defaults)
- BOOLEAN: user-friendly text (`True/False` or configurable)
- TEXT: identity

### Built-in + override composition

- Built-in registry always exists and provides type defaults.
- App-specific behavior is applied by wrapping/delegating to built-in registry:
  - resolve custom override first,
  - delegate to built-in when no override exists.
- `Prism.reset()` restores built-in defaults and default formatting config.

---

## Integration Plan (High Level)

1. Add formatter contracts/config/resolver in `:core`.
2. Wire resolver in table rendering path in `:ui-charts` (`PrismTableChart`) for record cells.
3. Wire resolver in chart value text paths in `:ui-charts` (axis labels/tooltips) with schema hints when available from calling layer.
4. Wire resolver in `:ui` creator preview and drilldown summary text.
5. Keep current label-mapping (`resolveColumnLabel`) as a parallel concern; value parsing is separate from column naming.

### Expected touch points

- `core/.../Prism.kt` (new registry property + resolver helper)
- `core/.../formatting/*` (new contracts/default formatters)
- `ui-charts/.../table/PrismTableChart.kt` (cell display mapping)
- `ui-charts/.../common/AxisRenderer.kt` and tooltip renderers (display mapping)
- `ui/.../creator/PrismChartCreatorScreen.kt` (preview value rendering path)
- `ui/.../detail/DrilldownCriteria.kt` and relevant screens (summary mapping)

Schema-type hint contract (locked):
- No new `:db-room` payload changes are required.
- UI resolves `PrismColumnType` via existing `SchemaProvider.discoverSchema()` using `(tableName, columnName)`.
- Resolver input always includes `columnType` when known; otherwise `null` and precedence rules apply.
- For chart surfaces where `columnType` cannot be determined, formatter must:
  - apply column/table override if configured,
  - skip type-default parsing,
  - return raw value fallback when no override exists.

---

## Error Handling

- Resolver wraps formatter execution and guarantees fallback to raw text.
- Optional warning logs for formatter exceptions (consistent with existing Prism logging conventions).
- Null value behavior remains explicit (`—` where UI currently chooses placeholder), while non-null parse failures remain raw.

---

## Testing Strategy

### `:core`

- Unit tests for:
  - precedence ordering,
  - DATE locale-default behavior with configurable override hooks,
  - DATE parser input variants (epoch millis/seconds, ISO strings, invalid values),
  - NUMBER parser edge cases (`NaN`, `Infinity`, invalid numeric text),
  - BOOLEAN token mapping and unknown token fallback,
  - parse failure fallback to raw value,
  - null handling,
  - unknown schema type + no override fallback path,
  - runtime registry/config swap + reset semantics.

### `:db-room`

- Verify schema-type metadata remains available to consumers for formatter decisions.

### `:ui-charts` / `:ui`

- Table-cell rendering uses resolver output.
- Axis/tooltip rendering uses resolver output where value text is displayed.
- Drilldown summary text uses resolver output.
- Regression checks for unchanged behavior when no custom overrides are configured.

---

## Risks and Mitigations

1. **Risk:** inconsistent formatter usage across UI paths.
   - **Mitigation:** enforce single resolver call-site pattern per value-rendering surface.

2. **Risk:** date formatting drift between modules.
   - **Mitigation:** centralize date formatter default/config in `:core`.

3. **Risk:** performance overhead with per-cell formatting.
   - **Mitigation:** keep formatters lightweight and deterministic; avoid allocations beyond necessary parse/format.

---

## Success Criteria

- Same raw value renders consistently across table/tooltip/axis/drilldown surfaces.
- Date values appear device-locale friendly by default.
- App can override formatting globally/table/column level.
- Formatting failures never break rendering and always show raw value fallback.
