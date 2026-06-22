# Multi-series Legend — Phase 3 Implementation Plan (Legend Position)

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development. Steps use checkbox (`- [ ]`) syntax.

**Goal:** Let the legend sit on any side of cartesian charts (line + bar) via `theme.legendPosition` (Top/Bottom/Left/Right), with the plot area reserving space on the chosen side.

**Architecture:** A `LegendPosition` enum + `theme.legendPosition` (default `Bottom`) and `theme.legendWidth` (the band width used for Left/Right). `computeCartesianChartBounds` reserves the legend band on the chosen side (vertical thickness for Top/Bottom, fixed horizontal `legendWidth` for Left/Right — keeping the shared, data-agnostic bounds calc simple). `drawLegend` dispatches on position: a wrapping horizontal row (Top/Bottom) or a vertical stack (Left/Right).

**Tech Stack:** Kotlin, Compose foundation (NO Material3), Paparazzi (Gradle 8.11.1), JUnit5/Kotest.

**Spec:** `docs/superpowers/specs/2026-06-22-multiseries-legend-design.md` (Component 3).

**Scope note:** Pie chart legend repositioning is DEFERRED (pie has a bespoke radius-reserve path). Phase 3 covers line + bar. Pie keeps its current bottom legend; document this. A later small task can extend pie.

## Global Constraints

- `:ui-charts` must NOT import Material3.
- All visual values from `ChartTheme`; no hardcoded colors/dimensions.
- KDoc on every public/internal API.
- Default `legendPosition = Bottom` must reproduce today's legend exactly (no golden drift for existing bottom-legend charts).
- `./gradlew` (Gradle 8.11.1) exists but UNTRACKED — never stage/commit `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`.
- Tests: `./gradlew :ui-charts:testDebugUnitTest`; goldens via `recordPaparazziDebug`/`verifyPaparazziDebug` (gitignored → `git add -f`).

## Context: current legend code

- `common/LegendRenderer.kt::drawLegend(entries, bounds, theme, textMeasurer)` — draws a wrapping horizontal row starting at `legendTopY = bounds.bottom + axisLabelGap*4`, items `cursorX` from `bounds.left`, wrapping at `bounds.right`. Swatch = filled square `legendSwatchSize`; label after `legendSwatchLabelGap`; items separated by `legendItemSpacing`.
- `common/CartesianBoundsCalculator.kt::computeCartesianChartBounds(...)` — `bottomInset` currently always adds `legendHeightPx = legendSwatchSize + axisLabelGap*3` when `theme.showLegend`, regardless of side.
- `ChartTheme` legend props: `showLegend`, `legendSwatchSize` (10.dp), `legendSwatchLabelGap` (6.dp), `legendItemSpacing` (16.dp), `legendLabelStyle`.

---

### Task 1: `LegendPosition` enum + theme properties

**Files:**
- Create: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/contract/LegendPosition.kt`
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/contract/ChartTheme.kt`
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/theme/DefaultPrismChartTheme.kt`
- Test: `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/theme/LegendPositionThemeTest.kt`

**Interfaces:**
- Produces: `enum class LegendPosition { Top, Bottom, Left, Right }`; `ChartTheme.legendPosition: LegendPosition` (default `Bottom`); `ChartTheme.legendWidth: Dp` (default `96.dp`, the reserved band width for Left/Right).

- [ ] **Step 1: Write the failing test**

Create `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/theme/LegendPositionThemeTest.kt`:

```kotlin
package dev.seenu.prism.ui.charts.theme

import androidx.compose.ui.unit.dp
import dev.seenu.prism.ui.charts.contract.LegendPosition
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class LegendPositionThemeTest {
    @Test
    fun defaults() {
        val t = DefaultPrismChartTheme()
        t.legendPosition shouldBe LegendPosition.Bottom
        t.legendWidth shouldBe 96.dp
    }

    @Test
    fun overrides() {
        val t = DefaultPrismChartTheme(legendPosition = LegendPosition.Right, legendWidth = 120.dp)
        t.legendPosition shouldBe LegendPosition.Right
        t.legendWidth shouldBe 120.dp
    }
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew :ui-charts:testDebugUnitTest --tests "*LegendPositionThemeTest"`
Expected: FAIL — unresolved `LegendPosition` / `legendPosition` / `legendWidth`.

- [ ] **Step 3: Create the enum**

Create `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/contract/LegendPosition.kt`:

```kotlin
package dev.seenu.prism.ui.charts.contract

/**
 * Placement of the chart legend relative to the plot area.
 *
 * [Top] and [Bottom] lay items out in a wrapping horizontal row; [Left] and [Right]
 * stack items vertically within a fixed-width band ([ChartTheme.legendWidth]).
 */
enum class LegendPosition { Top, Bottom, Left, Right }
```

- [ ] **Step 4: Add theme properties**

In `contract/ChartTheme.kt` legend section, add:

```kotlin
    /** Side of the plot area on which to draw the legend. Default: [LegendPosition.Bottom]. */
    val legendPosition: LegendPosition get() = LegendPosition.Bottom

    /**
     * Width of the reserved legend band when [legendPosition] is [LegendPosition.Left] or
     * [LegendPosition.Right]. Long labels may truncate within this band. Ignored for
     * Top/Bottom. Default: `96.dp`.
     */
    val legendWidth: Dp get() = 96.dp
```

- [ ] **Step 5: Add constructor params**

In `theme/DefaultPrismChartTheme.kt`, add after the legend params (near `legendLabelStyle`):

```kotlin
    override val legendPosition: LegendPosition = LegendPosition.Bottom,
    override val legendWidth: Dp = 96.dp,
```

Add `@param legendPosition Side of the plot on which the legend is drawn.` and `@param legendWidth Reserved band width for Left/Right legends.` to the KDoc, plus `import dev.seenu.prism.ui.charts.contract.LegendPosition`.

- [ ] **Step 6: Run to verify it passes**

Run: `./gradlew :ui-charts:testDebugUnitTest --tests "*LegendPositionThemeTest"`
Expected: PASS (2 tests).

- [ ] **Step 7: Commit**

```bash
git add ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/contract/LegendPosition.kt \
        ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/contract/ChartTheme.kt \
        ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/theme/DefaultPrismChartTheme.kt \
        ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/theme/LegendPositionThemeTest.kt
git commit -m "feat(ui-charts): add LegendPosition + legendWidth theme options"
```

---

### Task 2: Position-aware bounds reserve + `drawLegend` layout

**Files:**
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/CartesianBoundsCalculator.kt` (reserve per position)
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/LegendRenderer.kt` (4-way layout)
- Test: `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/line/PrismLineChartLegendPositionTest.kt`

**Interfaces:**
- Consumes: `LegendPosition` + `legendWidth` (Task 1).
- Produces: `drawLegend` honors `theme.legendPosition`; `computeCartesianChartBounds` reserves the matching side. No signature changes.

- [ ] **Step 1: Write the failing Paparazzi tests**

Create `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/line/PrismLineChartLegendPositionTest.kt`:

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
import dev.seenu.prism.ui.charts.contract.LegendPosition
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme
import org.junit.Rule
import org.junit.Test

class PrismLineChartLegendPositionTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.NEXUS_5.copy(
            density = Density.MEDIUM, xdpi = 160, ydpi = 160, screenWidth = 650, screenHeight = 450
        )
    )

    private val data = ChartData(
        label = "Sales",
        series = listOf(
            DataSeries("North", listOf(DataPoint("Jan", 100.0), DataPoint("Feb", 150.0), DataPoint("Mar", 120.0))),
            DataSeries("South", listOf(DataPoint("Jan", 80.0), DataPoint("Feb", 60.0), DataPoint("Mar", 140.0)))
        )
    )

    private fun snap(pos: LegendPosition) {
        paparazzi.snapshot {
            PrismLineChart(
                data = data,
                theme = DefaultPrismChartTheme(showLegend = true, animationEnabled = false, legendPosition = pos),
                modifier = Modifier.size(550.dp, 380.dp)
            )
        }
    }

    @Test fun legend_top() = snap(LegendPosition.Top)
    @Test fun legend_bottom() = snap(LegendPosition.Bottom)
    @Test fun legend_left() = snap(LegendPosition.Left)
    @Test fun legend_right() = snap(LegendPosition.Right)
}
```

- [ ] **Step 2: Record the baseline (shows the bug)**

Run: `./gradlew :ui-charts:recordPaparazziDebug --tests "*PrismLineChartLegendPositionTest"`
Expected: all four currently render the legend at the BOTTOM (position ignored). Don't keep — implement, then re-record.

- [ ] **Step 3: Reserve the legend band per position**

In `common/CartesianBoundsCalculator.kt`, replace the body of the `Density` overload (the `with(density) { ... }` block) with:

```kotlin
    val paddingPx = theme.chartPadding.toPx()
    val labelGapPx = theme.axisLabelGap.toPx()
    val pos = theme.legendPosition

    // Legend reserve: vertical thickness for Top/Bottom, fixed width band for Left/Right.
    val legendThicknessPx = if (theme.showLegend) theme.legendSwatchSize.toPx() + labelGapPx * 3 else 0f
    val legendWidthPx = if (theme.showLegend) theme.legendWidth.toPx() else 0f
    val legendTop = if (theme.showLegend && pos == LegendPosition.Top) legendThicknessPx else 0f
    val legendBottom = if (theme.showLegend && pos == LegendPosition.Bottom) legendThicknessPx else 0f
    val legendLeft = if (theme.showLegend && pos == LegendPosition.Left) legendWidthPx else 0f
    val legendRight = if (theme.showLegend && pos == LegendPosition.Right) legendWidthPx else 0f

    val yLabelInset = if (theme.showYAxisLabels) {
        val measured = textMeasurer.measure(formatAxisValue(maxValue), theme.axisLabelStyle)
        measured.size.width.toFloat() + labelGapPx
    } else 0f

    val xLabelInset = if (theme.showXAxisLabels && hasLabels) {
        val measured = textMeasurer.measure("Wg", theme.axisLabelStyle)
        measured.size.height.toFloat() + labelGapPx
    } else 0f

    ChartBounds(
        left = paddingPx + yLabelInset + legendLeft,
        top = paddingPx + theme.pointSize.toPx() + legendTop,
        right = canvasSize.width - paddingPx - legendRight,
        bottom = canvasSize.height - paddingPx - xLabelInset - legendBottom
    )
```

Add `import dev.seenu.prism.ui.charts.contract.LegendPosition`.

> Verify: with `legendPosition = Bottom` (default), `legendBottom = legendThicknessPx` and the other three are 0 → `bottom` inset = `padding + xLabel + legendThickness`, exactly the old `bottomInset`; `left`/`top`/`right` unchanged. **No drift for existing bottom-legend charts.**

- [ ] **Step 4: Make `drawLegend` position-aware**

Replace the body of `drawLegend` in `common/LegendRenderer.kt` with a position dispatch. Keep `LegendEntry` as-is.

```kotlin
internal fun DrawScope.drawLegend(
    entries: List<LegendEntry>,
    bounds: ChartBounds,
    theme: ChartTheme,
    textMeasurer: TextMeasurer
) {
    if (entries.isEmpty()) return
    when (theme.legendPosition) {
        LegendPosition.Bottom -> drawLegendHorizontal(entries, theme, textMeasurer,
            startX = bounds.left, rightLimit = bounds.right,
            topY = bounds.bottom + theme.axisLabelGap.toPx() * 4)
        LegendPosition.Top -> drawLegendHorizontal(entries, theme, textMeasurer,
            startX = bounds.left, rightLimit = bounds.right,
            topY = theme.chartPadding.toPx())
        LegendPosition.Left -> drawLegendVertical(entries, theme, textMeasurer,
            startX = theme.chartPadding.toPx(), startY = bounds.top)
        LegendPosition.Right -> drawLegendVertical(entries, theme, textMeasurer,
            startX = bounds.right + theme.axisLabelGap.toPx() * 2, startY = bounds.top)
    }
}

private fun DrawScope.drawLegendHorizontal(
    entries: List<LegendEntry>,
    theme: ChartTheme,
    textMeasurer: TextMeasurer,
    startX: Float,
    rightLimit: Float,
    topY: Float
) {
    val swatch = theme.legendSwatchSize.toPx()
    val swatchGap = theme.legendSwatchLabelGap.toPx()
    val itemGap = theme.legendItemSpacing.toPx()
    val rowGap = theme.axisLabelGap.toPx() * 2
    var cursorX = startX
    var cursorY = topY
    entries.forEachIndexed { index, entry ->
        val label = textMeasurer.measure(entry.label, theme.legendLabelStyle)
        val itemWidth = swatch + swatchGap + label.size.width
        if (index > 0 && cursorX + itemWidth > rightLimit) {
            cursorX = startX
            cursorY += swatch + rowGap
        }
        val swatchTop = cursorY + (label.size.height - swatch) / 2f
        drawRect(color = entry.color, topLeft = Offset(cursorX, swatchTop), size = Size(swatch, swatch))
        drawText(label, topLeft = Offset(cursorX + swatch + swatchGap, cursorY))
        cursorX += itemWidth + itemGap
    }
}

private fun DrawScope.drawLegendVertical(
    entries: List<LegendEntry>,
    theme: ChartTheme,
    textMeasurer: TextMeasurer,
    startX: Float,
    startY: Float
) {
    val swatch = theme.legendSwatchSize.toPx()
    val swatchGap = theme.legendSwatchLabelGap.toPx()
    val rowGap = theme.axisLabelGap.toPx() * 2
    var cursorY = startY
    entries.forEach { entry ->
        val label = textMeasurer.measure(entry.label, theme.legendLabelStyle)
        val rowHeight = maxOf(swatch, label.size.height.toFloat())
        val swatchTop = cursorY + (rowHeight - swatch) / 2f
        drawRect(color = entry.color, topLeft = Offset(startX, swatchTop), size = Size(swatch, swatch))
        drawText(label, topLeft = Offset(startX + swatch + swatchGap, cursorY + (rowHeight - label.size.height) / 2f))
        cursorY += rowHeight + rowGap
    }
}
```

Add imports as needed: `import dev.seenu.prism.ui.charts.contract.LegendPosition` (the others — `Offset`, `Size`, `drawText`, `TextMeasurer` — are already imported in this file).

- [ ] **Step 5: Re-record, verify, eyeball**

Run: `./gradlew :ui-charts:recordPaparazziDebug --tests "*PrismLineChartLegendPositionTest"`
Run: `./gradlew :ui-charts:verifyPaparazziDebug --tests "*PrismLineChartLegendPositionTest"`
Open the 4 PNGs and confirm the legend (North/South) sits, and the plot is inset, on the correct side:
- `legend_top`: legend row above the plot; plot pushed down.
- `legend_bottom`: legend row below (same as today).
- `legend_left`: legend stacked vertically on the left; plot pushed right.
- `legend_right`: legend stacked vertically on the right; plot narrower.
Do not commit a wrong golden.

- [ ] **Step 6: Full suite — no regression**

Run: `./gradlew :ui-charts:testDebugUnitTest :ui-charts:verifyPaparazziDebug`
Expected: BUILD SUCCESSFUL. Existing bottom-legend goldens (multi-series line/bar from Phase 1/2) MUST be unchanged (default position = Bottom reproduces old insets + layout). If any shifts, the Bottom path drifted — fix before committing.

- [ ] **Step 7: Commit**

```bash
git add ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/CartesianBoundsCalculator.kt \
        ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/LegendRenderer.kt \
        ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/line/PrismLineChartLegendPositionTest.kt
git add -f ui-charts/src/test/snapshots
git commit -m "feat(ui-charts): legend position (top/bottom/left/right) for cartesian charts"
```

---

## Self-Review

**Spec coverage (Phase 3):**
- `LegendPosition` enum + `legendPosition` + `legendWidth` → Task 1. ✅
- Position-aware bounds reserve (Top/Bottom vertical, Left/Right fixed-width band) → Task 2 Step 3. ✅
- `drawLegend` horizontal (top/bottom) + vertical (left/right) layout → Task 2 Step 4. ✅
- Bottom-default no-regression (insets + layout identical) → Task 2 Steps 3, 6. ✅
- Pie legend position → DEFERRED (documented in plan scope note); pie keeps bottom legend.

**Placeholder scan:** none — complete code in every step.

**Type consistency:** `LegendPosition { Top, Bottom, Left, Right }` + `theme.legendPosition`/`legendWidth` from Task 1, consumed in Task 2's bounds + `drawLegend`. `drawLegend(entries, bounds, theme, textMeasurer)` signature unchanged; new `private` helpers `drawLegendHorizontal`/`drawLegendVertical` are file-local. `LegendEntry` unchanged.

**Known follow-ups:** pie legend repositioning; Left/Right long-label truncation within `legendWidth` band (documented).
