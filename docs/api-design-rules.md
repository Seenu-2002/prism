# Prism API Design Rules

This document defines the standards for all public APIs in Prism. Every public class, function, and interface must follow these rules.

---

## KDoc Standards

**Every public API must have comprehensive KDoc.** No exceptions.

### Required Sections

All public declarations must include:

1. **Summary (one-line)** — What this does, not why
2. **Detailed description (multi-line, optional)** — How it works, edge cases, examples
3. **`@param` tags** — For every parameter
4. **`@return` tag** — What the function/property returns
5. **`@throws` tag** — Exceptions thrown (or note if none)
6. **`@see` tag** — Related APIs (optional)
7. **`@sample` tag** — Code example (optional but highly recommended)

### KDoc Template

```kotlin
/**
 * Brief one-sentence description of what this does.
 *
 * Longer explanation if needed, including edge cases,
 * assumptions, and performance characteristics.
 *
 * @param paramName Description of the parameter and its constraints.
 * @param anotherParam Description.
 * @return What the function returns and what it means.
 * @throws ExceptionType When this exception is thrown and why.
 * @see RelatedClass
 * @see relatedFunction
 *
 * @sample dev.seenu.prism.example.ExampleClass.sampleUsage
 */
public fun myFunction(paramName: String, anotherParam: Int): String {
    // ...
}
```

### KDoc Examples

#### Interface

```kotlin
/**
 * Contract for querying the host database and returning chart data.
 *
 * Implementations must execute queries read-only and never modify
 * the host database. All operations are asynchronous using Kotlin Flow.
 *
 * Implementations should validate chart configurations before querying
 * to provide meaningful error messages.
 *
 * @see ChartConfigStore
 * @see SchemaProvider
 * @see PrismResult
 */
public interface AnalyticsDataSource {

    /**
     * Execute a chart query and return the resulting data.
     *
     * The returned Flow emits data whenever the underlying data changes
     * (if supported by the backend). For backends that don't support
     * reactive updates, the Flow emits once.
     *
     * @param config The chart configuration specifying table, columns, and filters.
     * @return A Flow that emits Success with chart data or Error.
     *
     * @sample dev.seenu.prism.sample.AnalyticsDataSourceSample.queryChartExample
     */
    fun queryChart(config: ChartConfig): Flow<PrismResult<ChartData>>

    /**
     * Validate that a chart configuration can be executed.
     *
     * This is a convenience method to check configuration validity before
     * attempting to query. It does not execute the full query, just validates
     * that the table and columns exist.
     *
     * @param config The configuration to validate.
     * @return Success if valid, Error if table/columns don't exist or are incompatible.
     *
     * @see queryChart
     */
    suspend fun validateChartConfig(config: ChartConfig): PrismResult<Unit>
}
```

#### Data Class

```kotlin
/**
 * Represents a single data point in a chart series.
 *
 * @param x The X-axis value.
 * @param y The Y-axis value.
 * @param label Optional label for this point (e.g., date, category name).
 */
public data class Point(
    val x: Float,
    val y: Float,
    val label: String? = null
)
```

#### Sealed Class

```kotlin
/**
 * Universal result wrapper for fallible operations in Prism.
 *
 * All operations that can fail must return this type instead of throwing
 * exceptions. This allows callers to handle errors without try-catch blocks
 * and provides uniform error reporting across modules.
 *
 * Usage:
 * ```kotlin
 * when (val result = dataSource.queryChart(config)) {
 *     is PrismResult.Success -> updateUI(result.data)
 *     is PrismResult.Error -> showError(result.message, result.code)
 * }
 * ```
 *
 * @see PrismException
 */
public sealed class PrismResult<T> {

    /**
     * Successful operation result.
     *
     * @param data The result data.
     */
    public data class Success<T>(val data: T) : PrismResult<T>()

    /**
     * Failed operation result.
     *
     * @param exception The underlying exception that caused the failure.
     * @param code A machine-readable error code (e.g., "TABLE_NOT_FOUND").
     * @param message A human-readable error message.
     */
    public data class Error<T>(
        val exception: PrismException,
        val code: String,
        val message: String
    ) : PrismResult<T>()
}
```

#### Composable

```kotlin
/**
 * A stateless line chart composable for rendering time-series data.
 *
 * This composable is fully stateless and renders deterministically based on
 * its parameters. The parent composable is responsible for managing state
 * and responding to user interactions.
 *
 * The chart automatically scales to fit the provided size, with axes labels
 * and legend positioned according to [theme].
 *
 * @param data The chart data containing axes and data points.
 * @param config The chart configuration (title, labels, filters).
 * @param theme The visual theme controlling colors, fonts, and dimensions.
 * @param modifier Optional Modifier for sizing and positioning.
 * @param onDataPointClick Callback when a user taps on a data point.
 *        The callback is not invoked if [data] is empty.
 * @return A Compose composable.
 *
 * @sample dev.seenu.prism.ui.charts.line.LineChartSample
 *
 * @see PrismBarChart
 * @see PrismPieChart
 * @see ChartTheme
 */
@Composable
public fun PrismLineChart(
    data: ChartData,
    config: ChartConfig,
    theme: ChartTheme,
    modifier: Modifier = Modifier,
    onDataPointClick: (point: ChartData.Point) -> Unit = {}
)
```

---

## Naming Conventions

### Interfaces

**Rule:** No `I` prefix. Use meaningful domain names.

```kotlin
// ✓ CORRECT
interface AnalyticsDataSource
interface ChartConfigStore
interface SchemaProvider

// ✗ WRONG
interface IAnalyticsDataSource
interface IChartConfigStore
interface ISchemaProvider
```

### Implementations

**Rule:** Prefix with backend/platform name if multiple implementations exist. Use `Impl` suffix only as last resort.

```kotlin
// ✓ CORRECT
class RoomAnalyticsDataSource : AnalyticsDataSource
class RoomChartConfigStore : ChartConfigStore
class SqlDelightAnalyticsDataSource : AnalyticsDataSource

// ✗ WRONG
class AnalyticsDataSourceImpl : AnalyticsDataSource
class AnalyticsDataSource2 : AnalyticsDataSource
```

### Composables

**Rule:** Prefix with `Prism`. No suffix like `Screen` unless it's a top-level navigation target.

```kotlin
// ✓ CORRECT
@Composable
fun PrismLineChart(...)

@Composable
fun PrismDashboardScreen(...)  // Top-level screen

@Composable
fun PrismChartCreatorScreen(...)

// ✗ WRONG
@Composable
fun LineChartComposable(...)

@Composable
fun DrawLineChart(...)
```

### ViewModels

**Rule:** `<Feature>ViewModel`, no `Presenter` or `Controller`.

```kotlin
// ✓ CORRECT
class DashboardViewModel : ViewModel()
class ChartCreatorViewModel : ViewModel()

// ✗ WRONG
class DashboardPresenter
class ChartCreatorController
```

### Data Classes

**Rule:** Use noun form, no `Data` suffix unless ambiguous.

```kotlin
// ✓ CORRECT
data class ChartConfig(...)
data class ChartData(...)
data class ChartTheme(...)
data class SchemaInfo(...)

// ✗ WRONG
data class ChartConfigData(...)
data class LineChartDataData(...)
```

### Factory Functions / Builders

**Rule:** Use `create`, `build`, `of`, or suffix with `Factory`.

```kotlin
// ✓ CORRECT
fun chartThemeOf(name: String): ChartTheme
class ChartConfigBuilder
object ChartThemeFactory { fun default(): ChartTheme }

// ✗ WRONG
fun makeChartTheme(name: String)
fun buildTheChart()
```

### Boolean Properties/Functions

**Rule:** Use `is`, `has`, `should`, `can` prefix.

```kotlin
// ✓ CORRECT
val isEmpty: Boolean
fun hasError(): Boolean
val canDelete: Boolean
val isLoading: Boolean

// ✗ WRONG
val empty: Boolean
val error: Boolean
val delete: Boolean
val loading: Boolean
```

### Extension Functions

**Rule:** Place in same file as receiver type if public. Use `Receiver.function` naming in docs.

```kotlin
// ✓ CORRECT (in Prism.kt or Prism+Db.kt)
fun Prism.Companion.init(database: RoomDatabase): Prism

// ✓ CORRECT (in ChartConfig.kt or ChartConfig+Validation.kt)
fun ChartConfig.isValid(): Boolean

// ✗ WRONG
fun initPrism(database: RoomDatabase): Prism
```

---

## Visibility & Packaging

### Public vs Internal

- **Public** — Part of the stable API, documented, backward-compatible
- **Internal** — Implementation detail, not part of stable API, can change

```kotlin
// Public interface — users depend on this
public interface AnalyticsDataSource {
    fun queryChart(config: ChartConfig): Flow<PrismResult<ChartData>>
}

// Internal implementation — users don't use this directly
internal class RoomAnalyticsDataSource(
    private val database: RoomDatabase
) : AnalyticsDataSource {
    // ...
}

// Public factory — users call this
fun Prism.Companion.init(database: RoomDatabase): Prism

// Internal helper — not part of stable API
internal fun parseChartConfig(json: String): ChartConfig
```

### Package Structure

**Rule:** Organize by feature/layer, not by type.

```
// ✓ CORRECT
dev.seenu.prism.model/          // Core models
dev.seenu.prism.datasource/     // Data layer contracts
dev.seenu.prism.db.room/        // Room implementation
dev.seenu.prism.ui/             // UI layer
dev.seenu.prism.ui.charts/      // Chart composables
dev.seenu.prism.ui.charts.line/ // Line chart specifics

// ✗ WRONG
dev.seenu.prism.models/
dev.seenu.prism.interfaces/
dev.seenu.prism.implementations/
dev.seenu.prism.composables/
```

---

## Experimental & Unstable APIs

### `@ExperimentalPrismApi`

Mark unstable or emerging APIs:

```kotlin
/**
 * Experimental API for natural language chart generation.
 * This API is unstable and may change significantly.
 *
 * @see PromptToChartConfig
 */
@RequiresOptIn(
    level = RequiresOptIn.Level.WARNING,
    message = "This API is experimental and may change in future releases."
)
@Retention(AnnotationRetention.BINARY)
public annotation class ExperimentalPrismApi

@ExperimentalPrismApi
public interface PromptToChartConfig {
    suspend fun generate(prompt: String): PrismResult<ChartConfig>
}

// Usage site
@OptIn(ExperimentalPrismApi::class)
fun UserPromptToChart() {
    val generator: PromptToChartConfig = ...
}
```

### Deprecation

Mark APIs for removal:

```kotlin
/**
 * Query chart data synchronously.
 *
 * Deprecated since 1.2.0. Use [queryChart] which returns Flow for
 * reactive updates.
 *
 * This function will be removed in Prism 1.4.0.
 */
@Deprecated(
    message = "Use queryChart() instead, which returns Flow<PrismResult<ChartData>>",
    replaceWith = ReplaceWith("queryChart(config)")
)
public suspend fun queryChartSync(config: ChartConfig): PrismResult<ChartData> {
    var result: PrismResult<ChartData>? = null
    queryChart(config).collect { result = it }
    return result ?: PrismResult.Error(
        exception = PrismException("No result"),
        code = "NO_RESULT",
        message = "Query returned no result"
    )
}
```

**Deprecation Policy:** Deprecated APIs remain for 2 minor versions before removal.

Example:
- Deprecated in 1.2.0 → Removed in 1.4.0

---

## Error Handling

### Sealed Results (Not Exceptions)

**Rule:** All operations that can fail return `PrismResult<T>`, never throw.

```kotlin
// ✓ CORRECT
public interface AnalyticsDataSource {
    fun queryChart(config: ChartConfig): Flow<PrismResult<ChartData>>
}

// Usage
when (val result = dataSource.queryChart(config)) {
    is PrismResult.Success -> updateUI(result.data)
    is PrismResult.Error -> {
        logger.error(result.code, result.message, result.exception)
        showError(result.message)
    }
}

// ✗ WRONG
public interface AnalyticsDataSource {
    fun queryChart(config: ChartConfig): Flow<ChartData>  // No error handling!
}
```

### Exception Classes

Create semantic exception types:

```kotlin
/**
 * Base exception for all Prism errors.
 */
public open class PrismException(
    message: String? = null,
    cause: Throwable? = null
) : RuntimeException(message, cause)

/**
 * Thrown when schema discovery fails.
 */
public class SchemaDiscoveryException(
    message: String? = null,
    cause: Throwable? = null
) : PrismException(message, cause)

/**
 * Thrown when a chart query fails.
 */
public class ChartQueryException(
    message: String? = null,
    cause: Throwable? = null
) : PrismException(message, cause)
```

---

## Function Signatures

### Async Functions

**Rule:** Use suspend for single async operations. Use Flow for streams.

```kotlin
// ✓ CORRECT
// Single async operation
public suspend fun validateChartConfig(config: ChartConfig): PrismResult<Unit>

// Streaming results
public fun queryChart(config: ChartConfig): Flow<PrismResult<ChartData>>

// ✗ WRONG
public fun validateChartConfig(
    config: ChartConfig,
    onSuccess: (Unit) -> Unit,
    onError: (PrismException) -> Unit
)  // Callback hell!

public suspend fun queryChart(config: ChartConfig): ChartData
    // No error handling, no streaming
```

### Optional Parameters

**Rule:** Use default values, not overloads.

```kotlin
// ✓ CORRECT
@Composable
fun PrismLineChart(
    data: ChartData,
    config: ChartConfig,
    theme: ChartTheme,
    modifier: Modifier = Modifier,
    onDataPointClick: (point: ChartData.Point) -> Unit = {}
)

// ✗ WRONG
@Composable
fun PrismLineChart(data: ChartData, config: ChartConfig, theme: ChartTheme)

@Composable
fun PrismLineChart(
    data: ChartData,
    config: ChartConfig,
    theme: ChartTheme,
    modifier: Modifier
)

@Composable
fun PrismLineChart(
    data: ChartData,
    config: ChartConfig,
    theme: ChartTheme,
    modifier: Modifier,
    onDataPointClick: (point: ChartData.Point) -> Unit
)
```

---

## Constants and Enums

### Enums

**Rule:** Use for finite, mutually-exclusive sets.

```kotlin
// ✓ CORRECT
public enum class ChartType {
    LINE,
    BAR,
    PIE,
    SCATTER
}

// ✗ WRONG
public const val CHART_TYPE_LINE = 1
public const val CHART_TYPE_BAR = 2
public const val CHART_TYPE_PIE = 3
```

### Constants

**Rule:** Use `object` for namespaced constants, `const val` for compile-time constants.

```kotlin
// ✓ CORRECT
public object ChartDefaults {
    public const val DEFAULT_ANIMATION_DURATION_MS = 300
    public val defaultTheme = ChartTheme(...)
}

// ✗ WRONG
public const val DEFAULT_CHART_THEME = "..."
public val COLORS = mapOf(...)  // Not namespaced
```

---

## Backward Compatibility

### Adding New Features

- Add new properties as optional with defaults
- Add new functions without breaking existing ones
- Use `@ExperimentalPrismApi` for unstable APIs

### Changing Existing APIs

- Deprecate old API (add `@Deprecated`)
- Provide replacement via `replaceWith` parameter
- Wait 2 minor versions before removal

### Example: Adding a Parameter to a Composable

```kotlin
// v1.0.0
@Composable
fun PrismLineChart(
    data: ChartData,
    config: ChartConfig,
    theme: ChartTheme,
    modifier: Modifier = Modifier
)

// v1.1.0 — Add new parameter with default
@Composable
fun PrismLineChart(
    data: ChartData,
    config: ChartConfig,
    theme: ChartTheme,
    modifier: Modifier = Modifier,
    onDataPointClick: (point: ChartData.Point) -> Unit = {}  // New
)

// v1.2.0 — Deprecate old signature
@Deprecated(
    "Use new signature with onDataPointClick parameter",
    level = DeprecationLevel.WARNING
)
@Composable
fun PrismLineChart(
    data: ChartData,
    config: ChartConfig,
    theme: ChartTheme,
    modifier: Modifier
) {
    PrismLineChart(data, config, theme, modifier, {})
}

// v1.4.0 — Remove old signature entirely
```

---

## Testing Public APIs

### Test Structure

```
src/
├── main/kotlin/dev/seenu/prism/...        // Source
└── test/kotlin/dev/seenu/prism/...        // Tests
```

### Test Naming

```kotlin
// ✓ CORRECT
class AnalyticsDataSourceTest {
    @Test
    fun queryChart_success_returns_chart_data() { ... }

    @Test
    fun queryChart_invalid_table_returns_error() { ... }

    @Test
    fun validateChartConfig_valid_returns_success() { ... }
}

// ✗ WRONG
class TestAnalyticsDataSource {
    @Test
    fun test1() { ... }

    @Test
    fun testQuery() { ... }
}
```

---

## Documentation Examples

### Public Class Example

```kotlin
/**
 * Configuration for rendering a chart.
 *
 * This immutable data class specifies which table/columns to query,
 * chart type, and visual customizations. Instances are serializable
 * and can be persisted for later reuse.
 *
 * @property title The chart title displayed at the top.
 * @property chartType The chart type (Line, Bar, Pie, etc.).
 * @property tableName The database table to query.
 * @property xColumn The column name for X-axis values.
 * @property yColumn The column name for Y-axis values.
 * @property filterExpression Optional WHERE clause filter.
 * @property orderBy Optional ORDER BY clause.
 * @property limit Maximum number of rows to query.
 *
 * @see ChartType
 * @see ChartData
 *
 * @sample dev.seenu.prism.model.ChartConfigSample.createLineChart
 */
@Serializable
public data class ChartConfig(
    public val title: String,
    public val chartType: ChartType,
    public val tableName: String,
    public val xColumn: String,
    public val yColumn: String,
    public val filterExpression: String? = null,
    public val orderBy: String? = null,
    public val limit: Int = 1000
)
```

---

## Summary

| Rule | Example |
|------|---------|
| KDoc on every public API | Required with `@param`, `@return`, `@sample` |
| No `I` prefix for interfaces | `AnalyticsDataSource`, not `IAnalyticsDataSource` |
| Backend name for implementations | `RoomAnalyticsDataSource` |
| `Prism` prefix for composables | `PrismLineChart()` |
| Results over exceptions | Return `PrismResult<T>`, never throw |
| Suspend for async, Flow for streams | Use Kotlin coroutines idioms |
| Public vs Internal visibility | Be explicit about stable vs implementation APIs |
| Deprecation before removal | Deprecated for 2 minor versions |
| Backward compatibility | Breaking changes only in major versions |

