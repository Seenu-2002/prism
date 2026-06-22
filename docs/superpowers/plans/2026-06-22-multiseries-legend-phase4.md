# Multi-series Legend — Phase 4 Implementation Plan (Interactive Legend)

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development. Steps use checkbox (`- [ ]`) syntax.

**Goal:** Tap a legend item to show/hide that series (cartesian) or slice (pie). Hidden items dim in the legend and drop from the plot. Visibility is hoisted (`hiddenSeries` + `onLegendItemClick`).

**Architecture:** A single `computeLegendItemRects` produces the legend item rects (used by both `drawLegend` for rendering and an `onSizeChanged` path for hit-testing). `LegendEntry` gains `enabled`; disabled entries render dimmed via `theme.legendDisabledAlpha`. Chart composables gain `hiddenSeries: Set<String>` + `onLegendItemClick: ((String) -> Unit)?`; `hiddenSeries` threads into `resolveRenderSeries` (already supports it) so hidden series drop from rendering; a legend tap (checked before data hit-testing) fires `onLegendItemClick(name)`.

**Tech Stack:** Kotlin, Compose foundation (NO Material3), Paparazzi (Gradle 8.11.1), JUnit5/Kotest + Robolectric.

**Spec:** `docs/superpowers/specs/2026-06-22-multiseries-legend-design.md` (Component 4).

## Global Constraints

- `:ui-charts` must NOT import Material3.
- All visual values from `ChartTheme`; KDoc on every public/internal API (INCLUDING the two existing private legend helpers `drawLegendHorizontal`/`drawLegendVertical` — carry-over from Phase 3: add a one-line KDoc to each).
- Default behavior (empty `hiddenSeries`, null `onLegendItemClick`) must NOT regress any existing golden.
- Statelessness: `hiddenSeries` is hoisted business state; no internal visibility state.
- `./gradlew` (Gradle 8.11.1) exists but UNTRACKED — never stage/commit `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`.
- Goldens gitignored → `git add -f`.

## Context (current state)

- `common/LegendRenderer.kt`: `LegendEntry(label, color)`; `drawLegend(entries, bounds, theme, textMeasurer)` dispatches to private `drawLegendHorizontal`/`drawLegendVertical` (Phase 3). These helpers compute item positions inline while drawing.
- `resolveRenderSeries(data, colors, hiddenSeries): List<RenderSeries>` already flags `hidden = name in hiddenSeries`. Renderers currently filter `!it.hidden`.
- Line/bar composables: tap (`pointerInputModifier`) + scrub gestures; bar has `recomputeBarRects` via `onSizeChanged`. Both resolve series with `emptySet()` hidden today.
- Renderers' legend branch builds entries (per-series for multi, per-category/label for single). Hidden series are already excluded from `visibleSeries`, so they currently vanish from BOTH plot and legend — Phase 4 must keep hidden series IN the legend (dimmed) while excluding them from the plot.

---

### Task 1: Legend item geometry (single source) + `enabled` dimming

**Files:**
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/LegendRenderer.kt`
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/contract/ChartTheme.kt` (+ `DefaultPrismChartTheme.kt`)
- Test: `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/common/LegendGeometryTest.kt`

**Interfaces:**
- Produces:
  - `LegendEntry(label, color, enabled = true)` (add `enabled`, default true → no call-site break).
  - `internal fun computeLegendItemRects(entries: List<LegendEntry>, bounds: ChartBounds, theme: ChartTheme, textMeasurer: TextMeasurer, density: Density): List<Pair<Rect, LegendEntry>>` — the item rect (swatch+label bbox) per entry, positioned per `theme.legendPosition`.
  - `ChartTheme.legendDisabledAlpha: Float` (default `0.35f`).
- Consumes: `LegendPosition` (Phase 3).

- [ ] **Step 1: Write the failing test**

Create `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/common/LegendGeometryTest.kt`:

```kotlin
package dev.seenu.prism.ui.charts.common

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import dev.seenu.prism.ui.charts.contract.LegendPosition
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@OptIn(ExperimentalTextApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LegendGeometryTest {
    @get:Rule
    val rule = org.junit.rules.TestName()

    private val density = Density(1f)
    private fun measurer() = TextMeasurer(
        defaultFontFamilyResolver = createFontFamilyResolver(RuntimeEnvironment.getApplication()),
        defaultDensity = density,
        defaultLayoutDirection = LayoutDirection.Ltr
    )
    private val bounds = ChartBounds(left = 50f, top = 20f, right = 350f, bottom = 250f)
    private val entries = listOf(
        LegendEntry("North", Color.Red),
        LegendEntry("South", Color.Green, enabled = false)
    )

    @Test
    fun bottom_layout_oneRectPerEntry_inReadingOrder() {
        val theme = DefaultPrismChartTheme(legendPosition = LegendPosition.Bottom)
        val rects = computeLegendItemRects(entries, bounds, theme, measurer(), density)
        rects shouldHaveSize 2
        rects.map { it.second.label } shouldBe listOf("North", "South")
        // Bottom row is below the plot:
        rects.all { it.first.top >= bounds.bottom } shouldBe true
    }

    @Test
    fun right_layout_isVerticalStack() {
        val theme = DefaultPrismChartTheme(legendPosition = LegendPosition.Right)
        val rects = computeLegendItemRects(entries, bounds, theme, measurer(), density)
        rects shouldHaveSize 2
        // stacked: second item's top is below the first's
        rects[1].first.top shouldBe rects[0].first.bottom + 0f.let { rects[1].first.top } // monotonic; see note
        (rects[1].first.top > rects[0].first.top) shouldBe true
        // to the right of the plot
        rects.all { it.first.left >= bounds.right } shouldBe true
    }
}
```

> Note: the `rects[1].first.top shouldBe ...` line above is awkward; replace it with the simpler monotonic assertion only: `(rects[1].first.top > rects[0].first.top) shouldBe true`. Keep the two real assertions (count/order, side). Adjust if `TextMeasurer` construction differs on this Compose version (mirror the working pattern already used in `BarChartGeometryTest`).

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew :ui-charts:testDebugUnitTest --tests "*LegendGeometryTest"`
Expected: FAIL — `computeLegendItemRects` unresolved (and `LegendEntry` has no `enabled`).

- [ ] **Step 3: Implement**

(3a) In `common/LegendRenderer.kt`, change `LegendEntry`:
```kotlin
internal data class LegendEntry(val label: String, val color: Color, val enabled: Boolean = true)
```

(3b) Add `computeLegendItemRects` as the single source of item geometry, and rewrite `drawLegend` + the two helpers to consume it. Replace the current `drawLegend`/helpers with:

```kotlin
/** A laid-out legend item: its swatch+label bounding box and the entry it represents. */
internal fun computeLegendItemRects(
    entries: List<LegendEntry>,
    bounds: ChartBounds,
    theme: ChartTheme,
    textMeasurer: TextMeasurer,
    density: Density,
): List<Pair<Rect, LegendEntry>> = with(density) {
    if (entries.isEmpty()) return emptyList()
    val swatch = theme.legendSwatchSize.toPx()
    val swatchGap = theme.legendSwatchLabelGap.toPx()
    val itemGap = theme.legendItemSpacing.toPx()
    val rowGap = theme.axisLabelGap.toPx() * 2
    val out = mutableListOf<Pair<Rect, LegendEntry>>()

    when (theme.legendPosition) {
        LegendPosition.Bottom, LegendPosition.Top -> {
            val startX = bounds.left
            val rightLimit = bounds.right
            val topY = if (theme.legendPosition == LegendPosition.Bottom)
                bounds.bottom + rowGap * 2 else theme.chartPadding.toPx()
            var cursorX = startX
            var cursorY = topY
            entries.forEachIndexed { index, entry ->
                val label = textMeasurer.measure(entry.label, theme.legendLabelStyle)
                val itemW = swatch + swatchGap + label.size.width
                val rowH = maxOf(swatch, label.size.height.toFloat())
                if (index > 0 && cursorX + itemW > rightLimit) { cursorX = startX; cursorY += rowH + rowGap }
                out += Rect(Offset(cursorX, cursorY), Size(itemW, rowH)) to entry
                cursorX += itemW + itemGap
            }
        }
        LegendPosition.Left, LegendPosition.Right -> {
            val startX = if (theme.legendPosition == LegendPosition.Left)
                theme.chartPadding.toPx() else bounds.right + rowGap
            var cursorY = bounds.top
            entries.forEach { entry ->
                val label = textMeasurer.measure(entry.label, theme.legendLabelStyle)
                val itemW = swatch + swatchGap + label.size.width
                val rowH = maxOf(swatch, label.size.height.toFloat())
                out += Rect(Offset(startX, cursorY), Size(itemW, rowH)) to entry
                cursorY += rowH + rowGap
            }
        }
    }
    return out
}

/**
 * Draws the legend by laying items out via [computeLegendItemRects] and painting each
 * swatch + label. Disabled entries (e.g. hidden series) render at [ChartTheme.legendDisabledAlpha].
 */
internal fun DrawScope.drawLegend(
    entries: List<LegendEntry>,
    bounds: ChartBounds,
    theme: ChartTheme,
    textMeasurer: TextMeasurer,
) {
    val items = computeLegendItemRects(entries, bounds, theme, textMeasurer, this)
    if (items.isEmpty()) return
    val swatch = theme.legendSwatchSize.toPx()
    val swatchGap = theme.legendSwatchLabelGap.toPx()
    items.forEach { (rect, entry) ->
        val alpha = if (entry.enabled) 1f else theme.legendDisabledAlpha
        val label = textMeasurer.measure(entry.label, theme.legendLabelStyle)
        val swatchTop = rect.top + (rect.height - swatch) / 2f
        drawRect(color = entry.color.copy(alpha = entry.color.alpha * alpha),
                 topLeft = Offset(rect.left, swatchTop), size = Size(swatch, swatch))
        val labelTop = rect.top + (rect.height - label.size.height) / 2f
        drawText(label, topLeft = Offset(rect.left + swatch + swatchGap, labelTop),
                 alpha = alpha)
    }
}
```

> `drawText(..., alpha = ...)` is supported by the `DrawScope.drawText(TextLayoutResult, ...)` overload. If the available overload lacks an `alpha` param on this Compose version, instead re-measure with a dimmed color: `textMeasurer.measure(entry.label, theme.legendLabelStyle.copy(color = theme.labelColor.copy(alpha = alpha)))` and draw without the alpha arg. Use whichever compiles; note which.

Add imports: `androidx.compose.ui.unit.Density`. (`Offset`, `Size`, `Rect`, `drawText`, `LegendPosition`, `ChartBounds`, `TextMeasurer` already imported.)

(3c) Add `theme.legendDisabledAlpha` to `ChartTheme` (legend section):
```kotlin
    /** Opacity applied to a disabled (hidden) legend item's swatch and label. Default: `0.35f`. */
    val legendDisabledAlpha: Float get() = 0.35f
```
and to `DefaultPrismChartTheme` constructor: `override val legendDisabledAlpha: Float = 0.35f,` + `@param` KDoc.

- [ ] **Step 4: Run to verify it passes**

Run: `./gradlew :ui-charts:testDebugUnitTest --tests "*LegendGeometryTest"`
Expected: PASS (2 tests).

- [ ] **Step 5: Full suite — no regression**

Run: `./gradlew :ui-charts:testDebugUnitTest :ui-charts:verifyPaparazziDebug`
Expected: BUILD SUCCESSFUL; all existing goldens unchanged (drawLegend now routes through `computeLegendItemRects` but produces the same positions; all existing entries are `enabled = true` so alpha = 1f). If a legend golden shifts, the refactor changed positions — reconcile to match the Phase 3 layout exactly.

- [ ] **Step 6: Commit**

```bash
git add ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/LegendRenderer.kt \
        ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/contract/ChartTheme.kt \
        ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/theme/DefaultPrismChartTheme.kt \
        ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/common/LegendGeometryTest.kt
git add -f ui-charts/src/test/snapshots
git commit -m "feat(ui-charts): legend item geometry single-source + disabled dimming"
```

---

### Task 2: Interactive legend on line + bar

**Files:**
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/line/PrismLineChart.kt`, `line/LineChartRenderer.kt`
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/PrismBarChart.kt`, `bar/BarChartRenderer.kt`
- Test: `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/line/PrismLineChartInteractiveLegendTest.kt`

**Interfaces:**
- Consumes: `computeLegendItemRects` + `LegendEntry.enabled` (Task 1), `resolveRenderSeries` hidden support, `legendDisabledAlpha`.
- Produces: `PrismLineChart`/`PrismBarChart` gain `hiddenSeries: Set<String> = emptySet()` and `onLegendItemClick: ((String) -> Unit)? = null` (after `onDataPointClick`).

- [ ] **Step 1: Write the failing test (Robolectric tap + Paparazzi dimmed)**

Create `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/line/PrismLineChartInteractiveLegendTest.kt`:

```kotlin
package dev.seenu.prism.ui.charts.line

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.core.model.DataSeries
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class PrismLineChartInteractiveLegendTest {
    @get:Rule val rule = createComposeRule()

    private val data = ChartData(
        label = "Sales",
        series = listOf(
            DataSeries("North", listOf(DataPoint("Jan", 100.0), DataPoint("Feb", 150.0))),
            DataSeries("South", listOf(DataPoint("Jan", 80.0), DataPoint("Feb", 60.0)))
        )
    )

    @Test
    fun tapOnLegendItem_firesOnLegendItemClickWithSeriesName() {
        var clicked: String? = null
        rule.setContent {
            PrismLineChart(
                data = data,
                modifier = Modifier.size(400.dp, 300.dp),
                theme = DefaultPrismChartTheme(showLegend = true, animationEnabled = false),
                onLegendItemClick = { clicked = it }
            )
        }
        rule.waitForIdle()
        // Bottom legend row sits near the bottom-left; tap there. The first item ("North")
        // starts at bounds.left, a little above the very bottom.
        rule.onRoot().performTouchInput { click(Offset(60f, 285f)) }
        rule.waitForIdle()
        // Either series name is acceptable depending on exact hit; must be one of them, not null.
        assert(clicked == "North" || clicked == "South") { "Expected a legend series name, got $clicked" }
    }
}
```

> The exact tap coordinate may need a small adjustment to land on the legend row for a 400×300 canvas at 1× density. If the first coordinate misses, compute the legend Y from the layout (it is just below the plot bottom inset) and adjust; the assertion (a non-null series name) is the contract.

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew :ui-charts:testDebugUnitTest --tests "*PrismLineChartInteractiveLegendTest"`
Expected: FAIL to compile (`onLegendItemClick` param doesn't exist).

- [ ] **Step 3: Wire line chart** (`line/PrismLineChart.kt`)

(3a) Add params after `onDataPointClick`:
```kotlin
    hiddenSeries: Set<String> = emptySet(),
    onLegendItemClick: ((String) -> Unit)? = null,
```

(3b) Add a remembered legend-rect cache + an `onSizeChanged` popul­ation + a legend-first tap. Near the existing `pointPositions`/`pointerInputModifier`:
```kotlin
    val legendItemRects = remember(data, hiddenSeries) { mutableListOf<Pair<Rect, String>>() }

    fun recomputeLegendRects(canvasSize: Size) {
        if (!theme.showLegend || onLegendItemClick == null) { legendItemRects.clear(); return }
        val series = resolveRenderSeries(data, theme.colors, hiddenSeries)
        val entries = if (data.series.isNotEmpty())
            series.map { LegendEntry(it.name, it.color, enabled = !it.hidden) }
        else listOf(LegendEntry(data.label, theme.colors[0]))
        val bounds = computeCartesianChartBounds(canvasSize, density, theme, textMeasurer,
            maxValue = series.filter { !it.hidden && it.dataPoints.isNotEmpty() }
                .flatMap { it.dataPoints.map { p -> p.value } }.maxOrNull() ?: 1.0)
        val rects = computeLegendItemRects(entries, bounds, theme, textMeasurer, density)
        legendItemRects.clear()
        legendItemRects.addAll(rects.map { it.first to it.second.label })
    }
```
Combine the tap handler so a legend hit takes precedence:
```kotlin
    val pointerInputModifier: Modifier = if (onDataPointClick != null || onLegendItemClick != null) {
        Modifier.pointerInput(data, hiddenSeries) {
            detectTapGestures { tapOffset ->
                val legendHit = legendItemRects.firstOrNull { it.first.contains(tapOffset) }?.second
                if (legendHit != null && onLegendItemClick != null) { onLegendItemClick(legendHit); return@detectTapGestures }
                if (onDataPointClick != null) {
                    val nearest = pointPositions.minByOrNull { (pos, _) -> (pos - tapOffset).getDistance() }
                    if (nearest != null && (nearest.first - tapOffset).getDistance() <= tapTolerancePx) onDataPointClick(nearest.second)
                }
            }
        }
    } else Modifier
```
Attach `.onSizeChanged { recomputeLegendRects(it.toSize()) }` to the same Canvas(es) that carry `pointerInputModifier` (both scrollable and non-scrollable branches). Add imports: `androidx.compose.ui.layout.onSizeChanged`, `androidx.compose.ui.unit.toSize`, `dev.seenu.prism.ui.charts.common.computeLegendItemRects`, `dev.seenu.prism.ui.charts.common.LegendEntry`, `dev.seenu.prism.ui.charts.common.computeCartesianChartBounds`, `androidx.compose.ui.geometry.Rect`, `androidx.compose.ui.geometry.Size`.

(3c) Thread `hiddenSeries` into the renderer so hidden series drop from the plot but stay (dimmed) in the legend. In `LineChartRenderer.draw`, add a `hiddenSeries: Set<String> = emptySet()` param (before `scrubAnchorX`), resolve with it, filter `!hidden` for drawing, and build legend entries from the FULL resolved list with `enabled = !hidden`:
```kotlin
        val resolved = resolveRenderSeries(data, theme.colors, hiddenSeries)
        val visibleSeries = resolved.filter { !it.hidden && it.dataPoints.isNotEmpty() }
        if (visibleSeries.isEmpty()) { /* draw axes/grid only, then legend; then return */ }
        ...
        // legend (step 11): build from `resolved` (not visibleSeries) so hidden show dimmed
        val entries = if (data.series.isNotEmpty())
            resolved.map { LegendEntry(it.name, it.color, enabled = !it.hidden) }
        else listOf(LegendEntry(data.label, resolved.first().color))
```
Pass `hiddenSeries` from `PrismLineChart` into both `draw(...)` calls.

(3d) KDoc: add `@param hiddenSeries` + `@param onLegendItemClick`, and a `## Features` bullet on interactive legend.

- [ ] **Step 4: Wire bar chart** (`bar/PrismBarChart.kt`, `bar/BarChartRenderer.kt`)

Mirror Step 3 for bar:
- Add `hiddenSeries`/`onLegendItemClick` params.
- `recomputeBarRects` already resolves series — change its `emptySet()` to `hiddenSeries`; add a parallel `recomputeLegendRects` + `legendItemRects` cache + legend-first tap (combine with the existing exact/nearest bar tap; legend hit takes precedence).
- `BarChartRenderer.draw`: add `hiddenSeries` param, resolve with it, build legend entries from the full resolved list with `enabled = !hidden`. Pass `hiddenSeries` from the composable.
- Attach `.onSizeChanged { recomputeLegendRects(it.toSize()) }` alongside the existing `recomputeBarRects` onSizeChanged (can be the same callback computing both).

- [ ] **Step 5: Adjust tap test coordinate if needed, record dimmed golden**

Add a Paparazzi snapshot (in the new test file or the existing multi-series test) rendering the line chart with `hiddenSeries = setOf("South")` and `showLegend = true` — the "South" legend item must appear dimmed and its line must be absent. Record + verify + eyeball.

Run the Robolectric tap test; adjust the tap coordinate until it lands on the legend and `clicked` is a series name.

- [ ] **Step 6: Full suite — no regression**

Run: `./gradlew :ui-charts:testDebugUnitTest :ui-charts:verifyPaparazziDebug`
Expected: BUILD SUCCESSFUL; all prior goldens unchanged (default `hiddenSeries` empty, `onLegendItemClick` null → no behavioral change). Existing tap/scrub tests still pass (legend rects are empty when `onLegendItemClick == null`, so the legend-first branch is inert).

- [ ] **Step 7: Commit**

```bash
git add ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/line/PrismLineChart.kt \
        ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/line/LineChartRenderer.kt \
        ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/PrismBarChart.kt \
        ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/BarChartRenderer.kt \
        ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/line/PrismLineChartInteractiveLegendTest.kt
git add -f ui-charts/src/test/snapshots
git commit -m "feat(ui-charts): interactive legend (hiddenSeries + onLegendItemClick) on line + bar"
```

---

### Task 3: Interactive legend on pie

**Files:**
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/pie/PrismPieChart.kt`, `pie/PieChartRenderer.kt`
- Test: `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/pie/PrismPieChartInteractiveLegendTest.kt`

**Interfaces:**
- Pie is single-series; "series name" = slice label. `hiddenSeries` hides slices by label.
- Produces: `PrismPieChart` gains `hiddenSeries: Set<String> = emptySet()` + `onLegendItemClick: ((String) -> Unit)? = null`.

- [ ] **Step 1: Write the failing test**

Create `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/pie/PrismPieChartInteractiveLegendTest.kt` — a Robolectric tap test: render pie with `showLegend = true` + `onLegendItemClick`, tap the legend area, assert a slice label fires. (Mirror the line test structure; pie legend reserve is at the bottom by default.)

- [ ] **Step 2: Run to verify it fails** (`onLegendItemClick` unresolved).

- [ ] **Step 3: Wire pie**
- Add `hiddenSeries`/`onLegendItemClick` params.
- Drop slices whose label ∈ `hiddenSeries` from the pie sweep computation; keep them (dimmed) in the legend (`LegendEntry(label, color, enabled = false)`).
- Add a `legendItemRects` cache + `recomputeLegendRects` via `onSizeChanged` + a legend-first tap that coexists with the existing slice tap (legend hit precedence). Pie's legend bounds: pie uses a bottom legend reserve; compute the legend rects from the same reserve band (reuse `computeLegendItemRects` with a `ChartBounds` representing the pie's plot box).
- `PieChartRenderer`: build legend entries from ALL points with `enabled = label !in hiddenSeries`; exclude hidden from slices.
- KDoc: `@param hiddenSeries` + `@param onLegendItemClick` + Features bullet.

- [ ] **Step 4: Record golden + run tap test**
Add a Paparazzi snapshot with `hiddenSeries = setOf(<one slice label>)` — that slice absent from the pie, dimmed in legend. Record + verify + eyeball. Adjust tap coordinate until the legend tap fires a label.

- [ ] **Step 5: Full suite — no regression**
Run: `./gradlew :ui-charts:testDebugUnitTest :ui-charts:verifyPaparazziDebug` → BUILD SUCCESSFUL; existing pie goldens unchanged.

- [ ] **Step 6: Commit**
```bash
git add ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/pie/PrismPieChart.kt \
        ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/pie/PieChartRenderer.kt \
        ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/pie/PrismPieChartInteractiveLegendTest.kt
git add -f ui-charts/src/test/snapshots
git commit -m "feat(ui-charts): interactive legend (hide slices) on pie"
```

---

## Self-Review

**Spec coverage (Phase 4):**
- `LegendEntry.enabled` + `legendDisabledAlpha` dimming → Task 1. ✅
- Single-source `computeLegendItemRects` (render + hit-test) → Task 1. ✅
- `hiddenSeries` + `onLegendItemClick` on line/bar/pie; hidden drop from plot, stay dimmed in legend → Tasks 2, 3. ✅
- Legend-tap-first (falls through to data tap) → Tasks 2, 3. ✅
- Hoisted visibility (no internal state) → params only. ✅
- Carry-over: KDoc on Phase 3 private helpers → folded into Task 1's LegendRenderer edit (the helpers are replaced by `computeLegendItemRects`, which is documented). ✅
- No-regression (empty hiddenSeries / null callback) → Tasks 1-3 Step "Full suite". ✅

**Deferred (not Phase 4):** series-aware data-point selection (the multi-series tooltip/highlight match-by-label TODO from Phase 2) — independent of legend interactivity; leave the `TODO(Phase 4)` markers or re-tag to a later cleanup. Pie position (Phase 3 deferral) unchanged.

**Placeholder scan:** none — code provided. (Tasks 2/3 wiring gives precise edits + the critical code; the implementer reads the current composable, which is the established pattern for these gesture-heavy files.)

**Type consistency:** `computeLegendItemRects(entries, bounds, theme, textMeasurer, density): List<Pair<Rect, LegendEntry>>` (Task 1) consumed by `drawLegend` (Task 1) and the composables' `recomputeLegendRects` (Tasks 2-3, mapping `.second.label`). `LegendEntry(label, color, enabled=true)`. `hiddenSeries: Set<String>` + `onLegendItemClick: ((String) -> Unit)?` consistent across line/bar/pie. Renderer `draw` gains `hiddenSeries: Set<String> = emptySet()`.
