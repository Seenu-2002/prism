# Chart Filters Implementation Plan

> **For agentic workers:** REQUIRED: Use superpowers:subagent-driven-development (if subagents available) or superpowers:executing-plans to implement this plan. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add nested AND/OR filter support to chart configs, with a reusable editor in `:ui`, canonical serialization in `:core`, and SQL translation in `:db-room`.

**Architecture:** Keep the persisted chart-config model as the source of truth and normalize legacy flat filters into a canonical recursive tree before preview/save/query. The UI will edit a separate draft tree with path-based actions, while `:db-room` will translate the canonical tree into parameterized SQLite WHERE clauses. Existing flat configs remain readable; nested configs are saved canonically.

**Tech Stack:** Kotlin, kotlinx.serialization, Compose Material3, ViewModel/StateFlow, SQLite parameter binding, JUnit 5, Kotest, Robolectric.

---

## Chunk 1: Core filter tree and compatibility

**Files:**
- Modify: `core/src/main/kotlin/dev/seenu/prism/core/query/Filter.kt`
- Create: `core/src/main/kotlin/dev/seenu/prism/core/query/FilterTree.kt`
- Create: `core/src/main/kotlin/dev/seenu/prism/core/query/ChartConfigExtensions.kt`
- Create: `core/src/main/kotlin/dev/seenu/prism/core/query/FilterTreeJson.kt`
- Modify: `core/src/main/kotlin/dev/seenu/prism/core/model/ChartConfig.kt`
- Modify: `core/src/main/kotlin/dev/seenu/prism/core/query/ChartQuery.kt`
- Modify: `core/src/main/kotlin/dev/seenu/prism/core/query/RecordQuery.kt`
- Create: `core/src/test/kotlin/dev/seenu/prism/core/query/FilterTreeSerializationTest.kt`
- Create: `core/src/test/kotlin/dev/seenu/prism/core/model/ChartConfigTest.kt`
- Create: `core/src/test/kotlin/dev/seenu/prism/core/query/ChartQueryTest.kt`
- Modify: `core/src/test/kotlin/dev/seenu/prism/core/query/RecordQueryTest.kt`

- [ ] **Step 1: Write the failing tests**

Add tests for:
- canonical root shape (`null` or `FilterGroup` only)
- legacy `filters`-only configs normalizing to an `AND` tree
- mixed `filters` + `filterExpression` preferring `filterExpression`
- polymorphic JSON for rule/group nodes
- serialization failure path for malformed payloads

- [ ] **Step 2: Run the tests to verify they fail**

Run: `./gradlew :core:test --tests "dev.seenu.prism.core.query.*" --tests "dev.seenu.prism.core.model.ChartConfigTest"`
Expected: failures for missing recursive model / compatibility behavior.

- [ ] **Step 3: Implement the minimal core changes**

Add `FilterExpression`, `FilterGroupOperator`, and `FilterGroup` in `FilterTree.kt`; add canonicalization helpers in `ChartConfigExtensions.kt`; add the shared JSON configuration in `FilterTreeJson.kt`; and thread `filterExpression` through `ChartConfig`, `ChartQuery`, and `RecordQuery`. Keep the existing `Filter` leaf type, and apply the legacy mirroring rules exactly as defined in the spec.

- [ ] **Step 3a: Update public API KDoc**

Document the new core types and the canonicalization/migration behavior so the public contract stays self-describing.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `./gradlew :core:test`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add core/src/main/kotlin/dev/seenu/prism/core/query/Filter.kt \
  core/src/main/kotlin/dev/seenu/prism/core/query/FilterTree.kt \
  core/src/main/kotlin/dev/seenu/prism/core/query/FilterTreeJson.kt \
  core/src/main/kotlin/dev/seenu/prism/core/model/ChartConfig.kt \
  core/src/main/kotlin/dev/seenu/prism/core/query/ChartQuery.kt \
  core/src/main/kotlin/dev/seenu/prism/core/query/RecordQuery.kt \
  core/src/main/kotlin/dev/seenu/prism/core/query/ChartConfigExtensions.kt \
  core/src/test/kotlin/dev/seenu/prism/core/query/FilterTreeSerializationTest.kt \
  core/src/test/kotlin/dev/seenu/prism/core/model/ChartConfigTest.kt \
  core/src/test/kotlin/dev/seenu/prism/core/query/ChartQueryTest.kt \
  core/src/test/kotlin/dev/seenu/prism/core/query/RecordQueryTest.kt
git commit -m "feat: add recursive chart filter core model"
```

---

## Chunk 2: Creator filter editor and draft validation

**Files:**
- Modify: `ui/src/main/kotlin/dev/seenu/prism/ui/creator/ChartCreatorViewModel.kt`
- Modify: `ui/src/main/kotlin/dev/seenu/prism/ui/creator/PrismChartCreatorScreen.kt`
- Create: `ui/src/main/kotlin/dev/seenu/prism/ui/creator/filter/FilterDraftModels.kt`
- Create: `ui/src/main/kotlin/dev/seenu/prism/ui/creator/filter/FilterBuilderSection.kt`
- Create: `ui/src/main/kotlin/dev/seenu/prism/ui/creator/filter/FilterDraftPath.kt`
- Create: `ui/src/test/kotlin/dev/seenu/prism/ui/creator/filter/FilterBuilderSectionTest.kt`
- Modify: `ui/src/test/kotlin/dev/seenu/prism/ui/creator/PrismChartCreatorScreenTest.kt`
- Modify: `ui/src/test/kotlin/dev/seenu/prism/ui/creator/ChartCreatorViewModelTest.kt`

- [ ] **Step 1: Write the failing tests**

Cover:
- draft rule/group creation and deletion
- root draft created from `null`
- table switch resets the draft
- schema refresh revalidates existing drafts
- stale/missing column errors disable save and preview
- invalid/stale nodes render inline error text in the filter builder
- no reorder behavior in v1
- path helpers correctly resolve nested add/update/remove targets

- [ ] **Step 2: Run the tests to verify they fail**

Run: `./gradlew :ui:testDebugUnitTest --tests "dev.seenu.prism.ui.creator.*"`
Expected: failures for missing draft state/action handling.

- [ ] **Step 3: Implement the creator draft model and UI**

Add the draft DTOs, path-based actions, validation state, and a stateless filter builder section. Normalize the draft into the canonical tree only when previewing or saving.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `./gradlew :ui:testDebugUnitTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add ui/src/main/kotlin/dev/seenu/prism/ui/creator/ChartCreatorViewModel.kt \
  ui/src/main/kotlin/dev/seenu/prism/ui/creator/PrismChartCreatorScreen.kt \
  ui/src/main/kotlin/dev/seenu/prism/ui/creator/filter/FilterDraftModels.kt \
  ui/src/main/kotlin/dev/seenu/prism/ui/creator/filter/FilterBuilderSection.kt \
  ui/src/main/kotlin/dev/seenu/prism/ui/creator/filter/FilterDraftPath.kt \
  ui/src/test/kotlin/dev/seenu/prism/ui/creator/filter/FilterBuilderSectionTest.kt \
  ui/src/test/kotlin/dev/seenu/prism/ui/creator/PrismChartCreatorScreenTest.kt \
  ui/src/test/kotlin/dev/seenu/prism/ui/creator/ChartCreatorViewModelTest.kt
git commit -m "feat: add chart filter builder editor"
```

---

## Chunk 3: Query translation and drilldown integration

**Files:**
- Modify: `ui/src/main/kotlin/dev/seenu/prism/ui/detail/DrilldownCriteria.kt`
- Modify: `ui/src/main/kotlin/dev/seenu/prism/ui/detail/PrismChartDetailScreen.kt`
- Modify: `ui/src/main/kotlin/dev/seenu/prism/ui/detail/PrismDrilldownRecordsScreen.kt`
- Modify: `ui/src/main/kotlin/dev/seenu/prism/ui/table/TableRecordQueries.kt`
- Modify: `db-room/src/main/kotlin/dev/seenu/prism/db/room/RoomAnalyticsDataSource.kt`
- Modify: `db-room/src/main/kotlin/dev/seenu/prism/db/room/RoomChartConfigStore.kt`
- Create: `db-room/src/main/kotlin/dev/seenu/prism/db/room/query/FilterExpressionSqlTranslator.kt`
- Create: `db-room/src/test/kotlin/dev/seenu/prism/db/room/query/FilterExpressionSqlTranslatorTest.kt`
- Modify: `db-room/src/test/kotlin/dev/seenu/prism/db/room/RoomAnalyticsDataSourceChartMappingTest.kt`
- Create: `db-room/src/test/kotlin/dev/seenu/prism/db/room/RoomChartConfigStoreTest.kt`
- Modify: `db-room/src/test/kotlin/dev/seenu/prism/db/room/RoomAnalyticsDataSourceRecordsTest.kt`
- Modify: `ui/src/test/kotlin/dev/seenu/prism/ui/detail/DrilldownCriteriaTest.kt`
- Modify: `ui/src/test/kotlin/dev/seenu/prism/ui/detail/PrismChartDetailScreenTest.kt`
- Modify: `ui/src/test/kotlin/dev/seenu/prism/ui/detail/PrismDrilldownRecordsScreenTest.kt`
- Create: `sample-app/src/test/kotlin/dev/seenu/prism/sample/app/ChartFilterIntegrationTest.kt`

- [ ] **Step 1: Write the failing tests**

Cover:
- recursive SQL translation with grouped parentheses
- parameter ordering for nested rules
- legacy flat filters and mixed payloads
- drilldown composition: saved tree AND selected point filter
- chart-query preview path using the same recursive tree as records
- date/number/boolean binding rules
- canonical config-store round trips
- malformed persisted payloads skipped/logged on read, encode failures returned as `PrismResult.Error`
- empty groups rejected, single-child groups preserved, unknown operators rejected
- sample-app end-to-end coverage for a saved filtered chart and drilldown path

- [ ] **Step 2: Run the tests to verify they fail**

Run: `./gradlew :db-room:test :ui:testDebugUnitTest :sample-app:testDebugUnitTest --tests "dev.seenu.prism.db.room.*" --tests "dev.seenu.prism.ui.detail.*" --tests "dev.seenu.prism.sample.app.*"`
Expected: failures for missing translator / integration behavior.

- [ ] **Step 3: Implement the SQL translator and integration wiring**

Translate the canonical tree recursively, keep query parameters bound, and ensure chart preview, drilldown, and table queries all use `filterExpression` rather than re-flattening. Compose the final drilldown `RecordQuery` in `DrilldownCriteria.toRecordQuery(...)` by AND-ing the saved canonical tree with the selection filter and writing the result to `RecordQuery.filterExpression` before handing it to `RoomAnalyticsDataSource.queryRecords(...)`.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `./gradlew :db-room:test :ui:testDebugUnitTest :sample-app:testDebugUnitTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add ui/src/main/kotlin/dev/seenu/prism/ui/detail/DrilldownCriteria.kt \
  ui/src/main/kotlin/dev/seenu/prism/ui/detail/PrismChartDetailScreen.kt \
  ui/src/main/kotlin/dev/seenu/prism/ui/detail/PrismDrilldownRecordsScreen.kt \
  ui/src/main/kotlin/dev/seenu/prism/ui/table/TableRecordQueries.kt \
  db-room/src/main/kotlin/dev/seenu/prism/db/room/RoomAnalyticsDataSource.kt \
  db-room/src/main/kotlin/dev/seenu/prism/db/room/RoomChartConfigStore.kt \
  db-room/src/main/kotlin/dev/seenu/prism/db/room/query/FilterExpressionSqlTranslator.kt \
  db-room/src/test/kotlin/dev/seenu/prism/db/room/query/FilterExpressionSqlTranslatorTest.kt \
  db-room/src/test/kotlin/dev/seenu/prism/db/room/RoomChartConfigStoreTest.kt \
  db-room/src/test/kotlin/dev/seenu/prism/db/room/RoomAnalyticsDataSourceRecordsTest.kt \
  ui/src/test/kotlin/dev/seenu/prism/ui/detail/DrilldownCriteriaTest.kt \
  ui/src/test/kotlin/dev/seenu/prism/ui/detail/PrismChartDetailScreenTest.kt \
  ui/src/test/kotlin/dev/seenu/prism/ui/detail/PrismDrilldownRecordsScreenTest.kt \
  sample-app/src/test/kotlin/dev/seenu/prism/sample/app/ChartFilterIntegrationTest.kt
git commit -m "feat: wire chart filters through queries and drilldown"
```
