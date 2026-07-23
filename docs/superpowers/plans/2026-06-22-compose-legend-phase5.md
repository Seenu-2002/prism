# Compose Legend Component — Phase 5 Implementation Plan (Demos + Teardown)

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development.

**Goal:** Demo the new legend (orientation/position/scroll) in `:sample-charts`, then delete the now-dead canvas-legend code.

**Tech Stack:** Kotlin, Compose (Material3 allowed in `:sample-charts`; foundation-only in `:ui-charts`), Paparazzi (Gradle 8.11.1).

**Spec:** `docs/superpowers/specs/2026-06-22-compose-legend-component-design.md` (Component 5 + removals).

## Global Constraints
- `:ui-charts` no Material3. KDoc. Statelessness.
- `./gradlew` (8.11.1) untracked — never commit `gradlew`/`gradlew.bat`/`gradle-wrapper.jar`. Goldens gitignored → `git add -f`.
- **Teardown must shift NO goldens** — all canvas-legend code is already inert (every chart passes a `showLegend=false` `plotTheme` to its renderer/bounds), so deleting it must not change any rendered output. If any golden shifts during Task 2, something was still live — STOP and investigate.

## Context
- All three charts (`PrismLineChart`/`PrismBarChart`/`PrismPieChart`) now render the legend via `PrismChartLegend` (outside the plot) and pass a `showLegend=false` `plotTheme` to their renderer/bounds. The renderers' `if (theme.showLegend) { ...drawLegend... }` blocks and the pie `legendReservePx` are therefore never executed; `computeCartesianChartBounds`' legend-reserve insets are always 0; `theme.legendWidth` (Phase 3, canvas L/R band) is unused.
- `drawLegend` + `computeLegendItemRects` live in `common/LegendRenderer.kt` alongside `LegendEntry` (KEEP `LegendEntry` — used by `PrismChartLegend` + `legendEntriesFor`).
- `:sample-charts` `ChartsSampleScreen.kt` already has a "Multi-series + Legend" section with grouping + legend-position selectors (from earlier work). Add an orientation selector + a many-series scroll demo.

---

### Task 1: Sample-charts demo — orientation + scroll

**Files:**
- Modify: `sample-charts/src/main/kotlin/dev/seenu/prism/sample/charts/ChartsSampleScreen.kt`

- [ ] **Step 1: Add an orientation selector + many-series scroll demo**

In the existing "Multi-series + Legend" section, add a `legendOrientation` selector mirroring the existing grouping/position selectors:
```kotlin
    var legendOrient by remember { mutableStateOf(LegendOrientation.Horizontal) }
    // ...in the section UI, after the legend-position selector:
    Text("Legend orientation", style = MaterialTheme.typography.bodyMedium)
    Row {
        LegendOrientation.entries.forEach { o ->
            if (o == legendOrient) Button(onClick = { legendOrient = o }) { Text(o.name) }
            else OutlinedButton(onClick = { legendOrient = o }) { Text(o.name) }
            Spacer(Modifier.width(8.dp))
        }
    }
```
Thread `legendOrientation = legendOrient` into the `DefaultPrismChartTheme(...)` used by that section's charts (alongside the existing `legendPosition`, `barGrouping`, `showLegend = true`).

Add a NEW `ChartSection` "Legend — Scroll (many series)" demonstrating the scrollable legend: build a `ChartData` with ~12 `DataSeries` (names "S1".."S12", a few points each) and render a `PrismLineChart` with `DefaultPrismChartTheme(showLegend = true, legendPosition = LegendPosition.Bottom, legendOrientation = LegendOrientation.Horizontal)` — the legend row should overflow and scroll horizontally. Reuse the `selectedPoint`/`onDataPointClick` pattern.

Imports: `dev.seenu.prism.ui.charts.contract.LegendOrientation`, `dev.seenu.prism.core.model.DataSeries` (if not already imported), Material3 `Button`/`OutlinedButton` (already used in the section).

- [ ] **Step 2: Verify compile**

Run: `./gradlew :sample-charts:compileDebugKotlin`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 3: Commit**

```bash
git add sample-charts/src/main/kotlin/dev/seenu/prism/sample/charts/ChartsSampleScreen.kt
git commit -m "docs(sample-charts): demo legend orientation + scrollable many-series legend"
```

---

### Task 2: Delete dead canvas-legend code

**Files:**
- Modify: `ui-charts/.../line/LineChartRenderer.kt`, `bar/BarChartRenderer.kt`, `pie/PieChartRenderer.kt`
- Modify: `ui-charts/.../common/CartesianBoundsCalculator.kt`, `common/LegendRenderer.kt`
- Modify: `ui-charts/.../contract/ChartTheme.kt`, `theme/DefaultPrismChartTheme.kt`

- [ ] **Step 1: Remove the renderers' dead legend blocks**

- `LineChartRenderer.draw`: delete the `// 11. Legend` block (`if (theme.showLegend) { ...drawLegend(...) }`) and any local `entries`/`resolved`-for-legend it builds solely for that block. Keep series resolution used for plotting.
- `BarChartRenderer.draw`: delete its `if (theme.showLegend) { ...drawLegend(...) }` block (+ legend-only entry building).
- `PieChartRenderer.draw`: delete the `legendReservePx` reservation and the `if (theme.showLegend) { ...drawLegend(...) }` block; the pie now uses the full canvas box for the circle (no bottom reserve). 
- In `LineChartRenderer.drawYAxisPanel` and `BarChartRenderer.drawYAxisPanel`: remove the `legendH` term from `bottomInset` (it was `if (theme.showLegend) ... else 0f` — now always 0). This MUST stay consistent with the bounds change in Step 2.
- Remove now-unused imports (`drawLegend`, `LegendEntry` if unused in the renderer, `computeLegendItemRects` if imported).

- [ ] **Step 2: Remove the legend reserve from `computeCartesianChartBounds`**

In `common/CartesianBoundsCalculator.kt`, delete the `legendThicknessPx`/`legendWidthPx`/`legendTop`/`legendBottom`/`legendLeft`/`legendRight` logic and the `theme.legendPosition`/`theme.legendWidth` reads. The bounds become: `left = padding + yLabelInset`, `top = padding + pointSize`, `right = canvasWidth - padding`, `bottom = canvasHeight - padding - xLabelInset`. (This equals the previous result whenever `showLegend=false`, which is now always the case for plot bounds — so no golden shift.) Keep the `import` for `LegendPosition` only if still referenced (it won't be — remove it).

- [ ] **Step 3: Delete `drawLegend` + `computeLegendItemRects`**

In `common/LegendRenderer.kt`, delete `drawLegend` and `computeLegendItemRects` and their now-unused imports. KEEP the public `LegendEntry` data class (used by `PrismChartLegend` + `legendEntriesFor`). If the file is now just `LegendEntry`, that's fine (optionally rename later — not now).

- [ ] **Step 4: Remove `legendWidth`**

In `contract/ChartTheme.kt`, delete the `legendWidth` property. In `theme/DefaultPrismChartTheme.kt`, delete the `legendWidth` constructor param + its `@param` KDoc. Grep to confirm no remaining references: `grep -rn legendWidth ui-charts/src` → none.

- [ ] **Step 5: Compile + FULL suite — zero golden shift**

Run: `./gradlew :ui-charts:testDebugUnitTest :ui-charts:verifyPaparazziDebug`
Expected: BUILD SUCCESSFUL. **Every existing golden byte-identical** (the deleted code was inert). If `verifyPaparazziDebug` reports ANY mismatch, a deleted path was still live — STOP, investigate, do not `record` over it blindly.
Also `grep -rn "drawLegend\|computeLegendItemRects\|legendWidth" ui-charts/src/main` → no matches.

- [ ] **Step 6: Commit**

```bash
git add ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/line/LineChartRenderer.kt \
        ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/BarChartRenderer.kt \
        ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/pie/PieChartRenderer.kt \
        ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/CartesianBoundsCalculator.kt \
        ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/LegendRenderer.kt \
        ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/contract/ChartTheme.kt \
        ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/theme/DefaultPrismChartTheme.kt
git commit -m "refactor(ui-charts): remove dead canvas-legend code + legendWidth (superseded by PrismChartLegend)"
```

---

## Self-Review

**Spec coverage (Phase 5):**
- Demos: orientation selector + scrollable many-series legend → Task 1. ✅
- Teardown: delete `drawLegend`/`computeLegendItemRects`, remove `legendWidth` + bounds reserve + renderer legend blocks + pie reserve → Task 2. ✅
- `LegendEntry` kept; `showLegend`/`legendPosition`/`legendOrientation`/`legendMaxExtentDp`/`legendDisabledAlpha` kept (still drive the Compose legend) → Task 2 keeps them. ✅
- Zero golden shift required + verified → Task 2 Step 5. ✅

**Placeholder scan:** none — removals are enumerated by symbol; demo code is concrete.

**Type consistency:** Only deletions of dead symbols (`drawLegend`, `computeLegendItemRects`, `legendWidth`) + the bounds-reserve internals; no signature changes to surviving APIs. `LegendOrientation.entries` used in the demo. `drawYAxisPanel` `bottomInset` simplification stays consistent with the bounds simplification (both drop the always-0 legend term).

**Note (optional follow-up, not this plan):** the `plotTheme` (`showLegend=false`) overrides in the three composables become no-ops once the renderers ignore `showLegend`; they are harmless and left in place to keep this teardown minimal.
