# Compose Legend Component — Phase 4 Implementation Plan (Pie wiring)

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development.

**Goal:** Render the pie chart's legend via `PrismChartLegend` (outside the plot, scrollable, orientable) and stop drawing its canvas legend — mirroring the shipped line (P2) and bar (P3) wiring. Simplest case: pie has a single Canvas, no scroll/scrub/zoom.

**Architecture:** `PrismPieChart` lays out `[Canvas plot] + PrismChartLegend` per `legendPosition`; a `showLegend=false` `plotTheme` override is passed to `PieChartRenderer.draw` so the Canvas skips its legend reserve + draw. The slice tap stays; the legend hit-test (`legendItemRects`/`recomputeLegendRects`/legend-first tap/`onSizeChanged`) is removed; legend clicks come from `PrismChartLegend`.

**Tech Stack:** Kotlin, Compose foundation (NO Material3), Paparazzi (Gradle 8.11.1), Robolectric.

**Spec:** `docs/superpowers/specs/2026-06-22-compose-legend-component-design.md`. Pattern reference: line `PrismLineChart.kt` (P2), bar `PrismBarChart.kt` (P3) — already shipped.

## Global Constraints
- No Material3. KDoc. Statelessness.
- Do NOT edit `PieChartRenderer`/`computeCartesianChartBounds`/`LegendRenderer` or remove `legendWidth` (Phase 5). Pie's canvas legend is made inert via the `plotTheme` override (the renderer's `legendReservePx`/legend draw are gated on `theme.showLegend`).
- `./gradlew` (8.11.1) untracked — never commit wrapper. Goldens gitignored → `git add -f`.
- **Expected golden shift:** `PrismPieChartInteractiveLegendSnapshotTest` (`pieChart_hiddenSlice_bananaDimmedInLegend`, `showLegend=true`) WILL shift — legend moves to the Compose component — and must be re-recorded + visually re-confirmed (hidden slice absent from pie; that slice dimmed in the external legend). Any pie golden WITHOUT a legend, and ALL line/bar goldens, stay byte-identical.

## Context (`PrismPieChart.kt` current)
- Single `Canvas` (~line 134) with `.onSizeChanged { recomputeLegendRects(it.toSize()) }` + a `pointerInput` whose `detectTapGestures` does legend-first then slice-angle hit-test + `draw(..., hiddenSeries = hiddenSeries)`.
- `legendItemRects = remember(...)` (~105) + `fun recomputeLegendRects(canvasSize)` (~107) build a bottom-band `legendBounds` and call `computeLegendItemRects` — REMOVE both.
- `visiblePoints` (~95) filters hidden — KEEP (used for slice rendering/tap).
- Pie has NO scrollable branch, NO scrub, NO Y-axis panel — the plot is just the one Canvas.
- `PieChartRenderer.draw` reserves legend space + draws the canvas legend when `theme.showLegend`.
- Available: `PrismChartLegend`, `legendEntriesFor(data, theme, hiddenSeries)` (single-series branch → per-slice entries, exactly pie's legend), `theme.legendOrientation/legendPosition/legendMaxExtentDp`.

---

### Task 1: Wrap pie chart with `PrismChartLegend`; drop canvas legend for pie

**Files:**
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/pie/PrismPieChart.kt`
- Test: re-record `PrismPieChartInteractiveLegendSnapshotTest`; add `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/pie/PrismPieChartLegendComponentTest.kt`

- [ ] **Step 1: Remove the legend hit-test machinery**

In `PrismPieChart.kt`:
- Delete `legendItemRects = remember(...)` and `fun recomputeLegendRects(canvasSize: Size) { ... }`.
- Remove `.onSizeChanged { recomputeLegendRects(it.toSize()) }` from the Canvas modifier.
- Revert the tap handler to slice-only: drop the legend-first branch (`val legendHit = ...; if (legendHit != null && onLegendItemClick != null) { onLegendItemClick(legendHit); return@detectTapGestures }`), keeping the slice-angle hit-test that calls `onDataPointClick`. The tap `pointerInput` should now be gated on `onDataPointClick != null` only.
- Remove now-unused imports: `onSizeChanged`, `toSize`, `computeLegendItemRects`, `ChartBounds` (if only used by the removed fn — verify), `Rect`/`Size` (if unused elsewhere). Keep `LegendEntry`/`legendEntriesFor` (used below), `visiblePoints`, `resolveRenderSeries`/`formatAxisValue` if still used.

- [ ] **Step 2: `plotTheme` override + wrap layout**

Add near the top (after `density`/`visiblePoints`):
```kotlin
    val plotTheme: ChartTheme = if (theme.showLegend) {
        object : ChartTheme by theme { override val showLegend: Boolean get() = false }
    } else theme
```
Change the `draw(...)` call's `theme` argument to `plotTheme` (so the renderer skips the legend reserve + draw). Keep `hiddenSeries = hiddenSeries` so hidden slices still drop from the pie.

Extract the `Canvas { ... draw(...) }` into a `plot` lambda using `Modifier.fillMaxSize()` (move the existing `modifier`/`fillMaxSize` to the wrapper), then wrap:
```kotlin
    val plot: @Composable () -> Unit = {
        Canvas(modifier = Modifier.fillMaxSize().then(pointerInputModifier)) { draw(..., theme = plotTheme, ...) }
    }

    if (theme.showLegend) {
        val entries = legendEntriesFor(data, theme, hiddenSeries)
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
Add the same `legendCellModifier` private helper used by line/bar:
```kotlin
@Composable
private fun legendCellModifier(position: LegendPosition, maxExtent: Dp): Modifier = when (position) {
    LegendPosition.Top, LegendPosition.Bottom -> Modifier.fillMaxWidth().heightIn(max = maxExtent)
    LegendPosition.Left, LegendPosition.Right -> Modifier.fillMaxHeight().widthIn(max = maxExtent)
}
```
Add imports: `androidx.compose.foundation.layout.{Box, Column, Row, fillMaxHeight, fillMaxWidth, fillMaxSize, heightIn, widthIn}`, `androidx.compose.ui.unit.Dp`, `dev.seenu.prism.ui.charts.contract.LegendPosition`, `dev.seenu.prism.ui.charts.legend.PrismChartLegend`, `dev.seenu.prism.ui.charts.legend.legendEntriesFor`. (Factor the existing tap `pointerInput` into a `pointerInputModifier` val if not already, so the `plot` lambda reads cleanly.)

> Pie pop-out/selection (`selectedDataPoint`) and donut hole are unaffected — they live in the renderer and use `plotTheme` (same colors/geometry; only `showLegend` differs).

- [ ] **Step 3: KDoc**

Update the `## Features` Legend + Interactive-legend bullets: legend is an external scrollable `PrismChartLegend` (positioned by `legendPosition`, flowing per `legendOrientation`); tapping fires `onLegendItemClick` (slice label).

- [ ] **Step 4: Test + re-record golden**

Add `PrismPieChartLegendComponentTest` (Paparazzi 1× MDPI): a pie with `showLegend=true` at `Right+Vertical`, and one at `Bottom+Horizontal`. Record + verify + eyeball (legend outside the pie, correct side; pie circle intact).
Re-record the shifted golden:
```
./gradlew :ui-charts:recordPaparazziDebug --tests "*PrismPieChartInteractiveLegendSnapshotTest" --tests "*PrismPieChartLegendComponentTest"
```
OPEN each: hidden slice absent from pie, that slice dimmed in the EXTERNAL legend; pie not malformed.
Add/confirm a Robolectric test that clicking a pie legend item fires `onLegendItemClick(label)` (mirror the line/bar interactive-legend tests; `onNodeWithText(label).performClick()`).

- [ ] **Step 5: Verify + full suite**

Run: `./gradlew :ui-charts:verifyPaparazziDebug :ui-charts:testDebugUnitTest`
Expected: BUILD SUCCESSFUL. Pie no-legend goldens + ALL line/bar goldens byte-identical. Pie slice-tap test passes (data hit-test unchanged).

- [ ] **Step 6: Commit**

```bash
git add ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/pie/PrismPieChart.kt \
        ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/pie/PrismPieChartLegendComponentTest.kt
git add -f ui-charts/src/test/snapshots
git commit -m "feat(ui-charts): pie chart uses PrismChartLegend (legend outside plot, scrollable)"
```

---

## Self-Review

**Spec coverage (Phase 4 / pie):**
- Pie legend via `PrismChartLegend` outside the plot, positioned + oriented → Steps 1-2. ✅
- Canvas legend suppressed via `plotTheme` override to `draw` → Step 2. ✅
- Legend hit-test removed; slice tap (data) kept; tap reverts to slice-only → Step 1. ✅
- Entries via `legendEntriesFor` (single-series per-slice) → Step 2. ✅
- Hidden-slice golden re-recorded + eyeballed; pie no-legend + line/bar goldens unchanged → Steps 4-5. ✅
- Shared `PieChartRenderer`/bounds/`drawLegend`/`legendWidth` untouched (Phase 5) → constraints. ✅

**Placeholder scan:** none — "...draw(...)" denotes the existing call with `theme = plotTheme`; structure fully specified.

**Type consistency:** `plotTheme: ChartTheme` delegate; `legendEntriesFor(data, theme, hiddenSeries)`; `PrismChartLegend(entries, orientation, theme, onItemClick, modifier)`; `legendCellModifier(position, maxExtent)`; `LegendPosition`. Consistent with P1-P3.
