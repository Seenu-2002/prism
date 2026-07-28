# Date Filter + List Jank Fix Implementation Plan

> **For agentic workers:** REQUIRED: Use superpowers:subagent-driven-development (if subagents available) or superpowers:executing-plans to implement this plan. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make DATE filters work correctly for timestamp-backed columns (like `expenses.date`) and remove first-render list jank caused by expensive UI-thread formatting on large datasets.

**Architecture:** The DATE fix is a db-room translation change: DATE `EQUALS`/`NOT_EQUALS` will be translated as day-range SQL instead of raw scalar equality so epoch timestamps with time-of-day still match the selected day. The jank fix is a UI formatting-path refactor: build per-table/per-column display format resolvers once and reuse them in dashboard/detail/drilldown table rendering, eliminating repeated schema scans and heavy per-cell work during composition.

**Tech Stack:** Kotlin, Jetpack Compose, Room/SQLite, Coroutines, JUnit/Robolectric.

---

## Chunk 1: Fix DATE filter behavior for timestamp columns

### Task 1: Add failing db-room regression tests for DATE equality semantics

**Files:**
- Modify: `db-room/src/test/kotlin/dev/seenu/prism/db/room/RoomAnalyticsDataSourceFilterExpressionTest.kt`

- [ ] **Step 1: Write failing test for DATE EQUALS day matching**

Add a new in-memory test table with a DATE-like `INTEGER` column containing multiple timestamps on the same calendar day and adjacent days. Assert `Filter(date, EQUALS, "<dayStartMillis>")` returns all rows from that day, not only exact midnight.

- [ ] **Step 2: Write failing test for DATE NOT_EQUALS day exclusion**

Assert `Filter(date, NOT_EQUALS, "<dayStartMillis>")` excludes rows from that day and keeps rows outside the day.

- [ ] **Step 3: Run tests to verify RED**

Run:  
`java -classpath gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain :db-room:test --tests "dev.seenu.prism.db.room.RoomAnalyticsDataSourceFilterExpressionTest"`

Expected: new DATE tests fail with current `=` / `!=` behavior.

### Task 2: Implement type-aware DATE SQL translation

**Files:**
- Modify: `db-room/src/main/kotlin/dev/seenu/prism/db/room/FilterExpressionSqlTranslator.kt`
- Modify: `db-room/src/main/kotlin/dev/seenu/prism/db/room/RoomAnalyticsDataSource.kt`

- [ ] **Step 1: Extend SQL translator API to accept column-type resolver**

Update `toSqlFilterFragment(...)`/`buildFilterClause(...)` to optionally resolve column type for each `Filter.column`.

- [ ] **Step 2: Implement DATE operator translation**

For `PrismColumnType.DATE`:
1. `EQUALS` -> `column >= ? AND column < ?` (start-of-day inclusive, next-day exclusive)  
2. `NOT_EQUALS` -> `column < ? OR column >= ?`  
3. keep current behavior for other operators (`>`, `<`, null checks, contains).

- [ ] **Step 3: Wire schema-derived type resolver from RoomAnalyticsDataSource**

Pass a resolver backed by discovered `TableSchema.columns` when building chart and record queries.

- [ ] **Step 4: Run tests to verify GREEN**

Run:  
`java -classpath gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain :db-room:test --tests "dev.seenu.prism.db.room.RoomAnalyticsDataSourceFilterExpressionTest"`

Expected: DATE regression tests pass.

- [ ] **Step 5: Commit**

```bash
git add db-room/src/main/kotlin/dev/seenu/prism/db/room/FilterExpressionSqlTranslator.kt \
        db-room/src/main/kotlin/dev/seenu/prism/db/room/RoomAnalyticsDataSource.kt \
        db-room/src/test/kotlin/dev/seenu/prism/db/room/RoomAnalyticsDataSourceFilterExpressionTest.kt
git commit -m "Fix DATE filter equality semantics for timestamp columns"
```

---

## Chunk 2: Remove initial list-screen frame drops

### Task 3: Add failing perf-oriented functional tests around formatting pipeline

**Files:**
- Create: `ui/src/test/kotlin/dev/seenu/prism/ui/formatting/TableCellDisplayFormatterTest.kt`
- Modify: `ui/src/test/kotlin/dev/seenu/prism/ui/dashboard/PrismDashboardScreenTest.kt` (if needed)

- [ ] **Step 1: Write failing tests for reusable column-type lookup and formatting**

Create tests that validate:
1. formatter resolves schema type once per column map build,  
2. formatter output matches current `UiDisplayValueResolver` behavior for DATE/NUMBER/TEXT,  
3. unknown columns/tables degrade gracefully to raw values.

- [ ] **Step 2: Run tests to verify RED**

Run:  
`java -classpath gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain :ui:testDebugUnitTest --tests "dev.seenu.prism.ui.formatting.TableCellDisplayFormatterTest"`

Expected: fails before new formatter exists.

### Task 4: Introduce cached table-cell formatter and wire it into table screens

**Files:**
- Create: `ui/src/main/kotlin/dev/seenu/prism/ui/formatting/TableCellDisplayFormatter.kt`
- Modify: `ui/src/main/kotlin/dev/seenu/prism/ui/dashboard/PrismDashboardScreen.kt`
- Modify: `ui/src/main/kotlin/dev/seenu/prism/ui/detail/PrismChartDetailScreen.kt`
- Modify: `ui/src/main/kotlin/dev/seenu/prism/ui/detail/PrismDrilldownRecordsScreen.kt`

- [ ] **Step 1: Implement formatter builder with precomputed column-type map**

Build a reusable formatter factory:
`buildTableCellFormatter(schemas, tableName): (columnName, rawValue) -> String?`  
that avoids repeated full-schema scans for every cell.

- [ ] **Step 2: Replace per-cell UiDisplayValueResolver calls with cached formatter**

In dashboard/detail/drilldown table rendering, build formatter once via `remember(schemas, tableName)` and reuse in `PrismTableChart(cellValue = ...)`.

- [ ] **Step 3: Keep behavior identical**

Ensure null placeholder behavior (`null -> UI placeholder`) and unknown-column fallback stay unchanged.

- [ ] **Step 4: Run tests to verify GREEN**

Run:  
`java -classpath gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain :ui:testDebugUnitTest --tests "dev.seenu.prism.ui.formatting.*" --tests "dev.seenu.prism.ui.dashboard.PrismDashboardScreenTest" --tests "dev.seenu.prism.ui.detail.PrismDrilldownRecordsScreenTest" --tests "dev.seenu.prism.ui.detail.PrismChartDetailScreenTest"`

Expected: all pass with unchanged UI semantics.

- [ ] **Step 5: Commit**

```bash
git add ui/src/main/kotlin/dev/seenu/prism/ui/formatting/TableCellDisplayFormatter.kt \
        ui/src/main/kotlin/dev/seenu/prism/ui/dashboard/PrismDashboardScreen.kt \
        ui/src/main/kotlin/dev/seenu/prism/ui/detail/PrismChartDetailScreen.kt \
        ui/src/main/kotlin/dev/seenu/prism/ui/detail/PrismDrilldownRecordsScreen.kt \
        ui/src/test/kotlin/dev/seenu/prism/ui/formatting/TableCellDisplayFormatterTest.kt
git commit -m "Reduce table-render jank with cached cell formatter pipeline"
```

---

## Chunk 3: Validate user-visible behavior in sample app path

### Task 5: Verify expense DATE filter flow and large-list rendering behavior

**Files:**
- No new code required; verification pass

- [ ] **Step 1: Run focused DATE filter UI tests**

Run:  
`java -classpath gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain :ui:testDebugUnitTest --tests "dev.seenu.prism.ui.creator.PrismChartFilterEditorScreenTest"`

- [ ] **Step 2: Run db-room filter tests**

Run:  
`java -classpath gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain :db-room:test --tests "dev.seenu.prism.db.room.RoomAnalyticsDataSourceFilterExpressionTest"`

- [ ] **Step 3: Run targeted UI suite for dashboard/detail list paths**

Run:  
`java -classpath gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain :ui:testDebugUnitTest --tests "dev.seenu.prism.ui.dashboard.*" --tests "dev.seenu.prism.ui.detail.*"`

- [ ] **Step 4: Commit verification-only doc note (if needed)**

If behavior notes are added to existing docs/comments, commit with a docs-oriented message; otherwise skip.

---

## Risks / Guardrails

- DATE equality semantics must remain backward-compatible for non-DATE columns.
- Do not move business state into `:ui-charts`; keep optimization inside `:ui` formatting layer.
- Keep type safety and sealed-result behavior unchanged.
- Avoid broad try/catch additions; preserve existing explicit error paths.

## Out of Scope

- New filter operators (e.g., `BETWEEN`, `IN`)
- Full macrobenchmark module setup
- Query planner/index management for host app tables
