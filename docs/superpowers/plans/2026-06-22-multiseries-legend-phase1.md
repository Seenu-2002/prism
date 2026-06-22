# Multi-series Legend — Phase 1 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Render `ChartData.series` as multiple lines on `PrismLineChart`, with one legend entry per series, while preserving exact single-series behavior when `series` is empty.

**Architecture:** A pure `resolveRenderSeries` helper normalizes `ChartData` → `List<RenderSeries>` (single-series fallback when `data.series` is empty). `LineChartRenderer.draw` iterates the resolved series: shared y-bounds across all series, one Catmull-Rom/straight path + point set per series in the series color, legend entries per series name. Interactivity (`hiddenSeries`) and positioning come in later phases — Phase 1 resolves with `hiddenSeries = emptySet()`.

**Tech Stack:** Kotlin, Jetpack Compose (foundation only — NO Material3), Paparazzi (Gradle 8.11.1), JUnit5/Kotest unit tests.

**Spec:** `docs/superpowers/specs/2026-06-22-multiseries-legend-design.md` (Components 1 & 2, line portion).

## Global Constraints

- `:ui-charts` must NOT import Material3.
- All visual values from `ChartTheme`; no hardcoded colors/dimensions (tooltip-literal exception already documented).
- KDoc on every public/internal API.
- Single-series behavior (when `data.series` is empty) must NOT regress.
- A working `./gradlew` (Gradle 8.11.1) exists but is UNTRACKED — never stage/commit `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`.
- Unit tests: `./gradlew :ui-charts:testDebugUnitTest`. Screenshots: `./gradlew :ui-charts:recordPaparazziDebug` then `:verifyPaparazziDebug`. Paparazzi snapshots live under `ui-charts/src/test/snapshots/` (gitignored — commit with `git add -f`).
- Package root: `dev.seenu.prism.ui.charts`. Models in `dev.seenu.prism.core.model` (`ChartData`, `DataPoint`, `DataSeries`).

---

### Task 1: Series resolution helper

**Files:**
- Create: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/SeriesResolver.kt`
- Test: `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/common/SeriesResolverTest.kt`

**Interfaces:**
- Produces:
  - `internal data class RenderSeries(val name: String, val color: Color, val dataPoints: List<DataPoint>, val hidden: Boolean)`
  - `internal fun resolveRenderSeries(data: ChartData, colors: List<Color>, hiddenSeries: Set<String>): List<RenderSeries>`

- [ ] **Step 1: Write the failing test**

Create `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/common/SeriesResolverTest.kt`:

```kotlin
package dev.seenu.prism.ui.charts.common

import androidx.compose.ui.graphics.Color
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.core.model.DataSeries
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class SeriesResolverTest {

    private val colors = listOf(Color.Red, Color.Green)

    @Test
    fun multiSeries_oneRenderSeriesPerDataSeries_withCyclingColors() {
        val data = ChartData(
            label = "Sales",
            series = listOf(
                DataSeries("A", listOf(DataPoint("Jan", 1.0))),
                DataSeries("B", listOf(DataPoint("Jan", 2.0))),
                DataSeries("C", listOf(DataPoint("Jan", 3.0)))
            )
        )
        val result = resolveRenderSeries(data, colors, emptySet())
        result.map { it.name } shouldBe listOf("A", "B", "C")
        result.map { it.color } shouldBe listOf(Color.Red, Color.Green, Color.Red) // cycles
        result.all { !it.hidden } shouldBe true
    }

    @Test
    fun singleSeries_fallsBackToDataPoints_withLabelName() {
        val data = ChartData(
            label = "Expenses",
            dataPoints = listOf(DataPoint("Jan", 10.0), DataPoint("Feb", 20.0))
        )
        val result = resolveRenderSeries(data, colors, emptySet())
        result.size shouldBe 1
        result[0].name shouldBe "Expenses"
        result[0].color shouldBe Color.Red
        result[0].dataPoints.size shouldBe 2
        result[0].hidden shouldBe false
    }

    @Test
    fun hiddenSeries_areFlaggedButRetained() {
        val data = ChartData(
            label = "Sales",
            series = listOf(
                DataSeries("A", listOf(DataPoint("Jan", 1.0))),
                DataSeries("B", listOf(DataPoint("Jan", 2.0)))
            )
        )
        val result = resolveRenderSeries(data, colors, setOf("B"))
        result.map { it.name } shouldBe listOf("A", "B")
        result.map { it.hidden } shouldBe listOf(false, true)
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :ui-charts:testDebugUnitTest --tests "*SeriesResolverTest"`
Expected: FAIL — `RenderSeries` / `resolveRenderSeries` unresolved.

- [ ] **Step 3: Write the implementation**

Create `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/SeriesResolver.kt`:

```kotlin
package dev.seenu.prism.ui.charts.common

import androidx.compose.ui.graphics.Color
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.DataPoint

/**
 * A single renderable series after normalizing [ChartData].
 *
 * @property name       Series name (used in legends). For single-series data this is the dataset label.
 * @property color      Color assigned by cycling the theme palette.
 * @property dataPoints The points belonging to this series.
 * @property hidden     `true` when the series name is in the caller's hidden set; the series is
 *                      retained (so the legend can show it dimmed) but should not be drawn.
 */
internal data class RenderSeries(
    val name: String,
    val color: Color,
    val dataPoints: List<DataPoint>,
    val hidden: Boolean,
)

/**
 * Normalizes [data] into a list of [RenderSeries], assigning a palette color to each.
 *
 * - When [ChartData.series] is non-empty, produces one [RenderSeries] per series, with
 *   `color = colors[index % colors.size]`.
 * - Otherwise falls back to a single series built from [ChartData.dataPoints], named
 *   [ChartData.label] and colored `colors[0]`.
 *
 * A series whose name is in [hiddenSeries] is flagged `hidden = true` but kept in the list.
 *
 * @param data        The chart data to normalize.
 * @param colors      The theme color palette (must be non-empty).
 * @param hiddenSeries Names of series the caller has hidden.
 * @return One [RenderSeries] per series (or a single fallback series), in source order.
 */
internal fun resolveRenderSeries(
    data: ChartData,
    colors: List<Color>,
    hiddenSeries: Set<String>,
): List<RenderSeries> {
    return if (data.series.isNotEmpty()) {
        data.series.mapIndexed { index, s ->
            RenderSeries(
                name = s.name,
                color = colors[index % colors.size],
                dataPoints = s.dataPoints,
                hidden = s.name in hiddenSeries,
            )
        }
    } else {
        listOf(
            RenderSeries(
                name = data.label,
                color = colors[0],
                dataPoints = data.dataPoints,
                hidden = data.label in hiddenSeries,
            )
        )
    }
}
```

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew :ui-charts:testDebugUnitTest --tests "*SeriesResolverTest"`
Expected: PASS (3 tests).

- [ ] **Step 5: Commit**

```bash
git add ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/SeriesResolver.kt \
        ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/common/SeriesResolverTest.kt
git commit -m "feat(ui-charts): add resolveRenderSeries multi-series helper"
```

---

### Task 2: Multi-series line rendering + per-series legend

**Files:**
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/line/LineChartRenderer.kt` (the `draw` function body, ~lines 60-221; keep `drawYAxisPanel` and `buildLinePath` unchanged)
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/line/PrismLineChart.kt` (KDoc `## Features` only)
- Test: `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/line/PrismLineChartMultiSeriesTest.kt`

**Interfaces:**
- Consumes: `resolveRenderSeries` + `RenderSeries` (Task 1); existing `buildLinePath`, `computeCartesianChartBounds`, `drawLegend`, `LegendEntry`, `drawAxes`, `drawHorizontalGrid`, `drawXAxisLabels`, `drawYAxisLabels`, `formatAxisValue`, `drawSelectionTooltip`.
- Produces: no signature change to `draw(...)` — same parameters. Behavior: iterates resolved series.

- [ ] **Step 1: Write the failing Paparazzi tests**

Create `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/line/PrismLineChartMultiSeriesTest.kt`:

```kotlin
package dev.seenu.prism.ui.charts.line

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.core.model.DataSeries
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme
import org.junit.Rule
import org.junit.Test

class PrismLineChartMultiSeriesTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.NEXUS_5.copy(
            density = Density.MEDIUM,
            xdpi = 160,
            ydpi = 160,
            screenWidth = 600,
            screenHeight = 400
        )
    )

    private val multiSeries = ChartData(
        label = "Sales",
        series = listOf(
            DataSeries("2023", listOf(DataPoint("Jan", 100.0), DataPoint("Feb", 150.0), DataPoint("Mar", 120.0), DataPoint("Apr", 170.0))),
            DataSeries("2024", listOf(DataPoint("Jan", 130.0), DataPoint("Feb", 90.0), DataPoint("Mar", 180.0), DataPoint("Apr", 110.0)))
        )
    )

    private val singleSeries = ChartData(
        label = "Expenses",
        dataPoints = listOf(DataPoint("Jan", 100.0), DataPoint("Feb", 150.0), DataPoint("Mar", 120.0))
    )

    @Test
    fun lineChart_multiSeries_withLegend() {
        paparazzi.snapshot {
            PrismLineChart(
                data = multiSeries,
                theme = DefaultPrismChartTheme(showLegend = true, animationEnabled = false),
                modifier = Modifier.size(500.dp, 350.dp)
            )
        }
    }

    @Test
    fun lineChart_singleSeries_unchanged() {
        paparazzi.snapshot {
            PrismLineChart(
                data = singleSeries,
                theme = DefaultPrismChartTheme(showLegend = true, animationEnabled = false),
                modifier = Modifier.size(500.dp, 350.dp)
            )
        }
    }
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew :ui-charts:recordPaparazziDebug --tests "*PrismLineChartMultiSeriesTest"`
Expected: it records, but the `multiSeries` golden shows only ONE line (current code ignores `data.series` and reads `data.dataPoints`, which is empty for `multiSeries` → EmptyChart/blank). This is the failing baseline; do NOT keep this wrong golden — proceed to implement, then re-record in Step 4.

> Note: `PrismLineChart` early-returns `EmptyChart` when `data.dataPoints.isEmpty()`. With `multiSeries`, `dataPoints` is empty, so today it renders nothing. Step 3 must also fix that guard.

- [ ] **Step 3: Implement multi-series rendering**

(3a) In `line/PrismLineChart.kt`, the empty-guard at the top currently reads:

```kotlin
    if (data.dataPoints.isEmpty()) {
        EmptyChart(modifier = modifier, theme = theme)
        return
    }
```

Replace with a guard that also accounts for series:

```kotlin
    if (data.dataPoints.isEmpty() && data.series.all { it.dataPoints.isEmpty() }) {
        EmptyChart(modifier = modifier, theme = theme)
        return
    }
```

(3b) In `line/LineChartRenderer.kt`, add the import:

```kotlin
import dev.seenu.prism.ui.charts.common.resolveRenderSeries
```

(3c) Replace the body of `fun DrawScope.draw(...)` (everything from `pointPositions.clear()` through the end of the legend block, i.e. the current lines ~69-220) with the following. Keep the function signature, `drawYAxisPanel`, and `buildLinePath` exactly as they are.

```kotlin
        pointPositions.clear()

        // Resolve series (single-series fallback when data.series is empty). Phase 1 has no
        // hidden-series wiring yet, so nothing is hidden.
        val visibleSeries = resolveRenderSeries(data, theme.colors, emptySet())
            .filter { !it.hidden && it.dataPoints.isNotEmpty() }
        if (visibleSeries.isEmpty()) return

        val allValues = visibleSeries.flatMap { s -> s.dataPoints.map { it.value } }
        val minValue = allValues.min()
        val maxValue = allValues.max().let { if (it == minValue) minValue + 1.0 else it }
        val valueRange = maxValue - minValue

        // Category axis is driven by the longest visible series.
        val labelPoints = visibleSeries.maxByOrNull { it.dataPoints.size }!!.dataPoints
        val categoryCount = labelPoints.size

        // When skipping the Y-axis, suppress the Y-axis label inset so lines fill from paddingPx.
        val boundsTheme = if (skipYAxis) {
            object : ChartTheme by theme { override val showYAxisLabels: Boolean get() = false }
        } else {
            theme
        }
        val bounds = computeCartesianChartBounds(
            canvasSize = size,
            theme = boundsTheme,
            textMeasurer = textMeasurer,
            maxValue = maxValue,
            hasLabels = true
        )

        // 1. Background
        drawRect(color = theme.backgroundColor)

        // 2. Grid
        drawHorizontalGrid(bounds, theme, theme.yAxisTickCount)

        // 2b. Scrub crosshair (behind data elements)
        if (scrubAnchorX != null && theme.showScrubCrosshair) {
            drawLine(
                color = theme.crosshairColor,
                start = Offset(scrubAnchorX, bounds.top),
                end = Offset(scrubAnchorX, bounds.bottom),
                strokeWidth = theme.strokeWidth.toPx()
            )
        }

        // 3. Axes — X-axis only when skipYAxis = true
        if (skipYAxis) {
            drawLine(
                color = theme.axisColor,
                start = Offset(bounds.left, bounds.bottom),
                end = Offset(bounds.right, bounds.bottom),
                strokeWidth = theme.strokeWidth.toPx()
            )
        } else {
            drawAxes(bounds, theme)
        }

        // 4. Y-axis labels (skipped when the panel canvas handles them)
        if (theme.showYAxisLabels && !skipYAxis) {
            drawYAxisLabels(bounds, minValue, maxValue, theme.yAxisTickCount, theme, textMeasurer)
        }

        val stepX = if (categoryCount > 1) bounds.width / (categoryCount - 1) else 0f
        fun xForIndex(i: Int): Float =
            if (categoryCount == 1) bounds.left + bounds.width / 2f else bounds.left + i * stepX
        fun yForValue(value: Double): Float =
            bounds.bottom - ((value - minValue) / valueRange).toFloat() * bounds.height * animationProgress

        // 5. X-axis labels (category labels from the longest series)
        if (theme.showXAxisLabels) {
            drawXAxisLabels(
                bounds = bounds,
                labels = labelPoints.map { it.label },
                xPositions = labelPoints.indices.map { xForIndex(it) },
                theme = theme,
                textMeasurer = textMeasurer
            )
        }

        // 6. Area fill — only for a single visible series (overlapping fills would muddy multi-series).
        if (theme.showAreaFill && visibleSeries.size == 1 && visibleSeries[0].dataPoints.size >= 2) {
            val s = visibleSeries[0]
            val positions = s.dataPoints.mapIndexed { i, p -> Offset(xForIndex(i), yForValue(p.value)) }
            val minDrawY = positions.minOf { it.y }
            val fillPath = buildLinePath(positions, theme.smoothCurve)
            fillPath.lineTo(positions.last().x, bounds.bottom)
            fillPath.lineTo(positions.first().x, bounds.bottom)
            fillPath.close()
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(s.color.copy(alpha = theme.areaFillAlpha), Color.Transparent),
                    startY = minDrawY,
                    endY = bounds.bottom
                )
            )
        }

        // 7-9. Per-series line path, point circles, selection highlight; populate pointPositions.
        val radius = theme.pointSize.toPx() / 2f
        visibleSeries.forEach { s ->
            val positions = s.dataPoints.mapIndexed { i, p -> Offset(xForIndex(i), yForValue(p.value)) }
            val linePath = buildLinePath(positions, theme.smoothCurve)
            drawPath(
                path = linePath,
                color = s.color,
                style = Stroke(width = theme.strokeWidth.toPx(), cap = StrokeCap.Round)
            )
            s.dataPoints.forEachIndexed { i, point ->
                val offset = positions[i]
                pointPositions += offset to point
                val isSelected = point.label == selectedDataPoint?.label
                if (isSelected) {
                    drawCircle(
                        color = theme.highlightColor,
                        radius = radius * 2.2f,
                        center = offset,
                        style = Stroke(width = theme.highlightStrokeWidth.toPx())
                    )
                    drawCircle(color = s.color, radius = radius * 1.4f, center = offset)
                } else {
                    drawCircle(color = s.color, radius = radius, center = offset)
                }
            }
        }

        // 10. Tooltip (topmost). Match by label; use the matched point's offset.
        if (theme.showSelectionTooltip && selectedDataPoint != null) {
            pointPositions.firstOrNull { (_, point) -> point.label == selectedDataPoint.label }
                ?.let { (offset, point) ->
                    drawSelectionTooltip(
                        label = point.label,
                        value = formatAxisValue(point.value),
                        anchorX = offset.x,
                        anchorY = offset.y - radius * 2.5f,
                        theme = theme,
                        textMeasurer = textMeasurer
                    )
                }
        }

        // 11. Legend — per-series for multi-series, single dataset label otherwise.
        if (theme.showLegend) {
            val entries = if (data.series.isNotEmpty()) {
                visibleSeries.map { LegendEntry(it.name, it.color) }
            } else {
                listOf(LegendEntry(data.label, visibleSeries.first().color))
            }
            drawLegend(
                entries = entries,
                bounds = bounds,
                theme = theme,
                textMeasurer = textMeasurer
            )
        }
```

> The `Brush`, `Color`, `Stroke`, `StrokeCap`, `Offset` imports already exist in this file. `ChartTheme` is already imported.

(3d) In `line/PrismLineChart.kt` KDoc `## Features`, add a bullet:

```kotlin
 * - **Multi-series:** when [ChartData.series] is non-empty, each series renders as its own
 *   line in a distinct palette color with a per-series legend entry. With only
 *   [ChartData.dataPoints], renders a single line (unchanged).
```

- [ ] **Step 4: Re-record goldens, then verify, then eyeball them**

Run: `./gradlew :ui-charts:recordPaparazziDebug --tests "*PrismLineChartMultiSeriesTest"`
Run: `./gradlew :ui-charts:verifyPaparazziDebug --tests "*PrismLineChartMultiSeriesTest"`
Expected: both BUILD SUCCESSFUL. Open the two PNGs under `ui-charts/src/test/snapshots/images/`:
- `lineChart_multiSeries_withLegend`: TWO lines in different colors, four x-labels (Jan–Apr), a legend row showing "2023" and "2024" with matching swatch colors.
- `lineChart_singleSeries_unchanged`: ONE line, three x-labels, legend showing "Expenses".
If either golden is wrong, fix the implementation — do not commit a wrong golden.

- [ ] **Step 5: Run the full module suite (no regressions)**

Run: `./gradlew :ui-charts:testDebugUnitTest :ui-charts:verifyPaparazziDebug`
Expected: BUILD SUCCESSFUL; all existing line/bar/overlay/scrub tests and goldens still pass (single-series rendering path is unchanged in output).

- [ ] **Step 6: Commit**

```bash
git add ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/line/LineChartRenderer.kt \
        ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/line/PrismLineChart.kt \
        ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/line/PrismLineChartMultiSeriesTest.kt
git add -f ui-charts/src/test/snapshots
git commit -m "feat(ui-charts): multi-series line rendering + per-series legend"
```

---

## Self-Review

**Spec coverage (Phase 1 scope):**
- Component 1 (series resolution, single-series fallback, hidden flag) → Task 1. ✅
- Component 2 line portion (multi-line rendering, shared y-bounds, per-series legend, single-series no-regression) → Task 2. ✅
- Empty-guard fix for series-only data → Task 2 Step 3a. ✅
- Area-fill restricted to single series → Task 2 Step 3c. ✅
- Deferred to later phases (NOT in this plan): bar grouped/stacked (Phase 2), legend position (Phase 3), `hiddenSeries`/`onLegendItemClick` + dimming + `legendDisabledAlpha` (Phase 4), demos (Phase 5). ✅

**Placeholder scan:** none — all steps contain complete code/commands.

**Type consistency:** `resolveRenderSeries(data, colors, hiddenSeries): List<RenderSeries>` and `RenderSeries(name, color, dataPoints, hidden)` defined in Task 1 and consumed verbatim in Task 2. `draw(...)` signature unchanged. `LegendEntry(label, color)` matches the existing 2-arg constructor (no `enabled` field yet — that arrives in Phase 4).
