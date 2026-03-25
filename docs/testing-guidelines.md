# Prism Testing Guidelines

Comprehensive testing ensures reliability and maintainability. This document specifies testing requirements and patterns for each Prism module.

---

## Test Strategy by Module

### `:core` — Pure JVM Unit Tests

**Framework:** JUnit 5 + Kotest

**What to Test:**
- Data class equality and serialization
- Enum variants
- Sealed class pattern matching
- Extension functions
- Validation logic

**What NOT to test:**
- Annotations (those are verified at compile-time by KSP)
- Android-specific APIs (there are none in :core)

**Example Setup:**

```gradle
testImplementation("junit:junit:4.13.2")
testImplementation("io.kotest:kotest-runner-junit5:5.7.0")
testImplementation("io.kotest:kotest-assertions-core:5.7.0")
testImplementation("io.kotest:kotest-property:5.7.0")
testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.7.1")
```

**Test Example:**

```kotlin
package dev.seenu.prism.model

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlinx.serialization.json.Json

class ChartConfigTest : FunSpec({
    context("ChartConfig") {
        test("serializes and deserializes correctly") {
            val original = ChartConfig(
                title = "Revenue by Region",
                chartType = ChartType.LINE,
                tableName = "sales",
                xColumn = "region",
                yColumn = "revenue"
            )

            val json = Json.encodeToString(ChartConfig.serializer(), original)
            val deserialized = Json.decodeFromString(
                ChartConfig.serializer(),
                json
            )

            deserialized shouldBe original
        }

        test("preserves optional fields during serialization") {
            val config = ChartConfig(
                title = "Test",
                chartType = ChartType.BAR,
                tableName = "table",
                xColumn = "x",
                yColumn = "y",
                filterExpression = "WHERE amount > 100",
                orderBy = "date DESC",
                limit = 500
            )

            val json = Json.encodeToString(ChartConfig.serializer(), config)
            val deserialized = Json.decodeFromString(
                ChartConfig.serializer(),
                json
            )

            deserialized.filterExpression shouldBe "WHERE amount > 100"
            deserialized.orderBy shouldBe "date DESC"
            deserialized.limit shouldBe 500
        }

        test("allows default values for optional fields") {
            val config = ChartConfig(
                title = "Test",
                chartType = ChartType.PIE,
                tableName = "t",
                xColumn = "x",
                yColumn = "y"
            )

            config.filterExpression shouldBe null
            config.orderBy shouldBe null
            config.limit shouldBe 1000
        }
    }
})

class PrismResultTest : FunSpec({
    context("PrismResult.Success") {
        test("wraps data correctly") {
            val data = ChartData(
                xAxis = ChartData.Axis("X", listOf(1f, 2f, 3f)),
                yAxis = ChartData.Axis("Y", listOf(1f, 2f, 3f)),
                points = emptyList()
            )
            val result = PrismResult.Success(data)

            (result as? PrismResult.Success)?.data shouldBe data
        }
    }

    context("PrismResult.Error") {
        test("wraps exception correctly") {
            val exception = SchemaDiscoveryException("Table not found")
            val result = PrismResult.Error(
                exception = exception,
                code = "TABLE_NOT_FOUND",
                message = "Could not find table"
            )

            (result as? PrismResult.Error)?.code shouldBe "TABLE_NOT_FOUND"
            (result as? PrismResult.Error)?.exception shouldBe exception
        }

        test("when pattern matching") {
            val result: PrismResult<String> = PrismResult.Error(
                exception = PrismException("test"),
                code = "ERROR",
                message = "Test error"
            )

            var errorHandled = false
            when (result) {
                is PrismResult.Success -> {} // Should not execute
                is PrismResult.Error -> { errorHandled = true }
            }

            errorHandled shouldBe true
        }
    }
})
```

---

### `:core:processor` — KSP Compile-Time Tests

**Framework:** kotlin-compile-testing

**What to Test:**
- Annotation processor generates correct code
- Validates entity structure at compile-time
- Handles edge cases (missing fields, invalid types)

**Dependencies:**

```gradle
testImplementation("com.github.tschuchortdev:kotlin-compile-testing:1.5.0")
testImplementation("dev.zacsweers:ksp-testing:1.1.0")
testImplementation("com.squareup:kotlinpoet:1.15.0")
```

**Test Example:**

```kotlin
package dev.seenu.prism.processor

import com.github.tschuchortdev.compiletesting.KotlinCompilation
import com.github.tschuchortdev.compiletesting.SourceFile
import org.junit.Test
import kotlin.test.assertContains

class PrismEntityProcessorTest {

    @Test
    fun processor_generates_schema_for_simple_entity() {
        val source = SourceFile.kotlin(
            name = "User.kt",
            contents = """
                package dev.seenu.prism.sample

                import androidx.room.Entity
                import androidx.room.PrimaryKey
                import dev.seenu.prism.annotation.PrismEntity

                @PrismEntity
                @Entity
                data class User(
                    @PrimaryKey val id: Int,
                    val name: String,
                    val email: String
                )
            """
        )

        val compilation = KotlinCompilation().apply {
            sources = listOf(source)
            processingOptions = mapOf(
                "ksp.class.path" to PrismEntityProcessor::class.java.protectionDomain.codeSource.location.path
            )
        }

        val result = compilation.compile()

        assert(result.exitCode == KotlinCompilation.ExitCode.OK)
        assertContains(result.generatedFiles, "GeneratedUserSchema")
    }

    @Test
    fun processor_fails_if_entity_missing_primary_key() {
        val source = SourceFile.kotlin(
            name = "BadEntity.kt",
            contents = """
                package dev.seenu.prism.sample

                import androidx.room.Entity
                import dev.seenu.prism.annotation.PrismEntity

                @PrismEntity
                @Entity
                data class BadEntity(
                    val id: Int,
                    val name: String
                )
            """
        )

        val compilation = KotlinCompilation().apply {
            sources = listOf(source)
        }

        val result = compilation.compile()

        assert(result.exitCode == KotlinCompilation.ExitCode.COMPILATION_ERROR)
        assertContains(result.messages, "PrismEntity requires @PrimaryKey")
    }
}
```

---

### `:db-room` — Android Integration Tests

**Frameworks:** JUnit 5, Robolectric (no device), Coroutines Test

**What to Test:**
- Room DAO queries execute correctly
- Schema discovery works
- Config persistence and retrieval
- Error handling for invalid queries
- Concurrent access patterns

**Dependencies:**

```gradle
androidTestImplementation("androidx.room:room-testing:2.5.2")
androidTestImplementation("org.robolectric:robolectric:4.11.1")
testImplementation("androidx.test:runner:1.5.2")
testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.7.1")
```

**In-Memory Database Setup:**

```kotlin
package dev.seenu.prism.db.room

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import org.junit.Before

abstract class RoomTestBase {
    protected lateinit var database: TestRoomDatabase

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            TestRoomDatabase::class.java
        ).build()
    }

    @After
    fun tearDown() {
        database.close()
    }
}
```

**Test Example:**

```kotlin
@RunWith(RobolectricTestRunner::class)
class RoomAnalyticsDataSourceTest : RoomTestBase() {

    private lateinit var dataSource: RoomAnalyticsDataSource

    @Before
    override fun setUp() {
        super.setUp()
        dataSource = RoomAnalyticsDataSource(database)
    }

    @Test
    fun queryChart_success_returns_data() = runTest {
        // Insert test data into host DB
        database.userDao().insert(
            User(id = 1, name = "Alice", salary = 100000f),
            User(id = 2, name = "Bob", salary = 120000f)
        )

        val config = ChartConfig(
            title = "Salaries",
            chartType = ChartType.BAR,
            tableName = "user",
            xColumn = "name",
            yColumn = "salary"
        )

        var result: PrismResult<ChartData>? = null
        dataSource.queryChart(config).collect { result = it }

        result as PrismResult.Success
        assertEquals(2, result.data.points.size)
        assertEquals("Alice", result.data.points[0].label)
        assertEquals(100000f, result.data.points[0].y)
    }

    @Test
    fun queryChart_invalid_table_returns_error() = runTest {
        val config = ChartConfig(
            title = "Invalid",
            chartType = ChartType.LINE,
            tableName = "nonexistent",
            xColumn = "x",
            yColumn = "y"
        )

        var result: PrismResult<ChartData>? = null
        dataSource.queryChart(config).collect { result = it }

        result as PrismResult.Error
        assertEquals("QUERY_FAILED", result.code)
    }

    @Test
    fun validateChartConfig_valid_returns_success() = runTest {
        database.userDao().insert(User(id = 1, name = "Test", salary = 50000f))

        val config = ChartConfig(
            title = "Valid",
            chartType = ChartType.BAR,
            tableName = "user",
            xColumn = "name",
            yColumn = "salary"
        )

        val result = dataSource.validateChartConfig(config)

        result as PrismResult.Success
    }

    @Test
    fun queryChart_with_filter_returns_filtered_data() = runTest {
        database.userDao().insertAll(
            User(id = 1, name = "Alice", salary = 100000f),
            User(id = 2, name = "Bob", salary = 150000f),
            User(id = 3, name = "Charlie", salary = 80000f)
        )

        val config = ChartConfig(
            title = "High Earners",
            chartType = ChartType.BAR,
            tableName = "user",
            xColumn = "name",
            yColumn = "salary",
            filterExpression = "WHERE salary >= 100000"
        )

        var result: PrismResult<ChartData>? = null
        dataSource.queryChart(config).collect { result = it }

        result as PrismResult.Success
        assertEquals(2, result.data.points.size)  // Alice and Bob only
    }
}

@RunWith(RobolectricTestRunner::class)
class RoomChartConfigStoreTest : RoomTestBase() {

    private lateinit var store: RoomChartConfigStore

    @Before
    override fun setUp() {
        super.setUp()
        store = RoomChartConfigStore(database)
    }

    @Test
    fun saveConfig_returns_id() = runTest {
        val config = ChartConfig(
            title = "Test Chart",
            chartType = ChartType.LINE,
            tableName = "users",
            xColumn = "date",
            yColumn = "count"
        )

        val result = store.saveConfig(config)

        result as PrismResult.Success
        assertTrue(result.data.toLongOrNull()!! > 0)
    }

    @Test
    fun getConfig_retrieves_saved_config() = runTest {
        val originalConfig = ChartConfig(
            title = "Sales",
            chartType = ChartType.BAR,
            tableName = "sales",
            xColumn = "region",
            yColumn = "revenue"
        )

        val saveResult = store.saveConfig(originalConfig)
        saveResult as PrismResult.Success
        val configId = saveResult.data

        val getResult = store.getConfig(configId)

        getResult as PrismResult.Success
        assertEquals("Sales", getResult.data.title)
        assertEquals(ChartType.BAR, getResult.data.chartType)
    }

    @Test
    fun deleteConfig_removes_config() = runTest {
        val config = ChartConfig(
            title = "To Delete",
            chartType = ChartType.PIE,
            tableName = "t",
            xColumn = "x",
            yColumn = "y"
        )

        val saveResult = store.saveConfig(config)
        saveResult as PrismResult.Success
        val configId = saveResult.data

        store.deleteConfig(configId)

        val getResult = store.getConfig(configId)
        getResult as PrismResult.Error
        assertEquals("CONFIG_NOT_FOUND", getResult.code)
    }

    @Test
    fun getAllConfigs_returns_all() = runTest {
        repeat(3) { i ->
            store.saveConfig(
                ChartConfig(
                    title = "Chart $i",
                    chartType = ChartType.LINE,
                    tableName = "t",
                    xColumn = "x",
                    yColumn = "y"
                )
            )
        }

        var result: PrismResult<List<ChartConfig>>? = null
        store.getAllConfigs().collect { result = it }

        result as PrismResult.Success
        assertEquals(3, result.data.size)
    }
}

@RunWith(RobolectricTestRunner::class)
class RoomSchemaProviderTest : RoomTestBase() {

    private lateinit var schemaProvider: RoomSchemaProvider

    @Before
    override fun setUp() {
        super.setUp()
        schemaProvider = RoomSchemaProvider(database)
    }

    @Test
    fun getTables_returns_all_tables() = runTest {
        database.userDao().insert(User(1, "Test", 50000f))

        val result = schemaProvider.getTables()

        result as PrismResult.Success
        val tableNames = result.data.map { it.name }
        assertContains(tableNames, "user")
        assertContains(tableNames, "saved_chart_config")
    }

    @Test
    fun getColumns_returns_columns_for_table() = runTest {
        val result = schemaProvider.getColumns("user")

        result as PrismResult.Success
        val columnNames = result.data.map { it.name }
        assertContains(columnNames, "id")
        assertContains(columnNames, "name")
        assertContains(columnNames, "salary")
    }

    @Test
    fun getColumns_invalid_table_returns_error() = runTest {
        val result = schemaProvider.getColumns("nonexistent")

        result as PrismResult.Error
        assertEquals("COLUMN_ERROR", result.code)
    }
}
```

---

### `:ui-charts` — Compose UI & Screenshot Tests

**Frameworks:** Paparazzi, Compose UI Tests

**What to Test:**
- Composables render correctly (visual regression via Paparazzi)
- Composables handle edge cases (empty data, single point, large dataset)
- Data point click callbacks fire
- Theme variations render correctly

**Dependencies:**

```gradle
testImplementation("app.cash.paparazzi:paparazzi:1.3.0")
androidTestImplementation("androidx.compose.ui:ui-test-junit4:1.5.0")
```

**Paparazzi Screenshot Test:**

```kotlin
package dev.seenu.prism.ui.charts.line

import androidx.compose.ui.unit.dp
import app.cash.paparazzi.Paparazzi
import dev.seenu.prism.model.ChartData
import dev.seenu.prism.model.ChartConfig
import dev.seenu.prism.model.ChartType
import org.junit.Rule
import org.junit.Test

class PrismLineChartTest {
    @get:Rule
    val paparazzi = Paparazzi()

    @Test
    fun line_renders_with_normal_data() {
        val data = ChartData(
            xAxis = ChartData.Axis("Time", listOf(1f, 2f, 3f, 4f, 5f)),
            yAxis = ChartData.Axis("Value", listOf(10f, 20f, 15f, 25f, 30f)),
            points = listOf(
                ChartData.Point(1f, 10f, "Jan"),
                ChartData.Point(2f, 20f, "Feb"),
                ChartData.Point(3f, 15f, "Mar"),
                ChartData.Point(4f, 25f, "Apr"),
                ChartData.Point(5f, 30f, "May")
            )
        )
        val config = ChartConfig(
            title = "Monthly Revenue",
            chartType = ChartType.LINE,
            tableName = "sales",
            xColumn = "month",
            yColumn = "revenue"
        )

        paparazzi.snapshot {
            PrismLineChart(
                data = data,
                config = config,
                theme = LineChartDefaults.theme(),
                modifier = Modifier.size(400.dp, 300.dp)
            )
        }
    }

    @Test
    fun line_renders_with_single_point() {
        val data = ChartData(
            xAxis = ChartData.Axis("X", listOf(1f)),
            yAxis = ChartData.Axis("Y", listOf(5f)),
            points = listOf(ChartData.Point(1f, 5f, "Single"))
        )
        val config = ChartConfig(
            title = "Single Point",
            chartType = ChartType.LINE,
            tableName = "t",
            xColumn = "x",
            yColumn = "y"
        )

        paparazzi.snapshot {
            PrismLineChart(
                data = data,
                config = config,
                theme = LineChartDefaults.theme(),
                modifier = Modifier.size(400.dp, 300.dp)
            )
        }
    }

    @Test
    fun line_renders_with_large_dataset() {
        val points = (0..100).map {
            ChartData.Point(x = it.toFloat(), y = (Math.random() * 100).toFloat())
        }
        val data = ChartData(
            xAxis = ChartData.Axis("Index", values = (0..100).map { it.toFloat() }),
            yAxis = ChartData.Axis("Value", values = points.map { it.y }),
            points = points
        )
        val config = ChartConfig(
            title = "Large Dataset",
            chartType = ChartType.LINE,
            tableName = "t",
            xColumn = "x",
            yColumn = "y"
        )

        paparazzi.snapshot {
            PrismLineChart(
                data = data,
                config = config,
                theme = LineChartDefaults.theme(),
                modifier = Modifier.size(400.dp, 300.dp)
            )
        }
    }

    @Test
    fun line_renders_with_custom_theme() {
        val data = ChartData(
            xAxis = ChartData.Axis("X", listOf(1f, 2f, 3f)),
            yAxis = ChartData.Axis("Y", listOf(1f, 2f, 3f)),
            points = listOf(
                ChartData.Point(1f, 1f),
                ChartData.Point(2f, 2f),
                ChartData.Point(3f, 3f)
            )
        )
        val config = ChartConfig(
            title = "Custom Theme",
            chartType = ChartType.LINE,
            tableName = "t",
            xColumn = "x",
            yColumn = "y"
        )

        paparazzi.snapshot {
            PrismLineChart(
                data = data,
                config = config,
                theme = LineChartDefaults.theme(
                    primaryColor = Color.Red,
                    gridColor = Color.Gray,
                    backgroundColor = Color.LightGray
                ),
                modifier = Modifier.size(400.dp, 300.dp)
            )
        }
    }

    @Test
    fun line_renders_empty_data() {
        val data = ChartData(
            xAxis = ChartData.Axis("X", emptyList()),
            yAxis = ChartData.Axis("Y", emptyList()),
            points = emptyList()
        )
        val config = ChartConfig(
            title = "No Data",
            chartType = ChartType.LINE,
            tableName = "t",
            xColumn = "x",
            yColumn = "y"
        )

        paparazzi.snapshot {
            PrismLineChart(
                data = data,
                config = config,
                theme = LineChartDefaults.theme(),
                modifier = Modifier.size(400.dp, 300.dp)
            )
        }
    }
}
```

**Compose UI Test:**

```kotlin
@RunWith(AndroidJUnit4::class)
class PrismLineChartInteractionTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun line_invokes_onDataPointClick() {
        var clickedPoint: ChartData.Point? = null
        val data = ChartData(
            xAxis = ChartData.Axis("X", listOf(1f, 2f, 3f)),
            yAxis = ChartData.Axis("Y", listOf(1f, 2f, 3f)),
            points = listOf(
                ChartData.Point(1f, 1f, "A"),
                ChartData.Point(2f, 2f, "B"),
                ChartData.Point(3f, 3f, "C")
            )
        )

        composeTestRule.setContent {
            PrismLineChart(
                data = data,
                config = ChartConfig(
                    title = "Test",
                    chartType = ChartType.LINE,
                    tableName = "t",
                    xColumn = "x",
                    yColumn = "y"
                ),
                theme = LineChartDefaults.theme(),
                onDataPointClick = { point -> clickedPoint = point }
            )
        }

        composeTestRule.onRoot().performTouchInput { click(Offset(100f, 100f)) }

        assertNotNull(clickedPoint)
        assertEquals("A", clickedPoint?.label)
    }
}
```

---

### `:ui` — ViewModel & Screen Tests

**Frameworks:** Paparazzi, Compose UI Tests, JUnit 5

**What to Test:**
- ViewModel collects data and emits UI state
- Screens render correctly with different states (loading, success, error)
- User interactions trigger ViewModel actions
- Navigation events fire

**Paparazzi Screen Test:**

```kotlin
class DashboardScreenTest {
    @get:Rule
    val paparazzi = Paparazzi()

    @Test
    fun dashboard_renders_loading_state() {
        paparazzi.snapshot {
            DashboardScreen(
                uiState = DashboardUiState.Loading
            )
        }
    }

    @Test
    fun dashboard_renders_success_state() {
        val chartConfigs = listOf(
            ChartConfig(
                title = "Sales",
                chartType = ChartType.LINE,
                tableName = "sales",
                xColumn = "date",
                yColumn = "amount"
            ),
            ChartConfig(
                title = "Users",
                chartType = ChartType.BAR,
                tableName = "users",
                xColumn = "country",
                yColumn = "count"
            )
        )

        paparazzi.snapshot {
            DashboardScreen(
                uiState = DashboardUiState.Success(chartConfigs)
            )
        }
    }

    @Test
    fun dashboard_renders_error_state() {
        paparazzi.snapshot {
            DashboardScreen(
                uiState = DashboardUiState.Error("Failed to load charts")
            )
        }
    }
}
```

**ViewModel Unit Test:**

```kotlin
class DashboardViewModelTest {
    @get:Rule
    val dispatcherRule = StandardTestDispatcher()

    @Test
    fun loadCharts_emits_success() = runTest {
        val mockStore = mockk<ChartConfigStore>()
        coEvery { mockStore.getAllConfigs() } returns flow {
            emit(
                PrismResult.Success(
                    listOf(
                        ChartConfig(
                            title = "Chart 1",
                            chartType = ChartType.LINE,
                            tableName = "t",
                            xColumn = "x",
                            yColumn = "y"
                        )
                    )
                )
            )
        }

        val viewModel = DashboardViewModel(mockStore)

        val state = viewModel.uiState.first()

        state as DashboardUiState.Success
        assertEquals(1, state.configs.size)
        assertEquals("Chart 1", state.configs[0].title)
    }

    @Test
    fun loadCharts_emits_error() = runTest {
        val mockStore = mockk<ChartConfigStore>()
        coEvery { mockStore.getAllConfigs() } returns flow {
            emit(
                PrismResult.Error(
                    exception = PrismException("DB error"),
                    code = "DB_ERROR",
                    message = "Cannot access database"
                )
            )
        }

        val viewModel = DashboardViewModel(mockStore)

        val state = viewModel.uiState.first()

        state as DashboardUiState.Error
        assertEquals("Cannot access database", state.message)
    }
}
```

---

## Test Naming Convention

**Format:** `should_<expectedBehavior>_when_<condition>`

```kotlin
// ✓ CORRECT
fun queryChart_success_returns_chart_data() { }
fun queryChart_invalid_table_returns_error() { }
fun saveConfig_with_null_title_returns_error() { }
fun line_renders_with_large_dataset() { }
fun dashboard_emits_success_state_when_configs_loaded() { }

// ✗ WRONG
fun test1() { }
fun testQuery() { }
fun lineChart() { }
fun renderChart() { }
```

---

## Coverage Requirements

| Module | Min Coverage |
|--------|-------------|
| `:core` | 100% (contracts are critical) |
| `:core:processor` | 100% (compile-time correctness is essential) |
| `:db-room` | 90%+ (all public functions and error paths) |
| `:ui-charts` | 90%+ (visual rendering + interaction logic) |
| `:ui` | 85%+ (ViewModels and screen composition) |
| `:llm` | 80%+ (stub, minimal coverage acceptable) |

Check coverage:

```bash
./gradlew jacocoTestReport
# Report: build/reports/jacoco/html/index.html
```

---

## Mock & Stub Guidelines

- Use `mockk` for Kotlin unit tests (more idiomatic than Mockito)
- Mock interfaces from `:core`, not implementations
- Stub test data with sensible defaults
- Never mock time-dependent code; use `TestDispatchers`

```kotlin
// ✓ CORRECT
@Test
fun queryChart_success() = runTest {
    val mockDataSource = mockk<AnalyticsDataSource>()
    coEvery { mockDataSource.queryChart(any()) } returns flow {
        emit(PrismResult.Success(testChartData))
    }

    // ... test ViewModel that uses mockDataSource
}

// ✗ WRONG
@Test
fun queryChart_success() {
    Thread.sleep(1000)  // ugh, don't do this
    // Test that doesn't use mocks or test dispatchers
}
```

---

## Test Data Factories

Create reusable test data:

```kotlin
// In test source set
object TestDataFactory {
    fun createChartData(
        numPoints: Int = 5,
        xMin: Float = 1f,
        xMax: Float = 5f,
        yMin: Float = 1f,
        yMax: Float = 100f
    ): ChartData {
        val points = (0 until numPoints).map {
            val x = xMin + (xMax - xMin) * it / numPoints
            val y = yMin + (yMax - yMin) * Math.random().toFloat()
            ChartData.Point(x, y, "P$it")
        }
        return ChartData(
            xAxis = ChartData.Axis("X", points.map { it.x }),
            yAxis = ChartData.Axis("Y", points.map { it.y }),
            points = points
        )
    }

    fun createChartConfig(
        title: String = "Test Chart",
        chartType: ChartType = ChartType.LINE,
        tableName: String = "test_table",
        xColumn: String = "x",
        yColumn: String = "y"
    ) = ChartConfig(
        title = title,
        chartType = chartType,
        tableName = tableName,
        xColumn = xColumn,
        yColumn = yColumn
    )
}

// Usage
@Test
fun test_something() {
    val data = TestDataFactory.createChartData(numPoints = 10)
    val config = TestDataFactory.createChartConfig(title = "Sales")
    // ... test
}
```

---

## Performance Testing

For performance-sensitive code (chart rendering, large queries):

```kotlin
@Test
fun lineChart_renders_large_dataset_within_sla() {
    val largeData = TestDataFactory.createChartData(numPoints = 10000)
    val config = TestDataFactory.createChartConfig()

    val startTime = System.currentTimeMillis()
    composeTestRule.setContent {
        PrismLineChart(data = largeData, config = config, theme = theme)
    }
    val renderTime = System.currentTimeMillis() - startTime

    assertTrue(renderTime < 500)  // SLA: render in <500ms
}
```

---

## CI/CD Integration

Add to CI pipeline:

```bash
# Run all tests
./gradlew test androidTest

# Generate coverage report
./gradlew jacocoTestReport

# Verify coverage thresholds
./gradlew jacocoTestCoverageVerification
```

Example GitHub Actions workflow:

```yaml
name: Tests

on: [push, pull_request]

jobs:
  test:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v3
      - uses: actions/setup-java@v3
        with:
          java-version: 17
      - run: ./gradlew test
      - run: ./gradlew androidTest
      - run: ./gradlew jacocoTestReport
      - uses: codecov/codecov-action@v3
        with:
          files: ./build/reports/jacoco/test/jacocoTestReport.xml
```

---

## Summary

- **`:core`** — Pure JVM + Kotest, 100% coverage
- **`:core:processor`** — kotlin-compile-testing, 100% coverage
- **`:db-room`** — Robolectric + in-memory Room, 90%+ coverage
- **`:ui-charts`** — Paparazzi + Compose UI tests, 90%+ coverage
- **`:ui`** — Paparazzi + Compose UI tests + ViewModels, 85%+ coverage

All test names follow `should_<behavior>_when_<condition>` pattern. Mock interfaces, not implementations. Use test data factories for reusable data.
