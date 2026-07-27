# Chart Creator, Dashboard, Detail UI Polish Implementation Plan

> **For agentic workers:** REQUIRED: Use superpowers:subagent-driven-development (if subagents available) or superpowers:executing-plans to implement this plan. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make selection states obvious and consistent, improve creator aesthetics, and make filters intuitive across Creator, Dashboard, and Detail without changing filter/query semantics.

**Architecture:** Keep all behavior changes in `:ui` and reuse the existing state/data flow (`ChartCreatorViewModel`, dashboard/detail view models, and canonical filter pipeline). Introduce small shared UI primitives for selected-surface behavior and filter group header composition to avoid duplicated styling logic. Preserve existing module boundaries and existing filter semantics from `:core`/`:db-room`.

**Tech Stack:** Kotlin, Jetpack Compose Material3, existing Prism `:ui` architecture, JUnit5/Compose tests/Paparazzi-compatible unit tests.

---

## File Structure Map

- **Modify:** `ui/src/main/kotlin/dev/seenu/prism/ui/creator/PrismChartCreatorScreen.kt`  
  Responsibility: creator layout hierarchy, section cards, selected-state rendering, filter-section visibility/placeholder.
- **Modify:** `ui/src/main/kotlin/dev/seenu/prism/ui/creator/CreatorColumnPickerSection.kt`  
  Responsibility: axis selectors with explicit selected-state visuals.
- **Modify:** `ui/src/main/kotlin/dev/seenu/prism/ui/creator/filter/FilterBuilderSection.kt`  
  Responsibility: guided filter UX text/actions, nesting readability affordances.
- **Create:** `ui/src/main/kotlin/dev/seenu/prism/ui/common/SelectionVisualSpec.kt`  
  Responsibility: centralized selected-state token values.
- **Create:** `ui/src/main/kotlin/dev/seenu/prism/ui/common/SelectableCardSurface.kt`  
  Responsibility: reusable selected/unselected card shell and selectable semantics.
- **Create:** `ui/src/main/kotlin/dev/seenu/prism/ui/creator/CreatorSections.kt`  
  Responsibility: extracted creator section composables (Basics, Axes/Aggregation, Filters, Preview, Actions) to keep `PrismChartCreatorScreen.kt` focused.
- **Create:** `ui/src/main/kotlin/dev/seenu/prism/ui/creator/filter/FilterGroupHeaderRow.kt`  
  Responsibility: consistent group header row for Match ALL/ANY + add/remove actions.
- **Modify:** `ui/src/main/kotlin/dev/seenu/prism/ui/dashboard/PrismDashboardScreen.kt`  
  Responsibility: selected chart card visual treatment and layout rhythm alignment.
- **Modify:** `ui/src/main/kotlin/dev/seenu/prism/ui/detail/PrismChartDetailScreen.kt`  
  Responsibility: selected datapoint summary visual hierarchy alignment.
- **Modify tests:**  
  - `ui/src/test/kotlin/dev/seenu/prism/ui/creator/PrismChartCreatorScreenTest.kt`  
  - `ui/src/test/kotlin/dev/seenu/prism/ui/creator/filter/FilterBuilderSectionTest.kt`  
  - `ui/src/test/kotlin/dev/seenu/prism/ui/dashboard/PrismDashboardScreenTest.kt`  
  - `ui/src/test/kotlin/dev/seenu/prism/ui/detail/PrismChartDetailScreenTest.kt`  
  Responsibility: selected-state and filter-UX assertions, accessibility semantics checks.

---

## Chunk 1: Creator selected states + visual hierarchy

### Task 1: Add shared selection UI primitives

**Files:**
- Create: `ui/src/main/kotlin/dev/seenu/prism/ui/common/SelectionVisualSpec.kt`
- Create: `ui/src/main/kotlin/dev/seenu/prism/ui/common/SelectableCardSurface.kt`
- Create test: `ui/src/test/kotlin/dev/seenu/prism/ui/common/SelectableCardSurfaceTest.kt`

- [ ] **Step 1: Write failing tests for `SelectableCardSurface` semantics contract**

Add tests asserting:
- selected clickable controls expose selected semantics,
- non-selected controls do not,
- selected non-clickable variant does **not** expose selectable semantics and does **not** render check icon.

- [ ] **Step 2: Run `SelectableCardSurface` tests to confirm failure**

Run: `java -classpath gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain :ui:test --tests "dev.seenu.prism.ui.common.SelectableCardSurfaceTest"`  
Expected: FAIL on missing selected-state assertions/components.

- [ ] **Step 3: Implement `SelectionVisualSpec`**

Define constants/contracts for:
- selected container color role,
- selected border width,
- selected corner shape,
- selected typography weight,
- check-icon display policy (clickable + selected only).

- [ ] **Step 4: Implement `SelectableCardSurface`**

Create reusable wrapper with:
- `selected: Boolean`
- `onClick: (() -> Unit)?`
- selected semantics when clickable
- check icon shown only when clickable + selected

- [ ] **Step 5: Re-run `SelectableCardSurface` tests**

Run same command as Step 2.  
Expected: PASS for new semantics contract assertions.

- [ ] **Step 6: Commit shared selection primitives**

```bash
git add ui/src/main/kotlin/dev/seenu/prism/ui/common/SelectionVisualSpec.kt ui/src/main/kotlin/dev/seenu/prism/ui/common/SelectableCardSurface.kt ui/src/test/kotlin/dev/seenu/prism/ui/common/SelectableCardSurfaceTest.kt
git commit -m "feat(ui): add shared selected-state surface primitives"
```

### Task 2: Rework creator layout and explicit selected states

**Files:**
- Modify: `ui/src/main/kotlin/dev/seenu/prism/ui/creator/PrismChartCreatorScreen.kt`
- Modify: `ui/src/main/kotlin/dev/seenu/prism/ui/creator/CreatorColumnPickerSection.kt`
- Create: `ui/src/main/kotlin/dev/seenu/prism/ui/creator/CreatorSections.kt`
- Test: `ui/src/test/kotlin/dev/seenu/prism/ui/creator/PrismChartCreatorScreenTest.kt`

- [ ] **Step 1: Write failing tests for creator section hierarchy + selected table/x/y indicators**

Add assertions for:
- visible section labels (Basics, Axes & Aggregation, Filters, Preview, Actions),
- explicit selected visuals for table/x/y selections,
- explicit selected visuals for chart type + aggregation selectors,
- selected summaries under table/x/y showing the current selected values.

- [ ] **Step 2: Run targeted test**

Run: `java -classpath gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain :ui:test --tests "dev.seenu.prism.ui.creator.PrismChartCreatorScreenTest"`  
Expected: FAIL on missing hierarchy and selected indicators.

- [ ] **Step 3: Implement creator section cards and spacing rhythm**

Refactor creator composable into section blocks without changing save/preview behavior.
Extract section composables into `CreatorSections.kt` with single-purpose functions for Basics, Axes/Aggregation, Filters, Preview, and Actions.

- [ ] **Step 4: Update table/x/y selector UI to use `SelectableCardSurface`**

Ensure selected state includes icon + tonal container + border + stronger label.
Apply the same explicit selected treatment to chart type + aggregation controls and add compact selected-value summary rows below table/x/y selectors.

- [ ] **Step 5: Re-run targeted creator test**

Run: `java -classpath gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain :ui:test --tests "dev.seenu.prism.ui.creator.PrismChartCreatorScreenTest"`  
Expected: PASS.

- [ ] **Step 6: Commit creator hierarchy update**

```bash
git add ui/src/main/kotlin/dev/seenu/prism/ui/creator/PrismChartCreatorScreen.kt ui/src/main/kotlin/dev/seenu/prism/ui/creator/CreatorColumnPickerSection.kt ui/src/main/kotlin/dev/seenu/prism/ui/creator/CreatorSections.kt ui/src/test/kotlin/dev/seenu/prism/ui/creator/PrismChartCreatorScreenTest.kt
git commit -m "feat(ui): polish creator layout and selection states"
```

---

## Chunk 2: Guided filter UX improvements in Creator

### Task 3: Extract group header component and improve filter affordances

**Files:**
- Create: `ui/src/main/kotlin/dev/seenu/prism/ui/creator/filter/FilterGroupHeaderRow.kt`
- Modify: `ui/src/main/kotlin/dev/seenu/prism/ui/creator/filter/FilterBuilderSection.kt`
- Test: `ui/src/test/kotlin/dev/seenu/prism/ui/creator/filter/FilterBuilderSectionTest.kt`

- [ ] **Step 1: Write failing tests for guided labels and root/non-root remove behavior copy**

Add assertions for:
- “Match ALL (AND)” / “Match ANY (OR)” labels,
- root clear wording and non-root remove wording,
- visible add condition/group actions,
- root remove resets draft to null,
- remove-last-child on root auto-collapses root group back to null,
- non-root remove deletes that subgroup subtree,
- depth-4+ fixture caps visual indentation at depth-3 level and shows “Nested group” label.

- [ ] **Step 2: Run filter builder tests**

Run: `java -classpath gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain :ui:test --tests "dev.seenu.prism.ui.creator.filter.FilterBuilderSectionTest"`  
Expected: FAIL.

- [ ] **Step 3: Implement `FilterGroupHeaderRow`**

Extract header row UI with operator control and actions; keep callback API explicit.

- [ ] **Step 4: Refactor `FilterBuilderSection` to use guided wording and improved nesting presentation**

Implement:
- clearer action labels (`+ Add Condition`, `+ Add Group`),
- nested readability card boundaries,
- indentation cap at depth 3 + depth label for levels deeper than 3.

- [ ] **Step 5: Re-run filter builder tests**

Run: `java -classpath gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain :ui:test --tests "dev.seenu.prism.ui.creator.filter.FilterBuilderSectionTest" --tests "dev.seenu.prism.ui.creator.ChartCreatorViewModelTest"`  
Expected: PASS.

- [ ] **Step 6: Commit filter UX improvement**

```bash
git add ui/src/main/kotlin/dev/seenu/prism/ui/creator/filter/FilterGroupHeaderRow.kt ui/src/main/kotlin/dev/seenu/prism/ui/creator/filter/FilterBuilderSection.kt ui/src/test/kotlin/dev/seenu/prism/ui/creator/filter/FilterBuilderSectionTest.kt
git commit -m "feat(ui): improve guided filter builder interaction model"
```

### Task 4: Preserve filter section visibility and prerequisite messaging

**Files:**
- Modify: `ui/src/main/kotlin/dev/seenu/prism/ui/creator/PrismChartCreatorScreen.kt`
- Test: `ui/src/test/kotlin/dev/seenu/prism/ui/creator/PrismChartCreatorScreenTest.kt`

- [ ] **Step 1: Add failing tests for filters section visibility before/after table selection**

Add assertions for:
- Filters heading always visible,
- placeholder text visible before table selection,
- guided filter builder visible after table selection,
- invalid nested group shows inline error near the corresponding node,
- preview/save controls disabled while invalid nested group exists.

- [ ] **Step 2: Run targeted creator tests**

Run: `java -classpath gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain :ui:test --tests "dev.seenu.prism.ui.creator.PrismChartCreatorScreenTest"`  
Expected: FAIL.

- [ ] **Step 3: Ensure filters section is always present with clear placeholder when table is not selected**

- [ ] **Step 4: Re-run targeted creator tests**

Run: `java -classpath gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain :ui:test --tests "dev.seenu.prism.ui.creator.PrismChartCreatorScreenTest"`  
Expected: PASS.

- [ ] **Step 5: Commit visibility behavior**

```bash
git add ui/src/main/kotlin/dev/seenu/prism/ui/creator/PrismChartCreatorScreen.kt ui/src/test/kotlin/dev/seenu/prism/ui/creator/PrismChartCreatorScreenTest.kt
git commit -m "fix(ui): keep filters section visible with prerequisite hint"
```

---

## Chunk 3: Dashboard + Detail selection polish and accessibility verification

### Task 5: Apply shared selected visual language to dashboard cards

**Files:**
- Modify: `ui/src/main/kotlin/dev/seenu/prism/ui/dashboard/PrismDashboardScreen.kt`
- Test: `ui/src/test/kotlin/dev/seenu/prism/ui/dashboard/PrismDashboardScreenTest.kt`

- [ ] **Step 1: Add failing dashboard tests for explicit selected card treatment + semantics**

Add assertions for:
- selected card check icon + border + tonal surface + emphasized title/value text,
- card tap target minimum size (48dp),
- consistent section spacing rhythm across loading/empty/content states.

- [ ] **Step 2: Run dashboard tests**

Run: `java -classpath gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain :ui:test --tests "dev.seenu.prism.ui.dashboard.PrismDashboardScreenTest"`  
Expected: FAIL.

- [ ] **Step 3: Implement dashboard selected-state rendering via `SelectableCardSurface`**

Keep existing dashboard behavior semantics intact while applying visual treatment and spacing alignment.

- [ ] **Step 4: Re-run dashboard tests**

Run: `java -classpath gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain :ui:test --tests "dev.seenu.prism.ui.dashboard.PrismDashboardScreenTest"`  
Expected: PASS.

- [ ] **Step 5: Commit dashboard polish**

```bash
git add ui/src/main/kotlin/dev/seenu/prism/ui/dashboard/PrismDashboardScreen.kt ui/src/test/kotlin/dev/seenu/prism/ui/dashboard/PrismDashboardScreenTest.kt
git commit -m "feat(ui): improve dashboard selected chart affordance"
```

### Task 6: Apply selected summary hierarchy to detail screen

**Files:**
- Modify: `ui/src/main/kotlin/dev/seenu/prism/ui/detail/PrismChartDetailScreen.kt`
- Test: `ui/src/test/kotlin/dev/seenu/prism/ui/detail/PrismChartDetailScreenTest.kt`

- [ ] **Step 1: Add failing detail tests for selected summary hierarchy**

Add assertions for:
- selected summary card is visually distinct,
- non-clickable summary variant does not show check icon,
- selected top-line x-axis label/value uses stronger typography than metadata rows,
- drilldown CTA remains primary action and metadata remains secondary,
- drilldown action semantics/behavior unchanged.

- [ ] **Step 2: Run detail tests**

Run: `java -classpath gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain :ui:test --tests "dev.seenu.prism.ui.detail.PrismChartDetailScreenTest"`  
Expected: FAIL.

- [ ] **Step 3: Implement selected summary visual hierarchy using shared token language (non-clickable surface variant)**

Do not change drilldown callback wiring or query semantics.

- [ ] **Step 4: Re-run detail tests**

Run: `java -classpath gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain :ui:test --tests "dev.seenu.prism.ui.detail.PrismChartDetailScreenTest"`  
Expected: PASS.

- [ ] **Step 5: Commit detail polish**

```bash
git add ui/src/main/kotlin/dev/seenu/prism/ui/detail/PrismChartDetailScreen.kt ui/src/test/kotlin/dev/seenu/prism/ui/detail/PrismChartDetailScreenTest.kt
git commit -m "feat(ui): improve detail selected summary hierarchy"
```

### Task 7: Accessibility and final regression run

**Files:**
- Modify: `ui/src/test/kotlin/dev/seenu/prism/ui/creator/PrismChartCreatorScreenTest.kt`
- Modify: `ui/src/test/kotlin/dev/seenu/prism/ui/dashboard/PrismDashboardScreenTest.kt`
- Modify: `ui/src/test/kotlin/dev/seenu/prism/ui/detail/PrismChartDetailScreenTest.kt`
- Modify: `ui/src/main/kotlin/dev/seenu/prism/ui/creator/PrismChartCreatorScreen.kt`
- Modify: `ui/src/main/kotlin/dev/seenu/prism/ui/dashboard/PrismDashboardScreen.kt`
- Modify: `ui/src/main/kotlin/dev/seenu/prism/ui/detail/PrismChartDetailScreen.kt`
- Modify: `ui/src/main/kotlin/dev/seenu/prism/ui/creator/filter/FilterBuilderSection.kt`
- Modify: `ui/src/test/kotlin/dev/seenu/prism/ui/creator/filter/FilterBuilderSectionTest.kt`

- [ ] **Step 1: Add failing accessibility semantics checks**

Cover:
- selected semantics exposed for selectable controls,
- content descriptions for filter actions in filter builder,
- stable labels for selected summaries,
- selected/unselected contrast checks asserted via test helper (minimum contrast threshold) against Material3 accessible contrast guidance.

- [ ] **Step 2: Run targeted ui test subset**

Run: `java -classpath gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain :ui:test --tests "dev.seenu.prism.ui.creator.PrismChartCreatorScreenTest" --tests "dev.seenu.prism.ui.creator.filter.FilterBuilderSectionTest" --tests "dev.seenu.prism.ui.dashboard.PrismDashboardScreenTest" --tests "dev.seenu.prism.ui.detail.PrismChartDetailScreenTest"`  
Expected: FAIL before implementation fixes.

- [ ] **Step 3: Implement creator accessibility adjustments in `PrismChartCreatorScreen.kt`**

- [ ] **Step 4: Implement dashboard accessibility adjustments in `PrismDashboardScreen.kt`**

- [ ] **Step 5: Implement detail accessibility adjustments in `PrismChartDetailScreen.kt`**

- [ ] **Step 6: Implement filter action content descriptions in `FilterBuilderSection.kt`**

- [ ] **Step 7: Re-run targeted subset**

Run: `java -classpath gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain :ui:test --tests "dev.seenu.prism.ui.creator.PrismChartCreatorScreenTest" --tests "dev.seenu.prism.ui.creator.filter.FilterBuilderSectionTest" --tests "dev.seenu.prism.ui.dashboard.PrismDashboardScreenTest" --tests "dev.seenu.prism.ui.detail.PrismChartDetailScreenTest"`  
Expected: PASS.

- [ ] **Step 8: Run full `:ui:test` regression**

Run: `java -classpath gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain :ui:test`  
Expected: PASS.

- [ ] **Step 9: Commit accessibility + regression updates**

```bash
git add ui/src/test/kotlin/dev/seenu/prism/ui/creator/PrismChartCreatorScreenTest.kt ui/src/test/kotlin/dev/seenu/prism/ui/creator/filter/FilterBuilderSectionTest.kt ui/src/test/kotlin/dev/seenu/prism/ui/dashboard/PrismDashboardScreenTest.kt ui/src/test/kotlin/dev/seenu/prism/ui/detail/PrismChartDetailScreenTest.kt ui/src/main/kotlin/dev/seenu/prism/ui/creator/PrismChartCreatorScreen.kt ui/src/main/kotlin/dev/seenu/prism/ui/creator/filter/FilterBuilderSection.kt ui/src/main/kotlin/dev/seenu/prism/ui/dashboard/PrismDashboardScreen.kt ui/src/main/kotlin/dev/seenu/prism/ui/detail/PrismChartDetailScreen.kt
git commit -m "test(ui): enforce selected-state accessibility semantics"
```
