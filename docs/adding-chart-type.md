# Adding a New Chart Type to Prism

This guide walks you through adding a new chart type (e.g., Scatter, Area, Bubble) to Prism. The process involves 7 steps spanning the core model, stateless composable, factory registration, and testing.

---

## Prerequisites Checklist

Before starting, verify:
- [ ] You understand `ChartData` structure (axes, points, labels)
- [ ] You understand `ChartTheme` and how it controls styling
- [ ] You understand stateless Compose (no `mutableStateOf`, no ViewModels)
- [ ] You understand Canvas drawing in Compose (see `Canvas` composable docs)
- [ ] You have read `docs/architecture.md` sections on `:ui-charts`
- [ ] You have Paparazzi installed in `:sample-charts`

---

## Step 1: Add Variant to `ChartType` Enum in `:core`

**File:** `core/src/main/kotlin/dev/seenu/prism/model/ChartType.kt`

Add your new chart type to the enum:

```kotlin
enum class ChartType {
    LINE,
    BAR,
    PIE,
    SCATTER,  // <-- NEW
    AREA      // <-- NEW
}
```

**Why:** The enum is serialized in `ChartConfig` and used as a discriminator when rendering. All chart references go through this enum.

---

## Step 2: Create Package Structure in `:ui-charts`

**Directory:** `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/scatter/`

Create subdirectory and files:

```
ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/
├── line/
│   └── PrismLineChart.kt
├── bar/
│   └── PrismBarChart.kt
├── pie/
│   └── PrismPieChart.kt
└── scatter/            # <-- NEW
    ├── PrismScatterChart.kt
    ├── ScatterChartRenderer.kt
    └── ScatterChartDefaults.kt
```

**Why:** Organize chart types by concern. Each chart is self-contained: composable + rendering logic + defaults.

---

## Step 3: Create Stateless Composable

**File:** `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/scatter/PrismScatterChart.kt`

```kotlin
package dev.seenu.prism.ui.charts.scatter

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.input.pointer.pointerInput
import dev.seenu.prism.model.ChartData
import dev.seenu.prism.model.ChartConfig
import dev.seenu.prism.ui.charts.theme.ChartTheme

/**
 * A stateless scatter plot composable that renders data points on a 2D plane.
 *
 * This composable accepts pre-computed data and configuration and is fully stateless.
 * The parent composable is responsible for managing state and responding to interactions.
 *
 * @param data The chart data containing axes and points to render.
 * @param config The chart configuration (axes, labels, title).
 * @param theme The visual theme (colors, fonts, dimensions).
 * @param modifier Optional modifier for sizing and positioning.
 * @param onDataPointClick Callback when a user taps on a data point.
 *
 * @sample dev.seenu.prism.ui.charts.scatter.ScatterChartSample
 */
@Composable
fun PrismScatterChart(
    data: ChartData,
    config: ChartConfig,
    theme: ChartTheme,
    modifier: Modifier = Modifier,
    onDataPointClick: (point: ChartData.Point) -> Unit = {}
) {
    require(config.chartType == ChartType.SCATTER) {
        "PrismScatterChart expects ChartType.SCATTER, got ${config.chartType}"
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    // Detect which point was tapped and invoke callback
                    ScatterChartRenderer.getPointAtOffset(
                        offset = offset,
                        data = data,
                        theme = theme
                    )?.let { point ->
                        onDataPointClick(point)
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            ScatterChartRenderer.render(
                canvas = this,
                data = data,
                config = config,
                theme = theme,
                size = size
            )
        }
    }
}

/**
 * Sample scatter chart.
 */
@Composable
fun ScatterChartSample() {
    val sampleData = ChartData(
        xAxis = ChartData.Axis(label = "X", values = listOf(1f, 2f, 3f, 4f, 5f)),
        yAxis = ChartData.Axis(label = "Y", values = listOf(2f, 4f, 3f, 5f, 4f)),
        points = listOf(
            ChartData.Point(x = 1f, y = 2f, label = "A"),
            ChartData.Point(x = 2f, y = 4f, label = "B"),
            // ... more points
        )
    )
    val config = ChartConfig(
        title = "Sample Scatter",
        chartType = ChartType.SCATTER
    )
    PrismScatterChart(
        data = sampleData,
        config = config,
        theme = ScatterChartDefaults.theme()
    )
}
```

**Key Points:**
- Composable is **100% stateless** — no `remember`, no `mutableStateOf`
- All parameters are value types or immutable
- `onDataPointClick` callback is the only way to communicate upward
- Parameters fully determine visual output
- KDoc with `@sample` annotation

---

## Step 4: Implement Canvas Rendering Logic

**File:** `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/scatter/ScatterChartRenderer.kt`

```kotlin
package dev.seenu.prism.ui.charts.scatter

import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntSize
import dev.seenu.prism.model.ChartData
import dev.seenu.prism.model.ChartConfig
import dev.seenu.prism.ui.charts.theme.ChartTheme
import kotlin.math.abs

/**
 * Handles all Canvas drawing logic for scatter charts.
 * Pure function, no state.
 */
internal object ScatterChartRenderer {

    /**
     * Main render function called from [PrismScatterChart].
     */
    fun render(
        canvas: DrawScope,
        data: ChartData,
        config: ChartConfig,
        theme: ChartTheme,
        size: IntSize
    ) {
        with(canvas) {
            // Background
            drawRect(color = theme.backgroundColor, size = size.toSize())

            // Calculate plot bounds
            val paddingPx = theme.padding.toPx()
            val plotLeft = paddingPx + 60f // Space for Y-axis label
            val plotTop = paddingPx + 40f // Space for title
            val plotRight = size.width - paddingPx
            val plotBottom = size.height - paddingPx - 40f // Space for X-axis label

            // Draw axes
            drawAxes(
                canvas = this,
                data = data,
                theme = theme,
                plotLeft = plotLeft,
                plotTop = plotTop,
                plotRight = plotRight,
                plotBottom = plotBottom
            )

            // Calculate scale
            val xMin = data.xAxis.values.minOrNull() ?: 0f
            val xMax = data.xAxis.values.maxOrNull() ?: 1f
            val yMin = data.yAxis.values.minOrNull() ?: 0f
            val yMax = data.yAxis.values.maxOrNull() ?: 1f

            val xScale = if (xMax != xMin) (plotRight - plotLeft) / (xMax - xMin) else 1f
            val yScale = if (yMax != yMin) (plotBottom - plotTop) / (yMax - yMin) else 1f

            // Draw data points
            data.points.forEach { point ->
                val screenX = plotLeft + (point.x - xMin) * xScale
                val screenY = plotBottom - (point.y - yMin) * yScale // Flip Y-axis

                drawCircle(
                    color = theme.primaryColor,
                    radius = 6f,
                    center = androidx.compose.ui.geometry.Offset(screenX, screenY)
                )
            }

            // Draw title
            drawTitle(
                canvas = this,
                title = config.title,
                theme = theme,
                width = size.width.toFloat()
            )
        }
    }

    /**
     * Detect which point was tapped based on screen offset.
     * Returns the data point if a point circle was hit, null otherwise.
     */
    fun getPointAtOffset(
        offset: androidx.compose.ui.geometry.Offset,
        data: ChartData,
        theme: ChartTheme
    ): ChartData.Point? {
        // Simplified hit detection: check distance to each point
        // In production, you would calculate actual screen positions
        return null // Placeholder; implement based on ScatterChartRenderer.render logic
    }

    private fun DrawScope.drawAxes(
        canvas: DrawScope,
        data: ChartData,
        theme: ChartTheme,
        plotLeft: Float,
        plotTop: Float,
        plotRight: Float,
        plotBottom: Float
    ) {
        with(canvas) {
            // Y-axis
            drawLine(
                color = theme.gridColor,
                start = androidx.compose.ui.geometry.Offset(plotLeft, plotTop),
                end = androidx.compose.ui.geometry.Offset(plotLeft, plotBottom),
                strokeWidth = 2f
            )

            // X-axis
            drawLine(
                color = theme.gridColor,
                start = androidx.compose.ui.geometry.Offset(plotLeft, plotBottom),
                end = androidx.compose.ui.geometry.Offset(plotRight, plotBottom),
                strokeWidth = 2f
            )

            // Grid lines and labels (implementation omitted for brevity)
        }
    }

    private fun DrawScope.drawTitle(
        canvas: DrawScope,
        title: String,
        theme: ChartTheme,
        width: Float
    ) {
        // Draw title text centered at top
        // Implementation uses TextMeasurer or similar
    }
}
```

**Key Points:**
- All drawing logic is in an `internal object` (not exposed publicly)
- Pure functions with no side effects
- Takes fully-formed parameters, returns nothing
- Coordinates are calculated fresh each render
- Hit detection helper for `onDataPointClick`

---

## Step 5: Create Chart Defaults

**File:** `ui-charts/src/main/kotlin/dev/seenu/prism/ui/charts/scatter/ScatterChartDefaults.kt`

```kotlin
package dev.seenu.prism.ui.charts.scatter

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.seenu.prism.ui.charts.theme.ChartTheme

/**
 * Default theme values for scatter charts.
 * Provides a consistent starting point for configuration.
 */
object ScatterChartDefaults {

    /**
     * Returns a default theme for scatter charts.
     *
     * @param primaryColor The color for data points.
     * @param gridColor The color for axes and grid lines.
     * @param backgroundColor The background color.
     *
     * @return A [ChartTheme] with scatter-appropriate defaults.
     */
    fun theme(
        primaryColor: Color = Color(0xFF1F77B4),
        gridColor: Color = Color(0xFFDDDDDD),
        backgroundColor: Color = Color.White,
        textColor: Color = Color.Black,
        axisLabelSize: androidx.compose.ui.unit.TextUnit = 12.sp,
        padding: androidx.compose.ui.unit.Dp = 16.dp
    ): ChartTheme = ChartTheme(
        primaryColor = primaryColor,
        secondaryColor = Color(0xFFFF7F0E),
        backgroundColor = backgroundColor,
        textColor = textColor,
        gridColor = gridColor,
        axisLabelSize = axisLabelSize,
        padding = padding
    )
}
```

**Why:** Provides sane defaults for the chart type. Users can override individual parameters.

---

## Step 6: Register in Chart Factory (`:ui` Module)

**File:** `ui/src/main/kotlin/dev/seenu/prism/ui/chart/ChartRendererFactory.kt`

```kotlin
@Composable
fun ChartRenderer(
    data: ChartData,
    config: ChartConfig,
    theme: ChartTheme,
    modifier: Modifier = Modifier,
    onDataPointClick: (point: ChartData.Point) -> Unit = {}
) {
    when (config.chartType) {
        ChartType.LINE -> PrismLineChart(data, config, theme, modifier, onDataPointClick)
        ChartType.BAR -> PrismBarChart(data, config, theme, modifier, onDataPointClick)
        ChartType.PIE -> PrismPieChart(data, config, theme, modifier, onDataPointClick)
        ChartType.SCATTER -> PrismScatterChart(data, config, theme, modifier, onDataPointClick) // <-- ADD
        ChartType.AREA -> TODO("Not yet implemented")
    }
}
```

**Why:** Central dispatch point in the UI layer. The creator screen references this factory to render previews.

---

## Step 7: Add Tests and Previews

### Paparazzi Screenshot Test

**File:** `sample-charts/src/test/kotlin/dev/seenu/prism/sample/charts/ScatterChartTest.kt`

```kotlin
package dev.seenu.prism.sample.charts

import androidx.compose.ui.unit.dp
import app.cash.paparazzi.Paparazzi
import dev.seenu.prism.model.ChartData
import dev.seenu.prism.model.ChartConfig
import dev.seenu.prism.model.ChartType
import dev.seenu.prism.ui.charts.scatter.PrismScatterChart
import dev.seenu.prism.ui.charts.scatter.ScatterChartDefaults
import org.junit.Rule
import org.junit.Test

class ScatterChartTest {
    @get:Rule
    val paparazzi = Paparazzi()

    @Test
    fun scatter_renders_with_normal_data() {
        val data = ChartData(
            xAxis = ChartData.Axis(label = "X", values = listOf(1f, 2f, 3f, 4f, 5f)),
            yAxis = ChartData.Axis(label = "Y", values = listOf(2f, 4f, 3f, 5f, 4f)),
            points = listOf(
                ChartData.Point(x = 1f, y = 2f, label = "A"),
                ChartData.Point(x = 2f, y = 4f, label = "B"),
                ChartData.Point(x = 3f, y = 3f, label = "C"),
                ChartData.Point(x = 4f, y = 5f, label = "D"),
                ChartData.Point(x = 5f, y = 4f, label = "E"),
            )
        )
        val config = ChartConfig(
            title = "Sales by Region",
            chartType = ChartType.SCATTER
        )

        paparazzi.snapshot {
            PrismScatterChart(
                data = data,
                config = config,
                theme = ScatterChartDefaults.theme(),
                modifier = Modifier.size(400.dp, 300.dp)
            )
        }
    }

    @Test
    fun scatter_renders_with_single_point() {
        val data = ChartData(
            xAxis = ChartData.Axis(label = "X", values = listOf(1f)),
            yAxis = ChartData.Axis(label = "Y", values = listOf(2f)),
            points = listOf(ChartData.Point(x = 1f, y = 2f, label = "Single"))
        )
        val config = ChartConfig(
            title = "Single Data Point",
            chartType = ChartType.SCATTER
        )

        paparazzi.snapshot {
            PrismScatterChart(
                data = data,
                config = config,
                theme = ScatterChartDefaults.theme(),
                modifier = Modifier.size(400.dp, 300.dp)
            )
        }
    }

    @Test
    fun scatter_renders_with_large_dataset() {
        // Generate 100 random points
        val points = (0..100).map {
            ChartData.Point(
                x = it.toFloat(),
                y = (Math.random() * 100).toFloat(),
                label = "P$it"
            )
        }
        val data = ChartData(
            xAxis = ChartData.Axis(label = "Index", values = (0..100).map { it.toFloat() }),
            yAxis = ChartData.Axis(label = "Value", values = points.map { it.y }),
            points = points
        )
        val config = ChartConfig(
            title = "Large Dataset",
            chartType = ChartType.SCATTER
        )

        paparazzi.snapshot {
            PrismScatterChart(
                data = data,
                config = config,
                theme = ScatterChartDefaults.theme(),
                modifier = Modifier.size(400.dp, 300.dp)
            )
        }
    }

    @Test
    fun scatter_renders_with_custom_theme() {
        val data = ChartData(
            xAxis = ChartData.Axis(label = "X", values = listOf(1f, 2f, 3f)),
            yAxis = ChartData.Axis(label = "Y", values = listOf(1f, 2f, 3f)),
            points = listOf(
                ChartData.Point(x = 1f, y = 1f),
                ChartData.Point(x = 2f, y = 2f),
                ChartData.Point(x = 3f, y = 3f)
            )
        )
        val config = ChartConfig(
            title = "Custom Theme",
            chartType = ChartType.SCATTER
        )

        paparazzi.snapshot {
            PrismScatterChart(
                data = data,
                config = config,
                theme = ScatterChartDefaults.theme(
                    primaryColor = Color.Red,
                    gridColor = Color.Gray,
                    backgroundColor = Color.Yellow
                ),
                modifier = Modifier.size(400.dp, 300.dp)
            )
        }
    }
}
```

### Compose UI Test

**File:** `ui-charts/src/androidTest/kotlin/dev/seenu/prism/ui/charts/scatter/ScatterChartTest.kt`

```kotlin
@RunWith(AndroidJUnit4::class)
class ScatterChartInteractionTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun scatter_invokes_onDataPointClick_when_point_tapped() {
        var clickedPoint: ChartData.Point? = null
        val data = ChartData(
            xAxis = ChartData.Axis(label = "X", values = listOf(1f, 2f)),
            yAxis = ChartData.Axis(label = "Y", values = listOf(1f, 2f)),
            points = listOf(
                ChartData.Point(x = 1f, y = 1f, label = "A"),
                ChartData.Point(x = 2f, y = 2f, label = "B")
            )
        )

        composeTestRule.setContent {
            PrismScatterChart(
                data = data,
                config = ChartConfig(title = "Test", chartType = ChartType.SCATTER),
                theme = ScatterChartDefaults.theme(),
                onDataPointClick = { point -> clickedPoint = point }
            )
        }

        composeTestRule.onRoot().performTouchInput { click(Offset(100f, 100f)) }
        // Assert that clickedPoint was set
    }
}
```

---

## Step 8: Add to Sample App (Optional)

**File:** `sample-app/src/main/kotlin/dev/seenu/prism/sample/SampleCharts.kt`

Add sample data for testing your new chart type:

```kotlin
fun createScatterChartConfig(): ChartConfig = ChartConfig(
    title = "Product Sales vs. Marketing Spend",
    chartType = ChartType.SCATTER,
    xAxisLabel = "Marketing Spend ($K)",
    yAxisLabel = "Sales ($K)"
)

fun createScatterChartData(): ChartData = ChartData(
    xAxis = ChartData.Axis(label = "Marketing Spend", values = listOf(10f, 20f, 30f, 40f, 50f)),
    yAxis = ChartData.Axis(label = "Sales", values = listOf(25f, 45f, 50f, 70f, 85f)),
    points = listOf(
        ChartData.Point(x = 10f, y = 25f, label = "Q1"),
        ChartData.Point(x = 20f, y = 45f, label = "Q2"),
        ChartData.Point(x = 30f, y = 50f, label = "Q3"),
        ChartData.Point(x = 40f, y = 70f, label = "Q4"),
        ChartData.Point(x = 50f, y = 85f, label = "Q5")
    )
)
```

---

## Completion Checklist

After implementing all steps, verify:

- [ ] `ChartType.SCATTER` enum variant added
- [ ] `PrismScatterChart()` composable created and is 100% stateless
- [ ] `ScatterChartRenderer` implements all Canvas drawing
- [ ] `ScatterChartDefaults.theme()` provides sensible defaults
- [ ] `ChartRendererFactory` includes the new chart type
- [ ] Paparazzi snapshot tests cover: normal data, single point, large dataset, custom theme
- [ ] Compose UI interaction tests verify `onDataPointClick` callback
- [ ] Sample app includes chart type with representative data
- [ ] All public APIs have KDoc with examples
- [ ] No hardcoded colors or dimensions (use `ChartTheme`)
- [ ] No internal state in composable
- [ ] No database queries in chart layer
- [ ] No Material3 imports in `:ui-charts`

---

## Common Mistakes to Avoid

### 1. Adding State to the Composable

❌ **WRONG:**
```kotlin
@Composable
fun PrismScatterChart(...) {
    val hoveredPoint = remember { mutableStateOf<ChartData.Point?>(null) }
    // ...
}
```

✅ **RIGHT:**
```kotlin
@Composable
fun PrismScatterChart(
    data: ChartData,
    config: ChartConfig,
    theme: ChartTheme,
    onDataPointHover: (point: ChartData.Point?) -> Unit = {}
) {
    // No internal state. Parent owns state.
}
```

### 2. Hardcoding Colors or Dimensions

❌ **WRONG:**
```kotlin
drawCircle(color = Color.Blue, radius = 8f, ...)
```

✅ **RIGHT:**
```kotlin
drawCircle(color = theme.primaryColor, radius = theme.pointRadius, ...)
```

### 3. Computing Values on Every Recomposition Without Caching

If heavy calculations are needed, compute during composition (once per recomposition), not in Lambda:

✅ **RIGHT:**
```kotlin
@Composable
fun PrismScatterChart(...) {
    val xScale = remember(data, size) {
        calculateScale(data.xAxis, size.width)
    }
    Canvas { ... }
}
```

### 4. Forgetting to Validate Input Parameters

✅ **RIGHT:**
```kotlin
@Composable
fun PrismScatterChart(...) {
    require(config.chartType == ChartType.SCATTER) {
        "Expected SCATTER, got ${config.chartType}"
    }
}
```

### 5. Not Using Sealed Results for Error Cases

If you need to return errors from helper functions, wrap them:

✅ **RIGHT:**
```kotlin
internal fun validateChartData(data: ChartData): PrismResult<Unit> {
    return if (data.points.isEmpty()) {
        PrismResult.Error(
            exception = PrismException("Empty data"),
            code = "EMPTY_DATA",
            message = "Chart requires at least one data point"
        )
    } else {
        PrismResult.Success(Unit)
    }
}
```

---

## Next Steps

1. Update `CHANGELOG.md` with the new chart type
2. Increment version in `gradle/libs.versions.toml`
3. Update module-level KDoc in `:ui-charts`
4. Consider creating a blog post or documentation page for users

See `docs/versioning-publishing.md` for release procedures.
