# Nice Axis Ticks & Label Visibility Fix

**Date:** 2026-07-26  
**Status:** Approved  
**Target:** Prism `:ui-charts` module  

---

## Problem Statement

### Visible Issues

1. **Y-axis labels invisible:** Bar chart Y-axis labels are clipped off-screen or hidden, especially in scrollable mode. For example, labels for intermediate tick values (e.g., "200" in a 0–1000 range) disappear while only the max tick label shows.

2. **X-axis labels drop at edges:** First and last bar labels disappear when the bar center is near the canvas boundary, even though there's space to draw them.

3. **Ugly, irregular tick values:** Y-axis ticks display awkward numbers like `11.14K`, `2.2K`, `4.4K` instead of clean values like `2.5K`, `5K`, `10K`.

### Root Causes

1. **Label visibility (Y-axis):**
   - `computeCartesianChartBounds()` reserves space for Y-axis inset by measuring only `formatAxisValue(maxValue)`.
   - Intermediate ticks often format to *wider* strings. Example: maxValue=1000 → `"1K"` (2 chars), but tick=200 → `"200"` (3 chars).
   - In `drawYAxisLabels()`, the label `textX = bounds.left - labelWidth - gap` goes negative for wider labels. The guard `if (textX >= 0f)` hides them.
   - The scrollable Y-axis panel width is calculated the same way, misaligning with actual label positions.

2. **Label visibility (X-axis):**
   - Guard `if (textX >= 0f && textX + width <= size.width)` drops first/last bar labels when the bar center is close to the canvas edge.

3. **Irregular ticks:**
   - Current algorithm: evenly space ticks regardless of range → `ticks = [min + i × (max−min)/tickCount]` for i=0..tickCount.
   - This produces mathematically even spacing, not human-readable values.
   - Example: dataMax=11,143, tickCount=5 → step=2,228.6 → ticks: `0, 2,228.6, 4,457.2, 6,685.8, 8,914.4, 11,143`.
   - Formatted: `0, 2.23K, 4.46K, 6.69K, 8.91K, 11.14K` — hard to reason about.

---

## Solution Overview

Implement **nice scale algorithm** (D3/Matplotlib standard) to generate clean tick values, and **measure across all ticks** to ensure label visibility.

### High-Level Approach

1. **New `NiceScale` data class** — encapsulates computed ticks and the "nice" maximum:
   ```kotlin
   data class NiceScale(
       val ticks: List<Double>,  // actual tick values to render
       val niceMax: Double        // use for height fractions instead of raw dataMax
   )
   ```

2. **Pure algorithm** — `computeNiceTicks(dataMax, targetCount): NiceScale`
   - Computes clean tick boundaries using magnitude + nice fraction strategy
   - Thread-safe, no Android imports, fully testable

3. **Thread through rendering pipeline:**
   - Renderers compute `NiceScale` once per draw
   - Pass `niceScale.ticks` to label drawers
   - Pass `niceScale.niceMax` for geometry calculations
   - Bounds calculator measures *widest* label across all ticks

4. **X-axis label fix** — replace clipping guard with clamping; always draw, let canvas clip naturally.

---

## Design Details

### 1. `NiceScale` Data Class & Algorithm

**File:** `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/NiceScale.kt`

```kotlin
internal data class NiceScale(
    val ticks: List<Double>,
    val niceMax: Double
)

internal fun computeNiceTicks(dataMax: Double, targetCount: Int): NiceScale {
    // Clamp to safe minimums: dataMax > 0, targetCount >= 1
    val safeMax = dataMax.coerceAtLeast(1e-10)
    val safeCount = targetCount.coerceAtLeast(1)

    // Step 1: Compute rough step size
    val roughStep = safeMax / safeCount
    
    // Step 2: Find the magnitude (power of 10)
    val magnitude = 10.0.pow(floor(log10(roughStep)))
    
    // Step 3: Normalize and pick a nice fraction
    val normalized = roughStep / magnitude
    val niceFraction = when {
        normalized < 1.5 -> 1.0
        normalized < 2.2 -> 2.0
        normalized < 3.0 -> 2.5
        normalized < 7.0 -> 5.0
        else -> 10.0
    }
    
    // Step 4: Compute step and niceMax
    val step = niceFraction * magnitude
    val niceMax = ceil(safeMax / step) * step
    
    // Step 5: Generate ticks from 0 to niceMax
    val ticks = mutableListOf<Double>()
    var tick = 0.0
    while (tick <= niceMax + 1e-9) {  // epsilon for floating-point safety
        ticks.add(tick)
        tick += step
    }
    
    return NiceScale(ticks, niceMax)
}
```

**Examples:**
- `computeNiceTicks(11143.0, 5)` → `NiceScale([0, 2500, 5000, 7500, 10000, 12500], 12500)`
- `computeNiceTicks(0.87, 5)` → `NiceScale([0, 0.2, 0.4, 0.6, 0.8, 1.0], 1.0)`
- `computeNiceTicks(42.0, 5)` → `NiceScale([0, 10, 20, 30, 40, 50], 50)`

### 2. `computeCartesianChartBounds` — Measure Widest Tick Label

**File:** `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/CartesianBoundsCalculator.kt`

**Current signature:**
```kotlin
fun computeCartesianChartBounds(
    canvasSize: Size,
    density: Density,
    theme: ChartTheme,
    textMeasurer: TextMeasurer,
    maxValue: Double,
    hasLabels: Boolean = true
): ChartBounds
```

**New signature:**
```kotlin
fun computeCartesianChartBounds(
    canvasSize: Size,
    density: Density,
    theme: ChartTheme,
    textMeasurer: TextMeasurer,
    niceScale: NiceScale,
    hasLabels: Boolean = true
): ChartBounds
```

**Implementation change:**
```kotlin
val yLabelInset = if (theme.showYAxisLabels) {
    // Measure the actual WIDEST label (by pixel width) across all ticks, not just max
    val widestLabelWidth = niceScale.ticks
        .maxOfOrNull { tick ->
            val label = formatAxisValue(tick)
            textMeasurer.measure(label, theme.axisLabelStyle).size.width
        }
        ?.toFloat() ?: 0f
    widestLabelWidth + labelGapPx
} else 0f
```

This ensures enough space is reserved for all tick labels by measuring actual pixel widths in the target font, not string length.

### 3. `drawYAxisLabels` — Iterate Ticks Directly

**File:** `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/AxisRenderer.kt`

**Current signature:**
```kotlin
fun DrawScope.drawYAxisLabels(
    bounds: ChartBounds,
    minValue: Double,
    maxValue: Double,
    tickCount: Int,
    theme: ChartTheme,
    textMeasurer: TextMeasurer,
    valueFormatter: ((String) -> String)? = null
)
```

**New signature:**
```kotlin
fun DrawScope.drawYAxisLabels(
    bounds: ChartBounds,
    niceScale: NiceScale,
    theme: ChartTheme,
    textMeasurer: TextMeasurer,
    valueFormatter: ((String) -> String)? = null
)
```

**Implementation:**
```kotlin
for (tick in niceScale.ticks) {
    val fraction = tick / niceScale.niceMax
    val y = bounds.bottom - fraction * bounds.height

    // Tick mark
    drawLine(
        color = theme.axisColor,
        start = Offset(bounds.left - 4f, y),
        end = Offset(bounds.left, y),
        strokeWidth = 1f
    )

    // Label
    val rawLabel = formatAxisValue(tick)
    val label = try {
        valueFormatter?.invoke(rawLabel) ?: rawLabel
    } catch (e: Exception) {
        rawLabel
    }
    val result = textMeasurer.measure(label, theme.axisLabelStyle)
    val textX = bounds.left - result.size.width - gapPx - 4f
    val textY = y - result.size.height / 2f
    
    // Always draw; don't drop based on textX < 0 (bounds calculator has already reserved space)
    drawText(result, topLeft = Offset(textX, textY))
}
```

### 4. `drawXAxisLabels` — Clamp Instead of Clip

**File:** `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/AxisRenderer.kt`

**Current logic (drops labels at edges):**
```kotlin
if (!isFirst && !isLast && x - lastDrawnX < minSpacing) return@forEachIndexed
val result = textMeasurer.measure(label, theme.axisLabelStyle)
val textX = x - result.size.width / 2f
if (textX >= 0f && textX + result.size.width <= size.width) {  // GUARD DROPS LABELS
    drawText(result, topLeft = Offset(textX, baselineY))
}
```

**New logic (clamps instead):**
```kotlin
if (!isFirst && !isLast && x - lastDrawnX < minSpacing) return@forEachIndexed
val result = textMeasurer.measure(label, theme.axisLabelStyle)
val textX = x - result.size.width / 2f
// Clamp to valid range, don't drop
val clampedX = textX.coerceIn(0f, (size.width - result.size.width).coerceAtLeast(0f))
drawText(result, topLeft = Offset(clampedX, baselineY))
lastDrawnX = x
```

Canvas clips naturally at boundaries, so no text escapes.

### 5. `BarChartRenderer.draw()` — Compute & Thread NiceScale

**File:** `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/BarChartRenderer.kt`

**Key change:** Compute `maxValue` first (from visible series or fallback), then derive `NiceScale` immediately, so it's available in all code paths.

At the start of the `draw` function, after computing `visibleSeries` and `maxValue`:
```kotlin
// After computing maxValue from visibleSeries (or using fallback if all hidden)
val maxValue = when (theme.barGrouping) {
    BarGrouping.Grouped ->
        visibleSeries.flatMap { it.dataPoints.map { p -> p.value } }.maxOrNull() ?: 1.0
    BarGrouping.Stacked ->
        (0 until categoryCount).maxOf { i -> visibleSeries.sumOf { s -> s.dataPoints.getOrNull(i)?.value ?: 0.0 } }
}.let { if (it <= 0.0) 1.0 else it }

// Compute NiceScale immediately after maxValue is finalized
val niceScale = computeNiceTicks(maxValue, theme.yAxisTickCount)
```

This placement ensures `niceScale` is computed in both the isEmpty branch and the normal path.

**Usage:** Replace all occurrences of `maxValue` with `niceScale.niceMax` in geometry calculations:
- Bounds: `computeCartesianChartBounds(..., niceScale = niceScale, ...)`
- Grid: `drawHorizontalGrid(bounds, theme, niceScale.ticks.size - 1)`
- Y-axis labels: `drawYAxisLabels(bounds, niceScale, theme, textMeasurer, valueFormatter)`

**Both the isEmpty and normal rendering paths** use the same `niceScale`, avoiding duplication.

### 6. `BarChartRenderer.drawYAxisPanel()` — NiceScale for Panel Width

**File:** `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/BarChartRenderer.kt`

**Current signature:**
```kotlin
fun DrawScope.drawYAxisPanel(
    minValue: Double,
    maxValue: Double,
    theme: ChartTheme,
    textMeasurer: TextMeasurer,
    valueFormatter: ((String) -> String)? = null
)
```

**New signature:**
```kotlin
fun DrawScope.drawYAxisPanel(
    niceScale: NiceScale,
    theme: ChartTheme,
    textMeasurer: TextMeasurer,
    valueFormatter: ((String) -> String)? = null
)
```

Use `niceScale.ticks` for label drawing. Callers must provide the `NiceScale`.

### 7. `PrismBarChart` Scrollable Layout — Panel Width Calculation

**File:** `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/PrismBarChart.kt`

**Current:**
```kotlin
val yAxisWidthDp: Dp = with(density) {
    val sample = textMeasurer.measure(formatAxisValue(maxValue), plotTheme.axisLabelStyle)
    (plotTheme.chartPadding.toPx() + sample.size.width + plotTheme.axisLabelGap.toPx()).toDp()
}
```

**New:**
```kotlin
val niceScale = computeNiceTicks(maxValue, plotTheme.yAxisTickCount)
val yAxisWidthDp: Dp = with(density) {
    val widestLabelWidth = niceScale.ticks
        .maxOfOrNull { tick ->
            val label = formatAxisValue(tick)
            textMeasurer.measure(label, plotTheme.axisLabelStyle).size.width
        }
        ?.toFloat() ?: 0f
    (plotTheme.chartPadding.toPx() + widestLabelWidth + plotTheme.axisLabelGap.toPx()).toDp()
}
```

Then pass `niceScale` to `drawYAxisPanel()`:
```kotlin
drawYAxisPanel(
    niceScale = niceScale,
    theme = plotTheme,
    textMeasurer = textMeasurer,
    valueFormatter = valueFormatter
)
```

This ensures the panel width reserves space for the actual widest label (by pixel width), and the panel receives the same `niceScale` for consistent rendering.

### 8. `LineChartRenderer` — Same Pattern as Bar

Apply the same changes:
- Compute `NiceScale` once at draw time
- Replace `maxValue` with `niceScale.niceMax`
- Pass `niceScale` to bounds, grid, and label drawers

### 9. `drawHorizontalGrid` — Tick Count from NiceScale

**File:** `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/GridRenderer.kt`

Callers now pass the grid tick count derived from `NiceScale`:
```kotlin
drawHorizontalGrid(bounds, theme, niceScale.ticks.size - 1)
```

No API change to `drawHorizontalGrid`; callers compute tick count from `niceScale.ticks.size`.

---

## Testing Strategy

### Unit Tests

**File:** `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/common/NiceScaleTest.kt`

Test cases for `computeNiceTicks`:

1. **Edge cases:**
   - `dataMax = 0.0` → returns `NiceScale([0.0, 1.0], 1.0)`
   - `dataMax < 0.0` → returns safe fallback
   - `targetCount <= 0` → returns safe fallback

2. **Powers of 10:**
   - `(1000, 5)` → `[0, 250, 500, 750, 1000]` or `[0, 200, 400, 600, 800, 1000]` (clean boundaries)
   - `(10_000, 5)` → `[0, 2500, 5000, 7500, 10000]`
   - `(1_000_000, 5)` → `[0, 250000, 500000, 750000, 1000000]`

3. **Decimals:**
   - `(0.87, 5)` → `[0, 0.2, 0.4, 0.6, 0.8, 1.0]`
   - `(0.123, 3)` → `[0, 0.05, 0.1, 0.15]` or similar
   - `(3.14, 5)` → `[0, 1, 2, 3, 4]` or `[0, 0.5, 1.0, 1.5, 2.0, 2.5, 3.0, 3.5]`

4. **Tick count reasonableness:**
   - `ticks.size` should be within `targetCount ± 2`
   - `ticks.size >= 2` (always at least `[0, niceMax]`)

5. **Monotonicity & spacing:**
   - Ticks are monotonically increasing
   - Step between consecutive ticks is constant
   - `niceMax >= dataMax`

6. **Determinism:**
   - Multiple calls with same inputs produce identical results
   - Formatted labels are stable

### Render & Integration Tests

Enhance existing render tests in `ui-charts/src/test/kotlin/...`:

1. **Y-axis label visibility:**
   - In `BarChartRenderTest.kt`, add assertion: all Y-axis label positions have `textX >= 0` after bounds calculation
   - Verify no labels are hidden by the removed `if (textX >= 0f)` guard
   - Test data: `ChartData` with maxValue=11143, verify all 6 ticks visible

2. **Label pixel-width measurement (not string length):**
   - Verify that bounds calculator calls `textMeasurer.measure(...).size.width`, not string length
   - Test with labels of different lengths in a proportional font (e.g., "0.1" vs "1000" — shorter string but potentially wider)

3. **Scrollable panel alignment:**
   - In `PrismBarChartTest.kt`, verify `yAxisWidthDp` matches the actual widest formatted label width
   - Check that Y-axis panel and chart canvas labels align vertically (no drift on scroll)

4. **X-axis label edges:**
   - Add regression test: first and last bar labels must be visible (clamped, not clipped)
   - Compare before/after clamping logic; verify old behavior dropped first/last label at edges

5. **Grid & tick consistency:**
   - Verify grid line count = `niceScale.ticks.size - 1`
   - Confirm grid lines align exactly with tick marks

6. **isEmpty edge case:**
   - Test with `ChartData(dataPoints = emptyList(), series = emptyList())`
   - Verify NiceScale computation still occurs (fallbackMaxValue = 1.0) and Y-axis renders correctly

### Manual Testing

Dashboard and detail screens with sample data:

1. **Large data (11,143):**
   - Verify Y-axis shows `0, 2.5K, 5K, 7.5K, 10K, 12.5K` (not `0, 2.2K, 4.4K, ...`)
   - All labels visible
   - Scrollable bar chart panel aligns with canvas labels

2. **Small data (0–1 range):**
   - Verify Y-axis shows `0, 0.2, 0.4, 0.6, 0.8, 1.0` (not `0.1, 0.2, 0.3, ...`)

3. **Bar charts with many categories:**
   - First and last bar labels visible at edges
   - No label clipping by boundary guard

4. **Negative data ranges** (if applicable):
   - Verify clamp to `max(dataMax, 1e-10)` handles edge cases without fallback artifacts

5. **Workout table stats (if rendered as chart):**
   - Duration in minutes displays sensibly
   - Dates display correctly with formatter integration

---

## Breaking Changes

**None.** All API signatures that change are internal (prefixed `internal`). Public composables (`PrismBarChart`, `PrismLineChart`, etc.) remain unchanged.

---

## Files Changed

### New Files
- `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/NiceScale.kt`
- `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/common/NiceScaleTest.kt`

### Modified Files
- `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/CartesianBoundsCalculator.kt`
- `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/AxisRenderer.kt`
- `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/GridRenderer.kt`
- `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/BarChartRenderer.kt`
- `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/PrismBarChart.kt`
- `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/line/LineChartRenderer.kt`
- `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/line/PrismLineChart.kt` (same pattern)
- `ui-charts/src/test/kotlin/...` (enhance render tests)

---

## Success Criteria

1. ✅ Y-axis labels all visible (no clipping by `textX >= 0f` guard)
2. ✅ X-axis labels visible at bar edges (clamped, not dropped)
3. ✅ Tick values are human-readable (1K, 2.5K, 5K; 0.2, 0.4, 0.6)
4. ✅ Tick spacing is uniform (constant step)
5. ✅ Scrollable bar chart panel aligns with label positions
6. ✅ All new unit tests pass
7. ✅ All existing render tests pass; enhancements added for label visibility
8. ✅ Manual testing on dashboard/detail screens confirms clean labels and visibility
9. ✅ No breaking API changes

---

## Implementation Notes

- Use `kotlin.math.log10`, `kotlin.math.floor`, `kotlin.math.ceil`, `kotlin.math.pow` from stdlib (no Android imports in NiceScale.kt)
- Floating-point safety: add small epsilon (1e-9) when comparing tick >= niceMax
- Thread-safety: `computeNiceTicks` is pure; stateless renderers store result locally
- Backward compat: theme's `yAxisTickCount` remains a *target hint*, not an exact count

