# :ui-charts — Stateless Canvas Composables

## Single Responsibility

Provide low-level, fully stateless Compose Canvas chart rendering composables. No Material3 dependency. No state management. Pure presentation layer.

## Dependencies

- `:core` (for `ChartData`, `ChartConfig`, `ChartTheme` models)
- `androidx.compose.ui:ui`
- `androidx.compose.foundation:foundation`
- `androidx.compose.ui:ui-graphics`
- No Material3

## Dependents

- `:ui` (composes charts into dashboard screens)
- `:sample-charts` (uses charts directly in preview/test app)
- `:sample-app` (via `:ui`)

## What's in This Module

### Public Composables

- `PrismLineChart()` — line chart with axes, grid, legend
- `PrismBarChart()` — bar chart with grouped bars
- `PrismPieChart()` — pie/donut chart with slices and labels
- Additional chart types added per `docs/adding-chart-type.md`

### Public Theme Interface

- `ChartTheme` — interface defining all visual properties (consumed from `:core`)
- `DefaultPrismChartTheme()` — factory function for default theme

### Public Interaction Types

- `DataPoint` — single data point (consumed from `:core`)

### Internal Rendering

- `<ChartType>Renderer` — internal rendering logic (e.g., `LineChartRenderer`)
- `<ChartType>Defaults` — chart-specific defaults (e.g., `LineChartDefaults`)
- `AxisRenderer` — shared axis drawing logic
- `LegendRenderer` — shared legend drawing logic
- `HitTester` — tap location detection for `onDataPointClick`

## Implementing a New Chart Type — Full Feature Guide

This section captures every design decision and pattern established for `PrismBarChart` and `PrismLineChart`. Follow this guide when creating any new chart type to get all features in one pass.

---

### 1. Composable signature

Every chart composable must accept `selectedDataPoint` and `onDataPointClick` as separate parameters. The parent controls selection state; the chart is purely stateless.

```kotlin
@Composable
fun PrismFooChart(
    data: ChartData,
    modifier: Modifier = Modifier,
    theme: ChartTheme = DefaultPrismChartTheme(),
    selectedDataPoint: DataPoint? = null,
    onDataPointClick: ((DataPoint) -> Unit)? = null
)
```

---

### 2. Drawing order — content before axes

Always draw data elements (bars, points, slices) **before** drawing axes. This ensures the X-axis baseline renders on top of element bottoms, giving a clean "sitting on the axis" appearance.

```
Background → Grid → [Data elements] → Axes → Labels → Selection highlight → Tooltip → Legend
```

---

### 3. Entry animation

Use `rememberChartAnimationProgress` at the composable level and pass `animationProgress: Float` to the renderer. Scale heights/radii by `animationProgress` so elements grow from the baseline on first composition. Never animate positions — only scale.

---

### 4. Selection highlight + tooltip

After drawing all elements, draw the highlight ring for the selected element, then draw the tooltip on top.

```kotlin
// In the renderer's draw() function:

// Highlight ring — after all elements
selectedDataPoint?.let { selected ->
    // draw highlight ring around the selected element
}

// Tooltip — topmost, drawn last so it's never occluded
if (theme.showSelectionTooltip && selectedDataPoint != null) {
    drawSelectionTooltip(
        label = selected.label,
        value = formatAxisValue(selected.value),
        anchorX = /* center-x of selected element */,
        anchorY = /* top of selected element */,
        theme = theme,
        textMeasurer = textMeasurer
    )
}
```

`drawSelectionTooltip` is in `common/TooltipRenderer.kt`. Theme controls: `showSelectionTooltip`, `tooltipBackgroundColor`, `tooltipTextColor`, `tooltipCornerRadius`.

---

### 5. Single-item centering

When `n = 1`, the single element must be **centered** in the plot area, not left-aligned. "Space evenly" semantics: equal space before and after.

- **Line chart**: `x = if (n == 1) bounds.left + bounds.width / 2f else bounds.left + i * stepX`
- **Bar chart (proportional)**: The `SPACING_FRACTION` formula distributes equal space on both sides automatically (`barSpacing = bounds.width * 0.25 / (n+1)`).
- **Any new chart**: explicitly check `n == 1` and place the element at `bounds.centerX`.

---

### 6. Scrollable layout with pinned Y-axis

Add a `ChartTheme` property for minimum element size (e.g., `minBarWidth: Dp`, `minPointSpacing: Dp`). When `> 0.dp`, use this layout instead of a single Canvas:

```
Row [pinchZoomModifier]
  ├── Canvas [width = yAxisWidthDp, fillMaxHeight]   ← drawYAxisPanel()
  └── BoxWithConstraints [weight = 1f]
        └── Box [horizontalScroll — only when contentWidthDp > availableWidth]
              └── Canvas [width = max(contentWidthDp, availableWidth), fillMaxHeight]
                    └── draw(..., skipYAxis = true)
```

**`yAxisWidthDp`** must mirror `computeCartesianChartBounds` exactly:
```kotlin
val yAxisWidthDp = with(density) {
    val sample = textMeasurer.measure(formatAxisValue(maxValue), theme.axisLabelStyle)
    (theme.chartPadding.toPx() + sample.size.width + theme.axisLabelGap.toPx()).toDp()
}
```

**`drawYAxisPanel()`** must mirror the same `topInset`/`bottomInset` as `computeCartesianChartBounds` so Y-axis tick lines align with the scrollable canvas grid lines.

---

### 7. Spread-to-fill vs scroll

`BoxWithConstraints` gives the available width. Compare with `contentWidthDp`:

| Condition | Behaviour |
|---|---|
| `contentWidthDp <= availableWidth` | Canvas fills container; renderer uses proportional layout |
| `contentWidthDp > availableWidth` | Canvas = `contentWidthDp`; `horizontalScroll` enabled |

**How to trigger proportional layout when fitting:**

- If the renderer derives element size from canvas bounds (e.g., `stepX = bounds.width / (n-1)`), it adapts automatically — no action needed.
- If the renderer reads element size from `ChartTheme` (e.g., `theme.minBarWidth`), pass a theme override with `minBarWidth = 0.dp` when not scrolling:

```kotlin
val drawTheme: ChartTheme = if (scrollEnabled) scaledTheme else {
    object : ChartTheme by theme { override val minBarWidth: Dp get() = 0.dp }
}
```

---

### 8. Pinch-to-zoom

Use a **custom `pointerInput`** — not `Modifier.transformable`. The custom handler only consumes 2-finger events, letting single-finger scroll pass through to `horizontalScroll` unaffected.

```kotlin
val pinchZoomModifier = Modifier.pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        do {
            val event = awaitPointerEvent()
            if (event.changes.size >= 2) {
                val zoom = event.calculateZoom()
                if (zoom != 1f) {
                    zoomFactor = (zoomFactor * zoom).coerceIn(1f, 8f)
                    event.changes.forEach { it.consume() }
                }
            }
        } while (event.changes.any { it.pressed })
    }
}
```

**Rules:**
- Clamp: `coerceIn(1f, 8f)` — zoom-out floor is `1×` (theme baseline), never smaller.
- Apply to the outer `Row` (encompasses Y-axis panel + scrollable canvas).
- Only set up inside the `if (scrollable)` branch.
- `zoomFactor` is `var ... by remember { mutableStateOf(1f) }` — local, resets on recomposition.

**Injecting zoom into the renderer:**

- *Canvas-size-driven* (line): `effectiveSpacingPx = minSpacingPx * zoomFactor` determines `contentWidthDp`. The renderer's `stepX = bounds.width / (n-1)` adapts automatically.
- *Theme-driven* (bar): override the theme so the renderer sees the zoomed size:
  ```kotlin
  val scaledTheme: ChartTheme = object : ChartTheme by theme {
      override val minBarWidth: Dp get() = with(density) { effectiveBarWidthPx.toDp() }
  }
  ```

---

### 9. `skipYAxis` pattern

When `skipYAxis = true`, the renderer must:
1. Compute bounds using a theme override that suppresses Y-axis label inset:
   ```kotlin
   val boundsTheme = if (skipYAxis) {
       object : ChartTheme by theme { override val showYAxisLabels: Boolean get() = false }
   } else theme
   ```
2. Draw only the X-axis baseline (not the full axes):
   ```kotlin
   if (skipYAxis) {
       drawLine(color = theme.axisColor, start = Offset(bounds.left, bounds.bottom),
                end = Offset(bounds.right, bounds.bottom), strokeWidth = theme.strokeWidth.toPx())
   } else {
       drawAxes(bounds, theme)
   }
   ```
3. Skip `drawYAxisLabels` (they are drawn in the pinned panel canvas).

---

### 10. `ChartTheme` additions checklist

When adding a new chart type, add theme properties for:

| Property | Purpose | Default |
|---|---|---|
| `min<Type>Width / minPointSpacing` | Enables scroll mode | `0.dp` |
| `smooth<Type>` | Optional smooth path/curve | `false` |

All properties must be interface defaults (`get() = ...`) and added as constructor params in `DefaultPrismChartTheme`.

---

### 11. Smooth path / curves

If the chart draws a path (line, area), separate path construction into a `buildPath(positions, smooth)` helper. Use Catmull-Rom → cubic Bezier for smooth mode:

```kotlin
for (i in 0 until positions.size - 1) {
    val p0 = if (i == 0) positions[0] else positions[i - 1]
    val p1 = positions[i]; val p2 = positions[i + 1]
    val p3 = if (i + 2 < positions.size) positions[i + 2] else positions[i + 1]
    path.cubicTo(
        p1.x + (p2.x - p0.x) / 6f, p1.y + (p2.y - p0.y) / 6f,
        p2.x - (p3.x - p1.x) / 6f, p2.y - (p3.y - p1.y) / 6f,
        p2.x, p2.y
    )
}
```

For area fill: call `buildPath(positions, smooth)`, then append closing `lineTo` calls to form the polygon before `drawPath`.

---

### 12. Convenience variant (donut pattern)

If a chart type has a popular configuration variant, add a thin wrapper composable with opinionated defaults:

```kotlin
// PrismDonutChart wraps PrismPieChart with donutFraction = 0.55f
@Composable
fun PrismDonutChart(
    data: ChartData,
    modifier: Modifier = Modifier,
    theme: ChartTheme = DefaultPrismChartTheme(donutFraction = 0.55f),
    selectedDataPoint: DataPoint? = null,
    onDataPointClick: ((DataPoint) -> Unit)? = null
) {
    PrismPieChart(data, modifier, theme, selectedDataPoint, onDataPointClick)
}
```

---

## Scrollable Charts & Pinch-to-Zoom Reference

Quick reference for the scrollable layout decision table:

| Theme property | Value | Effect |
|---|---|---|
| `minBarWidth` | `0.dp` | Proportional bars, no scroll (default interface value) |
| `minBarWidth` | `> 0.dp` | Fixed-width bars, scroll when overflow, spread when sparse |
| `minPointSpacing` | `0.dp` | Proportional point spacing, no scroll (default interface value) |
| `minPointSpacing` | `> 0.dp` | Fixed point spacing, scroll when overflow, spread when sparse |

`DefaultPrismChartTheme` sets `minBarWidth = 12.dp` (scroll on by default for bars) and `minPointSpacing = 0.dp` (proportional for lines unless set).

## What MUST NOT be in This Module

- Material3 components (Button, Card, TextField, etc.)
- ViewModels or state management (`mutableStateOf`, `ViewModel`)
- Navigation logic or routes
- Database queries or `:db-room` imports
- Screen-level layouts (that's `:ui`)
- Hard-coded colors or dimensions (all from `ChartTheme`)
  > Exception: tooltip internal padding/gap and label font sizes in `common/TooltipRenderer.kt` (`drawSelectionTooltip`) and `common/ChartScrubOverlay.kt` are intentional literals kept consistent between the two tooltip renderers; tooltip colors and corner radius still come from `ChartTheme`.

## Module Conventions

### Composable Signature Pattern

All chart composables follow this pattern:

```kotlin
/**
 * [Document what this chart is, when to use it, and any special behavior]
 *
 * This composable is fully stateless. The parent composable manages data loading,
 * state, and user interactions.
 *
 * @param data The chart data with axes and points to render.
 * @param modifier Optional modifier for sizing and positioning.
 * @param theme The visual theme (colors, fonts, dimensions).
 * @param onDataPointClick Optional callback when user taps a data point.
 *
 * @sample dev.seenu.prism.ui.charts.<type>.<Type>ChartSample
 */
@Composable
public fun Prism<Type>Chart(
    data: ChartData,
    modifier: Modifier = Modifier,
    theme: ChartTheme = DefaultPrismChartTheme(),
    onDataPointClick: ((DataPoint) -> Unit)? = null
)
```

### Statelessness Rules

> **Boundary (matches the live code):** *Ephemeral interaction state* — zoom factor,
> hit-test position caches, the transient scrub target — is allowed and lives local to
> the composable via `remember { mutableStateOf(...) }`. *Business/selection state* —
> the selected data point — stays hoisted to the parent via `selectedDataPoint` +
> `onDataPointClick`. The "no state" examples below refer to business/selection state.

A composable is stateless if:

```kotlin
// ✓ CORRECT - fully stateless (business state hoisted)
@Composable
fun PrismLineChart(
    data: ChartData,
    modifier: Modifier = Modifier,
    theme: ChartTheme = DefaultPrismChartTheme(),
    onDataPointClick: ((DataPoint) -> Unit)? = null
) {
    Canvas(modifier = modifier) {
        // Render directly from parameters
        drawLine(color = theme.axisColor, strokeWidth = theme.strokeWidth.toPx())
        // No business state, no side effects
    }
}

// ✓ ALLOWED - ephemeral interaction state is local
@Composable
fun PrismLineChart(...) {
    var zoomFactor by remember { mutableStateOf(1f) }  // OK: ephemeral
    var scrubbed by remember { mutableStateOf<ScrubTarget?>(null) }  // OK: ephemeral
}

// ✗ WRONG - contains business state (selected point should be hoisted)
@Composable
fun PrismLineChart(...) {
    val selectedPoint = remember { mutableStateOf<DataPoint?>(null) }  // NO!
    // ...
}

// ✗ WRONG - side effects
@Composable
fun PrismLineChart(...) {
    LaunchedEffect(data) {  // NO!
        // Load data, compute scaling, etc.
    }
}
```

### Theme Consumption

All visual properties come from `ChartTheme`. Never hardcode:

```kotlin
// ✓ CORRECT - all from theme
drawRect(
    color = theme.backgroundColor,
    size = Size(width = theme.chartWidth.toPx(), height = theme.chartHeight.toPx())
)
drawText(
    text = "Sales",
    color = theme.textColor,
    fontSize = theme.axisLabelSize
)

// ✗ WRONG - hardcoded values
drawRect(color = Color.White, size = Size(400f, 300f))
drawText(text = "Sales", color = Color.Black, fontSize = 12.sp)
```

### Data Point Colors

For multi-series data, cycle through theme colors:

```kotlin
// ✓ CORRECT - use theme colors cycling
val seriesCount = data.dataPoints.groupBy { it.series }.size
data.dataPoints.forEachIndexed { index, point ->
    val colorIndex = index % theme.colors.size
    val color = theme.colors[colorIndex]
    drawCircle(color = color, radius = 4f, center = position)
}
```

### Interaction via Tap Detection

Implement `onDataPointClick` using `pointerInput` and hit testing:

```kotlin
// ✓ CORRECT - tap detection with hit testing
Modifier.pointerInput(data) {
    detectTapGestures { offset ->
        // Find nearest data point within tap radius
        val tappedPoint = hitTester.findNearestPoint(offset, tapRadiusPx = 20f)
        if (tappedPoint != null) {
            onDataPointClick?.invoke(tappedPoint)
        }
    }
}
```

### Scrub tooltip (long-press + drag)

Line and bar charts support a scrub gesture: `detectDragGesturesAfterLongPress` resolves
the nearest element by x (via `common/findNearestByX`) into an ephemeral
`ScrubTarget(anchor, point)`, rendered by `common/ChartScrubOverlay` — a foundation-only
Compose overlay placed as a sibling of the `Canvas` inside the width-pinned content `Box`
so it shares canvas coordinates (and tracks scroll). The overlay clamps itself to the
canvas via `graphicsLayer` (reads its own measured size — no state). Release clears the
scrub; selection is untouched. Gated by `theme.scrubEnabled`; optional crosshair via
`theme.showScrubCrosshair` / `theme.crosshairColor`, drawn in the renderer behind data.

Tap hit tolerance is `theme.tapHitToleranceDp` (line nearest-point + bar nearest-bar
fallback). Pie is unchanged (wedge hit-test).

### Edge Cases

Always handle gracefully:

```kotlin
// ✓ CORRECT - handles edge cases
@Composable
fun PrismLineChart(...) {
    Canvas(...) {
        if (data.dataPoints.isEmpty()) {
            // Draw "No data" placeholder
            drawText(text = "No data available", ...)
            return@Canvas
        }

        if (data.dataPoints.size == 1) {
            // Single point: draw larger marker, no line
            drawCircle(color = theme.highlightColor, radius = 8f, ...)
            return@Canvas
        }

        // Normal multi-point rendering
        // ...
    }
}
```

## Code Organization

```
ui-charts/
├── CLAUDE.md (this file)
├── build.gradle.kts
└── src/
    ├── main/kotlin/dev/seenu/prism/ui/charts/
    │   ├── PrismLineChart.kt          # Line chart composable
    │   ├── PrismBarChart.kt           # Bar chart composable
    │   ├── PrismPieChart.kt           # Pie chart composable
    │   ├── line/
    │   │   ├── LineChartRenderer.kt   # internal rendering
    │   │   └── LineChartDefaults.kt   # internal defaults
    │   ├── bar/
    │   │   ├── BarChartRenderer.kt
    │   │   └── BarChartDefaults.kt
    │   ├── pie/
    │   │   ├── PieChartRenderer.kt
    │   │   └── PieChartDefaults.kt
    │   ├── common/
    │   │   ├── AxisRenderer.kt        # shared axis logic
    │   │   ├── LegendRenderer.kt      # shared legend logic
    │   │   ├── HitTester.kt           # tap detection
    │   │   └── ChartMeasure.kt        # shared measurements
    │   └── theme/
    │       ├── ChartTheme.kt          # interface (from :core)
    │       └── DefaultChartTheme.kt   # default impl
    └── test/kotlin/dev/seenu/prism/ui/charts/
        ├── PrismLineChartTest.kt
        ├── PrismBarChartTest.kt
        ├── PrismPieChartTest.kt
        ├── line/
        │   └── LineChartRendererTest.kt
        └── common/
            └── HitTesterTest.kt
```

## Testing

**Framework:** JUnit 5 + Paparazzi + Compose UI Test

**Test Coverage:** Paparazzi screenshot tests for all chart types + variations

**Snapshot Golden Images:** The `:ui-charts` snapshot golden images under `src/test/snapshots/` are gitignored by default but ARE committed (via `git add -f`) so `verifyPaparazziDebug` works in CI. After any rendering-affecting change, regenerate them with `./gradlew :ui-charts:recordPaparazziDebug` and re-commit.

**Test Patterns:**

1. **Screenshot Tests (Paparazzi):**
   ```kotlin
   class PrismLineChartTest {
       @get:Rule
       val paparazzi = Paparazzi()

       @Test
       fun lineChart_standardData() {
           paparazzi.snapshot {
               PrismLineChart(
                   data = ChartData(
                       label = "Sales",
                       dataPoints = listOf(
                           DataPoint("Jan", 100.0),
                           DataPoint("Feb", 150.0),
                           DataPoint("Mar", 120.0)
                       )
                   ),
                   modifier = Modifier.size(400.dp, 300.dp)
               )
           }
       }

       @Test
       fun lineChart_emptyData() {
           paparazzi.snapshot {
               PrismLineChart(
                   data = ChartData(label = "Empty"),
                   modifier = Modifier.size(400.dp, 300.dp)
               )
           }
       }

       @Test
       fun lineChart_singlePoint() {
           paparazzi.snapshot {
               PrismLineChart(
                   data = ChartData(
                       label = "Single",
                       dataPoints = listOf(DataPoint("Only", 42.0))
                   ),
                   modifier = Modifier.size(400.dp, 300.dp)
               )
           }
       }

       @Test
       fun lineChart_customTheme() {
           paparazzi.snapshot {
               PrismLineChart(
                   data = testData,
                   theme = DefaultPrismChartTheme(
                       backgroundColor = Color.Black,
                       textColor = Color.White
                   ),
                   modifier = Modifier.size(400.dp, 300.dp)
               )
           }
       }
   }
   ```

2. **Interaction Tests (Compose UI Test):**
   ```kotlin
   class PrismLineChartInteractionTest {
       @get:Rule
       val composeTestRule = createComposeRule()

       @Test
       fun lineChart_onDataPointClick_called() {
           var clickedPoint: DataPoint? = null

           composeTestRule.setContent {
               PrismLineChart(
                   data = testData,
                   onDataPointClick = { point -> clickedPoint = point }
               )
           }

           // Simulate tap
           composeTestRule.onRoot().performTouchInput { click(Offset(100f, 100f)) }

           clickedPoint shouldNotBe null
       }
   }
   ```

## Feature Demo Rule (non-negotiable)

**Every `:ui-charts` feature must be exercisable in `:sample-charts`.** When you add a new
chart type, theme option, or interaction, you MUST either add a new demo chart/section in
`sample-charts/.../ChartsSampleScreen.kt` or enable/wire the feature into an existing sample
chart — paired with a Paparazzi golden and/or interaction test where it makes sense. A chart
feature is not "done" until it is visible and testable in the sample app. Include this as an
explicit task in any implementation plan.

## Adding New Chart Types

See `docs/adding-chart-type.md` for the complete process. In brief:

1. Add variant to `ChartType` enum in `:core`
2. Create `Prism<Type>Chart()` composable in this module
3. Create internal `<Type>Renderer` and `<Type>Defaults`
4. Add Paparazzi screenshot tests (standard, empty, single point, custom theme)
5. Register in `:ui` chart factory
6. Add to `:sample-charts` app (per the Feature Demo Rule above)

## Links

- Architecture: `docs/architecture.md`
- Adding Chart Type: `docs/adding-chart-type.md`
- Testing: `docs/testing-guidelines.md`
- Root CLAUDE.md: `../CLAUDE.md`
