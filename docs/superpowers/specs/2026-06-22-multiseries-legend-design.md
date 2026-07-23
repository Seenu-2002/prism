# Multi-series + Legend System — Design

**Date:** 2026-06-22
**Module:** `:ui-charts` (model touch in `:core`, demos in `:sample-charts`)
**Status:** Approved for planning
**Branch guidance:** Land on its **own branch off `master`** after `feature/charts-interaction` is merged. Do not stack on the scrub branch — these are independent features and mixing them muddies review/history.

## Summary

A basic per-item canvas legend already exists (`common/LegendRenderer.kt::drawLegend`, gated by `theme.showLegend`, drawn below the plot, wrapping). `ChartData.series: List<DataSeries>` exists in `:core` but **no chart renders it** — every renderer draws only `data.dataPoints` as a single series. This feature makes the legend meaningful by adding true multi-series rendering, legend positioning, and interactive show/hide.

Five components, implemented in phases:

1. **Series resolution** — normalize `ChartData` → `List<RenderSeries>`.
2. **Multi-series rendering** — line (multiple lines) + bar (grouped/stacked) + series-based legend.
3. **Legend position** — `Top | Bottom | Left | Right`.
4. **Interactive legend** — hoisted `hiddenSeries` + `onLegendItemClick`, legend item hit-testing.
5. **Demos** — `:sample-charts`.

## Non-goals

- No multi-series for pie (inherently single-series; slices already legend per-slice). Pie gains position + interactive (toggle slices) support only.
- No new chart types.
- No change to the existing scrub/tap behavior beyond the hit-test geometry reconciliation that grouped/stacked bars force.
- No Material3 in `:ui-charts`.

## Global constraints (bind every task)

- `:ui-charts` must not import Material3.
- All visual values from `ChartTheme`.
- KDoc on every public API.
- Statelessness: ephemeral interaction state local; business state (selection, `hiddenSeries`) hoisted.
- `:core` stays Android-free; model changes are `@Serializable` data classes only.
- Run tests via `./gradlew :ui-charts:testDebugUnitTest` and `:ui-charts:verifyPaparazziDebug` (Gradle 8.11.1; Paparazzi works there).

## Component 1 — Series resolution

New pure helper in `common/SeriesResolver.kt`:

```kotlin
internal data class RenderSeries(
    val name: String,
    val color: Color,
    val dataPoints: List<DataPoint>,
    val hidden: Boolean,
)

internal fun resolveRenderSeries(
    data: ChartData,
    colors: List<Color>,
    hiddenSeries: Set<String>,
): List<RenderSeries>
```

- `data.series` non-empty → one `RenderSeries` per `DataSeries`; `color = colors[i % colors.size]`; `name = series.name`.
- else → single `RenderSeries(name = data.label, color = colors[0], dataPoints = data.dataPoints)`.
- `hidden = name in hiddenSeries` — kept in the list (legend shows it dimmed) but skipped when drawing data.

Pure (no Compose/Canvas) → unit-testable on the JVM.

## Component 2 — Multi-series rendering

**Line (`LineChartRenderer`):**
- Iterate visible series; one path + point set each, `series.color`.
- Shared y-bounds = min/max over all **visible** series' values (fallback to `[0,1]` if none visible).
- X positions by category index; categories taken from the longest visible series. Series shorter than the category count simply stop early (no interpolation).
- `pointPositions` (hit-test/scrub) records every drawn point across visible series, paired with its `DataPoint`.

**Bar (`BarChartRenderer` + `BarChartGeometry`):**
- `theme.barGrouping: BarGrouping = Grouped` (`Grouped | Stacked`).
- **Grouped:** each category slot split into N sub-bars (N = visible series count), side by side, `series.color`.
- **Stacked:** one bar per category; visible series stacked bottom-up; y-bounds use per-category **sums**.
- `computeBarRects` becomes the single source for both layouts, returning one `Pair<Rect, DataPoint>` per rendered sub-bar/segment (so existing tap nearest-bar fallback + scrub keep working over `barRects` unchanged — they operate on the list, not on per-category assumptions). Scrub anchor stays `Offset(rect.center.x, rect.top)` per rendered rect.

**Legend semantics:**
- Multi-series (`data.series` non-empty) → legend entries are **series names** (one per series, `series.color`).
- Single-series (only `dataPoints`) → **preserve current behavior**: bar = per-category entries, line = single `data.label`, pie = per-slice. No regression.

**Pie:** unchanged rendering; single-series.

## Component 3 — Legend position

- New enum `contract/LegendPosition.kt`: `Top, Bottom, Left, Right` (in `:ui-charts`, beside `ChartTheme`).
- `theme.legendPosition: LegendPosition = Bottom`.
- `computeCartesianChartBounds` reserves space on the chosen side: Top/Bottom reserve vertical inset (as today for Bottom), Left/Right reserve horizontal inset sized to the widest legend item.
- `drawLegend` lays out a wrapping horizontal row (Top/Bottom) or a vertical stack (Left/Right) within the reserved band.
- Pie's existing `legendReservePx` generalizes to the same position logic.

## Component 4 — Interactive legend

- Chart composables (`PrismLineChart`, `PrismBarChart`, `PrismPieChart`) gain:
  - `hiddenSeries: Set<String> = emptySet()`
  - `onLegendItemClick: ((String) -> Unit)? = null`
- **Single source of legend geometry:** extract `common/LegendGeometry.kt::computeLegendItemRects(entries, bounds, theme, textMeasurer, position): List<Pair<Rect, String>>` used by BOTH `drawLegend` (to render) and an `onSizeChanged`-driven population of a remembered `legendItemRects` list (mirrors the bar `computeBarRects`/`recomputeBarRects` single-source pattern, so hit-testing works without relying on the draw pass — testable under Robolectric).
- A tap (only when `onLegendItemClick != null`) hit-tests `legendItemRects`; a hit fires `onLegendItemClick(seriesName)`. Coexists with the existing tap (`onDataPointClick`) — a tap in the legend band maps to legend; a tap in the plot maps to data. (Resolve by checking `legendItemRects` first; if none hit, fall through to data hit-testing.)
- `LegendEntry` gains `enabled: Boolean = true`; disabled (hidden) entries render dimmed via `color.copy(alpha = theme.legendDisabledAlpha)` and the label in `labelColor.copy(alpha = ...)`.
- New `theme.legendDisabledAlpha: Float = 0.35f`.
- Parent owns `hiddenSeries` (e.g. `remember { mutableStateOf(emptySet<String>()) }`), toggling on callback. Hidden series are excluded from `resolveRenderSeries` drawing but still listed (dimmed) in the legend so they can be re-enabled.

**Pie interactivity:** `onLegendItemClick` toggles slice labels (slice name); hidden slices drop from the pie and dim in the legend.

## Component 5 — Demos (`:sample-charts`)

- A multi-series dataset (`ChartData` with 2–3 `DataSeries`).
- Sections: multi-series line; grouped bar; stacked bar (toggle); legend-position selector (Top/Bottom/Left/Right); interactive show/hide (tap legend → toggles a `remember`ed `hiddenSeries` set, passed back in).

## ChartTheme additions

| Property | Type | Default | Purpose |
|---|---|---|---|
| `legendPosition` | `LegendPosition` | `Bottom` | Legend placement |
| `barGrouping` | `BarGrouping` | `Grouped` | Multi-series bar layout |
| `legendDisabledAlpha` | `Float` | `0.35f` | Dim factor for hidden legend items |

New enums `LegendPosition`, `BarGrouping` in `ui-charts/contract/`.

## Composable signature additions (line, bar, pie)

```kotlin
hiddenSeries: Set<String> = emptySet(),
onLegendItemClick: ((String) -> Unit)? = null,
```
Placed after the existing `selectedDataPoint` / `onDataPointClick` params; defaults keep all existing call sites compiling.

## Files (by phase)

**Phase 1 — series + multi-line + legend entries**
- Create `common/SeriesResolver.kt` (+ test).
- `line/LineChartRenderer.kt` — render visible series; legend entries per series; single-series fallback.
- Adjust `drawLegend`/`LegendEntry` for `enabled`.

**Phase 2 — multi-series bar**
- `contract/ChartTheme.kt` + `contract/BarGrouping.kt`; `theme/DefaultPrismChartTheme.kt`.
- `bar/BarChartGeometry.kt` — grouped + stacked rect generation (single source).
- `bar/BarChartRenderer.kt` + `bar/PrismBarChart.kt` — render from rects; reconcile tap/scrub over per-sub-bar `barRects`.

**Phase 3 — legend position**
- `contract/LegendPosition.kt`; `ChartTheme.legendPosition` + `DefaultPrismChartTheme`.
- `common/CartesianBoundsCalculator.kt` — reserve per position.
- `common/LegendRenderer.kt` — horizontal vs vertical layout per position; pie reserve generalization.

**Phase 4 — interactive legend**
- `common/LegendGeometry.kt::computeLegendItemRects` (+ test).
- `ChartTheme.legendDisabledAlpha` + `DefaultPrismChartTheme`.
- `PrismLineChart` / `PrismBarChart` / `PrismPieChart` — `hiddenSeries` + `onLegendItemClick` params, legend hit-test gesture, `onSizeChanged` legend-rect population, dimmed rendering.

**Phase 5 — demos**
- `sample-charts/.../ChartsSampleScreen.kt` — multi-series sections.

## Error handling & edge cases

- `data.series` empty → single-series fallback (today's behavior); legend unchanged.
- All series hidden → draw axes/grid only (no data), legend still lists all (dimmed) so they can be re-enabled. No crash, no `EmptyChart` (data exists, just hidden).
- Series of differing lengths → render each to its own length; bounds over present values.
- `hiddenSeries` containing unknown names → ignored.
- Grouped bars with many series × categories → relies on existing scrollable/min-width path; sub-bar width = slot width / N.
- Legend tap vs data tap overlap → legend rects checked first; plot taps fall through.

## Testing

- **Unit (JVM):** `resolveRenderSeries` (multi/single/hidden), `computeLegendItemRects` (positions, wrapping, hit mapping), bar grouped/stacked geometry (rect counts/positions), y-bounds with hidden series.
- **Paparazzi:** multi-series line; grouped bar; stacked bar; each legend position; a hidden-series state (dimmed legend + dropped data). Record under the 1× density harness already established.
- **Robolectric/Compose:** legend tap fires `onLegendItemClick(name)`; data tap still fires `onDataPointClick`; hidden series excluded from `barRects`/`pointPositions`.

## Open questions

None — resolved during brainstorming (bar = Grouped+Stacked flag; visibility hoisted).
