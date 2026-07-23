# Compose Legend Component — Design

**Date:** 2026-06-22
**Module:** `:ui-charts` (demos in `:sample-charts`)
**Status:** Approved for planning
**Branch:** continue on `feature/charts-interaction` (current legend work lives here).

## Summary

Replace the canvas-drawn legend (Phases 3–4) with a foundation-only **`PrismChartLegend`** composable rendered **outside** the plot Canvas, in a scrollable container, with an independent **orientation** (Horizontal/Vertical). Applies to line, bar, and pie. Net effect: scrollable + never-clipped legends, legend drawn outside the axis, and natively-clickable items (removing the canvas hit-test machinery).

## Motivation / requirements

- **Orientation:** `legendOrientation = Horizontal | Vertical`, independent of `legendPosition`. Default `Horizontal`.
- **Scrollable container:** many legend items scroll instead of clipping (horizontal legend scrolls horizontally; vertical scrolls vertically).
- **Outside the axis:** the legend is a sibling Compose component outside the plot Canvas, in a layout wrapping the chart — it never overlaps the plot/axis.
- **Pie legend:** pie uses the same component (delivers a proper pie legend).

## Non-goals

- No Material3 in `:ui-charts` (legend uses `androidx.compose.foundation` only).
- No change to chart data rendering (lines/bars/slices) beyond removing the in-canvas legend draw + reserve.
- No new selection behavior (the `TODO(Phase 4)` series-aware data selection stays deferred).

## Global constraints (bind every task)

- `:ui-charts` must not import Material3.
- All visual values from `ChartTheme`; KDoc on every public/internal API.
- Statelessness: legend visibility stays hoisted (`hiddenSeries` + `onLegendItemClick`); only ephemeral UI state (scroll state) is local.
- `./gradlew` is Gradle 8.11.1 (untracked wrapper — never commit `gradlew`/`gradlew.bat`/`gradle-wrapper.jar`).
- Tests: `:ui-charts:testDebugUnitTest`, `:ui-charts:verifyPaparazziDebug` (goldens gitignored → `git add -f`).
- **Feature Demo Rule** (per `ui-charts/CLAUDE.md`): demo in `:sample-charts`.

## Architecture

### New: `PrismChartLegend` (public composable, `ui-charts/.../legend/PrismChartLegend.kt`)

```kotlin
@Composable
fun PrismChartLegend(
    entries: List<LegendEntry>,
    orientation: LegendOrientation,
    theme: ChartTheme = DefaultPrismChartTheme(),
    onItemClick: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
)
```
- `Horizontal` → `Row(modifier.horizontalScroll(rememberScrollState()))`; `Vertical` → `Column(modifier.verticalScroll(rememberScrollState()))`.
- Each item: a swatch (`Box` with `background(entry.color)`, size `theme.legendSwatchSize`) + gap + `BasicText(entry.label, theme.legendLabelStyle)`, separated by `theme.legendItemSpacing`.
- When `onItemClick != null`, each item is wrapped in `Modifier.clickable { onItemClick(entry.label) }`.
- When `entry.enabled == false`, swatch + label render at `theme.legendDisabledAlpha` (via `graphicsLayer { alpha = ... }` or color-copy — foundation-safe).
- Foundation only: `Row`/`Column`/`Box`/`Spacer`, `horizontalScroll`/`verticalScroll`, `clickable`, `background`, `BasicText`. No Material3.

`LegendEntry(label, color, enabled = true)` is reused as-is (already in `common/LegendRenderer.kt`; may relocate to the legend package — implementer's call, keep it `internal`-or-public consistent with use).

### New: `LegendOrientation` enum (`contract/LegendOrientation.kt`)
`enum class LegendOrientation { Horizontal, Vertical }`.

### New: `legendEntriesFor` helper (`common` or `legend` package)
```kotlin
internal fun legendEntriesFor(data: ChartData, theme: ChartTheme, hiddenSeries: Set<String>): List<LegendEntry>
```
- Multi-series (`data.series` non-empty): one entry per series — `LegendEntry(name, colors[i % n], enabled = name !in hiddenSeries)`.
- Single-series line: `listOf(LegendEntry(data.label, colors[0]))`.
- Single-series bar: per category — `dataPoints.mapIndexed { i, p -> LegendEntry(p.label, colors[i % n], enabled = p.label !in hiddenSeries) }`.
- Pie: per slice — `dataPoints.mapIndexed { i, p -> LegendEntry(p.label, colors[i % n], enabled = p.label !in hiddenSeries) }`.
This consolidates the per-chart entry logic currently scattered in the renderers.

### Chart composable layout change (line, bar, pie)

Each chart, when `theme.showLegend`, wraps its existing plot content in a position-driven layout:
```kotlin
val legend = @Composable {
    PrismChartLegend(
        entries = legendEntriesFor(data, theme, hiddenSeries),
        orientation = theme.legendOrientation,
        theme = theme,
        onItemClick = onLegendItemClick,
        modifier = Modifier.legendExtentCap(theme),  // bounds main axis so scroll engages, never eats plot
    )
}
val plot = @Composable { /* existing Canvas / scrollable chart, in a Box(Modifier.weight(1f)) */ }

when (theme.legendPosition) {
    Bottom -> Column(modifier) { Box(Modifier.weight(1f)) { plot() }; legend() }
    Top    -> Column(modifier) { legend(); Box(Modifier.weight(1f)) { plot() } }
    Right  -> Row(modifier)    { Box(Modifier.weight(1f)) { plot() }; legend() }
    Left   -> Row(modifier)    { legend(); Box(Modifier.weight(1f)) { plot() } }
}
```
When `!theme.showLegend`, render just the plot (today's behavior).

`legendExtentCap` = a small modifier helper applying `heightIn(max = theme.legendMaxExtentDp)` (Top/Bottom) or `widthIn(max = theme.legendMaxExtentDp)` (Left/Right) so the legend region is bounded and scrolls beyond the cap rather than starving the plot.

### Removals (canvas legend machinery)
- `common/LegendRenderer.kt`: `drawLegend` + `computeLegendItemRects` (delete; `LegendEntry` kept/relocated).
- `common/CartesianBoundsCalculator.kt`: drop the legend reserve from insets (the outer layout now owns legend space). Plot bounds no longer shrink for the legend.
- `PieChartRenderer`: drop the bottom legend reserve + legend draw; pie Canvas just draws the pie within its (now legend-free) box.
- Line/bar/pie composables: remove `legendItemRects`, `recomputeLegendRects`, and the legend-first branch in the tap handler (legend clicks now come from `PrismChartLegend`). The data-tap handler reverts to data-only.
- `ChartTheme.legendWidth` (Phase 3): remove (obsolete — was the canvas L/R band width).

### Theme changes
| Property | Change | Default |
|---|---|---|
| `legendOrientation: LegendOrientation` | **add** | `Horizontal` |
| `legendMaxExtentDp: Dp` | **add** | `160.dp` |
| `legendWidth: Dp` | **remove** | — |
| `legendPosition`, `legendDisabledAlpha`, `legendSwatchSize`, `legendSwatchLabelGap`, `legendItemSpacing`, `legendLabelStyle`, `showLegend` | keep | unchanged |

## Data flow

`ChartData` + `hiddenSeries` → `legendEntriesFor` → `List<LegendEntry>` → `PrismChartLegend` (renders + emits clicks) → `onLegendItemClick(name)` → parent toggles `hiddenSeries` → recomposition hides series in plot (`resolveRenderSeries` filter, unchanged) and dims the legend entry. The plot Canvas no longer knows about the legend at all.

## Error handling & edge cases

- No entries / `showLegend = false` → no legend region rendered (plot fills the cell).
- All series hidden → plot draws axes/grid only (existing behavior), legend still lists all entries dimmed and clickable (re-enable path) — now trivially correct since the legend is independent of the plot's empty state.
- Many entries → legend scrolls (the headline feature); capped by `legendMaxExtentDp`.
- Orientation vs position mismatch (e.g., Vertical at Bottom) → works: a vertical Column capped at `legendMaxExtentDp` height, scrolls.
- Scrollable chart (minBarWidth/minPointSpacing) → plot scroll stays inside the plot cell; legend is outside and does not scroll with the plot.

## Testing

- **Unit:** `legendEntriesFor` (multi/single/bar-per-category/pie-per-slice/hidden flagging).
- **Paparazzi:** `PrismChartLegend` standalone (horizontal, vertical, with a disabled/dimmed item); each chart with legend at a couple positions/orientations; a many-items legend showing the scroll container; pie with legend.
- **Robolectric/Compose:** clicking a legend item fires `onItemClick(label)`; data tap on the plot still fires `onDataPointClick` and is unaffected by the legend.

## Phasing (sequential plans)

1. `LegendOrientation` + `legendOrientation`/`legendMaxExtentDp` theme props (+ remove `legendWidth`) + `legendEntriesFor` helper + `PrismChartLegend` component (standalone, golden + unit + click test).
2. Line: wrap layout; remove line's canvas legend draw, bounds reserve usage, and legend hit-test.
3. Bar: same.
4. Pie: same (delivers pie legend).
5. `:sample-charts` demo (orientation selector + many-items scroll demo) + docs; final cleanup (delete `drawLegend`/`computeLegendItemRects`, `legendWidth`).

## Open questions

None — resolved during brainstorming (full canvas-legend replacement; `legendOrientation` independent, default `Horizontal`).
