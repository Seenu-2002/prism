# Compose Legend Component — Phase 1 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development. Steps use checkbox (`- [ ]`) syntax.

**Goal:** Build the foundation-only `PrismChartLegend` composable (scrollable, orientable, clickable) plus its enum, theme options, and the `legendEntriesFor` helper — standalone, before wiring it into the charts.

**Architecture:** A public `PrismChartLegend` renders a `Row` (Horizontal) or `Column` (Vertical) with scroll, swatch+label items, clickable to emit the entry label, dimmed when disabled. `legendEntriesFor` derives the entry list from `ChartData` + `hiddenSeries` (multi-series → per series, single → per category/label/slice). Additive only — the existing canvas legend stays untouched this phase.

**Tech Stack:** Kotlin, Jetpack Compose **foundation only (NO Material3)**, Paparazzi (Gradle 8.11.1), JUnit5/Kotest + Robolectric.

**Spec:** `docs/superpowers/specs/2026-06-22-compose-legend-component-design.md`.

## Global Constraints

- `:ui-charts` must NOT import Material3 (`androidx.compose.material3.*`). Legend uses `androidx.compose.foundation.*` + `androidx.compose.ui.*` only (`BasicText`, `background`, `clickable`, `horizontalScroll`/`verticalScroll`).
- All visual values from `ChartTheme`; KDoc on every public/internal API.
- Statelessness: only ephemeral UI state (scroll state) is local; no business state.
- Additive phase: do NOT remove `drawLegend`, `computeLegendItemRects`, `legendWidth`, or the bounds legend-reserve yet (later phases). `LegendEntry` stays in `common/LegendRenderer.kt` (made public here).
- `./gradlew` (Gradle 8.11.1) exists but UNTRACKED — never stage/commit `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`.
- Tests: `:ui-charts:testDebugUnitTest`; goldens via `recordPaparazziDebug`/`verifyPaparazziDebug` (gitignored → `git add -f`).
- Reuse `resolveRenderSeries(data, colors, hiddenSeries): List<RenderSeries>` (from `common/SeriesResolver.kt`).

## Context

- `common/LegendRenderer.kt` currently has `internal data class LegendEntry(val label: String, val color: Color, val enabled: Boolean = true)` and `drawLegend`/`computeLegendItemRects` (canvas legend — leave them; they keep compiling).
- `ChartTheme` legend props: `showLegend`, `legendPosition`, `legendWidth`, `legendDisabledAlpha`, `legendSwatchSize` (10.dp), `legendSwatchLabelGap` (6.dp), `legendItemSpacing` (16.dp), `legendLabelStyle`.
- Multi-series: `ChartData.series: List<DataSeries>` (each `name` + `dataPoints`); single-series uses `dataPoints` + `label`.

---

### Task 1: `LegendOrientation` enum + theme props

**Files:**
- Create: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/contract/LegendOrientation.kt`
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/contract/ChartTheme.kt`
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/theme/DefaultPrismChartTheme.kt`
- Test: `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/theme/LegendOrientationThemeTest.kt`

**Interfaces:**
- Produces: `enum class LegendOrientation { Horizontal, Vertical }`; `ChartTheme.legendOrientation` (default `Horizontal`); `ChartTheme.legendMaxExtentDp: Dp` (default `160.dp`).

- [ ] **Step 1: Write the failing test**

Create `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/theme/LegendOrientationThemeTest.kt`:

```kotlin
package dev.seenu.prism.ui.charts.theme

import androidx.compose.ui.unit.dp
import dev.seenu.prism.ui.charts.contract.LegendOrientation
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class LegendOrientationThemeTest {
    @Test
    fun defaults() {
        val t = DefaultPrismChartTheme()
        t.legendOrientation shouldBe LegendOrientation.Horizontal
        t.legendMaxExtentDp shouldBe 160.dp
    }

    @Test
    fun overrides() {
        val t = DefaultPrismChartTheme(legendOrientation = LegendOrientation.Vertical, legendMaxExtentDp = 200.dp)
        t.legendOrientation shouldBe LegendOrientation.Vertical
        t.legendMaxExtentDp shouldBe 200.dp
    }
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew :ui-charts:testDebugUnitTest --tests "*LegendOrientationThemeTest"`
Expected: FAIL — `LegendOrientation` / `legendOrientation` / `legendMaxExtentDp` unresolved.

- [ ] **Step 3: Create the enum**

Create `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/contract/LegendOrientation.kt`:

```kotlin
package dev.seenu.prism.ui.charts.contract

/**
 * Flow direction of legend items, independent of [ChartTheme.legendPosition].
 *
 * - [Horizontal]: items in a row that scrolls horizontally when they overflow.
 * - [Vertical]: items in a column that scrolls vertically when they overflow.
 */
enum class LegendOrientation { Horizontal, Vertical }
```

- [ ] **Step 4: Add theme properties**

In `contract/ChartTheme.kt` legend section, add:

```kotlin
    /** Flow direction of legend items, independent of [legendPosition]. Default: [LegendOrientation.Horizontal]. */
    val legendOrientation: LegendOrientation get() = LegendOrientation.Horizontal

    /**
     * Maximum extent of the legend region along the axis perpendicular to the plot
     * (height for Top/Bottom, width for Left/Right). The legend scrolls beyond this so it
     * never starves the plot. Default: `160.dp`.
     */
    val legendMaxExtentDp: Dp get() = 160.dp
```

- [ ] **Step 5: Add constructor params**

In `theme/DefaultPrismChartTheme.kt`, add after the legend params (near `legendWidth`):

```kotlin
    override val legendOrientation: LegendOrientation = LegendOrientation.Horizontal,
    override val legendMaxExtentDp: Dp = 160.dp,
```
Add `@param legendOrientation Flow direction of legend items.` + `@param legendMaxExtentDp Max legend region extent before it scrolls.` to the KDoc, and `import dev.seenu.prism.ui.charts.contract.LegendOrientation`.

- [ ] **Step 6: Run to verify it passes**

Run: `./gradlew :ui-charts:testDebugUnitTest --tests "*LegendOrientationThemeTest"`
Expected: PASS (2 tests).

- [ ] **Step 7: Commit**

```bash
git add ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/contract/LegendOrientation.kt \
        ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/contract/ChartTheme.kt \
        ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/theme/DefaultPrismChartTheme.kt \
        ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/theme/LegendOrientationThemeTest.kt
git commit -m "feat(ui-charts): add LegendOrientation + legendMaxExtentDp theme options"
```

---

### Task 2: `legendEntriesFor` helper + make `LegendEntry` public

**Files:**
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/LegendRenderer.kt` (change `LegendEntry` visibility `internal` → public)
- Create: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/legend/LegendEntries.kt`
- Test: `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/legend/LegendEntriesTest.kt`

**Interfaces:**
- Consumes: `LegendEntry` (now public), `resolveRenderSeries`.
- Produces: `internal fun legendEntriesFor(data: ChartData, theme: ChartTheme, hiddenSeries: Set<String>): List<LegendEntry>`.

- [ ] **Step 1: Write the failing test**

Create `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/legend/LegendEntriesTest.kt`:

```kotlin
package dev.seenu.prism.ui.charts.legend

import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.core.model.DataSeries
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class LegendEntriesTest {
    private val theme = DefaultPrismChartTheme()

    @Test
    fun multiSeries_oneEntryPerSeries_hiddenFlagged() {
        val data = ChartData(
            label = "X",
            series = listOf(
                DataSeries("A", listOf(DataPoint("Jan", 1.0))),
                DataSeries("B", listOf(DataPoint("Jan", 2.0)))
            )
        )
        val entries = legendEntriesFor(data, theme, hiddenSeries = setOf("B"))
        entries.map { it.label } shouldBe listOf("A", "B")
        entries.map { it.enabled } shouldBe listOf(true, false)
        entries[0].color shouldBe theme.colors[0]
        entries[1].color shouldBe theme.colors[1]
    }

    @Test
    fun singleSeries_perCategory_forBarLikeData() {
        // Single-series (no data.series): entry per data point (category), colors cycle by index.
        val data = ChartData(
            label = "Sales",
            dataPoints = listOf(DataPoint("Elec", 10.0), DataPoint("Food", 20.0))
        )
        val entries = legendEntriesFor(data, theme, hiddenSeries = setOf("Food"))
        entries.map { it.label } shouldBe listOf("Elec", "Food")
        entries.map { it.enabled } shouldBe listOf(true, false)
        entries.map { it.color } shouldBe listOf(theme.colors[0], theme.colors[1])
    }

    @Test
    fun empty_returnsEmpty() {
        legendEntriesFor(ChartData(label = "E"), theme, emptySet()) shouldBe emptyList()
    }
}
```

> Note: this helper treats single-series uniformly as per-data-point entries (works for bar per-category and pie per-slice). The line chart's single-series "one entry = `data.label`" case is handled at the line wiring site in Phase 2 (line passes a single-entry list itself when `data.series` is empty); `legendEntriesFor` is the multi-series + per-category/slice source. The line chart will call `legendEntriesFor` only for multi-series and fall back to `listOf(LegendEntry(data.label, colors[0]))` for single-series. Document this in the helper KDoc.

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew :ui-charts:testDebugUnitTest --tests "*LegendEntriesTest"`
Expected: FAIL — `legendEntriesFor` unresolved.

- [ ] **Step 3: Make `LegendEntry` public**

In `common/LegendRenderer.kt`, change:
```kotlin
internal data class LegendEntry(val label: String, val color: Color, val enabled: Boolean = true)
```
to:
```kotlin
/**
 * A legend item: a series/category/slice [label], its [color], and whether it is [enabled]
 * (disabled entries render dimmed). Consumed by `PrismChartLegend` and `legendEntriesFor`.
 */
data class LegendEntry(val label: String, val color: Color, val enabled: Boolean = true)
```
(Visibility only — keeps `drawLegend`/`computeLegendItemRects` compiling.)

- [ ] **Step 4: Implement `legendEntriesFor`**

Create `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/legend/LegendEntries.kt`:

```kotlin
package dev.seenu.prism.ui.charts.legend

import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.ui.charts.common.LegendEntry
import dev.seenu.prism.ui.charts.common.resolveRenderSeries
import dev.seenu.prism.ui.charts.contract.ChartTheme

/**
 * Derives legend entries from [data] for the multi-series and per-category/per-slice cases.
 *
 * - Multi-series ([ChartData.series] non-empty): one entry per series, colored by palette index,
 *   `enabled = name !in hiddenSeries`.
 * - Single-series ([ChartData.dataPoints] only): one entry per data point (category for bars,
 *   slice for pie), colored by index, `enabled = label !in hiddenSeries`.
 *
 * The line chart's single-series "one entry = dataset label" case is NOT produced here; the line
 * chart supplies that single entry itself. Returns empty when there is no data.
 */
internal fun legendEntriesFor(
    data: ChartData,
    theme: ChartTheme,
    hiddenSeries: Set<String>,
): List<LegendEntry> {
    val colors = theme.colors
    return if (data.series.isNotEmpty()) {
        data.series.mapIndexed { i, s ->
            LegendEntry(s.name, colors[i % colors.size], enabled = s.name !in hiddenSeries)
        }
    } else {
        data.dataPoints.mapIndexed { i, p ->
            LegendEntry(p.label, colors[i % colors.size], enabled = p.label !in hiddenSeries)
        }
    }
}
```

- [ ] **Step 5: Run to verify it passes**

Run: `./gradlew :ui-charts:testDebugUnitTest --tests "*LegendEntriesTest"`
Expected: PASS (3 tests).

- [ ] **Step 6: Commit**

```bash
git add ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/LegendRenderer.kt \
        ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/legend/LegendEntries.kt \
        ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/legend/LegendEntriesTest.kt
git commit -m "feat(ui-charts): legendEntriesFor helper; make LegendEntry public"
```

---

### Task 3: `PrismChartLegend` composable

**Files:**
- Create: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/legend/PrismChartLegend.kt`
- Test: `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/legend/PrismChartLegendTest.kt` (Paparazzi)
- Test: `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/legend/PrismChartLegendClickTest.kt` (Robolectric)

**Interfaces:**
- Consumes: `LegendEntry` (public), `LegendOrientation`, `ChartTheme` props.
- Produces: `@Composable fun PrismChartLegend(entries: List<LegendEntry>, orientation: LegendOrientation, theme: ChartTheme = DefaultPrismChartTheme(), onItemClick: ((String) -> Unit)? = null, modifier: Modifier = Modifier)`.

- [ ] **Step 1: Write the failing Paparazzi test**

Create `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/legend/PrismChartLegendTest.kt`:

```kotlin
package dev.seenu.prism.ui.charts.legend

import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import dev.seenu.prism.ui.charts.common.LegendEntry
import dev.seenu.prism.ui.charts.contract.LegendOrientation
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme
import org.junit.Rule
import org.junit.Test

class PrismChartLegendTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.NEXUS_5.copy(
            density = Density.MEDIUM, xdpi = 160, ydpi = 160, screenWidth = 400, screenHeight = 200
        )
    )

    private val entries = listOf(
        LegendEntry("North", Color(0xFF6200EE)),
        LegendEntry("South", Color(0xFF03DAC5), enabled = false),
        LegendEntry("East", Color(0xFFFF6D00))
    )

    @Test
    fun horizontal() {
        paparazzi.snapshot {
            PrismChartLegend(entries, LegendOrientation.Horizontal,
                theme = DefaultPrismChartTheme(), modifier = Modifier.padding(8.dp))
        }
    }

    @Test
    fun vertical() {
        paparazzi.snapshot {
            PrismChartLegend(entries, LegendOrientation.Vertical,
                theme = DefaultPrismChartTheme(), modifier = Modifier.padding(8.dp))
        }
    }
}
```

- [ ] **Step 2: Write the failing Robolectric click test**

Create `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/legend/PrismChartLegendClickTest.kt`:

```kotlin
package dev.seenu.prism.ui.charts.legend

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.seenu.prism.ui.charts.common.LegendEntry
import dev.seenu.prism.ui.charts.contract.LegendOrientation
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
class PrismChartLegendClickTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun clickingItem_firesOnItemClickWithLabel() {
        var clicked: String? = null
        rule.setContent {
            PrismChartLegend(
                entries = listOf(LegendEntry("North", Color.Red), LegendEntry("South", Color.Green)),
                orientation = LegendOrientation.Horizontal,
                theme = DefaultPrismChartTheme(),
                onItemClick = { clicked = it }
            )
        }
        rule.onNodeWithText("South").performClick()
        rule.waitForIdle()
        clicked shouldBeEqual "South"
    }
}

private infix fun String?.shouldBeEqual(expected: String) {
    assert(this == expected) { "Expected $expected, got $this" }
}
```

- [ ] **Step 3: Run to verify they fail**

Run: `./gradlew :ui-charts:testDebugUnitTest --tests "*PrismChartLegendClickTest"` and `./gradlew :ui-charts:recordPaparazziDebug --tests "*PrismChartLegendTest"`
Expected: FAIL — `PrismChartLegend` unresolved.

- [ ] **Step 4: Implement `PrismChartLegend`**

Create `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/legend/PrismChartLegend.kt`:

```kotlin
package dev.seenu.prism.ui.charts.legend

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import dev.seenu.prism.ui.charts.common.LegendEntry
import dev.seenu.prism.ui.charts.contract.ChartTheme
import dev.seenu.prism.ui.charts.contract.LegendOrientation
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme

/**
 * A scrollable, orientable legend rendered outside the chart plot.
 *
 * Foundation-only (no Material3). [Horizontal][LegendOrientation.Horizontal] lays items in a
 * horizontally-scrolling [Row]; [Vertical][LegendOrientation.Vertical] in a vertically-scrolling
 * [Column]. Each item is a color swatch + label; disabled entries render at
 * [ChartTheme.legendDisabledAlpha]. When [onItemClick] is non-null, items are clickable and emit
 * their [LegendEntry.label].
 *
 * @param entries     Legend items to display (see `legendEntriesFor`).
 * @param orientation Item flow / scroll direction.
 * @param theme       Supplies swatch size, spacing, label style, and disabled alpha.
 * @param onItemClick Optional click callback receiving the tapped entry's label.
 * @param modifier    Layout modifier (callers cap the extent, e.g. `heightIn`/`widthIn`).
 */
@Composable
fun PrismChartLegend(
    entries: List<LegendEntry>,
    orientation: LegendOrientation,
    theme: ChartTheme = DefaultPrismChartTheme(),
    onItemClick: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    if (entries.isEmpty()) return

    val itemContent: @Composable (LegendEntry) -> Unit = { entry ->
        val clickMod = if (onItemClick != null) Modifier.clickable { onItemClick(entry.label) } else Modifier
        Row(
            modifier = clickMod.alpha(if (entry.enabled) 1f else theme.legendDisabledAlpha),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(theme.legendSwatchSize).background(entry.color, RoundedCornerShape(2.dp)))
            Spacer(Modifier.width(theme.legendSwatchLabelGap))
            BasicText(text = entry.label, style = theme.legendLabelStyle)
        }
    }

    when (orientation) {
        LegendOrientation.Horizontal -> Row(
            modifier = modifier.horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            entries.forEachIndexed { i, e ->
                if (i > 0) Spacer(Modifier.width(theme.legendItemSpacing))
                itemContent(e)
            }
        }
        LegendOrientation.Vertical -> Column(
            modifier = modifier.verticalScroll(rememberScrollState()),
        ) {
            entries.forEachIndexed { i, e ->
                if (i > 0) Spacer(Modifier.height(theme.legendItemSpacing))
                itemContent(e)
            }
        }
    }
}
```

> No Material3: `Row`/`Column`/`Box`/`Spacer` from `foundation.layout`, `background`/`clickable`/`*Scroll` from `foundation`, `BasicText` from `foundation.text`, `alpha` from `ui.draw`. `RoundedCornerShape` from `foundation.shape`.

- [ ] **Step 5: Record goldens, verify, eyeball; run click test**

Run: `./gradlew :ui-charts:recordPaparazziDebug --tests "*PrismChartLegendTest"`
Run: `./gradlew :ui-charts:verifyPaparazziDebug --tests "*PrismChartLegendTest"`
Open the 2 PNGs: `horizontal` shows North / South(dimmed) / East in a row with swatches; `vertical` shows them stacked. Confirm the disabled "South" is visibly dimmed.
Run: `./gradlew :ui-charts:testDebugUnitTest --tests "*PrismChartLegendClickTest"` → PASS (clicking "South" fires the label).

- [ ] **Step 6: Full suite — no regression**

Run: `./gradlew :ui-charts:testDebugUnitTest :ui-charts:verifyPaparazziDebug`
Expected: BUILD SUCCESSFUL; existing tests/goldens unchanged (this phase is purely additive).

- [ ] **Step 7: Commit**

```bash
git add ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/legend/PrismChartLegend.kt \
        ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/legend/PrismChartLegendTest.kt \
        ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/legend/PrismChartLegendClickTest.kt
git add -f ui-charts/src/test/snapshots
git commit -m "feat(ui-charts): PrismChartLegend scrollable orientable legend composable"
```

---

## Self-Review

**Spec coverage (Phase 1):**
- `LegendOrientation` + `legendOrientation` (default Horizontal) + `legendMaxExtentDp` → Task 1. ✅
- `legendEntriesFor` (multi/single per-category/slice + hidden) → Task 2. ✅
- `PrismChartLegend` foundation-only, scrollable (H/V), clickable, dimmed-when-disabled → Task 3. ✅
- `LegendEntry` made public (needed for the public component) → Task 2. ✅
- Additive only — canvas legend (`drawLegend`/`computeLegendItemRects`), `legendWidth`, and bounds reserve untouched (removed in Phases 2-5). ✅
- Line single-series "dataset label" entry handled at the line site (Phase 2), documented in the helper KDoc. ✅

**Placeholder scan:** none — complete code in every step.

**Type consistency:** `LegendOrientation { Horizontal, Vertical }` + `theme.legendOrientation`/`legendMaxExtentDp` (Task 1) consumed by `PrismChartLegend` (Task 3). `legendEntriesFor(data, theme, hiddenSeries): List<LegendEntry>` (Task 2). `PrismChartLegend(entries, orientation, theme, onItemClick, modifier)` (Task 3). `LegendEntry(label, color, enabled=true)` public. All consistent.
