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

## What MUST NOT be in This Module

- Material3 components (Button, Card, TextField, etc.)
- ViewModels or state management (`mutableStateOf`, `ViewModel`)
- Navigation logic or routes
- Database queries or `:db-room` imports
- Screen-level layouts (that's `:ui`)
- Hard-coded colors or dimensions (all from `ChartTheme`)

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

A composable is stateless if:

```kotlin
// ✓ CORRECT - fully stateless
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
        // No state, no side effects, no remember blocks
    }
}

// ✗ WRONG - contains state
@Composable
fun PrismLineChart(
    data: ChartData,
    modifier: Modifier = Modifier,
    theme: ChartTheme = DefaultPrismChartTheme(),
    onDataPointClick: ((DataPoint) -> Unit)? = null
) {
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

## Adding New Chart Types

See `docs/adding-chart-type.md` for the complete process. In brief:

1. Add variant to `ChartType` enum in `:core`
2. Create `Prism<Type>Chart()` composable in this module
3. Create internal `<Type>Renderer` and `<Type>Defaults`
4. Add Paparazzi screenshot tests (standard, empty, single point, custom theme)
5. Register in `:ui` chart factory
6. Add to `:sample-charts` app

## Links

- Architecture: `docs/architecture.md`
- Adding Chart Type: `docs/adding-chart-type.md`
- Testing: `docs/testing-guidelines.md`
- Root CLAUDE.md: `../CLAUDE.md`
