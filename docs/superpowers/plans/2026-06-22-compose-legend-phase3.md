# Compose Legend Component — Phase 3 Implementation Plan (Bar wiring)

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development.

**Goal:** Render the bar chart's legend via `PrismChartLegend` (outside the plot, scrollable, orientable) and stop drawing its canvas legend — mirroring the proven line-chart wiring (Phase 2).

**Architecture:** Same as Phase 2: `PrismBarChart` lays out `[plot] + PrismChartLegend` per `legendPosition`; a `showLegend=false` `plotTheme` override is threaded through the plot so the Canvas skips its legend + bounds reserve. The bar **data** hit-test (`recomputeBarRects` → `barRects` for tap/scrub) STAYS; only the **legend** hit-test (`legendItemRects`, `recomputeLegendRects`, legend-first tap) is removed.

**Tech Stack:** Kotlin, Compose foundation (NO Material3), Paparazzi (Gradle 8.11.1), Robolectric.

**Spec:** `docs/superpowers/specs/2026-06-22-compose-legend-component-design.md`. Pattern reference: `docs/superpowers/plans/2026-06-22-compose-legend-phase2.md` (line — already shipped).

## Global Constraints
- No Material3. KDoc. Statelessness.
- Do NOT delete `drawLegend`/`computeLegendItemRects`/`legendWidth` or edit `computeCartesianChartBounds`/`BarChartRenderer`/`BarChartGeometry` (Phase 5). Bar's canvas legend is made inert via the `plotTheme` override.
- `./gradlew` (8.11.1) untracked — never commit `gradlew`/`gradlew.bat`/`gradle-wrapper.jar`. Goldens gitignored → `git add -f`.
- **Expected golden shifts:** the 3 `PrismBarChartMultiSeriesTest` goldens (`bar_grouped_multiSeries`, `bar_stacked_multiSeries`, `bar_singleSeries_unchanged`) use `showLegend=true` → they WILL shift (legend moves to the Compose component) and must be **re-recorded + visually re-confirmed** (legend present outside the plot). Bar goldens without a legend, and ALL line/pie goldens, must stay byte-identical.

## Context (`PrismBarChart.kt` current)
- `legendItemRects = remember(...)` (~line 126) — REMOVE.
- `fun recomputeBarRects(canvasSize, effectiveTheme, skipYAxis)` (~135) — KEEP (feeds `barRects` for tap nearest-bar + scrub). It calls `computeBarLayout` whose bounds depend on `effectiveTheme.showLegend` indirectly via `computeCartesianChartBounds` — so it MUST receive the same `showLegend=false` theme the draw uses, else hit-test rects diverge from drawn bars.
- `fun recomputeLegendRects(...)` (~147) — REMOVE.
- `pointerInputModifier` (~177) has a legend-first branch — revert to data-only (keep exact-rect + nearest-bar fallback).
- Scrollable branch (~274): `Row` with Y-axis panel + `BoxWithConstraints` + `scaledTheme`/`drawTheme` (zoom bar-width overrides) + `.onSizeChanged { recomputeBarRects(...); recomputeLegendRects(...) }` + `draw(...)` + `ChartScrubOverlay`. Non-scroll branch (~351): `BoxWithConstraints` + `.onSizeChanged { recomputeBarRects(...); recomputeLegendRects(...) }` + `draw(...)`.
- Available: `PrismChartLegend`, `legendEntriesFor(data, theme, hiddenSeries)` (its single-series branch produces bar's per-category entries — so bar uses it for BOTH multi and single), `theme.legendOrientation/legendPosition/legendMaxExtentDp`.

---

### Task 1: Wrap bar chart with `PrismChartLegend`; drop canvas legend for bar

**Files:**
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/PrismBarChart.kt`
- Test: re-record the 3 `PrismBarChartMultiSeriesTest` goldens; add `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/bar/PrismBarChartLegendComponentTest.kt`

- [ ] **Step 1: Define the `plotTheme` override and thread it through the plot**

Near the top (after `val density`/before building modifiers), add:
```kotlin
    val plotTheme: ChartTheme = if (theme.showLegend) {
        object : ChartTheme by theme { override val showLegend: Boolean get() = false }
    } else theme
```
Thread `plotTheme` (not `theme`) into EVERY plot-geometry site so the canvas drops its legend + reserve and the hit-test matches:
- The scrollable branch's `scaledTheme` and the spread-to-fill `drawTheme` fallback must delegate from `plotTheme` instead of `theme` (e.g. `object : ChartTheme by plotTheme { override val minBarWidth ... }`).
- Both `draw(...)` calls receive `theme = <the drawTheme/plotTheme already used there>` — confirm the value chain roots in `plotTheme`.
- `drawYAxisPanel(...)` receives `plotTheme`.
- Every `recomputeBarRects(it.toSize(), <theme>, skipYAxis = ...)` call passes the SAME theme the adjacent `draw` uses (the `plotTheme`-rooted `drawTheme`/`plotTheme`) — so `barRects` geometry matches drawn bars. (`recomputeBarRects` already takes an `effectiveTheme` param — pass the plotTheme-rooted one.)
- Any `yAxisWidthDp`/`contentWidthDp`/`maxValue` bounds-measure that reads `theme` for the panel width must use `plotTheme`.

(`ChartScrubOverlay`, animation, and `PrismChartLegend` keep the full `theme`.)

- [ ] **Step 2: Remove the legend hit-test machinery**

- Delete `legendItemRects` and `fun recomputeLegendRects(...)`.
- Remove both `recomputeLegendRects(it.toSize(), ...)` calls from the two `onSizeChanged` lambdas (keep the `recomputeBarRects(...)` calls).
- Revert `pointerInputModifier` to data-only:
```kotlin
    val pointerInputModifier: Modifier = if (onDataPointClick != null) {
        Modifier.pointerInput(data.dataPoints, data.series, hiddenSeries) {
            detectTapGestures { tapOffset ->
                val exact = barRects.firstOrNull { (rect, _) -> rect.contains(tapOffset) }?.second
                val hit = exact ?: findNearestByX(
                    elements = barRects.map { (rect, point) -> rect.center.x to point },
                    targetX = tapOffset.x,
                    tolerancePx = tapTolerancePx
                )
                hit?.let(onDataPointClick)
            }
        }
    } else Modifier
```
- Remove now-unused imports (`Rect` if unused, `computeLegendItemRects`, `computeCartesianChartBounds` if only used by the removed fn, `onSizeChanged`/`toSize` ONLY if no longer used — they ARE still used by `recomputeBarRects`'s onSizeChanged, so keep them). Keep `resolveRenderSeries` (still used by `recomputeBarRects`) and `LegendEntry`/`legendEntriesFor` (used below).

- [ ] **Step 3: Wrap plot + legend per position**

Extract the existing `if (scrollable) Row{...} else BoxWithConstraints{...}` into a `plot` lambda (internal `Modifier.fillMaxSize()`; the scrollable `Row` keeps `.then(pinchZoomModifier)`), then:
```kotlin
    val plot: @Composable () -> Unit = {
        if (scrollable) { Row(modifier = Modifier.fillMaxSize().then(pinchZoomModifier)) { /* ...existing scrollable body... */ } }
        else { BoxWithConstraints(modifier = Modifier.fillMaxSize()) { /* ...existing non-scroll body... */ } }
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
Add the same private helper used by line:
```kotlin
@Composable
private fun legendCellModifier(position: LegendPosition, maxExtent: Dp): Modifier = when (position) {
    LegendPosition.Top, LegendPosition.Bottom -> Modifier.fillMaxWidth().heightIn(max = maxExtent)
    LegendPosition.Left, LegendPosition.Right -> Modifier.fillMaxHeight().widthIn(max = maxExtent)
}
```
Add imports: `androidx.compose.foundation.layout.Column`, `heightIn`, `widthIn`, `fillMaxWidth`, `dev.seenu.prism.ui.charts.contract.LegendPosition`, `dev.seenu.prism.ui.charts.legend.PrismChartLegend`, `dev.seenu.prism.ui.charts.legend.legendEntriesFor`. (`Box`/`Row`/`fillMaxHeight`/`fillMaxSize`/`Dp` already imported.)

- [ ] **Step 4: KDoc**

Update the `## Features` Legend + Interactive-legend bullets to describe the external scrollable `PrismChartLegend` (positioned by `legendPosition`, flowing per `legendOrientation`, tap fires `onLegendItemClick`).

- [ ] **Step 5: Test + re-record goldens**

Add `PrismBarChartLegendComponentTest` (Paparazzi, 1× MDPI): multi-series bar grouped at `Bottom+Horizontal`, and multi-series bar stacked at `Right+Vertical`. Record + verify + eyeball (legend outside the plot, correct side/orientation, bars unaffected).

Re-record the shifted bar goldens:
```
./gradlew :ui-charts:recordPaparazziDebug --tests "*PrismBarChartMultiSeriesTest" --tests "*PrismBarChartLegendComponentTest"
```
OPEN each: confirm the legend is now a Compose component outside the plot and the bars/axes are intact. Don't accept a golden where the legend vanished or bars are malformed.

Add/confirm a Robolectric test that clicking the bar's legend item fires `onLegendItemClick` (mirror the line `*InteractiveLegendTest`; `onNodeWithText(seriesName).performClick()`).

- [ ] **Step 6: Verify + full suite**

Run: `./gradlew :ui-charts:verifyPaparazziDebug :ui-charts:testDebugUnitTest`
Expected: BUILD SUCCESSFUL. Bar no-legend goldens + ALL line/pie goldens byte-identical. Bar tap nearest-bar + scrub tests pass (data hit-test unchanged).

- [ ] **Step 7: Commit**

```bash
git add ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/PrismBarChart.kt \
        ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/bar/PrismBarChartLegendComponentTest.kt
git add -f ui-charts/src/test/snapshots
git commit -m "feat(ui-charts): bar chart uses PrismChartLegend (legend outside plot, scrollable)"
```

---

## Self-Review

**Spec coverage (Phase 3 / bar):**
- Bar legend via `PrismChartLegend` outside the plot, positioned + oriented → Steps 1, 3. ✅
- Canvas legend suppressed via `plotTheme` override, threaded through `scaledTheme`/`drawTheme`/`draw`/`drawYAxisPanel`/`recomputeBarRects` so hit-test matches → Step 1. ✅
- Legend hit-test removed; data hit-test (`recomputeBarRects`/`barRects`) kept; tap reverts to data-only nearest-bar → Step 2. ✅
- Entries via `legendEntriesFor` (covers bar multi AND single per-category) → Step 3. ✅
- Bar legend goldens re-recorded + eyeballed; bar no-legend + line/pie goldens unchanged → Steps 5-6. ✅
- Shared `drawLegend`/`computeLegendItemRects`/`legendWidth`/bounds/renderer untouched (Phase 5) → constraints. ✅

**Placeholder scan:** none — "...existing body..." denotes moving present code verbatim into `plot`; surrounding structure + new code fully specified.

**Type consistency:** `plotTheme: ChartTheme` delegate overriding only `showLegend`; `legendEntriesFor(data, theme, hiddenSeries)`; `PrismChartLegend(entries, orientation, theme, onItemClick, modifier)`; `legendCellModifier(position, maxExtent)`; `LegendPosition`. All consistent with Phase 1/2.
