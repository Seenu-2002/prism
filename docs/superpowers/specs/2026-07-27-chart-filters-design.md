# Chart Filters — Design Spec

**Date:** 2026-07-27  
**Branch:** `master`  
**Status:** Draft

---

## Problem

Chart configs can currently only express flat `AND` filters. That is enough for simple cases like "expense by category", but not for real filtering workflows where users need grouped conditions such as:

- category = Food AND (amount > 100 OR amount IS NULL)
- (paymentMethod = Cash OR paymentMethod = Card) AND date >= 2026-01-01

Users need to define these filters while configuring a chart, save them with the chart, and have the same filters apply everywhere the chart config is used.

---

## Goals

- Support nested filter groups with `AND` / `OR`.
- Save filters on `ChartConfig` so they apply to preview, chart rendering, saved charts, and drilldown.
- Keep the editor in `:ui` and the SQL translation in `:db-room`.
- Preserve backward compatibility for existing flat filter configs.
- Keep query execution parameterized.

## Non-Goals

- Advanced expression syntax or free-form SQL.
- Cross-table joins or relational filtering.
- New chart types or rendering changes.
- Server-side filtering outside Prism.

---

## Architecture

### `:core`

Introduce a recursive filter model that can represent both rules and groups.

#### New types

```kotlin
@Serializable
sealed interface FilterExpression

@Serializable
@kotlinx.serialization.SerialName("rule")
data class Filter(
    val column: String,
    val operator: FilterOperator,
    val value: String
) : FilterExpression

@Serializable
enum class FilterGroupOperator { AND, OR }

@Serializable
@kotlinx.serialization.SerialName("group")
data class FilterGroup(
    val operator: FilterGroupOperator = FilterGroupOperator.AND,
    val children: List<FilterExpression> = emptyList()
) : FilterExpression
```

`ChartConfig`, `ChartQuery`, and `RecordQuery` get an optional `filterExpression: FilterExpression? = null`.

`ChartConfig` remains source-compatible for existing callers by keeping the legacy `filters: List<Filter> = emptyList()` parameter and adding `filterExpression` with a default of `null`. New code can pass either shape, but the canonical path is always `filterExpression` when present.
For saved configs, the canonical root shape is `null` or `FilterGroup` only. A top-level `Filter` is normalized into a single-child `FilterGroup` before persistence/querying so the tree shape is consistent across UI and backend.

This is a type evolution, not a rename: the existing `dev.seenu.prism.core.query.Filter` remains the leaf rule type and simply participates in the recursive tree via `FilterExpression`.

Persisted JSON uses a `type` polymorphic discriminator. Leaf rules serialize as `{"type":"rule", ...}` and groups serialize as `{"type":"group", ...}`. There is no per-layer custom adapter.
The serializer configuration itself is owned by `:core` as a shared helper used by all chart-config round-tripping paths and tested directly in `:core`. `:db-room` consumes that shared serializer for persistence; it does not define a second, divergent JSON shape.

The existing flat `filters: List<Filter>` shape stays available during migration and is treated as a legacy `AND`-only bridge. New saves write `filterExpression`; old configs that only have flat filters still deserialize and behave as a single `AND` group. If both shapes are present, `filterExpression` wins and `filters` is ignored.

Canonicalization lives in `:core` as a helper on `ChartConfig` (for example, `canonicalFilterExpression()`), which returns `filterExpression ?: legacyAndGroup(filters)` and is the single normalization path used by both `:ui` preview/save and `:db-room` query translation. Legacy configs are not rewritten automatically on load; they are only persisted back in canonical tree form when the user saves the chart again.

Save/load compatibility rules:

- **Load:** if `filterExpression` is present, it is authoritative. Otherwise, legacy `filters` are wrapped in a single `AND` group.
- **Save:** new charts always persist `filterExpression`. If the expression is a flat `AND` group of rules, Prism also mirrors it into the legacy `filters` field so older readers can still understand simple configs.
- **Round-trip:** loading a legacy config and saving it again may rewrite it into canonical tree form, but the logical filter behavior must remain identical.
- **Stored rows:** existing rows in the internal chart-config database do not need a schema migration because the payload remains a serializable JSON blob. Old rows are read through the defaulted `filterExpression` field, canonicalized in memory, and only rewritten in canonical tree form when the user saves.
- **Nested trees:** nested filter trees are not required to round-trip in older Prism readers. Only flat `AND` trees are mirrored into the legacy `filters` field for older compatibility; nested trees rely on `filterExpression` and are intentionally unsupported by older clients.
- **Query models:** `ChartQuery` and `RecordQuery` keep their legacy flat `filters` field for compatibility and gain `filterExpression` as an optional field. Their builders always normalize through `ChartConfig.canonicalFilterExpression()` before SQL translation.
- **Query models:** `ChartQuery` and `RecordQuery` keep their legacy flat `filters` field for compatibility and gain `filterExpression` as an optional field. `ChartQuery.fromConfig(...)` and `DrilldownCriteria.toRecordQuery(...)` are the only constructors for their respective canonical paths; both receive a precomposed `filterExpression` and do not re-derive it internally.
- **Serialization failures:** `RoomChartConfigStore` surfaces decode/encode failures as `PrismResult.Error(PrismException.ConfigSerializationException(...))`, including unknown discriminators and malformed persisted payloads.

Compatibility matrix:

| Stored shape | Load behavior | Save behavior |
|-------------|---------------|---------------|
| Legacy `filters` only | Convert to canonical `AND` group in memory | Rewritten to canonical tree; mirrors back to `filters` only when the tree is a flat `AND` of rules |
| Canonical `filterExpression` only | Use as-is | Persist as canonical tree |
| Mixed `filters` + `filterExpression` | `filterExpression` wins | Persist canonical tree; ignore legacy `filters` for query behavior |

Concrete JSON examples:

```json
// Legacy flat config
{
  "filters": [
    { "column": "category", "operator": "EQUALS", "value": "Food" }
  ]
}

// New canonical config
{
  "filterExpression": {
    "type": "group",
    "operator": "AND",
    "children": [
      { "type": "rule", "column": "category", "operator": "EQUALS", "value": "Food" }
    ]
  }
}

// Mixed config during migration: filterExpression wins
{
  "filters": [
    { "column": "category", "operator": "EQUALS", "value": "Food" }
  ],
  "filterExpression": {
    "type": "group",
    "operator": "OR",
    "children": [
      { "type": "rule", "column": "category", "operator": "EQUALS", "value": "Food" },
      { "type": "rule", "column": "category", "operator": "EQUALS", "value": "Travel" }
    ]
  }
}
```

### `:ui`

Add a `FilterBuilderSection` to `PrismChartCreatorScreen`.

The creator screen owns the draft tree in `ChartCreatorViewModel` as a `filterDraft: FilterExpression?` field. `FilterBuilderSection` is stateless and receives:

- the current draft tree
- available columns and schema types for the selected table
- a single `onAction(FilterDraftAction)` callback
- a validation state for disabled save/preview behavior

```kotlin
sealed interface FilterDraftAction {
    data class AddRule(val path: String) : FilterDraftAction
    data class AddGroup(val path: String) : FilterDraftAction
    data class UpdateRule(val path: String, val rule: Filter) : FilterDraftAction
    data class UpdateGroupOperator(val path: String, val operator: FilterGroupOperator) : FilterDraftAction
    data class RemoveNode(val path: String) : FilterDraftAction
    data object Clear : FilterDraftAction
}
```

The path format is the same `root/0/1` validation path used for errors. Paths always point at the addressed node, except `AddRule` and `AddGroup`, which use the path as the insertion target (the parent group). `AddRule(root)` and `AddGroup(root)` create the root group when the draft is `null`. `Update*` mutates the addressed node, `RemoveNode` deletes the addressed node, and `Clear` resets the draft to `null`.

| Action | Example path | Meaning |
|--------|--------------|---------|
| `AddRule` | `root` | Add a rule to the root group; create the root if needed |
| `AddGroup` | `root/1` | Add a nested group inside child group 1 |
| `UpdateRule` | `root/0/2` | Update the rule at child index 2 of group `root/0` |
| `UpdateGroupOperator` | `root/0` | Change the operator for group `root/0` |
| `RemoveNode` | `root/0/2` | Remove the addressed rule or group |

The editor supports:

- adding a root group
- adding nested groups inside groups
- adding rules inside groups
- changing group operator (`AND` / `OR`)
- choosing operators based on column type
- entering rule values
- deleting rules and groups
- no reorder UI in v1; sibling order is append-only to keep paths stable

The creator ViewModel owns the draft filter tree so preview and save always use the same configuration the user sees. Draft cleanup (for example, collapsing deleted nodes back to `null`) happens in the ViewModel, while canonical tree normalization for persisted configs happens in `:core`.
An unfiltered chart is represented by `filterExpression = null`. The UI may temporarily hold an empty root group while editing, but deleting the last rule or group must collapse the draft back to `null` instead of saving an empty tree.
Groups are not auto-collapsed when they end up with a single child; the group stays explicit so paths and grouping semantics remain stable.
Selecting a different table resets the draft to `null`, because filters are table-specific. A schema refresh does not clear the draft; it revalidates the existing tree and marks stale nodes if the table still matches but column metadata changed.

### Allowed operators by column type

- **Text:** `EQUALS`, `NOT_EQUALS`, `CONTAINS`, `NOT_CONTAINS`, `IS_NULL`, `IS_NOT_NULL`
- **Number:** `EQUALS`, `NOT_EQUALS`, `GREATER_THAN`, `GREATER_THAN_OR_EQUAL`, `LESS_THAN`, `LESS_THAN_OR_EQUAL`, `IS_NULL`, `IS_NOT_NULL`
- **Date:** `EQUALS`, `NOT_EQUALS`, `GREATER_THAN`, `GREATER_THAN_OR_EQUAL`, `LESS_THAN`, `LESS_THAN_OR_EQUAL`, `IS_NULL`, `IS_NOT_NULL`
- **Boolean:** `EQUALS`, `NOT_EQUALS`, `IS_NULL`, `IS_NOT_NULL`

Column type comes from `SchemaProvider` / discovered `ColumnSchema.type`. If the type is unknown or `AUTO`, the UI falls back to the text-safe operator set plus null checks.

Drafts may contain empty groups while the user is editing, but save/preview validation must reject any empty group anywhere in the tree. A rule is valid only when it has a column, an allowed operator, and a value unless the operator is null-check only.

Validation model:

```kotlin
sealed interface FilterTreeValidationState {
    data object Valid : FilterTreeValidationState
    data class Invalid(val errors: List<FilterTreeValidationError>) : FilterTreeValidationState
}

sealed interface FilterTreeValidationError {
    data class EmptyGroup(val path: String) : FilterTreeValidationError
    data class MissingColumn(val path: String) : FilterTreeValidationError
    data class MissingValue(val path: String) : FilterTreeValidationError
    data class UnsupportedOperator(val path: String, val operator: FilterOperator) : FilterTreeValidationError
    data class StaleColumn(val path: String, val column: String) : FilterTreeValidationError
    data class InvalidValue(val path: String, val reason: String) : FilterTreeValidationError
}
```

`ChartCreatorViewModel` exposes a validation state and disables save/preview unless it is `Valid`. The UI shows inline errors next to the affected group or rule. An unfiltered chart is still represented by `filterExpression = null` and counts as valid.
Validation paths are ephemeral, zero-based address strings such as `root/0/1` (group 0, then child 1). They are regenerated on each validation pass and are only used for UI error targeting, not persisted state.

Canonical value rules:

- **Text rules:** store the raw text exactly as entered.
- **Number rules:** store a plain decimal string with no grouping separators and no redundant trailing fraction zeros (for example, `1213`, `1213.5`).
- **Date rules:** parse in the UI using the active timezone, then store a UTC epoch-millis string (`Instant.toEpochMilli().toString()`). This matches Prism's current INTEGER-backed DATE columns and keeps comparisons numeric in SQLite.
- **Boolean rules:** store `true` / `false` strings.
- **CONTAINS / NOT_CONTAINS:** the backend escapes `%`, `_`, and `\` before binding the `LIKE` parameter and uses `ESCAPE '\\'`.
- **Type coercion failures:** if a rule value cannot be canonicalized for its selected type (for example, `abc` in a number field or an unparsable date string), the editor marks the rule `InvalidValue` and blocks save/preview. If such a value reaches the backend from a persisted config, query execution returns `PrismResult.Error`.

### Stale schema behavior

- If a saved filter references a deleted or renamed column, the creator shows the rule as stale and disables save/preview until the user fixes or removes it.
- If a column's type changes, the editor re-evaluates the allowed operator set; an operator that is no longer valid marks the rule stale.
- If backend query execution encounters a stale column reference in an already-saved config, it returns `PrismResult.Error` instead of silently dropping the rule.

### `:db-room`

Update the SQL builders to translate the recursive tree into parameterized `WHERE` clauses.

Rules are rendered as parameterized comparisons, and groups are wrapped in parentheses to preserve precedence. The same translator is used for:

- chart preview / saved chart queries
- drilldown record queries

Drilldown composition example:

```kotlin
// Saved chart filters:
// AND(
//   OR(category = Food, category = Travel),
//   amount > 100
// )
//
// User taps a point with x-axis value category = Food.
//
// Final drilldown tree:
// AND(
//   AND(
//     OR(category = Food, category = Travel),
//     amount > 100
//   ),
//   category = Food
// )
```

Concrete backend ownership:

- `ChartConfig.canonicalFilterExpression()` in `:core` provides the one normalized tree for any config.
- `ChartQuery.fromConfig(...)` and `ChartConfig.toTableRecordQuery(...)` consume the canonical tree and copy it into the query object.
- `RoomAnalyticsDataSource.buildSql(...)` and `RoomAnalyticsDataSource.buildRecordQuery(...)` use a single internal `FilterExpressionSqlTranslator`.
- `RoomChartConfigStore` persists the canonical config shape and is responsible for round-tripping the polymorphic JSON.

Backend malformed-tree rules:

- empty group -> `PrismResult.Error`
- single-child group -> valid and rendered with parentheses around the child
- unknown node type or unknown operator -> `PrismResult.Error`
- any invalid descendant makes the whole tree invalid

### SQL comparison mapping

| Column type | Allowed operators | Bound value behavior |
|-------------|-------------------|----------------------|
| Text / unknown | `=`, `!=`, `LIKE`, `NOT LIKE`, `IS NULL`, `IS NOT NULL` | Bind the canonical text string unchanged; escape `LIKE` wildcards before binding. |
| Number | `=`, `!=`, `>`, `>=`, `<`, `<=`, `IS NULL`, `IS NOT NULL` | Validate/canonicalize in the UI as a decimal string, then bind the canonical numeric string unchanged. |
| Date | `=`, `!=`, `>`, `>=`, `<`, `<=`, `IS NULL`, `IS NOT NULL` | Validate/canonicalize in the UI as a round-trippable date string, then bind the canonical string unchanged. |
| Boolean | `=`, `!=`, `IS NULL`, `IS NOT NULL` | Convert to canonical `1` / `0` before binding. |

---

## Data Flow

1. User configures a chart in `PrismChartCreatorScreen`.
2. The creator ViewModel updates an in-memory filter tree.
3. Preview/save serializes that tree onto `ChartConfig`.
4. `RoomAnalyticsDataSource` translates the tree into SQL with grouped conditions.
5. `PrismChartDetailScreen` and drilldown record screens reuse the same saved tree.

---

## Compatibility

- Existing charts with flat `filters` remain valid.
- A flat filter list is treated as a single `AND` group.
- New nested filters are saved in `filterExpression`.
- If a config contains both `filters` and `filterExpression`, the recursive tree is authoritative.
- Drilldown adds its own selection filter as an outer `AND` so saved chart filters are preserved.

---

## Error Handling

- Invalid or incomplete rules are blocked in the creator UI before save.
- Schema lookup failures fall back to the safest operator set and a visible editor error state instead of crashing.
- Malformed legacy configs surface as `PrismResult.Error` from storage/query layers rather than throwing.
- SQL translation never concatenates untrusted values into SQL literals.
- If a filter tree cannot be translated, the backend returns `PrismResult.Error` instead of throwing across the module boundary.

---

## Testing

- `:core`: serialization tests for the new filter model and compatibility cases.
- `:ui`: ViewModel tests for add/remove rule and group behavior; screen tests for the filter builder.
- `:db-room`: SQL builder tests for nested `AND` / `OR` precedence, parameter order, and compatibility with flat filters.
- End-to-end sample coverage for a chart filtered by category and a grouped numeric rule.
