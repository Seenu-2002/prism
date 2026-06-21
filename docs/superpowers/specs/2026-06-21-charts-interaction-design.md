# Charts Interaction Enhancements — Design

**Date:** 2026-06-21
**Module:** `:ui-charts` (with previews in `:sample-charts`)
**Status:** Approved for planning

## Summary

Three requests came in for the charts. Investigation showed two are already implemented;
this work fills the real gaps:

| Request | Current state | Work in this spec |
|---|---|---|
| 1. Tap nearby point (hard to hit exact point) | Line ✅ (`minByOrNull` + 40px const), Pie ✅ (wedge hit-test), **Bar ❌** (exact `rect.contains`) | Add nearest-bar fallback; move tap tolerance into `ChartTheme` |
| 2. Overlay tooltip | Canvas-drawn tooltip exists but is **clipped** to canvas and **scrolls away** in scroll mode | New **long-press + drag scrub** tooltip rendered as a **Compose overlay layer** (line + bar) |
| 3. Bezier lines + area gradient | Both already exist (`theme.smoothCurve`, `theme.showAreaFill` + `areaFillAlpha`) | **No renderer change** — add `:sample-charts` preview sections |

## Non-goals

- No pie-chart scrub (angular geometry doesn't map to a horizontal scrub gesture; pie keeps tap + canvas tooltip).
- No change to the existing tap-selection / `onDataPointClick` / persistent-highlight path.
- No new bezier mode (monotone) and no new gradient theme knobs — explicitly deferred.
- No Material3 in `:ui-charts` (hard module rule).

## Statelessness boundary (clarification)

`ui-charts/CLAUDE.md` currently says "no `remember { mutableStateOf }`." The **live code already
contradicts this**: `PrismLineChart` uses `var zoomFactor by remember { mutableStateOf(1f) }` and
`remember { mutableListOf() }` for hit-test caches. The real, established boundary is:

- **Ephemeral interaction state** (zoom factor, hit-test position cache, transient scrub point) — allowed, local to the composable.
- **Business / selection state** (the selected data point) — hoisted to the parent via `selectedDataPoint` + `onDataPointClick`.

The scrub point is ephemeral interaction state, same category as `zoomFactor`. This spec updates
`ui-charts/CLAUDE.md` to state this boundary explicitly so the rule matches reality.

## Feature 1 — Nearest-point tap for bar chart

**Problem:** `bar/PrismBarChart.kt` tap handler uses `barRects.firstOrNull { it.rect.contains(tapOffset) }`.
Thin bars (default `minBarWidth = 12.dp`) and taps just outside a bar register no hit.

**Change:**
1. In the tap handler, if no rect contains the tap, fall back to the bar whose **center-x** is nearest
   the tap x, accepting it only when within `tapHitToleranceDp` (converted to px). Vertical position is
   ignored for the fallback (matches "tap the column" intent).
2. Replace the line chart's hardcoded `LineChartDefaults.POINT_HIT_TOLERANCE_PX = 40f` with
   `theme.tapHitToleranceDp` (converted via `LocalDensity`). Keep `LineChartDefaults` only if other
   constants remain; otherwise remove the now-empty tolerance const.

**Pie:** unchanged — wedge hit-test is already forgiving.

## Feature 2 — Scrub tooltip overlay (line + bar)

### Gesture

- **Trigger:** `detectDragGesturesAfterLongPress` (long-press, then drag). Disambiguates from:
  - **Tap** → still fires `onDataPointClick` (existing).
  - **Single-finger scroll** in scrollable mode → still scrolls (drag without long-press).
  - **Pinch zoom** → still works (2-finger).
- **During drag:** resolve the nearest element to the finger x (reusing `pointPositions` for line,
  `barRects` for bar) and store it as ephemeral `var scrubbed by remember { mutableStateOf<ScrubTarget?>(null) }`.
- **On release / cancel:** `scrubbed = null` → tooltip hides. Scrub is fully transient; it does **not**
  alter the selected point.

`ScrubTarget` is a small internal holder: `data class ScrubTarget(val anchor: Offset, val point: DataPoint)`
(canvas-coordinate anchor + the data point).

### Overlay rendering

New shared file `common/ChartScrubOverlay.kt` — a **foundation-only** composable (no Material3):

```kotlin
@Composable
internal fun ChartScrubOverlay(
    target: ScrubTarget?,
    theme: ChartTheme,
    canvasWidthPx: Float,
    modifier: Modifier = Modifier,
)
```

- Renders nothing when `target == null`.
- A `Box` with `theme.tooltipBackgroundColor` background + `BasicText` rows (label small, value bold)
  using `theme.tooltipTextColor`, positioned via `Modifier.offset { IntOffset(...) }`.
- Horizontal position clamped to `[0, canvasWidthPx - tooltipWidth]`; vertical position floats just
  above the anchor and is allowed to sit at the top of the chart area (unlike the canvas tooltip it
  never clips to the data point).

### Composable wiring (line and bar)

Wrap the existing Canvas (in **both** the scrollable and non-scrollable branches) in a `Box`:

```
Box
 ├── Canvas( ... existing draw ... , .then(scrubGestureModifier).then(tapModifier) )
 └── ChartScrubOverlay(target = scrubbed, theme = theme, canvasWidthPx = <canvas px width>)
```

- The overlay is a **sibling of the Canvas inside the innermost width-constrained Box**. In scrollable
  mode that Box lives inside `horizontalScroll`, so the overlay shares the canvas coordinate space —
  no scroll-offset math needed; the tooltip tracks the scrubbed point through scroll.
- Optional **crosshair**: when `theme.showScrubCrosshair`, draw a vertical line at the scrub anchor x
  inside the Canvas `draw()` (passed the scrub anchor). Drawing it in-canvas keeps it aligned with
  content in scroll mode.

Pie: not wrapped, no scrub.

### Renderer changes

- `LineChartRenderer.draw` / `BarChartRenderer.draw` gain an optional `scrubAnchorX: Float? = null`
  param; when non-null and `theme.showScrubCrosshair`, draw the vertical crosshair line
  (`theme.crosshairColor`) from top to baseline at that x. This is the only renderer change for scrub
  (the tooltip itself is the Compose overlay, not canvas).

## Feature 3 — Sample previews only

Add sections to `sample-charts/.../ChartsSampleScreen.kt` (no library code):

- **"Line Chart — Smooth (Bezier)"** — `DefaultPrismChartTheme(smoothCurve = true)`.
- **"Line Chart — Area Gradient"** — `DefaultPrismChartTheme(showAreaFill = true, smoothCurve = true)`.
- **"Line Chart — Scrub Tooltip"** — standard theme; caption telling the user to long-press and drag.
- **"Bar Chart — Scrub Tooltip"** — standard theme; same caption.

## `ChartTheme` additions

All as interface defaults, also added as `DefaultPrismChartTheme` constructor params:

| Property | Type | Default | Purpose |
|---|---|---|---|
| `tapHitToleranceDp` | `Dp` | `20.dp` | Tap tolerance for line nearest-point + bar nearest-bar fallback (replaces 40px const) |
| `scrubEnabled` | `Boolean` | `true` | Enables long-press-drag scrub on line + bar |
| `showScrubCrosshair` | `Boolean` | `true` | Vertical crosshair line at the scrub x |
| `crosshairColor` | `Color` | `Color(0x99000000)` (≈60% black) | Crosshair color |

Scrub reuses existing tooltip colors (`tooltipBackgroundColor`, `tooltipTextColor`, `tooltipCornerRadius`).

## Files touched

**`:ui-charts`**
- `contract/ChartTheme.kt` — 4 new properties.
- `theme/DefaultPrismChartTheme.kt` — 4 new constructor params + wiring.
- `common/ChartScrubOverlay.kt` — **new** overlay composable + `ScrubTarget`.
- `line/PrismLineChart.kt` — Box wrap, long-press-drag scrub gesture, overlay, themed tolerance.
- `line/LineChartRenderer.kt` — optional `scrubAnchorX` crosshair.
- `line/LineChartDefaults.kt` — remove/trim hardcoded tolerance const.
- `bar/PrismBarChart.kt` — nearest-bar fallback, Box wrap, scrub gesture, overlay.
- `bar/BarChartRenderer.kt` — optional `scrubAnchorX` crosshair.
- `CLAUDE.md` — statelessness boundary clarification; document scrub + tap tolerance.

**`:sample-charts`**
- `ChartsSampleScreen.kt` — 4 new preview sections.

## Error handling & edge cases

- Empty data: scrub gesture is a no-op (nearest resolves to null → no overlay). Existing `EmptyChart` path unaffected.
- Single point: scrub snaps to the one point.
- Scrub x beyond first/last element: clamp to nearest end element (always show the closest).
- `scrubEnabled = false`: no long-press gesture attached; tap + scroll + zoom unchanged.
- Overlay near top edge: floats at top of chart area, never clipped (the whole point vs the canvas tooltip).

## Testing

Per `docs/testing-guidelines.md` (Paparazzi + Compose UI test):

- **Paparazzi**: line/bar with a non-null scrub target (drive via a test-only entry or by snapshotting
  `ChartScrubOverlay` directly with a fixed target) — verify overlay renders unclipped near the top edge;
  smooth-curve and area-gradient snapshots in `:sample-charts`.
- **Compose UI test**: bar nearest-bar fallback fires `onDataPointClick` for a tap *between/near* bars;
  long-press-drag updates the scrubbed point; release hides the overlay and leaves `selectedDataPoint` unchanged.
- **Unit**: nearest-element resolution (nearest by center-x within tolerance; clamp past ends).

## Open questions

None — all resolved during brainstorming.
