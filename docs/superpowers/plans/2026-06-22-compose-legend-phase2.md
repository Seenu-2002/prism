# Compose Legend Component — Phase 2 Implementation Plan (Line wiring)

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development.

**Goal:** Render the line chart's legend via the new `PrismChartLegend` (outside the plot, scrollable, orientable) and stop drawing the canvas legend for line — without touching the shared bounds calc or renderer legend code yet (final teardown is Phase 5).

**Architecture:** `PrismLineChart` lays out `[plot] + PrismChartLegend` in a `Column`/`Row` chosen by `legendPosition` (when `showLegend`). The plot's `draw`/`drawYAxisPanel`/bounds receive a **`showLegend=false` theme override** so the Canvas skips its own legend and its bounds reserve drops — the plot fills the cell, the Compose legend sits outside. The legend-tap hit-test machinery (`legendItemRects`, `recomputeLegendRects`, legend-first tap branch, `onSizeChanged`) is removed; legend clicks now come from `PrismChartLegend`.

**Tech Stack:** Kotlin, Compose foundation (NO Material3), Paparazzi (Gradle 8.11.1), Robolectric.

**Spec:** `docs/superpowers/specs/2026-06-22-compose-legend-component-design.md`.

## Global Constraints
- No Material3 in `:ui-charts`. KDoc maintained. Statelessness preserved.
- Do NOT yet delete `drawLegend`/`computeLegendItemRects`, remove `legendWidth`, or change `computeCartesianChartBounds` — those are Phase 5 (still used by bar + pie until their phases). For line, the `showLegend=false` override makes them inert.
- `./gradlew` (8.11.1) untracked — never commit `gradlew`/`gradlew.bat`/`gradle-wrapper.jar`.
- Goldens gitignored → `git add -f`.
- **Expected golden shifts:** line goldens rendered with `showLegend = true` (in `PrismLineChartMultiSeriesTest`, `PrismLineChartLegendPositionTest`, `PrismLineChartHiddenSeriesSnapshotTest`) WILL change — the legend moves from the canvas to the Compose component and the plot resizes. These must be **re-recorded and visually re-confirmed** (legend still present + correct, just relocated outside the plot). Line goldens WITHOUT a legend must stay byte-identical.

## Context
`PrismLineChart` (current): top-level `if (scrollable) Row{ yAxisPanel + BoxWithConstraints{ Box(scroll){ Box(width){ Canvas{draw}; ChartScrubOverlay } } } } else BoxWithConstraints{ Canvas{draw}; ChartScrubOverlay }`. It has `legendItemRects` + `recomputeLegendRects` + a legend-first branch in `pointerInputModifier` + `.onSizeChanged { recomputeLegendRects(...) }` on both Canvases. `LineChartRenderer.draw` draws the canvas legend when `theme.showLegend`. Available: `PrismChartLegend(entries, orientation, theme, onItemClick, modifier)`, `legendEntriesFor(data, theme, hiddenSeries)`, `LegendEntry`, `theme.legendPosition/legendOrientation/legendMaxExtentDp`.

---

### Task 1: Wrap line chart with `PrismChartLegend`; drop canvas legend for line

**Files:**
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/line/PrismLineChart.kt`
- Test: re-record affected line goldens; add `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/line/PrismLineChartLegendComponentTest.kt`

- [ ] **Step 1: Remove the canvas legend hit-test machinery**

In `PrismLineChart.kt`:
- Delete `val legendItemRects = remember(...) { ... }` and the entire `fun recomputeLegendRects(canvasSize: Size) { ... }`.
- Revert `pointerInputModifier` to data-only:
```kotlin
    val pointerInputModifier: Modifier = if (onDataPointClick != null) {
        Modifier.pointerInput(data, hiddenSeries) {
            detectTapGestures { tapOffset ->
                val nearest = pointPositions.minByOrNull { (pos, _) -> (pos - tapOffset).getDistance() }
                if (nearest != null && (nearest.first - tapOffset).getDistance() <= tapTolerancePx) {
                    onDataPointClick(nearest.second)
                }
            }
        }
    } else Modifier
```
- Remove both `.onSizeChanged { recomputeLegendRects(it.toSize()) }` modifiers from the Canvases.
- Remove now-unused imports: `onSizeChanged`, `toSize`, `Rect`, `Size` (if unused elsewhere — `Size` may still be used; check), `computeLegendItemRects`, `resolveRenderSeries` (if only used in the removed fn), `computeCartesianChartBounds` (if only used there). Keep `LegendEntry` (used below) and `formatAxisValue`.

- [ ] **Step 2: Add the `showLegend=false` plot-theme override + extract `plot` content**

After the empty-guard and before building modifiers, add:
```kotlin
    // The Compose legend (below) renders the legend outside the plot. Tell the Canvas to skip its
    // own canvas legend + bounds reserve so the plot fills its cell.
    val plotTheme: ChartTheme = if (theme.showLegend) {
        object : ChartTheme by theme { override val showLegend: Boolean get() = false }
    } else theme
```
Then in BOTH `draw(...)` calls and the `drawYAxisPanel(...)` call and the `yAxisWidthDp` sample-measure bounds, replace the `theme =`/measure `theme` argument with `plotTheme`. (The scrub overlay, animation, and `PrismChartLegend` keep using the full `theme`.)

- [ ] **Step 3: Wrap plot + legend in a position layout**

Refactor the top-level so the existing `if (scrollable) Row{...} else BoxWithConstraints{...}` becomes a `plot` lambda taking `Modifier.fillMaxSize()`, and wrap:

```kotlin
    val plot: @Composable () -> Unit = {
        if (scrollable) {
            Row(modifier = Modifier.fillMaxSize().then(pinchZoomModifier)) { /* ...existing scrollable body... */ }
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) { /* ...existing non-scrollable body... */ }
        }
    }

    if (theme.showLegend) {
        val entries = if (data.series.isNotEmpty()) {
            legendEntriesFor(data, theme, hiddenSeries)
        } else {
            listOf(LegendEntry(data.label, theme.colors[0]))
        }
        val legend: @Composable () -> Unit = {
            PrismChartLegend(
                entries = entries,
                orientation = theme.legendOrientation,
                theme = theme,
                onItemClick = onLegendItemClick,
                modifier = legendCellModifier(theme.legendPosition, theme.legendMaxExtentDp),
            )
        }
        when (theme.legendPosition) {
            LegendPosition.Bottom -> Column(modifier) { Box(Modifier.weight(1f).fillMaxWidth()) { plot() }; legend() }
            LegendPosition.Top    -> Column(modifier) { legend(); Box(Modifier.weight(1f).fillMaxWidth()) { plot() } }
            LegendPosition.Right  -> Row(modifier)    { Box(Modifier.weight(1f).fillMaxHeight()) { plot() }; legend() }
            LegendPosition.Left   -> Row(modifier)    { legend(); Box(Modifier.weight(1f).fillMaxHeight()) { plot() } }
        }
    } else {
        Box(modifier.fillMaxSize()) { plot() }
    }
```

Add a file-local helper:
```kotlin
@Composable
private fun legendCellModifier(position: LegendPosition, maxExtent: Dp): Modifier = when (position) {
    LegendPosition.Top, LegendPosition.Bottom -> Modifier.fillMaxWidth().heightIn(max = maxExtent)
    LegendPosition.Left, LegendPosition.Right -> Modifier.fillMaxHeight().widthIn(max = maxExtent)
}
```

Add imports: `androidx.compose.foundation.layout.Column`, `heightIn`, `widthIn`, `fillMaxWidth`, `dev.seenu.prism.ui.charts.contract.LegendPosition`, `dev.seenu.prism.ui.charts.legend.PrismChartLegend`, `dev.seenu.prism.ui.charts.legend.legendEntriesFor`. (`Box`, `Row`, `fillMaxHeight`, `fillMaxSize`, `Dp` already imported.)

> Note: inside the `scrollable` branch the outer `Row` currently applies `modifier.fillMaxSize().then(pinchZoomModifier)`. In the `plot` lambda it must apply `Modifier.fillMaxSize().then(pinchZoomModifier)` (the outer `modifier` now belongs to the wrapping Column/Row). Same for the non-scroll `BoxWithConstraints`: use `Modifier.fillMaxSize()`.

- [ ] **Step 4: Update KDoc**

Update the `## Features` "Legend" + "Interactive legend" bullets to describe the new behavior: legend is a scrollable `PrismChartLegend` drawn outside the plot, positioned by `legendPosition`, flowing per `legendOrientation`; tapping an item fires `onLegendItemClick`.

- [ ] **Step 5: Add a component-legend test + re-record shifted goldens**

Add `PrismLineChartLegendComponentTest` (Paparazzi, 1× MDPI harness): multi-series line with `showLegend=true` at `legendPosition=Right, legendOrientation=Vertical` and one at `Bottom, Horizontal`. Record + verify + eyeball: legend sits outside the plot on the correct side, scrollable orientation correct.

Re-record the now-shifted existing line goldens:
```
./gradlew :ui-charts:recordPaparazziDebug --tests "*PrismLineChartMultiSeriesTest" --tests "*PrismLineChartLegendPositionTest" --tests "*PrismLineChartHiddenSeriesSnapshotTest" --tests "*PrismLineChartLegendComponentTest"
```
Then OPEN each re-recorded PNG and confirm the legend is still present + correct (now a Compose component outside the plot, plot resized to fill its cell). Do NOT accept a golden where the legend vanished or the plot is malformed.

- [ ] **Step 6: Verify + full suite**

Run: `./gradlew :ui-charts:verifyPaparazziDebug :ui-charts:testDebugUnitTest`
Expected: BUILD SUCCESSFUL. Line goldens WITHOUT a legend unchanged; bar/pie goldens unchanged (their canvas legends untouched this phase); line scrub/tap tests pass (the data tap still works; legend clicks now via the component — add/confirm a Robolectric test that clicking the line's legend item fires `onLegendItemClick`).

- [ ] **Step 7: Commit**

```bash
git add ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/line/PrismLineChart.kt \
        ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/line/PrismLineChartLegendComponentTest.kt
git add -f ui-charts/src/test/snapshots
git commit -m "feat(ui-charts): line chart uses PrismChartLegend (legend outside plot, scrollable)"
```

---

## Self-Review

**Spec coverage (Phase 2 / line):**
- Line legend rendered via `PrismChartLegend` outside the plot, positioned + oriented → Steps 2-3. ✅
- Canvas legend suppressed for line via `showLegend=false` plot-theme override (no shared-code change) → Step 2. ✅
- Legend hit-test machinery removed; clicks via the component → Step 1. ✅
- No-legend line goldens unchanged; legend goldens re-recorded + eyeballed → Steps 5-6. ✅
- Shared `drawLegend`/`computeLegendItemRects`/`legendWidth`/bounds reserve untouched (Phase 5) → constraints. ✅

**Placeholder scan:** none — the "...existing body..." in Step 3 refers to moving the already-present code verbatim into the `plot` lambda; the surrounding structure + new code are fully specified.

**Type consistency:** `PrismChartLegend(entries, orientation, theme, onItemClick, modifier)`, `legendEntriesFor(data, theme, hiddenSeries)`, `LegendEntry`, `LegendPosition`, `theme.legendOrientation`/`legendMaxExtentDp` — all from Phase 1 / earlier, used consistently. `plotTheme` is a `ChartTheme` delegate overriding only `showLegend`.
