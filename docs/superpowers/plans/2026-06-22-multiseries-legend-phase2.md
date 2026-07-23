# Multi-series Legend — Phase 2 Implementation Plan (Bar)

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax.

**Goal:** Render `ChartData.series` on `PrismBarChart` as **grouped** or **stacked** bars (per `theme.barGrouping`), one legend entry per series, while preserving exact single-series (per-category) behavior when `series` is empty.

**Architecture:** A single multi-series geometry function `computeBarLayout` returns one `BarSlot(rect, point, color, roundedTop)` per drawn rect; it is the sole source used by both the renderer (drawing) and `PrismBarChart.recomputeBarRects` (hit-testing) — so they can't diverge. Animation scales every rect toward the baseline uniformly, which works for both groupings. Single-series data resolves to one series and renders per-category colored bars exactly as today.

**Tech Stack:** Kotlin, Jetpack Compose (foundation only — NO Material3), Paparazzi (Gradle 8.11.1), JUnit5/Kotest.

**Spec:** `docs/superpowers/specs/2026-06-22-multiseries-legend-design.md` (Component 2, bar portion).

## Global Constraints

- `:ui-charts` must NOT import Material3.
- All visual values from `ChartTheme`; no hardcoded colors/dimensions (existing tooltip-literal exception aside).
- KDoc on every public/internal API.
- **Single-series behavior (empty `data.series`) must NOT regress** — existing bar goldens must still pass.
- A working `./gradlew` (Gradle 8.11.1) exists but is UNTRACKED — never stage/commit `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`.
- Tests: `./gradlew :ui-charts:testDebugUnitTest`; screenshots: `recordPaparazziDebug` then `verifyPaparazziDebug`; goldens in `ui-charts/src/test/snapshots/` are gitignored → commit with `git add -f`.
- Reuse `resolveRenderSeries(data, colors, hiddenSeries): List<RenderSeries>` and `RenderSeries(name, color, dataPoints, hidden)` from Phase 1 (`common/SeriesResolver.kt`).

## Context: current bar code (post-scrub-refactor)

- `bar/BarChartGeometry.kt::computeBarRects(canvasSize, density, theme, textMeasurer, points: List<DataPoint>, skipYAxis): List<Pair<Rect, DataPoint>>` — single source today; one rect per `DataPoint` (category). Used by the renderer (`localBarRects`) and by `PrismBarChart.recomputeBarRects` (→ `barRects` for tap/scrub).
- `bar/BarChartRenderer.kt::draw(data, theme, textMeasurer, animationProgress, selectedDataPoint, scrubAnchorX, skipYAxis)` — draws from `computeBarRects`, colors bars per-category (`theme.colors[index % size]`), legend per-category, animates `rect.height * progress`.
- `bar/PrismBarChart.kt` — `barRects` populated by `recomputeBarRects(canvasSize, theme, skipYAxis)` (calls `computeBarRects(... points = data.dataPoints ...)`) from `onSizeChanged`; tap nearest-bar fallback + scrub read `barRects`; scrollable branch computes `contentWidthDp` from `data.dataPoints.size`.
- `bar/BarChartDefaults.kt` — `SPACING_FRACTION = 0.25f`, `DEFAULT_BAR_SPACING_DP = 12`.

Phase 2 replaces `computeBarRects` with `computeBarLayout` (richer, multi-series). `recomputeBarRects` and the renderer both switch to it. Phase 2 does NOT wire `hiddenSeries` (that's Phase 4); it resolves with `hiddenSeries = emptySet()`.

---

### Task 1: `BarGrouping` enum + theme property

**Files:**
- Create: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/contract/BarGrouping.kt`
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/contract/ChartTheme.kt`
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/theme/DefaultPrismChartTheme.kt`
- Test: `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/theme/BarGroupingThemeTest.kt`

**Interfaces:**
- Produces: `enum class BarGrouping { Grouped, Stacked }`; `ChartTheme.barGrouping: BarGrouping` (default `Grouped`).

- [ ] **Step 1: Write the failing test**

Create `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/theme/BarGroupingThemeTest.kt`:

```kotlin
package dev.seenu.prism.ui.charts.theme

import dev.seenu.prism.ui.charts.contract.BarGrouping
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class BarGroupingThemeTest {
    @Test
    fun default_isGrouped() {
        DefaultPrismChartTheme().barGrouping shouldBe BarGrouping.Grouped
    }

    @Test
    fun override_isApplied() {
        DefaultPrismChartTheme(barGrouping = BarGrouping.Stacked).barGrouping shouldBe BarGrouping.Stacked
    }
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew :ui-charts:testDebugUnitTest --tests "*BarGroupingThemeTest"`
Expected: FAIL — `BarGrouping` / `barGrouping` unresolved.

- [ ] **Step 3: Create the enum**

Create `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/contract/BarGrouping.kt`:

```kotlin
package dev.seenu.prism.ui.charts.contract

/**
 * Layout strategy for multi-series bar charts.
 *
 * - [Grouped]: series render side-by-side within each category slot (clustered columns).
 * - [Stacked]: series stack vertically into a single bar per category.
 *
 * Has no effect on single-series data (one bar per category either way).
 */
enum class BarGrouping { Grouped, Stacked }
```

- [ ] **Step 4: Add the theme property**

In `contract/ChartTheme.kt`, in the bar-chart section (after `minBarWidth`), add:

```kotlin
    /**
     * Multi-series bar layout: [BarGrouping.Grouped] (side-by-side) or
     * [BarGrouping.Stacked]. No effect on single-series data. Default: [BarGrouping.Grouped].
     */
    val barGrouping: BarGrouping get() = BarGrouping.Grouped
```

Add the import at the top of `ChartTheme.kt` if the file uses explicit imports for contract types (same package — no import needed; `BarGrouping` is in `dev.seenu.prism.ui.charts.contract`, same as `ChartTheme`).

- [ ] **Step 5: Add the constructor param**

In `theme/DefaultPrismChartTheme.kt`, add a constructor param after `minBarWidth` (keep ordering near other bar props), e.g. immediately after the `minBarWidth` override line:

```kotlin
    override val barGrouping: BarGrouping = BarGrouping.Grouped,
```

Add KDoc `@param barGrouping Multi-series bar layout (Grouped or Stacked).` and the import `import dev.seenu.prism.ui.charts.contract.BarGrouping`.

- [ ] **Step 6: Run to verify it passes**

Run: `./gradlew :ui-charts:testDebugUnitTest --tests "*BarGroupingThemeTest"`
Expected: PASS (2 tests).

- [ ] **Step 7: Commit**

```bash
git add ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/contract/BarGrouping.kt \
        ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/contract/ChartTheme.kt \
        ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/theme/DefaultPrismChartTheme.kt \
        ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/theme/BarGroupingThemeTest.kt
git commit -m "feat(ui-charts): add BarGrouping theme option"
```

---

### Task 2: Multi-series bar geometry (`computeBarLayout`)

**Files:**
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/BarChartGeometry.kt` (add `BarSlot` + `computeBarLayout`; keep the old `computeBarRects` for now so nothing breaks until Task 3 switches callers)
- Test: `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/bar/BarChartGeometryTest.kt`

**Interfaces:**
- Consumes: `RenderSeries` (Phase 1), `BarGrouping` (Task 1), existing `computeCartesianChartBounds`, `BarChartDefaults`.
- Produces:
  - `internal data class BarSlot(val rect: Rect, val point: DataPoint, val color: Color, val roundedTop: Boolean)`
  - `internal fun computeBarLayout(canvasSize: Size, density: Density, theme: ChartTheme, textMeasurer: TextMeasurer, series: List<RenderSeries>, multiSeries: Boolean, skipYAxis: Boolean): List<BarSlot>`
    - `multiSeries = true` → color per series; `false` → per-category (single-series legacy coloring).
    - grouping read from `theme.barGrouping`.

- [ ] **Step 1: Write the failing tests**

Create `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/bar/BarChartGeometryTest.kt`:

```kotlin
package dev.seenu.prism.ui.charts.bar

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.unit.Density
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.ui.charts.common.RenderSeries
import dev.seenu.prism.ui.charts.contract.BarGrouping
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.floats.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTextApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BarChartGeometryTest {

    private val density = Density(1f)
    private val canvas = Size(400f, 300f)

    // A TextMeasurer requires a font/density environment — Robolectric provides it.
    private fun measurer(): TextMeasurer = androidx.compose.ui.text.TextMeasurer(
        defaultFontFamilyResolver = androidx.compose.ui.text.font.createFontFamilyResolver(
            org.robolectric.RuntimeEnvironment.getApplication()
        ),
        defaultDensity = density,
        defaultLayoutDirection = androidx.compose.ui.unit.LayoutDirection.Ltr
    )

    private val twoSeries = listOf(
        RenderSeries("A", Color.Red, listOf(DataPoint("Jan", 10.0), DataPoint("Feb", 20.0)), false),
        RenderSeries("B", Color.Green, listOf(DataPoint("Jan", 5.0), DataPoint("Feb", 15.0)), false)
    )

    @Test
    fun grouped_twoSeriesTwoCategories_producesFourSlots_coloredPerSeries() {
        val theme = DefaultPrismChartTheme(minBarWidth = 0.dpZero(), barGrouping = BarGrouping.Grouped)
        val slots = computeBarLayout(canvas, density, theme, measurer(), twoSeries, multiSeries = true, skipYAxis = false)
        slots shouldHaveSize 4
        // Each series colored consistently; all rounded tops in grouped mode.
        slots.filter { it.point.label == "Jan" }.map { it.color }.toSet() shouldBe setOf(Color.Red, Color.Green)
        slots.all { it.roundedTop } shouldBe true
        slots.all { it.rect.height > 0f } shouldBe true
    }

    @Test
    fun stacked_twoSeries_producesFourSegments_onlyTopRounded_andStacksContiguously() {
        val theme = DefaultPrismChartTheme(minBarWidth = 0.dpZero(), barGrouping = BarGrouping.Stacked)
        val slots = computeBarLayout(canvas, density, theme, measurer(), twoSeries, multiSeries = true, skipYAxis = false)
        slots shouldHaveSize 4
        // For category "Jan": two segments share the same x/width and stack (one's bottom == other's top).
        val jan = slots.filter { it.point.label == "Jan" }.sortedBy { it.rect.top }
        jan shouldHaveSize 2
        jan[0].rect.left shouldBe jan[1].rect.left
        // top segment sits above bottom segment: bottom segment top == top segment bottom
        jan[1].rect.top shouldBe jan[0].rect.bottom
        // exactly one rounded top per category (the topmost segment)
        jan.count { it.roundedTop } shouldBe 1
        jan[0].roundedTop shouldBe true // topmost (smallest top)
    }

    @Test
    fun singleSeries_perCategoryColors_oneSlotPerPoint() {
        val theme = DefaultPrismChartTheme(minBarWidth = 0.dpZero())
        val single = listOf(
            RenderSeries("Sales", theme.colors[0], listOf(DataPoint("Jan", 10.0), DataPoint("Feb", 20.0), DataPoint("Mar", 5.0)), false)
        )
        val slots = computeBarLayout(canvas, density, theme, measurer(), single, multiSeries = false, skipYAxis = false)
        slots shouldHaveSize 3
        // per-category coloring: colors cycle by category index
        slots.map { it.color } shouldBe listOf(theme.colors[0], theme.colors[1], theme.colors[2])
    }

    @Test
    fun empty_returnsEmpty() {
        val theme = DefaultPrismChartTheme()
        computeBarLayout(canvas, density, theme, measurer(), emptyList(), multiSeries = false, skipYAxis = false)
            .shouldHaveSize(0)
    }
}

private fun Int.dpZeroUnused() = this // placeholder to avoid unused import noise
private fun androidx.compose.ui.unit.Dp.Companion.unused() = Unit
// helper to express 0.dp without importing dp at call sites above
private fun dpZeroHolder() = androidx.compose.ui.unit.Dp(0f)
private fun Number.dpZero() = androidx.compose.ui.unit.Dp(0f)
```

> Note on the test helpers: the three `private fun` lines at the bottom are scaffolding so `minBarWidth = 0.dpZero()` resolves to `Dp(0f)` without juggling `dp` imports. If the implementer prefers, replace `minBarWidth = X.dpZero()` with `minBarWidth = androidx.compose.ui.unit.Dp(0f)` directly and delete the helpers. Either way, `minBarWidth = 0.dp` (proportional layout) is the intent.

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew :ui-charts:testDebugUnitTest --tests "*BarChartGeometryTest"`
Expected: FAIL — `BarSlot` / `computeBarLayout` unresolved.

- [ ] **Step 3: Implement `computeBarLayout`**

In `bar/BarChartGeometry.kt`, add the imports:

```kotlin
import androidx.compose.ui.graphics.Color
import dev.seenu.prism.ui.charts.common.RenderSeries
import dev.seenu.prism.ui.charts.contract.BarGrouping
```

Append below the existing `computeBarRects` (do not delete `computeBarRects` yet):

```kotlin
/**
 * A single rendered bar rect (sub-bar in Grouped mode, segment in Stacked mode).
 *
 * @property rect       Non-animated (full) rect, baseline-anchored for grouped / stacked from below.
 * @property point      The data point this rect represents.
 * @property color      Fill color (per series in multi-series, per category in single-series).
 * @property roundedTop Whether the top corners should be rounded (always in Grouped;
 *                      only the topmost segment in Stacked).
 */
internal data class BarSlot(
    val rect: Rect,
    val point: DataPoint,
    val color: Color,
    val roundedTop: Boolean,
)

/**
 * Single source of truth for multi-series bar geometry. Returns one [BarSlot] per drawn rect.
 *
 * Categories come from the longest series. Slot width/spacing reuse [BarChartDefaults]
 * (proportional when `theme.minBarWidth == 0.dp`, else fixed slot width). In [BarGrouping.Grouped]
 * each category slot is split into one sub-bar per series; in [BarGrouping.Stacked] each category
 * is a single column of stacked segments.
 *
 * Coloring: [multiSeries] `true` → each series uses its own [RenderSeries.color]; `false`
 * (single-series legacy) → bars colored per category via `theme.colors[categoryIndex % size]`.
 *
 * @param series      Visible series (already filtered for hidden/empty).
 * @param multiSeries Whether the source data carried `ChartData.series` (drives coloring rule).
 * @param skipYAxis   Mirrors the renderer's bounds suppression for the pinned-Y-axis layout.
 * @return One [BarSlot] per rect, or empty when canvas/series are empty.
 */
internal fun computeBarLayout(
    canvasSize: Size,
    density: Density,
    theme: ChartTheme,
    textMeasurer: TextMeasurer,
    series: List<RenderSeries>,
    multiSeries: Boolean,
    skipYAxis: Boolean,
): List<BarSlot> {
    if (canvasSize.width <= 0f || canvasSize.height <= 0f) return emptyList()
    val visible = series.filter { it.dataPoints.isNotEmpty() }
    if (visible.isEmpty()) return emptyList()

    val grouping = theme.barGrouping
    val categoryCount = visible.maxOf { it.dataPoints.size }

    // maxValue: grouped → max single value; stacked → max per-category sum.
    val maxValue = when (grouping) {
        BarGrouping.Grouped -> visible.flatMap { it.dataPoints.map { p -> p.value } }.maxOrNull() ?: 1.0
        BarGrouping.Stacked -> (0 until categoryCount).maxOf { i ->
            visible.sumOf { s -> s.dataPoints.getOrNull(i)?.value ?: 0.0 }
        }
    }.let { if (it <= 0.0) 1.0 else it }

    val boundsTheme: ChartTheme = if (skipYAxis) {
        object : ChartTheme by theme { override val showYAxisLabels: Boolean get() = false }
    } else theme

    val bounds = computeCartesianChartBounds(
        canvasSize = canvasSize,
        density = density,
        theme = boundsTheme,
        textMeasurer = textMeasurer,
        maxValue = maxValue,
        hasLabels = true,
    )

    // Slot (category) width + spacing — same formulas as before but per CATEGORY.
    val minBarWidthPx = with(density) { theme.minBarWidth.toPx() }
    val (slotWidth, slotSpacing) = if (minBarWidthPx > 0f) {
        minBarWidthPx to with(density) { BarChartDefaults.DEFAULT_BAR_SPACING_DP.dp.toPx() }
    } else {
        val total = bounds.width * BarChartDefaults.SPACING_FRACTION
        (bounds.width - total) / categoryCount to total / (categoryCount + 1)
    }

    fun heightFor(value: Double): Float = ((value / maxValue) * bounds.height).toFloat()
    fun slotLeft(category: Int): Float = bounds.left + slotSpacing + category * (slotWidth + slotSpacing)

    val slots = mutableListOf<BarSlot>()

    for (category in 0 until categoryCount) {
        val x0 = slotLeft(category)
        when (grouping) {
            BarGrouping.Grouped -> {
                val n = visible.size
                val subW = slotWidth / n
                visible.forEachIndexed { j, s ->
                    val point = s.dataPoints.getOrNull(category) ?: return@forEachIndexed
                    val h = heightFor(point.value)
                    val left = x0 + j * subW
                    val color = if (multiSeries) s.color else theme.colors[category % theme.colors.size]
                    slots += BarSlot(
                        rect = Rect(Offset(left, bounds.bottom - h), Size(subW, h)),
                        point = point,
                        color = color,
                        roundedTop = true,
                    )
                }
            }
            BarGrouping.Stacked -> {
                var top = bounds.bottom
                // Determine the topmost (last non-zero) series index for rounding.
                val lastIdx = visible.indices.lastOrNull { visible[it].dataPoints.getOrNull(category)?.value ?: 0.0 > 0.0 }
                visible.forEachIndexed { j, s ->
                    val point = s.dataPoints.getOrNull(category) ?: return@forEachIndexed
                    val h = heightFor(point.value)
                    if (h <= 0f) return@forEachIndexed
                    val segTop = top - h
                    val color = if (multiSeries) s.color else theme.colors[category % theme.colors.size]
                    slots += BarSlot(
                        rect = Rect(Offset(x0, segTop), Size(slotWidth, h)),
                        point = point,
                        color = color,
                        roundedTop = (j == lastIdx),
                    )
                    top = segTop
                }
            }
        }
    }
    return slots
}
```

- [ ] **Step 4: Run to verify it passes**

Run: `./gradlew :ui-charts:testDebugUnitTest --tests "*BarChartGeometryTest"`
Expected: PASS (4 tests). (Robolectric provides the font environment for `TextMeasurer`.)

- [ ] **Step 5: Commit**

```bash
git add ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/BarChartGeometry.kt \
        ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/bar/BarChartGeometryTest.kt
git commit -m "feat(ui-charts): multi-series bar geometry (grouped + stacked)"
```

---

### Task 3: Render multi-series bars + per-series legend + wiring

**Files:**
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/BarChartRenderer.kt` (draw from `computeBarLayout`)
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/PrismBarChart.kt` (empty guard for series-only; `recomputeBarRects` via `computeBarLayout`; scrollable `contentWidthDp` from series; KDoc)
- Remove: the old `computeBarRects` in `bar/BarChartGeometry.kt` once no caller remains
- Test: `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/bar/PrismBarChartMultiSeriesTest.kt`

**Interfaces:**
- Consumes: `BarSlot` + `computeBarLayout` (Task 2), `resolveRenderSeries` (Phase 1), `theme.barGrouping`.
- Produces: no public signature change to `PrismBarChart` (Phase 4 adds `hiddenSeries`); `draw` signature unchanged.

- [ ] **Step 1: Write the failing Paparazzi tests**

Create `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/bar/PrismBarChartMultiSeriesTest.kt`:

```kotlin
package dev.seenu.prism.ui.charts.bar

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.core.model.DataSeries
import dev.seenu.prism.ui.charts.contract.BarGrouping
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme
import org.junit.Rule
import org.junit.Test

class PrismBarChartMultiSeriesTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.NEXUS_5.copy(
            density = Density.MEDIUM, xdpi = 160, ydpi = 160, screenWidth = 600, screenHeight = 400
        )
    )

    private val multi = ChartData(
        label = "Sales",
        series = listOf(
            DataSeries("A", listOf(DataPoint("Jan", 100.0), DataPoint("Feb", 150.0), DataPoint("Mar", 120.0))),
            DataSeries("B", listOf(DataPoint("Jan", 80.0), DataPoint("Feb", 60.0), DataPoint("Mar", 140.0)))
        )
    )
    private val single = ChartData(
        label = "Categories",
        dataPoints = listOf(DataPoint("Elec", 250.0), DataPoint("Food", 320.0), DataPoint("Books", 95.0))
    )

    @Test
    fun bar_grouped_multiSeries() {
        paparazzi.snapshot {
            PrismBarChart(
                data = multi,
                theme = DefaultPrismChartTheme(showLegend = true, animationEnabled = false, minBarWidth = 0.dp, barGrouping = BarGrouping.Grouped),
                modifier = Modifier.size(500.dp, 350.dp)
            )
        }
    }

    @Test
    fun bar_stacked_multiSeries() {
        paparazzi.snapshot {
            PrismBarChart(
                data = multi,
                theme = DefaultPrismChartTheme(showLegend = true, animationEnabled = false, minBarWidth = 0.dp, barGrouping = BarGrouping.Stacked),
                modifier = Modifier.size(500.dp, 350.dp)
            )
        }
    }

    @Test
    fun bar_singleSeries_unchanged() {
        paparazzi.snapshot {
            PrismBarChart(
                data = single,
                theme = DefaultPrismChartTheme(showLegend = true, animationEnabled = false, minBarWidth = 0.dp),
                modifier = Modifier.size(500.dp, 350.dp)
            )
        }
    }
}
```

- [ ] **Step 2: Run to record the failing baseline**

Run: `./gradlew :ui-charts:recordPaparazziDebug --tests "*PrismBarChartMultiSeriesTest"`
Expected: the `multi` goldens render blank/empty (current renderer reads `data.dataPoints`, empty for multi). Do not keep these — implement, then re-record in Step 5.

- [ ] **Step 3: Update the renderer to draw from `computeBarLayout`**

Replace the body of `BarChartRenderer.draw` from the `val points = data.dataPoints` line through the end of the legend block with the following. Keep the signature, `drawYAxisPanel` unchanged. Add imports `import dev.seenu.prism.ui.charts.common.LegendEntry` (already present), `import dev.seenu.prism.ui.charts.common.resolveRenderSeries`.

```kotlin
        val visibleSeries = resolveRenderSeries(data, theme.colors, emptySet())
            .filter { !it.hidden && it.dataPoints.isNotEmpty() }
        if (visibleSeries.isEmpty()) return
        val multiSeries = data.series.isNotEmpty()

        // Y-axis max mirrors computeBarLayout (grouped: max value; stacked: max per-category sum).
        val categoryCount = visibleSeries.maxOf { it.dataPoints.size }
        val maxValue = when (theme.barGrouping) {
            dev.seenu.prism.ui.charts.contract.BarGrouping.Grouped ->
                visibleSeries.flatMap { it.dataPoints.map { p -> p.value } }.maxOrNull() ?: 1.0
            dev.seenu.prism.ui.charts.contract.BarGrouping.Stacked ->
                (0 until categoryCount).maxOf { i -> visibleSeries.sumOf { s -> s.dataPoints.getOrNull(i)?.value ?: 0.0 } }
        }.let { if (it <= 0.0) 1.0 else it }

        val boundsTheme: ChartTheme = if (skipYAxis) {
            object : ChartTheme by theme { override val showYAxisLabels: Boolean get() = false }
        } else theme
        val bounds = computeCartesianChartBounds(
            canvasSize = size, theme = boundsTheme, textMeasurer = textMeasurer,
            maxValue = maxValue, hasLabels = true
        )

        val slots = computeBarLayout(
            canvasSize = size, density = this, theme = theme, textMeasurer = textMeasurer,
            series = visibleSeries, multiSeries = multiSeries, skipYAxis = skipYAxis
        )
        val cornerRadiusPx = theme.barCornerRadius.toPx()

        // 1. Background
        drawRect(color = theme.backgroundColor)
        // 2. Grid
        drawHorizontalGrid(bounds, theme, theme.yAxisTickCount)
        // 2b. Scrub crosshair
        if (scrubAnchorX != null && theme.showScrubCrosshair) {
            drawLine(theme.crosshairColor, Offset(scrubAnchorX, bounds.top), Offset(scrubAnchorX, bounds.bottom), strokeWidth = theme.strokeWidth.toPx())
        }

        // 3. Bars — animate each rect uniformly toward the baseline (works for grouped + stacked).
        slots.forEach { slot ->
            val animTop = bounds.bottom - (bounds.bottom - slot.rect.top) * animationProgress
            val animBottom = bounds.bottom - (bounds.bottom - slot.rect.bottom) * animationProgress
            val h = animBottom - animTop
            if (h > 0f) {
                val tl = if (slot.roundedTop) CornerRadius(cornerRadiusPx) else CornerRadius.Zero
                val barPath = Path().apply {
                    addRoundRect(
                        RoundRect(
                            rect = Rect(Offset(slot.rect.left, animTop), Size(slot.rect.width, h)),
                            topLeft = tl, topRight = tl, bottomLeft = CornerRadius.Zero, bottomRight = CornerRadius.Zero
                        )
                    )
                }
                val isSelected = slot.point.label == selectedDataPoint?.label
                drawPath(barPath, if (isSelected) slot.color.copy(alpha = 0.85f) else slot.color)
            }
        }

        // 4. Axes
        if (skipYAxis) {
            drawLine(theme.axisColor, Offset(bounds.left, bounds.bottom), Offset(bounds.right, bounds.bottom), strokeWidth = theme.strokeWidth.toPx())
        } else drawAxes(bounds, theme)

        // 5. Y-axis labels
        if (theme.showYAxisLabels && !skipYAxis) drawYAxisLabels(bounds, 0.0, maxValue, theme.yAxisTickCount, theme, textMeasurer)

        // 6. X-axis labels — one per category, centered under the category slot.
        if (theme.showXAxisLabels) {
            val labelPoints = visibleSeries.maxByOrNull { it.dataPoints.size }!!.dataPoints
            // category center x = midpoint of that category's slots
            val centers = (0 until categoryCount).map { c ->
                val catSlots = slots.filter { s -> labelPoints.getOrNull(c)?.let { it.label == s.point.label } == true }
                if (catSlots.isEmpty()) bounds.left else (catSlots.minOf { it.rect.left } + catSlots.maxOf { it.rect.right }) / 2f
            }
            drawXAxisLabels(bounds, labelPoints.map { it.label }, centers, theme, textMeasurer)
        }

        // 7. Selection highlight border (first matching slot)
        selectedDataPoint?.let { sel ->
            slots.firstOrNull { it.point.label == sel.label }?.let { slot ->
                val tl = if (slot.roundedTop) CornerRadius(cornerRadiusPx) else CornerRadius.Zero
                val borderPath = Path().apply {
                    addRoundRect(RoundRect(rect = slot.rect, topLeft = tl, topRight = tl, bottomLeft = CornerRadius.Zero, bottomRight = CornerRadius.Zero))
                }
                drawPath(borderPath, theme.highlightColor, style = Stroke(width = theme.highlightStrokeWidth.toPx() * 2))
            }
        }

        // 8. Tooltip
        if (theme.showSelectionTooltip && selectedDataPoint != null) {
            slots.firstOrNull { it.point.label == selectedDataPoint.label }?.let { slot ->
                drawSelectionTooltip(slot.point.label, formatAxisValue(slot.point.value), slot.rect.center.x, slot.rect.top, theme, textMeasurer)
            }
        }

        // 9. Legend — per series (multi) or per category (single-series legacy)
        if (theme.showLegend) {
            val entries = if (multiSeries) {
                visibleSeries.map { LegendEntry(it.name, it.color) }
            } else {
                visibleSeries.first().dataPoints.mapIndexed { i, p -> LegendEntry(p.label, theme.colors[i % theme.colors.size]) }
            }
            drawLegend(entries, bounds, theme, textMeasurer)
        }
```

> Remove the now-unused `minBarWidthPx`/`barWidth`/`barCenterXList` locals from the old body. `CornerRadius`, `RoundRect`, `Path`, `Stroke`, `Offset`, `Size`, `Rect` imports already present.

- [ ] **Step 4: Update `PrismBarChart` — guard, recompute, scrollable width, KDoc**

In `bar/PrismBarChart.kt`:

(4a) Empty guard — replace `if (data.dataPoints.isEmpty()) {` with:
```kotlin
    if (data.dataPoints.isEmpty() && data.series.all { it.dataPoints.isEmpty() }) {
```

(4b) `recomputeBarRects` currently calls `computeBarRects(... points = data.dataPoints ...)` and stores `(Rect, DataPoint)`. Replace its body to use `computeBarLayout` and map slots → `(rect, point)`:
```kotlin
    fun recomputeBarRects(canvasSize: Size, effectiveTheme: ChartTheme, skipYAxis: Boolean) {
        val series = resolveRenderSeries(data, effectiveTheme.colors, emptySet())
            .filter { !it.hidden && it.dataPoints.isNotEmpty() }
        val rects = computeBarLayout(
            canvasSize = canvasSize, density = density, theme = effectiveTheme,
            textMeasurer = textMeasurer, series = series,
            multiSeries = data.series.isNotEmpty(), skipYAxis = skipYAxis
        ).map { it.rect to it.point }
        barRects.clear()
        barRects.addAll(rects)
    }
```
Add imports `import dev.seenu.prism.ui.charts.common.resolveRenderSeries`. (`computeBarLayout` is same package.)

(4c) Scrollable `contentWidthDp` + `scrollable` flag currently use `data.dataPoints.size`. Replace with the category count derived from series so multi-series scrolls correctly:
```kotlin
    val categoryCount = run {
        val s = resolveRenderSeries(data, theme.colors, emptySet()).filter { it.dataPoints.isNotEmpty() }
        if (s.isEmpty()) 0 else s.maxOf { it.dataPoints.size }
    }
```
Then use `categoryCount` everywhere the scrollable branch previously used `data.dataPoints.size` / `n` (the `contentWidthDp` formula and the `n` value). Leave the rest of the scrollable layout intact.

(4d) KDoc `## Features` — add:
```kotlin
 * - **Multi-series:** when [ChartData.series] is non-empty, series render as grouped or stacked
 *   bars per [ChartTheme.barGrouping], each series in a distinct color with a per-series legend.
 *   With only [ChartData.dataPoints], renders one per-category bar (unchanged).
```

- [ ] **Step 5: Remove the old `computeBarRects`, re-record, verify, eyeball**

Delete the `computeBarRects` function from `bar/BarChartGeometry.kt` (now unused — confirm with a grep that no caller remains: `grep -rn computeBarRects ui-charts/src/main`). If any caller remains, switch it to `computeBarLayout` first.

Run: `./gradlew :ui-charts:recordPaparazziDebug --tests "*PrismBarChartMultiSeriesTest"`
Run: `./gradlew :ui-charts:verifyPaparazziDebug --tests "*PrismBarChartMultiSeriesTest"`
Open the three PNGs and confirm:
- `bar_grouped_multiSeries`: each of Jan/Feb/Mar shows TWO side-by-side bars (series A & B colors), 2-entry legend (A, B).
- `bar_stacked_multiSeries`: each category is ONE bar with two stacked segments; legend A, B.
- `bar_singleSeries_unchanged`: three per-category-colored bars; legend Elec/Food/Books — must match the pre-existing single-series look.
Do not commit a wrong golden.

- [ ] **Step 6: Full suite — no regression**

Run: `./gradlew :ui-charts:testDebugUnitTest :ui-charts:verifyPaparazziDebug`
Expected: BUILD SUCCESSFUL; all prior bar/line/scrub/overlay tests + goldens pass. In particular the EXISTING bar goldens (single-series) must be unchanged — if they differ, the single-series path regressed; fix before committing.

- [ ] **Step 7: Commit**

```bash
git add ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/BarChartRenderer.kt \
        ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/PrismBarChart.kt \
        ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/BarChartGeometry.kt \
        ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/bar/PrismBarChartMultiSeriesTest.kt
git add -f ui-charts/src/test/snapshots
git commit -m "feat(ui-charts): multi-series bar rendering (grouped/stacked) + per-series legend"
```

---

## Self-Review

**Spec coverage (Phase 2):**
- `BarGrouping` flag (Grouped+Stacked) → Task 1. ✅
- Multi-series geometry single-source (`computeBarLayout`), grouped + stacked, per-sub-bar/segment rects → Task 2. ✅
- Renderer draws per-series colors, animation works for both groupings, per-series legend, single-series no-regression (per-category color preserved) → Task 3. ✅
- Hit-test/scrub reconciliation: `barRects` now populated from `computeBarLayout` slots (per sub-bar/segment); tap nearest-bar + scrub operate over that list unchanged → Task 3 (4b). ✅
- Scrollable width derived from category count → Task 3 (4c). ✅
- Pie untouched; `hiddenSeries`/interactive deferred to Phase 4; positioning to Phase 3; demos to Phase 5. ✅

**Placeholder scan:** none — all steps have complete code. (The test-helper `dpZero()` scaffolding in Task 2 is explicitly explained with a simpler alternative.)

**Type consistency:** `BarSlot(rect, point, color, roundedTop)` and `computeBarLayout(canvasSize, density, theme, textMeasurer, series, multiSeries, skipYAxis): List<BarSlot>` defined in Task 2, consumed verbatim in Task 3. `BarGrouping { Grouped, Stacked }` + `theme.barGrouping` from Task 1. `resolveRenderSeries`/`RenderSeries` from Phase 1. `draw` signature unchanged.

**Known follow-ups (later phases):** selection/tooltip match-by-label picks the first matching slot across series (acceptable; Phase 4 may refine to series-aware selection); X-axis label centering recomputed from slots.
