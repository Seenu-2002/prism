# Axis Label Mapper Implementation Plan

> **For agentic workers:** REQUIRED: Use superpowers:subagent-driven-development (if subagents available) or superpowers:executing-plans to implement this plan. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace raw table/axis column names with human-readable labels everywhere Prism shows column names.

**Architecture:** Keep label resolution in `:core` behind a small provider interface, then pass resolved display labels down into UI surfaces as plain strings/functions. The data/query layers continue to store and query raw column names; only presentation code maps them for display.

**Tech Stack:** Kotlin, Jetpack Compose, JUnit5, Robolectric/Compose UI tests, existing Prism core contracts.

---

## File Structure

- `core/src/main/kotlin/dev/seenu/prism/core/Prism.kt` — add the label provider property, reset handling, and safe resolution helper.
- `core/src/main/kotlin/dev/seenu/prism/core/labels/ColumnLabelProvider.kt` — new interface for resolving column display labels.
- `core/src/main/kotlin/dev/seenu/prism/core/labels/TitleCaseColumnLabelProvider.kt` — default implementation that turns snake_case into title case.
- `core/src/test/kotlin/dev/seenu/prism/core/labels/TitleCaseColumnLabelProviderTest.kt` — provider unit tests.
- `core/src/test/kotlin/dev/seenu/prism/core/PrismTest.kt` — tests for reset and exception-safe resolution.
- `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/table/PrismTableChart.kt` — accept a label resolver lambda and render mapped headers.
- `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/table/PrismTableChartRenderingTest.kt` — verify mapped headers render correctly.
- `ui/src/main/kotlin/dev/seenu/prism/ui/detail/DrilldownCriteria.kt` — store the resolved x-axis column label in drilldown text.
- `ui/src/main/kotlin/dev/seenu/prism/ui/detail/PrismChartDetailScreen.kt` — pass resolved labels into table drilldown presentation.
- `ui/src/main/kotlin/dev/seenu/prism/ui/detail/PrismDrilldownRecordsScreen.kt` — pass resolved labels into drilldown table headers/summary.
- `ui/src/main/kotlin/dev/seenu/prism/ui/dashboard/PrismDashboardScreen.kt` — pass resolved labels into dashboard table cards.
- `ui/src/main/kotlin/dev/seenu/prism/ui/creator/PrismChartCreatorScreen.kt` — render column pickers with mapped labels while preserving raw values internally.
- `ui/src/test/kotlin/dev/seenu/prism/ui/detail/DrilldownCriteriaTest.kt` — update summary expectations for resolved labels.
- `ui/src/test/kotlin/dev/seenu/prism/ui/dashboard/PrismDashboardScreenTest.kt` — screen-level Compose test for mapped table-card headers.
- `ui/src/test/kotlin/dev/seenu/prism/ui/detail/PrismDrilldownRecordsScreenTest.kt` — screen-level Compose test for mapped drilldown table headers.
- `ui/src/test/kotlin/dev/seenu/prism/ui/detail/PrismChartDetailScreenTest.kt` — screen-level Compose test for the drilldown CTA path.
- `ui/src/test/kotlin/dev/seenu/prism/ui/creator/PrismChartCreatorScreenTest.kt` — screen-level Compose test for the creator picker labels.
- `ui/src/main/kotlin/dev/seenu/prism/ui/creator/CreatorColumnPickerSection.kt` — small internal picker/content helper for the creator screen.
- `ui/src/test/kotlin/dev/seenu/prism/ui/TestPrismFixtures.kt` — shared fake Prism-contract setup for UI tests.
- `ui/build.gradle.kts` — add unit-test Compose/Robolectric test setup.
- `sample-charts/build.gradle.kts` — add unit-test Compose/Robolectric/JUnit setup.
- `sample-charts/src/test/kotlin/dev/seenu/prism/sample/charts/ChartsSampleScreenTest.kt` — Compose test proving the sample table renders mapped labels.

---

## Chunk 1: Core column label provider

**Files:**
- Create: `core/src/main/kotlin/dev/seenu/prism/core/labels/ColumnLabelProvider.kt`
- Create: `core/src/main/kotlin/dev/seenu/prism/core/labels/TitleCaseColumnLabelProvider.kt`
- Modify: `core/src/main/kotlin/dev/seenu/prism/core/Prism.kt`
- Create: `core/src/test/kotlin/dev/seenu/prism/core/labels/TitleCaseColumnLabelProviderTest.kt`
- Create: `core/src/test/kotlin/dev/seenu/prism/core/PrismTest.kt`

- [ ] **Step 1: Write the failing tests**

Add tests that prove:
1. snake_case becomes Title Case,
2. single-word columns stay title-cased (`id` → `Id`),
3. leading/consecutive underscores are collapsed,
4. `Prism.resolveColumnLabel()` returns the provider value on the happy path,
5. empty strings and all-underscore strings fall back safely,
6. `Prism.resolveColumnLabel()` falls back to raw names when provider is null,
7. `Prism.resolveColumnLabel()` falls back to raw names when provider throws,
8. `Prism.reset()` restores the default provider.
Use `@BeforeEach`/`@AfterEach` to reset the `Prism` singleton around tests that mutate `columnLabelProvider`.
Use JUnit5 assertions with Kotest assertions where they make the test clearer, matching the existing `:core` test style.

- [ ] **Step 2: Run the targeted tests and confirm they fail**

Run: `./gradlew :core:test --tests dev.seenu.prism.core.labels.TitleCaseColumnLabelProviderTest --tests dev.seenu.prism.core.PrismTest --no-daemon`

Expected: failures for missing types/methods and/or assertion mismatches.

- [ ] **Step 3: Implement the core types**

Add the new provider interface and default implementation in `:core`. Update `Prism` to hold a `@Volatile columnLabelProvider: ColumnLabelProvider?`, reset it in `reset()`, and add the top-level `fun Prism.resolveColumnLabel(tableName, column)` extension with a `logger.warn(...)` on provider exceptions and fallback to the raw column name.
Add full KDoc for every new public API in this chunk: summary, params, return, throws, and explicit `@see`/`@sample` tags where applicable.

- [ ] **Step 4: Run the core tests until green**

Run: `./gradlew :core:test --tests dev.seenu.prism.core.labels.TitleCaseColumnLabelProviderTest --tests dev.seenu.prism.core.PrismTest --no-daemon`

Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add core/src/main/kotlin/dev/seenu/prism/core/labels core/src/main/kotlin/dev/seenu/prism/core/Prism.kt core/src/test/kotlin/dev/seenu/prism/core/labels core/src/test/kotlin/dev/seenu/prism/core/PrismTest.kt
git commit -m "feat: add column label provider core contract"
```

## Chunk 2: Table chart label wiring

**Files:**
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/table/PrismTableChart.kt`
- Modify: `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/table/PrismTableChartRenderingTest.kt`
- Modify: `ui/src/main/kotlin/dev/seenu/prism/ui/dashboard/PrismDashboardScreen.kt`
- Modify: `ui/src/main/kotlin/dev/seenu/prism/ui/detail/PrismDrilldownRecordsScreen.kt`
- Modify: `ui/src/main/kotlin/dev/seenu/prism/ui/detail/PrismChartDetailScreen.kt`
- Modify: `ui/build.gradle.kts`
- Modify: `sample-charts/src/main/kotlin/dev/seenu/prism/sample/charts/ChartsSampleScreen.kt`
- Modify: `sample-charts/build.gradle.kts`
- Create: `sample-charts/src/test/kotlin/dev/seenu/prism/sample/charts/ChartsSampleScreenTest.kt`
- Create: `ui/src/test/kotlin/dev/seenu/prism/ui/TestPrismFixtures.kt`

- [ ] **Step 1: Write the failing UI test**

Update the table chart rendering test so one case renders the chart with a mapped header label and asserts the mapped label is displayed instead of the raw column name, and a second case leaves `columnLabel` unset to confirm the default identity lambda still renders raw headers. Use only fake `RecordTablePage` fixtures; `PrismTableChart` is parameter-driven and doesn't need `Prism` singleton setup.

- [ ] **Step 2: Run the targeted UI chart test and confirm it fails**

Run: `./gradlew :ui-charts:testDebugUnitTest --tests dev.seenu.prism.ui.charts.table.PrismTableChartRenderingTest --no-daemon`

Expected: assertion failure because the chart still prints raw column names.

- [ ] **Step 3: Wire the label lambda through the table chart**

Add a `columnLabel: (String) -> String` parameter to `PrismTableChart` with a default identity lambda (`{ it }`) and use it for the header row only. Keep the row data untouched; those are record values, not column names.
Update the `PrismTableChart` KDoc to describe the new label callback.

- [ ] **Step 4: Pass the resolver from dashboard, detail, drilldown, and sample screens**

Update the table-chart call sites in the `ChartCard` branch of `PrismDashboardScreen.kt`, the drilldown records screen, chart detail, and the sample screen to pass `Prism.resolveColumnLabel(tableName, column)` through a closure that captures the current table name.
For `ChartsSampleScreen.kt`, use a local `SAMPLE_TABLE_NAME` constant, pass `columnLabel = { column -> Prism.resolveColumnLabel(SAMPLE_TABLE_NAME, column) }` into `PrismTableChart`, and rename the table-section columns and row-map keys to snake_case so the sample still renders values under the mapped headers.
`DashboardViewModel.kt` stays unchanged; the dashboard screen handles label mapping at render time.

- [ ] **Step 5: Add the unit-test Compose setup to `:ui` and `:sample-charts`**

Update `ui/build.gradle.kts` and `sample-charts/build.gradle.kts` with the `:ui-charts`-style unit-test setup: `android { testOptions { unitTests { isIncludeAndroidResources = true; all { useJUnitPlatform() } } } }`, plus `testImplementation(libs.junit5.api)`, `testRuntimeOnly(libs.junit5.engine)`, `testRuntimeOnly(libs.junit5.vintage.engine)`, `testImplementation(platform(libs.compose.bom))`, `testImplementation(libs.compose.ui.test.junit4)`, `testImplementation(libs.robolectric)`, and `testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.11.4")` in both modules.

- [ ] **Step 6: Add dashboard and drilldown-records screen tests**

Add `ui/src/test/kotlin/dev/seenu/prism/ui/dashboard/PrismDashboardScreenTest.kt` to assert a table card shows mapped headers, and `ui/src/test/kotlin/dev/seenu/prism/ui/detail/PrismDrilldownRecordsScreenTest.kt` to assert the drilldown table headers use mapped labels. Use `TestPrismFixtures.kt` to initialize `Prism` with fake `AnalyticsDataSource`, `ChartConfigStore`, and `SchemaProvider` implementations, call `Prism.reset()` around each test, and call `waitForIdle()` before asserting so the singleton doesn’t leak state.

- [ ] **Step 7: Run the UI chart tests and relevant UI compilation**

Run:
`./gradlew :ui-charts:testDebugUnitTest :ui:testDebugUnitTest :ui:compileDebugKotlin --no-daemon`

Expected: PASS. If `PrismTableChart` Paparazzi snapshots exist in `:ui-charts`, refresh them with `./gradlew :ui-charts:recordPaparazziDebug` and commit the updated snapshots alongside the code change so the header-label rendering change is captured. Otherwise, note that no snapshot is maintained for this component yet.

- [ ] **Step 8: Add and run the sample Compose test**

Add `sample-charts/src/test/kotlin/dev/seenu/prism/sample/charts/ChartsSampleScreenTest.kt` to render `ChartsSampleScreen()` and assert the sample table shows the expected title-cased headers (for example, `Transaction Date`, `Payment Status`) after the snake_case fixture update. Then record the Paparazzi snapshot with `./gradlew :sample-charts:recordPaparazziDebug` and commit the snapshot alongside the code change to capture the mapped-header rendering visually.

Run: `./gradlew :sample-charts:testDebugUnitTest --no-daemon`

Expected: PASS, with the sample table headers visibly mapped and the Paparazzi snapshot recorded.

- [ ] **Step 9: Verify the sample demo compiles with mapped labels**

Run: `./gradlew :sample-charts:compileDebugKotlin --no-daemon`

Expected: PASS.

- [ ] **Step 10: Commit**

```bash
git add ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/table/PrismTableChart.kt ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/table/PrismTableChartRenderingTest.kt ui/src/main/kotlin/dev/seenu/prism/ui/dashboard/PrismDashboardScreen.kt ui/src/main/kotlin/dev/seenu/prism/ui/detail/PrismDrilldownRecordsScreen.kt ui/src/main/kotlin/dev/seenu/prism/ui/detail/PrismChartDetailScreen.kt ui/src/test/kotlin/dev/seenu/prism/ui/dashboard/PrismDashboardScreenTest.kt ui/src/test/kotlin/dev/seenu/prism/ui/detail/PrismDrilldownRecordsScreenTest.kt ui/src/test/kotlin/dev/seenu/prism/ui/TestPrismFixtures.kt ui/build.gradle.kts sample-charts/build.gradle.kts sample-charts/src/main/kotlin/dev/seenu/prism/sample/charts/ChartsSampleScreen.kt sample-charts/src/test/kotlin/dev/seenu/prism/sample/charts/ChartsSampleScreenTest.kt
git commit -m "feat: resolve table chart column labels in ui"
```

## Chunk 3: UI label resolution and creator mapping

**Files:**
- Modify: `ui/src/main/kotlin/dev/seenu/prism/ui/detail/DrilldownCriteria.kt`
- Modify: `ui/src/main/kotlin/dev/seenu/prism/ui/detail/PrismChartDetailScreen.kt`
- Modify: `ui/src/main/kotlin/dev/seenu/prism/ui/creator/PrismChartCreatorScreen.kt`
- Modify: `ui/src/test/kotlin/dev/seenu/prism/ui/detail/DrilldownCriteriaTest.kt`
- Create: `ui/src/test/kotlin/dev/seenu/prism/ui/detail/PrismChartDetailScreenTest.kt`
- Create: `ui/src/main/kotlin/dev/seenu/prism/ui/creator/CreatorColumnPickerSection.kt`
- Create or modify: `ui/src/test/kotlin/dev/seenu/prism/ui/creator/PrismChartCreatorScreenTest.kt`

- [ ] **Step 1: Write the failing tests**

Adjust `DrilldownCriteriaTest.kt` so `summaryText` uses the resolved column label for `fromSelection()`, `fromXAxisValue()`, and `fromRow()`. Use immutable `TestPrismFixtures.create*Label(...)` helpers (e.g., `TestPrismFixtures.createTitleCaseProvider()`) or inline label functions directly in the test without singleton setup—`DrilldownCriteria` is a pure data class and doesn't depend on `Prism.schemaProvider`. Extract a `CreatorScreenContent(tableName: String, columns: List<ColumnSchema>, selectedXColumn: ColumnSchema?, selectedYColumn: ColumnSchema?, onXColumnSelected: (ColumnSchema) -> Unit, onYColumnSelected: (ColumnSchema) -> Unit, columnLabel: (String) -> String = { it })` wrapper composable in `PrismChartCreatorScreen.kt` (keeping it internal to the file), plus a `CreatorColumnPickerSection(tableName, columns, selectedXColumn, selectedYColumn, onXColumnSelected, onYColumnSelected, columnLabel)` helper in `CreatorColumnPickerSection.kt`. Add a `ui/src/test/kotlin/dev/seenu/prism/ui/creator/PrismChartCreatorScreenTest.kt` screen-level Compose test that renders the wrapper with a fixed snake_case column fixture, asserts mapped labels are displayed instead of raw column names, and verifies the callbacks still receive the raw `columnName` values.

- [ ] **Step 2: Run the focused UI tests and confirm they fail**

Run: `./gradlew :ui:testDebugUnitTest --tests dev.seenu.prism.ui.detail.DrilldownCriteriaTest --tests dev.seenu.prism.ui.creator.PrismChartCreatorScreenTest --no-daemon`

Expected: failure because summary text still uses raw column names.

- [ ] **Step 3: Update drilldown criteria and creator picker rendering**

Add `xAxisColumnLabel: String` to `DrilldownCriteria`, update `summaryText` to use it, and update `fromSelection()`, `fromXAxisValue()`, and `fromRow()` to pass a resolved `columnLabel` parameter to `summaryText()`. In `PrismChartCreatorScreen.kt`, replace the main content with a call to `CreatorScreenContent(tableName = selectedTable.tableName, columns = columns, selectedXColumn = selectedXColumn, selectedYColumn = selectedYColumn, onXColumnSelected = { ... }, onYColumnSelected = { ... }, columnLabel = { Prism.resolveColumnLabel(selectedTable.tableName, it) })`. Inside `CreatorScreenContent`, render the table preview using the passed `columnLabel` parameter to map header labels, and render the column-picker using the mapped labels for display while keeping the raw `columnName` as the callback value. Keep `CreatorColumnPickerSection` as a pure composable helper so it can be tested in isolation.

- [ ] **Step 4: Update detail screen wiring**

Verify `PrismChartDetailScreen.kt` still shows the mapped-label drilldown CTA for line/bar/pie selections, and that the TABLE row-selection path shows a row-based CTA with the resolved x-axis label. Add `ui/src/test/kotlin/dev/seenu/prism/ui/detail/PrismChartDetailScreenTest.kt` to render a detail screen using `TestPrismFixtures.kt`, assert the line/bar/pie CTA uses the mapped label, tap the row tagged by the fixture (for example, `drilldown-row-0`), and assert the row-based CTA text includes the mapped label.

- [ ] **Step 5: Run the full targeted verification sweep**

Run:
`./gradlew :core:test :ui-charts:testDebugUnitTest :ui:testDebugUnitTest :ui:compileDebugKotlin :sample-charts:testDebugUnitTest :sample-charts:compileDebugKotlin --no-daemon`

Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add ui/src/main/kotlin/dev/seenu/prism/ui/detail/DrilldownCriteria.kt ui/src/main/kotlin/dev/seenu/prism/ui/detail/PrismChartDetailScreen.kt ui/src/main/kotlin/dev/seenu/prism/ui/creator/PrismChartCreatorScreen.kt ui/src/main/kotlin/dev/seenu/prism/ui/creator/CreatorColumnPickerSection.kt ui/src/test/kotlin/dev/seenu/prism/ui/detail/DrilldownCriteriaTest.kt ui/src/test/kotlin/dev/seenu/prism/ui/detail/PrismChartDetailScreenTest.kt ui/src/test/kotlin/dev/seenu/prism/ui/creator/PrismChartCreatorScreenTest.kt
git commit -m "feat: map axis labels across Prism ui"
```
