# Row UI Value Parsing Implementation Plan

> **For agentic workers:** REQUIRED: Use superpowers:subagent-driven-development (if subagents available) or superpowers:executing-plans to implement this plan. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add a single, configurable raw-value-to-display-value formatting layer and use it across table cells, chart axis/tooltips, creator preview, and drilldown summaries.

**Architecture:** Keep formatting policy in `:core` behind a Prism-level resolver, with built-in schema-type defaults and optional app overrides. Keep `:db-room` as raw-value source of truth; UI layers resolve display text at render time using table/column/type context. Preserve safe behavior: if formatting fails, return raw value unchanged.

**Tech Stack:** Kotlin, Java time (`java.time`), existing Prism contracts (`:core`), Compose UI (`:ui`, `:ui-charts`), JUnit5/Robolectric/Compose tests.

---

## File Structure

- `core/src/main/kotlin/dev/seenu/prism/core/Prism.kt` — add formatter registry/config properties + `resolveDisplayValue(...)`.
- `core/src/main/kotlin/dev/seenu/prism/core/formatting/UiValueContext.kt` — immutable input context.
- `core/src/main/kotlin/dev/seenu/prism/core/formatting/UiValueFormatter.kt` — formatter contract.
- `core/src/main/kotlin/dev/seenu/prism/core/formatting/UiValueFormatterRegistry.kt` — registry contract + lookup API.
- `core/src/main/kotlin/dev/seenu/prism/core/formatting/UiValueFormattingConfig.kt` — locale/timezone/date/number/boolean config.
- `core/src/main/kotlin/dev/seenu/prism/core/formatting/DefaultUiValueFormatterRegistry.kt` — built-in DATE/NUMBER/BOOLEAN/TEXT defaults + safe fallback behavior.
- `core/src/test/kotlin/dev/seenu/prism/core/formatting/DefaultUiValueFormatterRegistryTest.kt` — parser/formatter behavior tests.
- `core/src/test/kotlin/dev/seenu/prism/core/PrismDisplayValueTest.kt` — Prism resolver/override/reset/thread-safety behavior tests.
- `ui/src/main/kotlin/dev/seenu/prism/ui/formatting/SchemaTypeResolver.kt` — resolve `PrismColumnType?` from discovered schema by `(table,column)`.
- `ui/src/main/kotlin/dev/seenu/prism/ui/formatting/UiDisplayValueResolver.kt` — thin helper wiring schema type + Prism resolver for UI screens.
- `ui/src/main/kotlin/dev/seenu/prism/ui/detail/DrilldownCriteria.kt` — use display-value resolver for summary values.
- `ui/src/main/kotlin/dev/seenu/prism/ui/detail/PrismChartDetailScreen.kt` — pass value-format lambda for table display and drilldown CTA text.
- `ui/src/main/kotlin/dev/seenu/prism/ui/detail/PrismDrilldownRecordsScreen.kt` — format displayed selected value text.
- `ui/src/main/kotlin/dev/seenu/prism/ui/creator/PrismChartCreatorScreen.kt` — format table preview cell values.
- `ui/src/main/kotlin/dev/seenu/prism/ui/dashboard/PrismDashboardScreen.kt` — format table card values.
- `ui/src/test/kotlin/dev/seenu/prism/ui/detail/DrilldownCriteriaTest.kt` — add display-value summary expectations.
- `ui/src/test/kotlin/dev/seenu/prism/ui/formatting/UiDisplayValueResolverTest.kt` — schema-type lookup + fallback tests.
- `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/table/PrismTableChart.kt` — add `cellValue` mapping callback for display transformation.
- `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/ValueFormatter.kt` — route numeric value formatting through shared resolver entry or adapter for chart numeric labels.
- `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/AxisRenderer.kt` — accept formatter callback for axis label rendering.
- `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/line/LineChartRenderer.kt` — use display value formatter in tooltips.
- `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/BarChartRenderer.kt` — use display value formatter in tooltips.
- `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/pie/PieChartRenderer.kt` — use display value formatter in tooltips.
- `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/table/PrismTableChartRenderingTest.kt` — assert transformed cell values render.
- `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/common/ValueFormatterTest.kt` (create if missing) — number/date/boolean edge cases.

---

## Chunk 1: Core formatting contracts and Prism resolver

**Files:**
- Create: `core/src/main/kotlin/dev/seenu/prism/core/formatting/UiValueContext.kt`
- Create: `core/src/main/kotlin/dev/seenu/prism/core/formatting/UiValueFormatter.kt`
- Create: `core/src/main/kotlin/dev/seenu/prism/core/formatting/UiValueFormatterRegistry.kt`
- Create: `core/src/main/kotlin/dev/seenu/prism/core/formatting/UiValueFormattingConfig.kt`
- Create: `core/src/main/kotlin/dev/seenu/prism/core/formatting/DefaultUiValueFormatterRegistry.kt`
- Modify: `core/src/main/kotlin/dev/seenu/prism/core/Prism.kt`
- Create: `core/src/test/kotlin/dev/seenu/prism/core/formatting/DefaultUiValueFormatterRegistryTest.kt`
- Create: `core/src/test/kotlin/dev/seenu/prism/core/PrismDisplayValueTest.kt`

- [ ] **Step 1: Write failing tests for default formatter behavior**

Add tests for:
1. DATE parsing precedence (epoch millis, epoch seconds, ISO instant, local date-time, local date).
2. DATE parse failure returns raw input.
3. NUMBER parsing formats with grouping/fraction rules.
4. NUMBER `NaN`/`Infinity` fall back to raw.
5. BOOLEAN token mapping (`true/1/yes/y`, `false/0/no/n`) and unknown token fallback.
6. `null` raw value returns `null`.
7. Empty and whitespace-only strings are preserved unchanged unless an override handles them.

- [ ] **Step 2: Run tests to verify RED**

Run:  
`./gradlew :core:test --tests dev.seenu.prism.core.formatting.DefaultUiValueFormatterRegistryTest --no-daemon`

Expected: failing tests because formatter contracts/implementation do not exist yet.

- [ ] **Step 3: Implement minimal core formatting contracts + default registry**

Implement:
- immutable `UiValueContext`
- functional formatter interface
- registry lookup interface
- config object:
  - locale
  - zoneId
  - dateStyle/timeStyle
  - number grouping/max fraction digits
  - true/false labels
- default registry with safe parsing rules from spec.

- [ ] **Step 4: Write failing Prism resolver tests**

Add tests for:
1. `Prism.resolveDisplayValue(...)` uses configured registry.
2. `column/table/type` precedence works.
3. formatter exception falls back to raw.
4. `Prism.reset()` restores default registry/config.
5. runtime registry swap affects subsequent calls.
6. `columnType = null` and unknown-type paths still honor override precedence, then raw fallback.

- [ ] **Step 5: Run resolver tests to verify RED**

Run:  
`./gradlew :core:test --tests dev.seenu.prism.core.PrismDisplayValueTest --no-daemon`

Expected: failures until Prism properties/helpers are added.

- [ ] **Step 6: Implement Prism properties + resolver**

In `Prism.kt`:
- add `uiValueFormatterRegistry` and `uiValueFormattingConfig` (process-wide, volatile).
- initialize defaults with `DefaultUiValueFormatterRegistry`.
- add `resolveDisplayValue(tableName, columnName, rawValue, columnType)` helper.
- add safe exception fallback + warning logging.
- ensure `reset()` restores defaults atomically.

- [ ] **Step 7: Run focused core tests**

Run:  
`./gradlew :core:test --tests dev.seenu.prism.core.formatting.DefaultUiValueFormatterRegistryTest --tests dev.seenu.prism.core.PrismDisplayValueTest --no-daemon`

Expected: PASS.

- [ ] **Step 8: Commit**

```bash
git add core/src/main/kotlin/dev/seenu/prism/core/Prism.kt core/src/main/kotlin/dev/seenu/prism/core/formatting core/src/test/kotlin/dev/seenu/prism/core/formatting/DefaultUiValueFormatterRegistryTest.kt core/src/test/kotlin/dev/seenu/prism/core/PrismDisplayValueTest.kt
git commit -m "feat: add core ui value formatting layer"
```

---

## Chunk 2: Table and drilldown value formatting integration

**Files:**
- Create: `ui/src/main/kotlin/dev/seenu/prism/ui/formatting/SchemaTypeResolver.kt`
- Create: `ui/src/main/kotlin/dev/seenu/prism/ui/formatting/UiDisplayValueResolver.kt`
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/table/PrismTableChart.kt`
- Modify: `ui/src/main/kotlin/dev/seenu/prism/ui/dashboard/PrismDashboardScreen.kt`
- Modify: `ui/src/main/kotlin/dev/seenu/prism/ui/detail/PrismChartDetailScreen.kt`
- Modify: `ui/src/main/kotlin/dev/seenu/prism/ui/detail/PrismDrilldownRecordsScreen.kt`
- Modify: `ui/src/main/kotlin/dev/seenu/prism/ui/creator/PrismChartCreatorScreen.kt`
- Modify: `ui/src/main/kotlin/dev/seenu/prism/ui/detail/DrilldownCriteria.kt`
- Modify: `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/table/PrismTableChartRenderingTest.kt`
- Create: `ui/src/test/kotlin/dev/seenu/prism/ui/formatting/UiDisplayValueResolverTest.kt`
- Modify: `ui/src/test/kotlin/dev/seenu/prism/ui/detail/DrilldownCriteriaTest.kt`
- Create: `ui/src/test/kotlin/dev/seenu/prism/ui/dashboard/PrismDashboardScreenTest.kt`
- Create: `ui/src/test/kotlin/dev/seenu/prism/ui/detail/PrismChartDetailScreenTest.kt`
- Create: `ui/src/test/kotlin/dev/seenu/prism/ui/detail/PrismDrilldownRecordsScreenTest.kt`
- Create: `ui/src/test/kotlin/dev/seenu/prism/ui/creator/PrismChartCreatorScreenTest.kt`

- [ ] **Step 1: Add failing table-chart rendering test for value formatting**

Add a test where:
- raw value is epoch millis string in a DATE column,
- `cellValue` lambda transforms it to locale date-time text,
- rendered cell shows formatted text instead of raw,
- `null` raw cell still renders the existing placeholder (`—`).

- [ ] **Step 2: Run table test to verify RED**

Run:  
`./gradlew :ui-charts:testDebugUnitTest --tests dev.seenu.prism.ui.charts.table.PrismTableChartRenderingTest --no-daemon`

Expected: failure because `PrismTableChart` does not support value transform callback yet.

- [ ] **Step 3: Add table cell formatter callback**

In `PrismTableChart`:
- add `cellValue: (columnName: String, rawValue: String?) -> String? = { _, value -> value }`.
- render `cellValue(column, row[column])`.
- keep placeholder ownership in table UI (`null` → `"—"`).

- [ ] **Step 4: Add failing resolver tests in `:ui`**

`UiDisplayValueResolverTest` should prove:
1. schema type is resolved from table/column.
2. unknown schema type path falls back to raw.
3. missing schema path still applies explicit column/table overrides if configured.

- [ ] **Step 5: Run `:ui` formatter tests to verify RED**

Run:  
`./gradlew :ui:testDebugUnitTest --tests dev.seenu.prism.ui.formatting.UiDisplayValueResolverTest --no-daemon`

Expected: failure until resolver helpers are implemented.

- [ ] **Step 6: Implement schema/type-aware UI resolver**

Create focused helpers:
- `SchemaTypeResolver`: table+column → `PrismColumnType?`.
- `UiDisplayValueResolver`: calls `Prism.resolveDisplayValue(...)` and returns UI string/nullable.

- [ ] **Step 7: Wire resolver into dashboard + detail table surfaces**

Update `PrismDashboardScreen.kt` and `PrismChartDetailScreen.kt` table call sites to pass:
- existing `columnLabel` for headers,
- new `cellValue` lambda for display value mapping via `UiDisplayValueResolver`.

- [ ] **Step 8: Wire resolver into creator + drilldown table surfaces**

Update `PrismChartCreatorScreen.kt` and `PrismDrilldownRecordsScreen.kt` table call sites with the same mapping pattern.

- [ ] **Step 9: Add failing drilldown summary formatting tests**

Update `DrilldownCriteriaTest` first so summary assertions expect formatted display values and keep existing null/empty behavior.

- [ ] **Step 10: Run drilldown tests to verify RED**

Run:  
`./gradlew :ui:testDebugUnitTest --tests dev.seenu.prism.ui.detail.DrilldownCriteriaTest --no-daemon`

Expected: failure until drilldown summary mapping is wired.

- [ ] **Step 11: Wire resolver into drilldown summary**

Update `DrilldownCriteria` (and tests) so displayed selected value text is parsed through resolver before summary rendering.

- [ ] **Step 12: Add dashboard table value-format regression test**

Create `PrismDashboardScreenTest` with seeded fixtures and assert dashboard table card displays formatted value text instead of raw value.

Run:  
`./gradlew :ui:testDebugUnitTest --tests dev.seenu.prism.ui.dashboard.PrismDashboardScreenTest --no-daemon`

Expected: PASS with formatted dashboard table values.

- [ ] **Step 13: Add detail + drilldown table value-format regression tests**

Create:
- `PrismChartDetailScreenTest` asserting detail table display uses formatted values.
- `PrismDrilldownRecordsScreenTest` asserting drilldown table display uses formatted values.

Run:  
`./gradlew :ui:testDebugUnitTest --tests dev.seenu.prism.ui.detail.PrismChartDetailScreenTest --tests dev.seenu.prism.ui.detail.PrismDrilldownRecordsScreenTest --no-daemon`

Expected: PASS with formatted values in detail + drilldown tables.

- [ ] **Step 14: Add creator table preview value-format regression test**

Create `PrismChartCreatorScreenTest` asserting table preview cells show formatted values.

Run:  
`./gradlew :ui:testDebugUnitTest --tests dev.seenu.prism.ui.creator.PrismChartCreatorScreenTest --no-daemon`

Expected: PASS with formatted values in creator preview cells.

- [ ] **Step 15: Run focused table tests**

Run:  
`./gradlew :ui-charts:testDebugUnitTest --tests dev.seenu.prism.ui.charts.table.PrismTableChartRenderingTest --no-daemon`

Expected: PASS.

- [ ] **Step 16: Run focused ui tests**

Run:  
`./gradlew :ui:testDebugUnitTest --tests dev.seenu.prism.ui.formatting.UiDisplayValueResolverTest --tests dev.seenu.prism.ui.detail.DrilldownCriteriaTest --tests dev.seenu.prism.ui.dashboard.PrismDashboardScreenTest --tests dev.seenu.prism.ui.detail.PrismChartDetailScreenTest --tests dev.seenu.prism.ui.detail.PrismDrilldownRecordsScreenTest --tests dev.seenu.prism.ui.creator.PrismChartCreatorScreenTest :ui:compileDebugKotlin --no-daemon`

Expected: PASS.

- [ ] **Step 17: Commit**

```bash
git add ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/table/PrismTableChart.kt ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/table/PrismTableChartRenderingTest.kt ui/src/main/kotlin/dev/seenu/prism/ui/formatting ui/src/main/kotlin/dev/seenu/prism/ui/dashboard/PrismDashboardScreen.kt ui/src/main/kotlin/dev/seenu/prism/ui/detail/PrismChartDetailScreen.kt ui/src/main/kotlin/dev/seenu/prism/ui/detail/PrismDrilldownRecordsScreen.kt ui/src/main/kotlin/dev/seenu/prism/ui/detail/DrilldownCriteria.kt ui/src/main/kotlin/dev/seenu/prism/ui/creator/PrismChartCreatorScreen.kt ui/src/test/kotlin/dev/seenu/prism/ui/formatting/UiDisplayValueResolverTest.kt ui/src/test/kotlin/dev/seenu/prism/ui/detail/DrilldownCriteriaTest.kt ui/src/test/kotlin/dev/seenu/prism/ui/dashboard/PrismDashboardScreenTest.kt ui/src/test/kotlin/dev/seenu/prism/ui/detail/PrismChartDetailScreenTest.kt ui/src/test/kotlin/dev/seenu/prism/ui/detail/PrismDrilldownRecordsScreenTest.kt ui/src/test/kotlin/dev/seenu/prism/ui/creator/PrismChartCreatorScreenTest.kt
git commit -m "feat: format raw record values for table and drilldown ui"
```

---

## Chunk 3: Axis/tooltip display value formatting integration

**Files:**
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/ValueFormatter.kt`
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/AxisRenderer.kt`
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/ChartScrubOverlay.kt`
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/line/LineChartRenderer.kt`
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/BarChartRenderer.kt`
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/pie/PieChartRenderer.kt`
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/line/PrismLineChart.kt`
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/PrismBarChart.kt`
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/pie/PrismPieChart.kt`
- Create/Modify: `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/common/ValueFormatterTest.kt`
- Modify: `ui/src/main/kotlin/dev/seenu/prism/ui/dashboard/PrismDashboardScreen.kt`
- Modify: `ui/src/main/kotlin/dev/seenu/prism/ui/detail/PrismChartDetailScreen.kt`
- Modify: `ui/src/main/kotlin/dev/seenu/prism/ui/creator/PrismChartCreatorScreen.kt`
- Create: `ui/src/main/kotlin/dev/seenu/prism/ui/formatting/ChartDisplayValueFormatterProvider.kt`
- Modify/Create: `ui/src/test/kotlin/dev/seenu/prism/ui/dashboard/PrismDashboardScreenTest.kt`
- Modify/Create: `ui/src/test/kotlin/dev/seenu/prism/ui/detail/PrismChartDetailScreenTest.kt`
- Modify/Create: `ui/src/test/kotlin/dev/seenu/prism/ui/creator/PrismChartCreatorScreenTest.kt`

- [ ] **Step 1: Write failing ui-charts tests for formatter callback invocation points**

Add tests that prove:
- X-axis label text path can accept formatter callback output.
- Y-axis axis-label text path can accept formatter callback output.
- selection tooltip text path uses callback output.
- scrub overlay text path uses callback output.
- unknown/null schema-type chart path falls back to raw value when callback provides no typed transform.
- when callback is absent, current default formatting remains unchanged.

- [ ] **Step 2: Run ui-charts tests to verify RED**

Run:  
`./gradlew :ui-charts:testDebugUnitTest --tests dev.seenu.prism.ui.charts.common.ValueFormatterTest --no-daemon`

Expected: failures before hooks are added.

- [ ] **Step 3: Implement formatter injection path for axis label text only**

Thread formatter callback through axis-rendering paths (X and Y), preserving existing defaults when callback is absent.

- [ ] **Step 4: Run axis formatter tests to verify GREEN**

Run:  
`./gradlew :ui-charts:testDebugUnitTest --tests dev.seenu.prism.ui.charts.common.ValueFormatterTest --no-daemon`

Expected: axis-related tests PASS; tooltip/scrub assertions may still fail.

- [ ] **Step 5: Add failing tooltip + scrub formatter tests**

Expand `ValueFormatterTest` coverage for tooltip and scrub overlay text mapping.

- [ ] **Step 6: Run tooltip/scrub tests to verify RED**

Run:  
`./gradlew :ui-charts:testDebugUnitTest --tests dev.seenu.prism.ui.charts.common.ValueFormatterTest --no-daemon`

Expected: tooltip/scrub scenarios FAIL before renderer wiring.

- [ ] **Step 7: Implement formatter injection path for tooltip and scrub text**

Thread formatter callback through tooltip and scrub overlay text paths, preserving existing defaults when callback is absent.

- [ ] **Step 8: Run ui-charts formatter tests to verify GREEN**

Run:  
`./gradlew :ui-charts:testDebugUnitTest --tests dev.seenu.prism.ui.charts.common.ValueFormatterTest --no-daemon`

Expected: PASS.

- [ ] **Step 9: Add failing UI boundary regression tests**

Add/expand:
- `PrismDashboardScreenTest` for chart surface formatted display text.
- `PrismChartDetailScreenTest` for chart surface formatted display text.
- `PrismChartCreatorScreenTest` for chart preview formatted display text.

- [ ] **Step 10: Run UI boundary tests to verify RED**

Run:  
`./gradlew :ui:testDebugUnitTest --tests dev.seenu.prism.ui.dashboard.PrismDashboardScreenTest --tests dev.seenu.prism.ui.detail.PrismChartDetailScreenTest --tests dev.seenu.prism.ui.creator.PrismChartCreatorScreenTest --no-daemon`

Expected: FAIL before UI wiring.

- [ ] **Step 11: Implement shared UI callback provider**

Create `ChartDisplayValueFormatterProvider.kt` with one responsibility: build `(rawValue, columnName, typeHint)->display` callbacks from chart/table context using schema resolver + `Prism.resolveDisplayValue(...)`.

- [ ] **Step 12: Wire chart callbacks in UI screens**

Use the shared provider in:
- `PrismDashboardScreen.kt`
- `PrismChartDetailScreen.kt`
- `PrismChartCreatorScreen.kt`

Ensure no duplicated formatting-construction logic remains in screen files.

- [ ] **Step 13: Run UI boundary tests to verify GREEN**

Run:  
`./gradlew :ui:testDebugUnitTest --tests dev.seenu.prism.ui.dashboard.PrismDashboardScreenTest --tests dev.seenu.prism.ui.detail.PrismChartDetailScreenTest --tests dev.seenu.prism.ui.creator.PrismChartCreatorScreenTest --no-daemon`

Expected: PASS.

- [ ] **Step 14: Run focused ui-charts + ui tests**

Run:  
`./gradlew :ui-charts:testDebugUnitTest :ui:testDebugUnitTest --no-daemon`

Expected: PASS.

- [ ] **Step 15: Run final verification sweep**

Run:  
`./gradlew :core:test :ui-charts:testDebugUnitTest :ui:testDebugUnitTest :ui:compileDebugKotlin :sample-app:compileDebugKotlin --no-daemon`

Expected: PASS.

- [ ] **Step 16: Commit**

```bash
git add ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/ValueFormatter.kt ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/AxisRenderer.kt ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/ChartScrubOverlay.kt ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/line/LineChartRenderer.kt ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/BarChartRenderer.kt ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/pie/PieChartRenderer.kt ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/line/PrismLineChart.kt ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/PrismBarChart.kt ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/pie/PrismPieChart.kt ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/common/ValueFormatterTest.kt ui/src/main/kotlin/dev/seenu/prism/ui/formatting/ChartDisplayValueFormatterProvider.kt ui/src/main/kotlin/dev/seenu/prism/ui/dashboard/PrismDashboardScreen.kt ui/src/main/kotlin/dev/seenu/prism/ui/detail/PrismChartDetailScreen.kt ui/src/main/kotlin/dev/seenu/prism/ui/creator/PrismChartCreatorScreen.kt ui/src/test/kotlin/dev/seenu/prism/ui/dashboard/PrismDashboardScreenTest.kt ui/src/test/kotlin/dev/seenu/prism/ui/detail/PrismChartDetailScreenTest.kt ui/src/test/kotlin/dev/seenu/prism/ui/creator/PrismChartCreatorScreenTest.kt
git commit -m "feat: apply ui value parsing to chart axis and tooltips"
```
