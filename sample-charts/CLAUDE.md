# :sample-charts — Chart Composable Testing

## Single Responsibility

Isolated testing and demonstration of chart composables from `:ui-charts` without the complexity of a full application.

## Dependencies

- `:core` (for `ChartData`, `ChartConfig`, `ChartTheme` models)
- `:ui-charts` (chart composables under test)
- `androidx.compose:compose-bom`
- `androidx.activity:activity-compose`

## Dependents

- None (this is a standalone test application)

## What's in This Module

### Test Activity

- `ChartsSampleActivity` — entry point Activity
- `ChartsPreviewScreen()` — scrollable composable showcasing all charts

### Chart Test Data

- `ChartTestData` — realistic test datasets for all chart types
- Test data includes:
  - Standard datasets (5-7 points, balanced)
  - Empty datasets
  - Single-point datasets
  - Large datasets (50+ points)
  - Datasets with null values

### Chart Theme Variations

- `SampleTheme()` — Material3 theme wrapper
- Multiple theme variants:
  - Default Prism theme
  - Dark theme
  - Custom accent colors

### Composable Tests

- One section per chart type
- Each section demonstrates:
  - Standard data
  - Empty data
  - Single point
  - Large dataset
  - Custom theme
  - `onDataPointClick` interaction

## What MUST NOT be in This Module

- Library code (this is demo only, not published)
- Database code (no Room, no queries)
- Full Prism screens (those are in `:sample-app`)
- Custom chart implementations (use only what's in `:ui-charts`)

## Module Conventions

### Chart Showcase Structure

Organize all charts in a scrollable screen:

```kotlin
/**
 * Showcase all chart types with various data scenarios.
 *
 * This screen is used for visual testing and manual preview during development.
 * It covers edge cases (empty data, single point, large datasets) and theme variations.
 */
@Composable
fun ChartsPreviewScreen(modifier: Modifier = Modifier) {
    val selectedPoint = remember { mutableStateOf<DataPoint?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        // Line Chart Tests
        item { ChartSection(title = "Line Chart — Standard Data") {
            PrismLineChart(
                data = ChartTestData.lineChartStandard,
                theme = DefaultPrismChartTheme(),
                modifier = Modifier.height(300.dp),
                onDataPointClick = { point -> selectedPoint.value = point }
            )
        } }

        item { ChartSection(title = "Line Chart — Empty Data") {
            PrismLineChart(
                data = ChartTestData.lineChartEmpty,
                theme = DefaultPrismChartTheme(),
                modifier = Modifier.height(300.dp)
            )
        } }

        item { ChartSection(title = "Line Chart — Single Point") {
            PrismLineChart(
                data = ChartTestData.lineChartSinglePoint,
                theme = DefaultPrismChartTheme(),
                modifier = Modifier.height(300.dp)
            )
        } }

        item { ChartSection(title = "Line Chart — Large Dataset") {
            PrismLineChart(
                data = ChartTestData.lineChartLargeDataset,
                theme = DefaultPrismChartTheme(),
                modifier = Modifier.height(300.dp)
            )
        } }

        item { ChartSection(title = "Line Chart — Custom Theme") {
            PrismLineChart(
                data = ChartTestData.lineChartStandard,
                theme = DefaultPrismChartTheme(
                    backgroundColor = Color.DarkGray,
                    textColor = Color.White,
                    axisColor = Color.LightGray
                ),
                modifier = Modifier.height(300.dp)
            )
        } }

        // Bar Chart Tests
        item { ChartSection(title = "Bar Chart — Standard Data") {
            PrismBarChart(
                data = ChartTestData.barChartStandard,
                theme = DefaultPrismChartTheme(),
                modifier = Modifier.height(300.dp)
            )
        } }

        // Pie Chart Tests
        item { ChartSection(title = "Pie Chart — Standard Data") {
            PrismPieChart(
                data = ChartTestData.pieChartStandard,
                theme = DefaultPrismChartTheme(),
                modifier = Modifier.height(300.dp)
            )
        } }

        // Display selected point info
        if (selectedPoint.value != null) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Selected: ${selectedPoint.value?.label}")
                        Text("Value: ${selectedPoint.value?.value}")
                    }
                }
            }
        }
    }
}

/**
 * Helper composable for organizing chart sections.
 */
@Composable
fun ChartSection(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(modifier = modifier) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Card(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}
```

### Test Data Factory

Create realistic test datasets:

```kotlin
/**
 * Factory for generating test data for chart composables.
 *
 * Provides datasets covering standard usage, edge cases, and stress tests.
 */
object ChartTestData {
    // Line Chart Data
    val lineChartStandard = ChartData(
        label = "Monthly Sales",
        dataPoints = listOf(
            DataPoint("Jan", 45000.0),
            DataPoint("Feb", 52000.0),
            DataPoint("Mar", 48000.0),
            DataPoint("Apr", 61000.0),
            DataPoint("May", 55000.0),
            DataPoint("Jun", 67000.0),
            DataPoint("Jul", 72000.0)
        )
    )

    val lineChartEmpty = ChartData(
        label = "Empty Data",
        dataPoints = emptyList()
    )

    val lineChartSinglePoint = ChartData(
        label = "Single Point",
        dataPoints = listOf(DataPoint("Only", 42000.0))
    )

    val lineChartLargeDataset = ChartData(
        label = "Large Dataset (100 points)",
        dataPoints = (0..100).map { i ->
            DataPoint("Day $i", (30000 + (i * 100 + Math.random() * 1000)).toDouble())
        }
    )

    // Bar Chart Data
    val barChartStandard = ChartData(
        label = "Sales by Category",
        dataPoints = listOf(
            DataPoint("Electronics", 250000.0),
            DataPoint("Clothing", 180000.0),
            DataPoint("Food", 320000.0),
            DataPoint("Home", 145000.0),
            DataPoint("Books", 95000.0)
        )
    )

    val barChartEmpty = ChartData(
        label = "Empty",
        dataPoints = emptyList()
    )

    // Pie Chart Data
    val pieChartStandard = ChartData(
        label = "Market Share",
        dataPoints = listOf(
            DataPoint("Product A", 35.0),
            DataPoint("Product B", 25.0),
            DataPoint("Product C", 20.0),
            DataPoint("Product D", 15.0),
            DataPoint("Product E", 5.0)
        )
    )

    val pieChartEmpty = ChartData(
        label = "Empty",
        dataPoints = emptyList()
    )
}
```

### Theme Variations

Test multiple theme configurations:

```kotlin
object ChartThemeVariations {
    val defaultTheme = DefaultPrismChartTheme()

    val darkTheme = DefaultPrismChartTheme(
        backgroundColor = Color(0xFF121212),
        textColor = Color.White,
        axisColor = Color.LightGray,
        gridColor = Color.DarkGray
    )

    val oceanTheme = DefaultPrismChartTheme(
        backgroundColor = Color(0xFFE0F7FA),
        textColor = Color(0xFF00695C),
        axisColor = Color(0xFF00897B),
        gridColor = Color(0xFFB2DFDB),
        colors = listOf(
            Color(0xFF006064),
            Color(0xFF0097A7),
            Color(0xFF00ACC1),
            Color(0xFF00BCD4),
            Color(0xFF80DEEA)
        )
    )

    val sunsetTheme = DefaultPrismChartTheme(
        backgroundColor = Color(0xFFFFF3E0),
        textColor = Color(0xFFE65100),
        axisColor = Color(0xFFFF6F00),
        gridColor = Color(0xFFFFB74D),
        colors = listOf(
            Color(0xFFE65100),
            Color(0xFFFF6F00),
            Color(0xFFFF9100),
            Color(0xFFFFB74D),
            Color(0xFFFFCC80)
        )
    )
}
```

## Code Organization

```
sample-charts/
├── CLAUDE.md (this file)
├── build.gradle.kts
└── src/
    ├── main/
    │   ├── AndroidManifest.xml
    │   └── kotlin/dev/seenu/prism/sample/charts/
    │       ├── ChartsActivity.kt          # Entry point Activity
    │       ├── screens/
    │       │   └── ChartsPreviewScreen.kt # Main screen
    │       ├── data/
    │       │   ├── ChartTestData.kt       # Test datasets
    │       │   └── ChartThemeVariations.kt # Theme variants
    │       └── ui/
    │           ├── ChartSection.kt        # Helper composable
    │           └── SampleTheme.kt         # Material3 theme
    └── test/
        └── kotlin/dev/seenu/prism/sample/charts/
            ├── ChartsPreviewScreenTest.kt # Screenshot tests
            └── ChartTestDataTest.kt       # Data validation
```

## Usage

This app is launched separately from the main sample app:

```bash
# In Android Studio, select :sample-charts as the launch module
# Or from command line:
./gradlew :sample-charts:installDebug
./adb shell am start -n dev.seenu.prism.sample.charts/.ChartsActivity
```

Use for:

1. **Visual Testing** — Quickly verify chart appearance changes
2. **Theme Development** — Test new theme configurations
3. **Edge Case Verification** — Ensure charts handle empty/single/large datasets
4. **Documentation** — Provide screenshots for README and guides

## Testing

This module has basic Paparazzi screenshot tests:

```kotlin
class ChartsPreviewScreenTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5
    )

    @Test
    fun chartsPreviewScreen_renders() {
        paparazzi.snapshot {
            ChartsPreviewScreen()
        }
    }
}
```

## Links

- Architecture: `docs/architecture.md`
- Adding Chart Type: `docs/adding-chart-type.md`
- Root CLAUDE.md: `../CLAUDE.md`
