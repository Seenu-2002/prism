# Charts Interaction Enhancements Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add a long-press-drag scrub tooltip overlay to the line and bar charts, give the bar chart a nearest-bar tap fallback, and showcase the existing bezier + area-gradient features in `:sample-charts`.

**Architecture:** Scrub is ephemeral interaction state (`var scrubbed by remember { mutableStateOf<ScrubTarget?>(null) }`, the same category as the existing `zoomFactor`). A `detectDragGesturesAfterLongPress` gesture resolves the nearest element by x and renders a foundation-only `ChartScrubOverlay` composable as a sibling of the `Canvas` (so it shares the canvas coordinate space, including under `horizontalScroll`). Nearest-by-x resolution is a pure helper shared by the scrub gesture and the bar tap fallback. Tap-selection and `onDataPointClick` are untouched.

**Tech Stack:** Kotlin 2.1.0, Jetpack Compose (foundation only — NO Material3 in `:ui-charts`), JVM 17, Paparazzi screenshot tests, Robolectric + Compose UI test for interaction.

## Global Constraints

- **No `gradlew` wrapper is committed.** Run all `./gradlew` commands from Android Studio's Gradle panel, or generate the wrapper once with a system Gradle 9.3.1 (`gradle wrapper`). All commands below assume `./gradlew` exists.
- **`:ui-charts` must not import Material3** (`androidx.compose.material3.*`). Foundation, ui, ui-graphics, ui-text only.
- **All visual values come from `ChartTheme`** — no hardcoded colors/dimensions in chart code.
- **Statelessness boundary:** ephemeral interaction state (scrub point, zoom, hit-test caches) is allowed and local; business/selection state stays hoisted via `selectedDataPoint` + `onDataPointClick`.
- **KDoc on every public API** (module rule). New public theme properties need KDoc.
- Unit/Robolectric tests run via `./gradlew :ui-charts:testDebugUnitTest`. Screenshot tests via `./gradlew :ui-charts:verifyPaparazziDebug` (and `:recordPaparazziDebug` to capture goldens).
- Package root: `dev.seenu.prism.ui.charts`.

---

### Task 1: Add scrub/tolerance properties to ChartTheme + DefaultPrismChartTheme

**Files:**
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/contract/ChartTheme.kt`
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/theme/DefaultPrismChartTheme.kt`
- Test: `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/theme/DefaultPrismChartThemeTest.kt`

**Interfaces:**
- Produces: four new `ChartTheme` members — `tapHitToleranceDp: Dp` (default `20.dp`), `scrubEnabled: Boolean` (default `true`), `showScrubCrosshair: Boolean` (default `true`), `crosshairColor: Color` (default `Color(0x99000000)`).

- [ ] **Step 1: Write the failing test**

Create `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/theme/DefaultPrismChartThemeTest.kt`:

```kotlin
package dev.seenu.prism.ui.charts.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class DefaultPrismChartThemeTest {

    @Test
    fun defaults_forNewInteractionProperties() {
        val theme = DefaultPrismChartTheme()
        theme.tapHitToleranceDp shouldBe 20.dp
        theme.scrubEnabled shouldBe true
        theme.showScrubCrosshair shouldBe true
        theme.crosshairColor shouldBe Color(0x99000000)
    }

    @Test
    fun overrides_areApplied() {
        val theme = DefaultPrismChartTheme(
            tapHitToleranceDp = 32.dp,
            scrubEnabled = false,
            showScrubCrosshair = false,
            crosshairColor = Color.Red
        )
        theme.tapHitToleranceDp shouldBe 32.dp
        theme.scrubEnabled shouldBe false
        theme.showScrubCrosshair shouldBe false
        theme.crosshairColor shouldBe Color.Red
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :ui-charts:testDebugUnitTest --tests "*DefaultPrismChartThemeTest"`
Expected: FAIL — compile error, `tapHitToleranceDp` / `scrubEnabled` / `showScrubCrosshair` / `crosshairColor` unresolved.

- [ ] **Step 3: Add the interface members**

In `contract/ChartTheme.kt`, add a new section just before the `// ── Tooltip ──` block (after `tooltipCornerRadius` is fine too — placement is cosmetic):

```kotlin
    // ── Interaction ───────────────────────────────────────────────────────────

    /**
     * Maximum tap/scrub distance (by x) that still registers a hit on a data
     * element. Used by line-chart point hit-testing and the bar-chart
     * nearest-bar tap fallback. Default: `20.dp`.
     */
    val tapHitToleranceDp: Dp get() = 20.dp

    /**
     * Enables the long-press-then-drag "scrub" tooltip on line and bar charts.
     * When `true`, holding then dragging shows a floating tooltip that snaps to
     * the nearest element under the finger. Default: `true`.
     */
    val scrubEnabled: Boolean get() = true

    /**
     * Whether to draw a vertical crosshair line at the scrubbed x position while
     * scrubbing. Default: `true`.
     */
    val showScrubCrosshair: Boolean get() = true

    /** Color of the scrub crosshair line. Default: `Color(0x99000000)` (≈60% black). */
    val crosshairColor: Color get() = Color(0x99000000)
```

- [ ] **Step 4: Add the constructor parameters**

In `theme/DefaultPrismChartTheme.kt`, add four params to the `data class` constructor immediately after `tooltipCornerRadius` (line 118), turning its trailing `) : ChartTheme {` into:

```kotlin
    override val tooltipCornerRadius: Dp = 6.dp,
    override val tapHitToleranceDp: Dp = 20.dp,
    override val scrubEnabled: Boolean = true,
    override val showScrubCrosshair: Boolean = true,
    override val crosshairColor: Color = Color(0x99000000)
) : ChartTheme {
```

Add matching `@param` KDoc lines after the `@param tooltipCornerRadius` line:

```kotlin
 * @param tapHitToleranceDp      Max tap/scrub hit distance (by x) on data elements.
 * @param scrubEnabled           Enables long-press-drag scrub tooltip on line/bar.
 * @param showScrubCrosshair     Draw a vertical crosshair at the scrub x.
 * @param crosshairColor         Color of the scrub crosshair line.
```

- [ ] **Step 5: Run test to verify it passes**

Run: `./gradlew :ui-charts:testDebugUnitTest --tests "*DefaultPrismChartThemeTest"`
Expected: PASS (2 tests).

- [ ] **Step 6: Commit**

```bash
git add ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/contract/ChartTheme.kt \
        ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/theme/DefaultPrismChartTheme.kt \
        ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/theme/DefaultPrismChartThemeTest.kt
git commit -m "feat(ui-charts): add scrub + tap-tolerance theme properties"
```

---

### Task 2: Pure nearest-by-x helper

**Files:**
- Create: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/NearestElement.kt`
- Test: `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/common/NearestElementTest.kt`

**Interfaces:**
- Produces: `internal fun <T> findNearestByX(elements: List<Pair<Float, T>>, targetX: Float, tolerancePx: Float? = null): T?` — returns the payload whose x is closest to `targetX`; when `tolerancePx != null`, returns `null` if the closest is farther than `tolerancePx`; returns `null` for an empty list.

- [ ] **Step 1: Write the failing test**

Create `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/common/NearestElementTest.kt`:

```kotlin
package dev.seenu.prism.ui.charts.common

import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class NearestElementTest {

    private val els = listOf(0f to "a", 100f to "b", 200f to "c")

    @Test
    fun returnsNearest_noTolerance() {
        findNearestByX(els, targetX = 120f) shouldBe "b"
        findNearestByX(els, targetX = 199f) shouldBe "c"
        findNearestByX(els, targetX = -50f) shouldBe "a"
    }

    @Test
    fun respectsTolerance() {
        findNearestByX(els, targetX = 130f, tolerancePx = 40f) shouldBe "b" // 30 away
        findNearestByX(els, targetX = 150f, tolerancePx = 40f).shouldBeNull() // 50 away from both
    }

    @Test
    fun emptyList_returnsNull() {
        findNearestByX(emptyList<Pair<Float, String>>(), targetX = 10f).shouldBeNull()
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :ui-charts:testDebugUnitTest --tests "*NearestElementTest"`
Expected: FAIL — `findNearestByX` unresolved.

- [ ] **Step 3: Write the implementation**

Create `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/NearestElement.kt`:

```kotlin
package dev.seenu.prism.ui.charts.common

import kotlin.math.abs

/**
 * Returns the payload of the element whose x-coordinate is closest to [targetX].
 *
 * Shared by line-chart point hit-testing, the bar-chart nearest-bar tap fallback,
 * and the scrub gesture. Only the x-axis distance is considered.
 *
 * @param elements    List of `(centerX, payload)` pairs.
 * @param targetX     The x-coordinate to match against (e.g., a tap/drag position).
 * @param tolerancePx When non-null, the nearest element is returned only if its x is
 *                    within this many pixels of [targetX]; otherwise `null`. When
 *                    `null`, the nearest element is always returned (if any exist).
 * @return The nearest payload, or `null` if [elements] is empty or nothing is in range.
 */
internal fun <T> findNearestByX(
    elements: List<Pair<Float, T>>,
    targetX: Float,
    tolerancePx: Float? = null
): T? {
    val nearest = elements.minByOrNull { (x, _) -> abs(x - targetX) } ?: return null
    if (tolerancePx != null && abs(nearest.first - targetX) > tolerancePx) return null
    return nearest.second
}
```

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew :ui-charts:testDebugUnitTest --tests "*NearestElementTest"`
Expected: PASS (3 tests).

- [ ] **Step 5: Commit**

```bash
git add ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/NearestElement.kt \
        ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/common/NearestElementTest.kt
git commit -m "feat(ui-charts): add pure findNearestByX helper"
```

---

### Task 3: Bar chart nearest-bar tap fallback

**Files:**
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/PrismBarChart.kt:91-99`
- Test: `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/bar/PrismBarChartTapTest.kt`

**Interfaces:**
- Consumes: `findNearestByX` (Task 2), `theme.tapHitToleranceDp` (Task 1).

- [ ] **Step 1: Write the failing test**

Create `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/bar/PrismBarChartTapTest.kt`. This uses Robolectric so the Compose UI test runs without an emulator:

```kotlin
package dev.seenu.prism.ui.charts.bar

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.DataPoint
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
class PrismBarChartTapTest {

    @get:Rule
    val rule = createComposeRule()

    private val data = ChartData(
        label = "Sales",
        dataPoints = listOf(
            DataPoint("A", 10.0),
            DataPoint("B", 20.0),
            DataPoint("C", 15.0)
        )
    )

    @Test
    fun tap_aboveAndBesideABar_stillSelectsNearestBar() {
        var clicked: DataPoint? = null
        rule.setContent {
            PrismBarChart(
                data = data,
                modifier = Modifier.size(300.dp, 200.dp),
                // Proportional (non-scroll) layout so bar centers are deterministic.
                theme = DefaultPrismChartTheme(minBarWidth = 0.dp),
                onDataPointClick = { clicked = it }
            )
        }
        // Tap near the top-center of the chart, above bar "B" but in empty space.
        rule.onRoot().performTouchInput { click(Offset(150f, 20f)) }
        rule.waitForIdle()
        assert(clicked != null) { "Expected nearest-bar fallback to fire, got null" }
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :ui-charts:testDebugUnitTest --tests "*PrismBarChartTapTest"`
Expected: FAIL — with the current exact `rect.contains` hit-test, a tap in empty space returns no bar and `clicked` stays null. (If the module lacks Robolectric/compose-ui-test deps, add them first — see note at end of this task.)

- [ ] **Step 3: Implement the fallback**

In `bar/PrismBarChart.kt`, replace the `pointerInputModifier` block (lines 91-99) with:

```kotlin
    val density = LocalDensity.current
    val tapTolerancePx = with(density) { theme.tapHitToleranceDp.toPx() }

    val pointerInputModifier: Modifier = if (onDataPointClick != null) {
        Modifier.pointerInput(data.dataPoints) {
            detectTapGestures { tapOffset ->
                val exact = barRects.firstOrNull { (rect, _) -> rect.contains(tapOffset) }?.second
                val hit = exact ?: findNearestByX(
                    elements = barRects.map { (rect, point) -> rect.center.x to point },
                    targetX = tapOffset.x,
                    tolerancePx = tapTolerancePx
                )
                hit?.let(onDataPointClick)
            }
        }
    } else Modifier
```

Then delete the now-duplicate `val density = LocalDensity.current` further down (currently line 101) so density is declared once.

Add the import at the top of the file:

```kotlin
import dev.seenu.prism.ui.charts.common.findNearestByX
```

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew :ui-charts:testDebugUnitTest --tests "*PrismBarChartTapTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/PrismBarChart.kt \
        ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/bar/PrismBarChartTapTest.kt
git commit -m "feat(ui-charts): bar chart nearest-bar tap fallback"
```

> **Dependency note for Step 2/3:** if `:ui-charts/build.gradle.kts` has no `robolectric` / `compose-ui-test-junit4` test deps, add to `dependencies`:
> ```kotlin
> testImplementation(libs.robolectric)
> testImplementation(libs.compose.ui.test.junit4)
> testImplementation(platform(libs.compose.bom))
> ```
> and set `android { testOptions { unitTests { isIncludeAndroidResources = true } } }`. Commit this as part of this task.

---

### Task 4: Line chart uses themed tap tolerance

**Files:**
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/line/PrismLineChart.kt:96-109` (and KDoc at line 70-72)
- Delete: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/line/LineChartDefaults.kt`

**Interfaces:**
- Consumes: `theme.tapHitToleranceDp` (Task 1).

- [ ] **Step 1: Replace the hardcoded tolerance**

In `line/PrismLineChart.kt`, the `density` val is currently declared at line 111 (after `pointerInputModifier`). Move tolerance computation up. Replace the `pointerInputModifier` block (lines 96-109) with:

```kotlin
    val density = LocalDensity.current
    val tapTolerancePx = with(density) { theme.tapHitToleranceDp.toPx() }

    val pointerInputModifier: Modifier = if (onDataPointClick != null) {
        Modifier.pointerInput(data.dataPoints) {
            detectTapGestures { tapOffset ->
                val nearest = pointPositions.minByOrNull { (pos, _) ->
                    (pos - tapOffset).getDistance()
                }
                if (nearest != null &&
                    (nearest.first - tapOffset).getDistance() <= tapTolerancePx
                ) {
                    onDataPointClick(nearest.second)
                }
            }
        }
    } else Modifier
```

Then delete the now-duplicate `val density = LocalDensity.current` at the old line 111.

- [ ] **Step 2: Delete LineChartDefaults and fix the KDoc reference**

Delete the file:

```bash
git rm ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/line/LineChartDefaults.kt
```

In `line/PrismLineChart.kt` KDoc (lines 70-72), replace the reference to `[LineChartDefaults.POINT_HIT_TOLERANCE_PX]` with `[ChartTheme.tapHitToleranceDp]`:

```kotlin
 * @param onDataPointClick  Callback invoked when the user taps near a data point.
 *                          The nearest point within [ChartTheme.tapHitToleranceDp]
 *                          is passed. `null` disables tap detection.
```

- [ ] **Step 3: Verify it compiles**

Run: `./gradlew :ui-charts:compileDebugKotlin`
Expected: BUILD SUCCESSFUL, no unresolved references to `LineChartDefaults`.

- [ ] **Step 4: Commit**

```bash
git add ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/line/PrismLineChart.kt
git commit -m "refactor(ui-charts): line tap tolerance from theme, drop LineChartDefaults"
```

---

### Task 5: ScrubTarget + ChartScrubOverlay composable

**Files:**
- Create: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/ChartScrubOverlay.kt`
- Test: `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/common/ChartScrubOverlayTest.kt`

**Interfaces:**
- Produces:
  - `internal data class ScrubTarget(val anchor: Offset, val point: DataPoint)`
  - `@Composable internal fun ChartScrubOverlay(target: ScrubTarget?, theme: ChartTheme, canvasWidthPx: Float, modifier: Modifier = Modifier)`

- [ ] **Step 1: Write the failing screenshot test**

Create `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/common/ChartScrubOverlayTest.kt`:

```kotlin
package dev.seenu.prism.ui.charts.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.Paparazzi
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme
import org.junit.Rule
import org.junit.Test

class ChartScrubOverlayTest {

    @get:Rule
    val paparazzi = Paparazzi()

    @Composable
    private fun Harness(target: ScrubTarget) {
        Canvas(Modifier.fillMaxSize()) { drawRect(Color(0xFFEFEFEF)) }
        ChartScrubOverlay(
            target = target,
            theme = DefaultPrismChartTheme(),
            canvasWidthPx = with(paparazzi) { 400f }
        )
    }

    @Test
    fun overlay_rendersAboveAnchor() {
        paparazzi.snapshot {
            androidx.compose.foundation.layout.Box(Modifier.size(400.dp, 300.dp)) {
                Harness(ScrubTarget(Offset(200f, 150f), DataPoint("Mar", 1234.0)))
            }
        }
    }

    @Test
    fun overlay_clampsNearTopAndRightEdge() {
        paparazzi.snapshot {
            androidx.compose.foundation.layout.Box(Modifier.size(400.dp, 300.dp)) {
                Harness(ScrubTarget(Offset(395f, 5f), DataPoint("Dec", 99.0)))
            }
        }
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :ui-charts:verifyPaparazziDebug --tests "*ChartScrubOverlayTest"`
Expected: FAIL — `ScrubTarget` / `ChartScrubOverlay` unresolved.

- [ ] **Step 3: Implement the overlay**

Create `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/ChartScrubOverlay.kt`:

```kotlin
package dev.seenu.prism.ui.charts.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.seenu.prism.core.model.DataPoint
import dev.seenu.prism.ui.charts.contract.ChartTheme
import kotlin.math.roundToInt

/**
 * The element currently under the scrub finger.
 *
 * @property anchor Canvas-space position to anchor the tooltip to (top of the element).
 * @property point  The data point being scrubbed.
 */
internal data class ScrubTarget(val anchor: Offset, val point: DataPoint)

/**
 * A floating tooltip rendered as a Compose overlay above the chart Canvas.
 *
 * Unlike the canvas-drawn selection tooltip, this is a real composable layer: it is
 * never clipped to the data point and, when placed as a sibling of the Canvas inside
 * the scrollable content Box, it tracks the scrubbed element through horizontal scroll.
 *
 * Positioning uses [graphicsLayer], which exposes the measured tooltip `size` so the
 * box can be centered on [ScrubTarget.anchor], floated just above it, and clamped to
 * `[0, canvasWidthPx]` horizontally and to the top edge vertically — all without state.
 *
 * Renders nothing when [target] is `null`.
 *
 * @param target        The scrubbed element, or `null` to hide.
 * @param theme         Supplies tooltip colors and corner radius.
 * @param canvasWidthPx Width of the canvas in pixels, used to clamp the tooltip.
 * @param modifier      Optional modifier.
 */
@Composable
internal fun ChartScrubOverlay(
    target: ScrubTarget?,
    theme: ChartTheme,
    canvasWidthPx: Float,
    modifier: Modifier = Modifier
) {
    if (target == null) return
    val anchorX = target.anchor.x
    val anchorY = target.anchor.y

    Column(
        modifier = modifier
            .offset { IntOffset(anchorX.roundToInt(), anchorY.roundToInt()) }
            .graphicsLayer {
                val gapPx = 8.dp.toPx()
                val halfW = size.width / 2f
                val left = (anchorX - halfW)
                    .coerceIn(0f, (canvasWidthPx - size.width).coerceAtLeast(0f))
                val top = (anchorY - size.height - gapPx).coerceAtLeast(0f)
                translationX = left - anchorX
                translationY = top - anchorY
            }
            .background(theme.tooltipBackgroundColor, RoundedCornerShape(theme.tooltipCornerRadius))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        BasicText(
            text = target.point.label,
            style = TextStyle(fontSize = 10.sp, color = theme.tooltipTextColor)
        )
        BasicText(
            text = formatAxisValue(target.point.value),
            style = TextStyle(
                fontSize = 12.sp,
                color = theme.tooltipTextColor,
                fontWeight = FontWeight.SemiBold
            )
        )
    }
}
```

- [ ] **Step 4: Record the golden images, then verify**

Run: `./gradlew :ui-charts:recordPaparazziDebug --tests "*ChartScrubOverlayTest"`
Then: `./gradlew :ui-charts:verifyPaparazziDebug --tests "*ChartScrubOverlayTest"`
Expected: record writes 2 PNGs under `ui-charts/src/test/snapshots/`; verify PASSES. Visually confirm the recorded PNGs show the tooltip above the anchor and clamped inside the right/top edges.

- [ ] **Step 5: Commit**

```bash
git add ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/ChartScrubOverlay.kt \
        ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/common/ChartScrubOverlayTest.kt \
        ui-charts/src/test/snapshots
git commit -m "feat(ui-charts): ScrubTarget + ChartScrubOverlay overlay composable"
```

---

### Task 6: Crosshair support in line & bar renderers

**Files:**
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/line/LineChartRenderer.kt:60-68` (signature) and `:94-95` (draw site)
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/BarChartRenderer.kt:59-67` (signature) and `:101-102` (draw site)

**Interfaces:**
- Produces: both `draw(...)` functions gain a new optional param `scrubAnchorX: Float? = null` placed immediately before `skipYAxis`. When non-null and `theme.showScrubCrosshair`, a vertical line in `theme.crosshairColor` is drawn from `bounds.top` to `bounds.bottom` at that x.
- Consumes: `theme.showScrubCrosshair`, `theme.crosshairColor` (Task 1).

- [ ] **Step 1: Add the param + crosshair to LineChartRenderer**

In `line/LineChartRenderer.kt`, change the `draw` signature (line 67) from:

```kotlin
        pointPositions: MutableList<Pair<Offset, DataPoint>>,
        skipYAxis: Boolean = false
```
to:
```kotlin
        pointPositions: MutableList<Pair<Offset, DataPoint>>,
        scrubAnchorX: Float? = null,
        skipYAxis: Boolean = false
```

Add the crosshair draw immediately after the grid call (currently line 95, `drawHorizontalGrid(...)`):

```kotlin
        // 2b. Scrub crosshair (behind data elements)
        if (scrubAnchorX != null && theme.showScrubCrosshair) {
            drawLine(
                color = theme.crosshairColor,
                start = Offset(scrubAnchorX, bounds.top),
                end = Offset(scrubAnchorX, bounds.bottom),
                strokeWidth = theme.strokeWidth.toPx()
            )
        }
```

- [ ] **Step 2: Add the param + crosshair to BarChartRenderer**

In `bar/BarChartRenderer.kt`, change the `draw` signature (line 66) from:

```kotlin
        barRects: MutableList<Pair<Rect, DataPoint>>,
        skipYAxis: Boolean = false
```
to:
```kotlin
        barRects: MutableList<Pair<Rect, DataPoint>>,
        scrubAnchorX: Float? = null,
        skipYAxis: Boolean = false
```

Add the crosshair immediately after the grid call (currently line 102, `drawHorizontalGrid(...)`):

```kotlin
        // 2b. Scrub crosshair (behind bars)
        if (scrubAnchorX != null && theme.showScrubCrosshair) {
            drawLine(
                color = theme.crosshairColor,
                start = Offset(scrubAnchorX, bounds.top),
                end = Offset(scrubAnchorX, bounds.bottom),
                strokeWidth = theme.strokeWidth.toPx()
            )
        }
```

- [ ] **Step 3: Verify it compiles**

Run: `./gradlew :ui-charts:compileDebugKotlin`
Expected: BUILD SUCCESSFUL. Existing call sites still compile because `scrubAnchorX` has a default.

- [ ] **Step 4: Commit**

```bash
git add ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/line/LineChartRenderer.kt \
        ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/BarChartRenderer.kt
git commit -m "feat(ui-charts): optional scrub crosshair in line/bar renderers"
```

---

### Task 7: Wire scrub into PrismLineChart

**Files:**
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/line/PrismLineChart.kt`
- Test: `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/line/PrismLineChartScrubTest.kt`

**Interfaces:**
- Consumes: `ScrubTarget`, `ChartScrubOverlay` (Task 5), `findNearestByX` (Task 2), renderer `scrubAnchorX` (Task 6), `theme.scrubEnabled` (Task 1).

- [ ] **Step 1: Write the failing test**

Create `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/line/PrismLineChartScrubTest.kt`:

```kotlin
package dev.seenu.prism.ui.charts.line

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.DataPoint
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
class PrismLineChartScrubTest {

    @get:Rule
    val rule = createComposeRule()

    private val data = ChartData(
        label = "Sales",
        dataPoints = (1..6).map { DataPoint("M$it", (it * 10).toDouble()) }
    )

    @Test
    fun longPress_doesNotCrash_andLeavesSelectionUntouched() {
        var selected: DataPoint? = null
        rule.setContent {
            PrismLineChart(
                data = data,
                modifier = Modifier.size(300.dp, 200.dp),
                theme = DefaultPrismChartTheme(animationEnabled = false),
                selectedDataPoint = null,
                onDataPointClick = { selected = it }
            )
        }
        // Long-press (enters scrub) then release; scrub must not alter selection.
        rule.onRoot().performTouchInput { longClick(Offset(150f, 100f)) }
        rule.waitForIdle()
        assert(selected == null) { "Scrub must not fire onDataPointClick; got $selected" }
    }
}
```

> This is a regression guard (scrub gesture coexists with tap and never triggers selection). Full drag-tracking assertions are covered by the overlay screenshot test in Task 5.

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :ui-charts:testDebugUnitTest --tests "*PrismLineChartScrubTest"`
Expected: FAIL to compile until the scrub wiring (and imports) are added — or, if it compiles against the pre-scrub composable, it passes trivially; either way proceed to add wiring and keep it green.

- [ ] **Step 3: Add scrub state, gesture, and overlay**

Edit `line/PrismLineChart.kt`:

(a) Add imports:

```kotlin
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.unit.dp
import dev.seenu.prism.ui.charts.common.ChartScrubOverlay
import dev.seenu.prism.ui.charts.common.ScrubTarget
import dev.seenu.prism.ui.charts.common.findNearestByX
```
(`androidx.compose.foundation.layout.Box` is already imported.)

(b) After the `pointerInputModifier` definition and the `density`/`tapTolerancePx` vals (from Task 4), add the shared scrub state + resolver + gesture:

```kotlin
    var scrubbed by remember(data.dataPoints) { mutableStateOf<ScrubTarget?>(null) }

    fun resolveScrub(x: Float): ScrubTarget? = findNearestByX(
        elements = pointPositions.map { (offset, _) -> offset.x to offset },
        targetX = x
    )?.let { offset ->
        val point = pointPositions.first { it.first == offset }.second
        ScrubTarget(anchor = offset, point = point)
    }

    val scrubModifier: Modifier = if (theme.scrubEnabled) {
        Modifier.pointerInput(data.dataPoints) {
            detectDragGesturesAfterLongPress(
                onDragStart = { off -> scrubbed = resolveScrub(off.x) },
                onDrag = { change, _ -> change.consume(); scrubbed = resolveScrub(change.position.x) },
                onDragEnd = { scrubbed = null },
                onDragCancel = { scrubbed = null }
            )
        }
    } else Modifier
```

(c) In the **scrollable** branch, replace the innermost scrollable `Box { Canvas { draw(...) } }` (lines 182-203) with a version that wraps the canvas and overlay in a width-pinned Box and passes the crosshair anchor:

```kotlin
                Box(
                    Modifier
                        .fillMaxSize()
                        .then(if (scrollEnabled) Modifier.horizontalScroll(scrollState) else Modifier)
                ) {
                    Box(
                        Modifier
                            .width(canvasWidth)
                            .fillMaxHeight()
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(pointerInputModifier)
                                .then(scrubModifier)
                        ) {
                            draw(
                                data = data,
                                theme = theme,
                                textMeasurer = textMeasurer,
                                animationProgress = animationProgress,
                                selectedDataPoint = selectedDataPoint,
                                pointPositions = pointPositions,
                                scrubAnchorX = scrubbed?.anchor?.x,
                                skipYAxis = true
                            )
                        }
                        ChartScrubOverlay(
                            target = scrubbed,
                            theme = theme,
                            canvasWidthPx = with(density) { canvasWidth.toPx() }
                        )
                    }
                }
```

(d) In the **non-scrollable** `else` branch (lines 206-221), wrap the Canvas in a `BoxWithConstraints` so the overlay has the canvas width, and add the scrub gesture + overlay:

```kotlin
    } else {
        BoxWithConstraints(modifier = modifier.fillMaxSize()) {
            val canvasWidthPx = constraints.maxWidth.toFloat()
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .then(pointerInputModifier)
                    .then(scrubModifier)
            ) {
                draw(
                    data = data,
                    theme = theme,
                    textMeasurer = textMeasurer,
                    animationProgress = animationProgress,
                    selectedDataPoint = selectedDataPoint,
                    pointPositions = pointPositions,
                    scrubAnchorX = scrubbed?.anchor?.x
                )
            }
            ChartScrubOverlay(
                target = scrubbed,
                theme = theme,
                canvasWidthPx = canvasWidthPx
            )
        }
    }
```

(`BoxWithConstraints` is already imported.)

- [ ] **Step 4: Run test + compile to verify green**

Run: `./gradlew :ui-charts:testDebugUnitTest --tests "*PrismLineChartScrubTest"`
Expected: PASS, and no compile errors.

- [ ] **Step 5: Commit**

```bash
git add ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/line/PrismLineChart.kt \
        ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/line/PrismLineChartScrubTest.kt
git commit -m "feat(ui-charts): long-press-drag scrub tooltip on line chart"
```

---

### Task 8: Wire scrub into PrismBarChart

**Files:**
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/PrismBarChart.kt`
- Test: `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/bar/PrismBarChartScrubTest.kt`

**Interfaces:**
- Consumes: `ScrubTarget`, `ChartScrubOverlay` (Task 5), `findNearestByX` (Task 2), renderer `scrubAnchorX` (Task 6), `theme.scrubEnabled` (Task 1).

- [ ] **Step 1: Write the failing test**

Create `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/bar/PrismBarChartScrubTest.kt`:

```kotlin
package dev.seenu.prism.ui.charts.bar

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import dev.seenu.prism.core.model.ChartData
import dev.seenu.prism.core.model.DataPoint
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
class PrismBarChartScrubTest {

    @get:Rule
    val rule = createComposeRule()

    private val data = ChartData(
        label = "Sales",
        dataPoints = listOf(DataPoint("A", 10.0), DataPoint("B", 20.0), DataPoint("C", 15.0))
    )

    @Test
    fun longPress_doesNotFireSelection() {
        var clicked: DataPoint? = null
        rule.setContent {
            PrismBarChart(
                data = data,
                modifier = Modifier.size(300.dp, 200.dp),
                theme = DefaultPrismChartTheme(animationEnabled = false, minBarWidth = 0.dp),
                onDataPointClick = { clicked = it }
            )
        }
        rule.onRoot().performTouchInput { longClick(Offset(150f, 100f)) }
        rule.waitForIdle()
        assert(clicked == null) { "Scrub long-press must not fire onDataPointClick; got $clicked" }
    }
}
```

- [ ] **Step 2: Run test to verify it fails / compiles**

Run: `./gradlew :ui-charts:testDebugUnitTest --tests "*PrismBarChartScrubTest"`
Expected: FAIL to compile until scrub wiring/imports added (proceed to implement and keep green).

- [ ] **Step 3: Add scrub state, gesture, and overlay**

Edit `bar/PrismBarChart.kt`:

(a) Add imports:

```kotlin
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.geometry.Offset
import dev.seenu.prism.ui.charts.common.ChartScrubOverlay
import dev.seenu.prism.ui.charts.common.ScrubTarget
```
(`findNearestByX` was imported in Task 3; `Box`, `BoxWithConstraints`, `width`, `fillMaxHeight`, `dp` already imported.)

(b) After the `pointerInputModifier` / `tapTolerancePx` block (from Task 3), add:

```kotlin
    var scrubbed by remember(data.dataPoints) { mutableStateOf<ScrubTarget?>(null) }

    fun resolveScrub(x: Float): ScrubTarget? = findNearestByX(
        elements = barRects.map { (rect, _) -> rect.center.x to rect },
        targetX = x
    )?.let { rect ->
        val point = barRects.first { it.first == rect }.second
        ScrubTarget(anchor = Offset(rect.center.x, rect.top), point = point)
    }

    val scrubModifier: Modifier = if (theme.scrubEnabled) {
        Modifier.pointerInput(data.dataPoints) {
            detectDragGesturesAfterLongPress(
                onDragStart = { off -> scrubbed = resolveScrub(off.x) },
                onDrag = { change, _ -> change.consume(); scrubbed = resolveScrub(change.position.x) },
                onDragEnd = { scrubbed = null },
                onDragCancel = { scrubbed = null }
            )
        }
    } else Modifier
```

(c) In the **scrollable** branch, replace the innermost `Box { Canvas { draw(...) } }` (lines 182-204) with a width-pinned Box holding the Canvas + overlay, passing the crosshair anchor:

```kotlin
                Box(
                    Modifier
                        .fillMaxSize()
                        .then(if (scrollEnabled) Modifier.horizontalScroll(scrollState) else Modifier)
                ) {
                    Box(
                        Modifier
                            .width(canvasWidth)
                            .fillMaxHeight()
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(pointerInputModifier)
                                .then(scrubModifier)
                        ) {
                            draw(
                                data = data,
                                theme = drawTheme,
                                textMeasurer = textMeasurer,
                                animationProgress = animationProgress,
                                selectedDataPoint = selectedDataPoint,
                                barRects = barRects,
                                scrubAnchorX = scrubbed?.anchor?.x,
                                skipYAxis = true
                            )
                        }
                        ChartScrubOverlay(
                            target = scrubbed,
                            theme = theme,
                            canvasWidthPx = with(density) { canvasWidth.toPx() }
                        )
                    }
                }
```

(d) Replace the **non-scrollable** `else` branch (lines 206-221) with a `BoxWithConstraints`-wrapped version:

```kotlin
    } else {
        BoxWithConstraints(modifier = modifier.fillMaxSize()) {
            val canvasWidthPx = constraints.maxWidth.toFloat()
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .then(pointerInputModifier)
                    .then(scrubModifier)
            ) {
                draw(
                    data = data,
                    theme = theme,
                    textMeasurer = textMeasurer,
                    animationProgress = animationProgress,
                    selectedDataPoint = selectedDataPoint,
                    barRects = barRects,
                    scrubAnchorX = scrubbed?.anchor?.x
                )
            }
            ChartScrubOverlay(
                target = scrubbed,
                theme = theme,
                canvasWidthPx = canvasWidthPx
            )
        }
    }
```

- [ ] **Step 4: Run test + compile to verify green**

Run: `./gradlew :ui-charts:testDebugUnitTest --tests "*PrismBarChartScrubTest"`
Expected: PASS, no compile errors.

- [ ] **Step 5: Commit**

```bash
git add ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/PrismBarChart.kt \
        ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/bar/PrismBarChartScrubTest.kt
git commit -m "feat(ui-charts): long-press-drag scrub tooltip on bar chart"
```

---

### Task 9: Sample previews for bezier, area gradient, and scrub

**Files:**
- Modify: `sample-charts/src/main/kotlin/dev/seenu/prism/sample/charts/ChartsSampleScreen.kt`

**Interfaces:**
- Consumes: existing `theme.smoothCurve`, `theme.showAreaFill`; the scrub feature from Tasks 7-8 (no API change — just demonstrated).

- [ ] **Step 1: Add the preview sections**

In `ChartsSampleScreen.kt`, add these four `ChartSection` blocks inside the `Column` (e.g., right after the existing "Pie Chart — Standard" section at line 123):

```kotlin
        // Line Chart — Smooth (Bezier)
        ChartSection(title = "Line Chart — Smooth (Bezier)") {
            PrismLineChart(
                data = standardData,
                theme = DefaultPrismChartTheme(smoothCurve = true),
                onDataPointClick = { selectedPoint = it }
            )
        }

        // Line Chart — Area Gradient
        ChartSection(title = "Line Chart — Area Gradient") {
            PrismLineChart(
                data = standardData,
                theme = DefaultPrismChartTheme(smoothCurve = true, showAreaFill = true),
                onDataPointClick = { selectedPoint = it }
            )
        }

        // Line Chart — Scrub tooltip (long-press, then drag)
        ChartSection(title = "Line Chart — Scrub (long-press + drag)") {
            PrismLineChart(
                data = standardData,
                theme = defaultTheme,
                onDataPointClick = { selectedPoint = it }
            )
        }

        // Bar Chart — Scrub tooltip (long-press, then drag)
        ChartSection(title = "Bar Chart — Scrub (long-press + drag)") {
            PrismBarChart(
                data = standardData,
                theme = defaultTheme,
                onDataPointClick = { selectedPoint = it }
            )
        }
```

- [ ] **Step 2: Verify it compiles**

Run: `./gradlew :sample-charts:compileDebugKotlin`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 3: Commit**

```bash
git add sample-charts/src/main/kotlin/dev/seenu/prism/sample/charts/ChartsSampleScreen.kt
git commit -m "docs(sample-charts): preview bezier, area gradient, and scrub tooltip"
```

---

### Task 10: Update module documentation

**Files:**
- Modify: `ui-charts/CLAUDE.md`

- [ ] **Step 1: Correct the statelessness boundary**

In `ui-charts/CLAUDE.md`, under **Statelessness Rules**, replace the absolute "no `remember { mutableStateOf }`" framing with the real boundary. Add this paragraph at the top of that section:

```markdown
> **Boundary (matches the live code):** *Ephemeral interaction state* — zoom factor,
> hit-test position caches, the transient scrub target — is allowed and lives local to
> the composable via `remember { mutableStateOf(...) }`. *Business/selection state* —
> the selected data point — stays hoisted to the parent via `selectedDataPoint` +
> `onDataPointClick`. The "no state" examples below refer to business/selection state.
```

- [ ] **Step 2: Document scrub + tap tolerance**

Add a new subsection under **Module Conventions** (after "Interaction via Tap Detection"):

```markdown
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
```

- [ ] **Step 3: Commit**

```bash
git add ui-charts/CLAUDE.md
git commit -m "docs(ui-charts): document scrub tooltip + statelessness boundary"
```

---

## Self-Review

**Spec coverage:**
- Feature 1 (bar nearest tap + themed tolerance) → Tasks 1, 2, 3, 4. ✅
- Feature 2 (scrub overlay tooltip, long-press-drag, hides on release, line+bar) → Tasks 1, 5, 6, 7, 8. ✅
- Feature 3 (sample previews for existing bezier + area gradient) → Task 9. ✅
- `ChartTheme` additions (4 props) → Task 1. ✅
- Statelessness clarification in module docs → Task 10. ✅
- Pie unchanged → no task touches pie. ✅
- Testing (Paparazzi + Robolectric/Compose, nearest unit test) → Tasks 2, 3, 5, 7, 8. ✅

**Type consistency:**
- `findNearestByX(elements: List<Pair<Float, T>>, targetX: Float, tolerancePx: Float?)` — defined Task 2, called Tasks 3/7/8 with matching shapes (`Float to payload`). ✅
- `ScrubTarget(anchor: Offset, point: DataPoint)` — defined Task 5, constructed Tasks 7/8. ✅
- `ChartScrubOverlay(target, theme, canvasWidthPx, modifier)` — defined Task 5, called Tasks 7/8 with named args. ✅
- `draw(..., scrubAnchorX: Float? = null, skipYAxis = false)` — param added Task 6, passed Tasks 7/8. ✅
- New theme props (`tapHitToleranceDp`, `scrubEnabled`, `showScrubCrosshair`, `crosshairColor`) — defined Task 1, consumed Tasks 3/4/6/7/8. ✅

**Placeholder scan:** No TBD/TODO; every code step has complete code. ✅
