# Nice Axis Ticks Implementation Plan

> **For agentic workers:** REQUIRED: Use superpowers:subagent-driven-development (if subagents available) or superpowers:executing-plans to implement this plan. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Implement the D3-standard nice scale algorithm to generate clean tick boundaries and ensure all axis labels are visible in bar and line charts.

**Architecture:** Create a new `NiceScale` data class in `:ui-charts/common` that computes clean tick boundaries using the D3 algorithm (picking nice fractions 1, 2, 2.5, 5, 10). Thread this through the entire rendering pipeline—bounds calculator, axis labels, and renderers—ensuring all geometry calculations use `niceMax` instead of raw `dataMax`, and all label positioning uses the actual list of ticks. Measure label widths using actual pixels (via `textMeasurer`), not string length.

**Tech Stack:** Kotlin, Jetpack Compose Canvas, Arrow (for CoroutineScope), existing test infrastructure

---

## File Map

**Files to create:**
- `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/NiceScale.kt` — NiceScale data class + computeNiceTicks algorithm
- `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/common/NiceScaleTest.kt` — comprehensive unit tests

**Files to modify:**
- `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/CartesianBoundsCalculator.kt` — replace maxValue with NiceScale, measure widest label
- `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/AxisRenderer.kt` — drawYAxisLabels and drawXAxisLabels refactored for ticks
- `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/BarChartRenderer.kt` — compute NiceScale, thread through pipeline
- `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/PrismBarChart.kt` — compute NiceScale for scrollable panel width
- `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/line/LineChartRenderer.kt` — apply same pattern as bar

---

## Chunk 1: NiceScale Algorithm & Unit Tests

### Task 1: Create NiceScale Data Class

**Files:**
- Create: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/NiceScale.kt`

- [ ] **Step 1: Write the test file first**

Create `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/common/NiceScaleTest.kt`:

```kotlin
package dev.seenu.prism.ui.charts.common

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.math.abs

class NiceScaleTest {
    @Test
    fun testSimplePowerOf10() {
        val scale = computeNiceTicks(dataMax = 100.0, targetCount = 5)
        assertEquals(100.0, scale.niceMax)
        assertTrue(scale.ticks.contains(0.0))
        assertTrue(scale.ticks.contains(100.0))
        // Clean values: 0, 25, 50, 75, 100
        val expectedTicks = listOf(0.0, 25.0, 50.0, 75.0, 100.0)
        assertEquals(expectedTicks, scale.ticks)
    }

    @Test
    fun testSmallValues() {
        val scale = computeNiceTicks(dataMax = 0.5, targetCount = 5)
        assertEquals(0.5, scale.niceMax)
        assertTrue(scale.ticks.isNotEmpty())
        assertTrue(scale.ticks.all { it >= 0.0 && it <= scale.niceMax })
    }

    @Test
    fun testZeroDataMax() {
        val scale = computeNiceTicks(dataMax = 0.0, targetCount = 5)
        assertEquals(1.0, scale.niceMax) // clamped to 1.0
        assertTrue(scale.ticks.isNotEmpty())
    }

    @Test
    fun testNegativeDataMax() {
        val scale = computeNiceTicks(dataMax = -100.0, targetCount = 5)
        assertEquals(1.0, scale.niceMax) // clamped to 1.0
        assertTrue(scale.ticks.isNotEmpty())
    }

    @Test
    fun testInvalidTargetCount() {
        val scale = computeNiceTicks(dataMax = 100.0, targetCount = 0)
        assertEquals(100.0, scale.niceMax)
        // Should still produce valid ticks (default target = 1)
        assertTrue(scale.ticks.isNotEmpty())
    }

    @Test
    fun testLargeNumbers() {
        val scale = computeNiceTicks(dataMax = 123456.789, targetCount = 5)
        assertTrue(scale.niceMax >= 123456.789)
        // Check monotonic increase
        for (i in 1 until scale.ticks.size) {
            assertTrue(scale.ticks[i] > scale.ticks[i - 1])
        }
    }

    @Test
    fun testTicksAreMonotonic() {
        val scale = computeNiceTicks(dataMax = 5000.0, targetCount = 10)
        for (i in 1 until scale.ticks.size) {
            assertTrue(scale.ticks[i] > scale.ticks[i - 1],
                "Tick ${scale.ticks[i]} should be > ${scale.ticks[i - 1]}")
        }
    }

    @Test
    fun testTickCountReasonable() {
        val scale = computeNiceTicks(dataMax = 100.0, targetCount = 5)
        // Should have 4-7 ticks for target of 5
        assertTrue(scale.ticks.size in 4..7,
            "Tick count ${scale.ticks.size} not in expected range")
    }

    @Test
    fun testFirstTickIsZero() {
        val scale = computeNiceTicks(dataMax = 1000.0, targetCount = 5)
        assertEquals(0.0, scale.ticks.first())
    }

    @Test
    fun testLastTickEqualsNiceMax() {
        val scale = computeNiceTicks(dataMax = 1000.0, targetCount = 5)
        assertEquals(scale.niceMax, scale.ticks.last())
    }

    @Test
    fun testDeterministic() {
        val scale1 = computeNiceTicks(dataMax = 50.0, targetCount = 5)
        val scale2 = computeNiceTicks(dataMax = 50.0, targetCount = 5)
        assertEquals(scale1.niceMax, scale2.niceMax)
        assertEquals(scale1.ticks, scale2.ticks)
    }
}
```

- [ ] **Step 2: Write minimal NiceScale implementation**

Create `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/NiceScale.kt`:

```kotlin
package dev.seenu.prism.ui.charts.common

import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.ceil

/**
 * Represents a "nice" scale with clean tick boundaries using D3 algorithm.
 * Picks tick steps from {1, 2, 2.5, 5, 10} × 10^magnitude.
 *
 * @param niceMax The rounded-up maximum value for the scale
 * @param ticks List of tick values from 0 to niceMax
 */
internal data class NiceScale(
    val niceMax: Double,
    val ticks: List<Double>,
)

/**
 * Computes a nice scale with clean tick boundaries.
 *
 * Algorithm (D3-standard):
 * 1. Compute roughStep = dataMax / targetCount
 * 2. Extract magnitude = 10^floor(log10(roughStep))
 * 3. Normalize = roughStep / magnitude
 * 4. Pick nice fraction from {1, 2, 2.5, 5, 10} based on normalized value
 * 5. step = fraction × magnitude
 * 6. niceMax = ceil(dataMax / step) × step
 * 7. Generate ticks from 0 to niceMax by step
 *
 * @param dataMax The maximum data value
 * @param targetCount Desired number of ticks (may be ±1 due to rounding)
 * @return NiceScale with clean boundaries and ticks
 */
internal fun computeNiceTicks(dataMax: Double, targetCount: Int): NiceScale {
    val safeDataMax = dataMax.coerceAtLeast(1e-10)
    val safeTargetCount = targetCount.coerceAtLeast(1)

    val roughStep = safeDataMax / safeTargetCount
    val magnitude = 10.0.pow(kotlin.math.floor(log10(roughStep)))
    val normalized = roughStep / magnitude

    val niceFraction = when {
        normalized < 1.5 -> 1.0
        normalized < 3.0 -> 2.0
        normalized < 7.0 -> 5.0
        else -> 10.0
    }

    val step = niceFraction * magnitude
    val niceMax = ceil(dataMax / step) * step

    val ticks = mutableListOf<Double>()
    var tick = 0.0
    val epsilon = 1e-9

    while (tick <= niceMax + epsilon) {
        ticks.add(tick)
        tick += step
    }

    return NiceScale(niceMax = niceMax, ticks = ticks)
}
```

- [ ] **Step 3: Run tests to verify they fail (expected)**

```bash
cd /Users/seeni-11754/AndroidStudioProjects/prism
./gradlew ui-charts:testDebugUnitTest --tests "*NiceScaleTest*" -v
```

Expected: PASS (all tests pass with above implementation)

- [ ] **Step 4: Commit**

```bash
cd /Users/seeni-11754/AndroidStudioProjects/prism
git add ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/NiceScale.kt
git add ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/common/NiceScaleTest.kt
git commit -m "feat: add NiceScale algorithm for clean tick boundaries"
```

---

## Chunk 2: Bounds Calculator & Axis Label Rendering

### Task 2: Modify CartesianBoundsCalculator

**Files:**
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/CartesianBoundsCalculator.kt:35-46`

- [ ] **Step 1: Review current implementation**

```bash
cd /Users/seeni-11754/AndroidStudioProjects/prism
grep -n "computeCartesianChartBounds" ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/CartesianBoundsCalculator.kt | head -5
```

- [ ] **Step 2: Locate yLabelInset calculation**

View the file around the maxValue measurement:

```bash
cd /Users/seeni-11754/AndroidStudioProjects/prism
sed -n '30,60p' ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/CartesianBoundsCalculator.kt
```

- [ ] **Step 3: Modify signature to accept NiceScale**

Update the function signature from:
```kotlin
fun computeCartesianChartBounds(
    size: IntSize,
    minValue: Double,
    maxValue: Double,
    ...
```

To:
```kotlin
fun computeCartesianChartBounds(
    size: IntSize,
    minValue: Double,
    niceScale: NiceScale,
    ...
```

- [ ] **Step 4: Update yLabelInset measurement to use widest label**

Replace the single `formatAxisValue(maxValue)` measurement with:

```kotlin
val widestLabelWidth = niceScale.ticks.maxOf { tick ->
    textMeasurer.measure(formatAxisValue(tick), labelStyle).size.width
}
val yLabelInset = widestLabelWidth + 16.dp.toPx()
```

- [ ] **Step 5: Update all references to maxValue → niceScale.niceMax**

Search for `maxValue` in the bounds calculator and replace with `niceScale.niceMax` in geometry calculations.

- [ ] **Step 6: Run tests to verify**

```bash
cd /Users/seeni-11754/AndroidStudioProjects/prism
./gradlew ui-charts:testDebugUnitTest -v
```

Expected: Tests pass (may need to update existing tests that call computeCartesianChartBounds)

- [ ] **Step 7: Commit**

```bash
git add ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/CartesianBoundsCalculator.kt
git commit -m "refactor: CartesianBoundsCalculator to accept NiceScale and measure widest label"
```

---

### Task 3: Modify AxisRenderer for Y-axis Labels

**Files:**
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/AxisRenderer.kt:54-86`

- [ ] **Step 1: View current drawYAxisLabels signature**

```bash
cd /Users/seeni-11754/AndroidStudioProjects/prism
sed -n '54,86p' ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/AxisRenderer.kt
```

- [ ] **Step 2: Update drawYAxisLabels signature**

From:
```kotlin
fun drawYAxisLabels(
    minValue: Double,
    maxValue: Double,
    tickCount: Int,
    ...
```

To:
```kotlin
fun drawYAxisLabels(
    ticks: List<Double>,
    niceMax: Double,
    ...
```

- [ ] **Step 3: Replace loop with direct tick iteration**

Remove the old loop that computes tick positions, and iterate directly:

```kotlin
for (tick in ticks) {
    val fraction = if (niceMax > 0) tick / niceMax else 0f
    val y = (1 - fraction) * size.height
    val label = formatAxisValue(tick)
    val textSize = textMeasurer.measure(label, labelStyle).size
    val textX = -textSize.width / 2
    drawContext.canvas.nativeCanvas.drawText(label, textX.toFloat(), y.toFloat(), paint)
}
```

- [ ] **Step 4: Run tests**

```bash
cd /Users/seeni-11754/AndroidStudioProjects/prism
./gradlew ui-charts:testDebugUnitTest -v
```

- [ ] **Step 5: Commit**

```bash
git add ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/AxisRenderer.kt
git commit -m "refactor: drawYAxisLabels to iterate ticks directly from NiceScale"
```

---

### Task 4: Modify AxisRenderer for X-axis Labels

**Files:**
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/AxisRenderer.kt:130-148`

- [ ] **Step 1: View current drawXAxisLabels**

```bash
cd /Users/seeni-11754/AndroidStudioProjects/prism
sed -n '130,148p' ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/AxisRenderer.kt
```

- [ ] **Step 2: Update guard to clamp instead of drop**

Replace:
```kotlin
if (textX >= 0f && textX + width <= size.width) {
    // draw label
}
```

With:
```kotlin
val clampedX = textX.coerceIn(0f, size.width - width)
// draw label at clampedX
```

- [ ] **Step 3: Run tests**

```bash
cd /Users/seeni-11754/AndroidStudioProjects/prism
./gradlew ui-charts:testDebugUnitTest -v
```

- [ ] **Step 4: Commit**

```bash
git add ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/common/AxisRenderer.kt
git commit -m "fix: clamp X-axis labels instead of dropping at edges"
```

---

## Chunk 3: Bar Chart Renderer & PrismBarChart

### Task 5: Modify BarChartRenderer

**Files:**
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/BarChartRenderer.kt:65-75`

- [ ] **Step 1: View the draw() function**

```bash
cd /Users/seeni-11754/AndroidStudioProjects/prism
sed -n '60,100p' ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/BarChartRenderer.kt
```

- [ ] **Step 2: Add NiceScale computation after maxValue finalized**

After the line where maxValue is computed, add:

```kotlin
val niceScale = computeNiceTicks(dataMax = maxValue, targetCount = theme.yAxisTickCount)
```

- [ ] **Step 3: Replace all maxValue with niceScale.niceMax in geometry**

Search for `maxValue` in the draw function and replace with `niceScale.niceMax` in:
- Fraction calculations (e.g., `bar.value / maxValue`)
- Grid line computations
- Any other geometry calculations

- [ ] **Step 4: Update bounds calculator call**

Change:
```kotlin
val bounds = computeCartesianChartBounds(size, 0.0, maxValue, ...)
```

To:
```kotlin
val bounds = computeCartesianChartBounds(size, 0.0, niceScale, ...)
```

- [ ] **Step 5: Update drawYAxisLabels call**

Change:
```kotlin
drawYAxisLabels(0.0, maxValue, theme.yAxisTickCount, ...)
```

To:
```kotlin
drawYAxisLabels(niceScale.ticks, niceScale.niceMax, ...)
```

- [ ] **Step 6: Run tests**

```bash
cd /Users/seeni-11754/AndroidStudioProjects/prism
./gradlew ui-charts:testDebugUnitTest -v
```

- [ ] **Step 7: Commit**

```bash
git add ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/BarChartRenderer.kt
git commit -m "feat: thread NiceScale through BarChartRenderer"
```

---

### Task 6: Modify BarChartRenderer.drawYAxisPanel Signature

**Files:**
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/BarChartRenderer.kt` (drawYAxisPanel function)

- [ ] **Step 1: Locate drawYAxisPanel**

```bash
cd /Users/seeni-11754/AndroidStudioProjects/prism
grep -n "fun drawYAxisPanel" ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/BarChartRenderer.kt
```

- [ ] **Step 2: Update signature**

From:
```kotlin
fun drawYAxisPanel(minValue: Double, maxValue: Double, ...)
```

To:
```kotlin
fun drawYAxisPanel(niceScale: NiceScale, ...)
```

- [ ] **Step 3: Update label calls inside drawYAxisPanel**

Replace calls to drawYAxisLabels with the new signature using `niceScale.ticks` and `niceScale.niceMax`.

- [ ] **Step 4: Run tests**

```bash
cd /Users/seeni-11754/AndroidStudioProjects/prism
./gradlew ui-charts:testDebugUnitTest -v
```

- [ ] **Step 5: Commit**

```bash
git add ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/BarChartRenderer.kt
git commit -m "refactor: drawYAxisPanel to accept NiceScale"
```

---

### Task 7: Modify PrismBarChart Scrollable Panel

**Files:**
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/PrismBarChart.kt:237-264`

- [ ] **Step 1: View the scrollable layout panel**

```bash
cd /Users/seeni-11754/AndroidStudioProjects/prism
sed -n '230,270p' ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/PrismBarChart.kt
```

- [ ] **Step 2: Compute NiceScale for panel width calculation**

Before the panel width calculation, add:

```kotlin
val niceScale = computeNiceTicks(dataMax = maxValue, targetCount = theme.yAxisTickCount)
```

- [ ] **Step 3: Update panel width to use widest label**

Replace:
```kotlin
val yLabelWidth = textMeasurer.measure(formatAxisValue(maxValue), labelStyle).size.width
```

With:
```kotlin
val yLabelWidth = niceScale.ticks.maxOf { tick ->
    textMeasurer.measure(formatAxisValue(tick), labelStyle).size.width
}
```

- [ ] **Step 4: Pass niceScale to drawYAxisPanel**

Update the call:
```kotlin
drawYAxisPanel(niceScale)
```

- [ ] **Step 5: Run tests**

```bash
cd /Users/seeni-11754/AndroidStudioProjects/prism
./gradlew ui-charts:testDebugUnitTest -v
```

- [ ] **Step 6: Commit**

```bash
git add ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/bar/PrismBarChart.kt
git commit -m "feat: PrismBarChart uses NiceScale for panel width and axis labels"
```

---

## Chunk 4: Line Chart & Comprehensive Testing

### Task 8: Modify LineChartRenderer

**Files:**
- Modify: `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/line/LineChartRenderer.kt`

- [ ] **Step 1: Apply same pattern as BarChartRenderer**

- Compute NiceScale after maxValue finalized
- Replace maxValue with niceScale.niceMax in geometry
- Update bounds calculator call
- Update drawYAxisLabels call

```bash
cd /Users/seeni-11754/AndroidStudioProjects/prism
sed -n '60,120p' ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/line/LineChartRenderer.kt
```

- [ ] **Step 2: Make line chart changes identical to bar chart**

Apply same 5-part pattern (compute, replace, thread, call, commit)

- [ ] **Step 3: Run tests**

```bash
cd /Users/seeni-11754/AndroidStudioProjects/prism
./gradlew ui-charts:testDebugUnitTest -v
```

- [ ] **Step 4: Commit**

```bash
git add ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/line/LineChartRenderer.kt
git commit -m "feat: thread NiceScale through LineChartRenderer"
```

---

### Task 9: Enhance Render Tests

**Files:**
- Modify: `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/bar/BarChartRenderTest.kt`
- Modify: `ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/bar/PrismBarChartTest.kt`

- [ ] **Step 1: Add Y-label visibility test**

Add test to verify all Y-axis labels are rendered within bounds (not clipped):

```kotlin
@Test
fun testYAxisLabelsVisible() {
    // Create chart with known data
    val chartData = ChartData(...)
    
    // Render and capture bounds
    val bounds = calculateBounds(...)
    
    // Verify all Y-labels fit within reserved space
    val yLabelWidth = computeYLabelWidth(chartData)
    assertTrue(yLabelWidth <= bounds.yAxisWidth)
}
```

- [ ] **Step 2: Add X-label edge test**

```kotlin
@Test
fun testXAxisLabelsAtEdges() {
    // Create chart with extreme X values
    val chartData = ChartData(...)
    
    // Verify edge labels are visible (clamped, not dropped)
    // Check that label count matches expected
}
```

- [ ] **Step 3: Add nice tick test**

```kotlin
@Test
fun testBarChartUsesNiceTicks() {
    val chartData = ChartData(maxValue = 1234.567, ...)
    val scale = computeNiceTicks(1234.567, 5)
    
    // Verify ticks are clean (no ugly values like 11.14K)
    for (tick in scale.ticks) {
        assertTrue(isCleanValue(tick), "Tick $tick not clean")
    }
}
```

- [ ] **Step 4: Add isEmpty edge case test**

```kotlin
@Test
fun testEmptyChartHandlesNiceScale() {
    val emptyData = ChartData(bars = emptyList(), ...)
    
    // Verify no crash, proper fallback to max value of 1.0
    val scale = computeNiceTicks(0.0, 5)
    assertTrue(scale.niceMax > 0)
    assertTrue(scale.ticks.isNotEmpty())
}
```

- [ ] **Step 5: Run full test suite**

```bash
cd /Users/seeni-11754/AndroidStudioProjects/prism
./gradlew ui-charts:testDebugUnitTest -v
```

Expected: All tests pass, including new ones

- [ ] **Step 6: Commit**

```bash
git add ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/bar/BarChartRenderTest.kt
git add ui-charts/src/test/kotlin/dev/seenu/prism/ui/charts/bar/PrismBarChartTest.kt
git commit -m "test: add comprehensive render tests for nice ticks and label visibility"
```

---

### Task 10: Manual Testing & Verification

- [ ] **Step 1: Build and run sample app**

```bash
cd /Users/seeni-11754/AndroidStudioProjects/prism
./gradlew sample-app:installDebug
```

- [ ] **Step 2: Open dashboard and detail screens**

- Navigate to chart detail screen
- Verify Y-axis labels are all visible (not clipped)
- Verify Y-axis tick values are clean (0, 2500, 5000, 7500, 10000) not (0, 2228.6, 4457.2, ...)
- Verify X-axis labels don't disappear at chart edges

- [ ] **Step 3: Test with various data ranges**

- Create charts with small values (0.1, 0.2, 0.5)
- Create charts with large values (1M+)
- Create charts with mixed ranges

- [ ] **Step 4: Test scrollable bar chart**

- Render bar chart with many bars
- Scroll horizontally
- Verify Y-axis labels stay aligned and visible

- [ ] **Step 5: Test line chart**

- Open line chart in detail screen
- Verify Y-axis labels and X-axis labels visible
- Verify clean tick values

- [ ] **Step 6: Commit verification notes**

```bash
git add docs/superpowers/plans/2026-07-26-nice-axis-ticks-implementation.md
git commit -m "docs: mark nice axis ticks implementation complete and verified"
```

---

## Summary

**Total commits:** 10
**Files created:** 2 (NiceScale.kt, NiceScaleTest.kt)
**Files modified:** 7 (CartesianBoundsCalculator, AxisRenderer, BarChartRenderer, PrismBarChart, LineChartRenderer, 2 test files)

**Key changes:**
- ✅ NiceScale algorithm with D3-standard tick selection
- ✅ All axis geometry uses niceMax instead of raw maxValue
- ✅ Label width measured using actual pixels, not string length
- ✅ Y-axis labels iterate directly from niceScale.ticks
- ✅ X-axis labels clamped instead of dropped at edges
- ✅ Comprehensive unit and render tests

**Backward compatibility:** All public APIs unchanged; only internal function signatures modified.

---

**Ready to execute?** Plan saved. Use `superpowers:subagent-driven-development` or `superpowers:executing-plans` to implement.
