# :core — Pure Kotlin Contracts & Models

## Single Responsibility

Define all public contracts, data models, sealed result types, annotations, and exceptions for Prism. Be the single source of truth for cross-module communication. Zero Android dependencies.

## Dependencies

- Kotlin stdlib only
- kotlinx.serialization (for model serialization)
- No Android libraries
- No Room, Jetpack, or Compose

## Dependents

- All other modules depend on `:core`
- `:core:processor` consumes annotations
- `:db-room`, `:ui-charts`, `:ui` implement/use contracts

## What's in This Module

### Public Contracts (Interfaces)

- `AnalyticsDataSource` — query host database for chart data
- `ChartConfigStore` — persist/retrieve saved chart configurations
- `SchemaProvider` — runtime table/column discovery

### Public Models (Data Classes)

- `ChartConfig` — chart definition (table, columns, filters, type)
- `ChartData` — query result with axes and data points
- `ChartData.Point` — single (x, y) data point
- `ChartData.Axis` — axis metadata (label, values)
- `ChartTheme` — visual styling (colors, fonts, dimensions)
- `SchemaInfo` — discovered table/column metadata
- `SchemaInfo.Table` — table info (name, row count)
- `SchemaInfo.Column` — column info (name, type, nullable)

### Public Enums

- `ChartType` — chart type variants (LINE, BAR, PIE, SCATTER, etc.)

### Sealed Result Type

- `PrismResult<T>` — Success<T> or Error<T> for all fallible operations

### Exceptions

- `PrismException` — base exception for all Prism errors
- `SchemaDiscoveryException` — when schema introspection fails
- `ChartQueryException` — when chart query fails
- `ConfigSerializationException` — when config serialization fails

### Annotations

- `@PrismEntity` — mark Room entities for schema discovery
- `@ExperimentalPrismApi` — mark unstable APIs

## What MUST NOT be in This Module

- Android imports (no `android.*`, `androidx.*`)
- Database-specific code (no Room, SQLite, SQL queries)
- UI/Compose code (no `androidx.compose.*`)
- Implementation details (e.g., `RoomAnalyticsDataSource` goes in `:db-room`)
- Hard-coded values or configuration
- HTTP/network code
- File I/O (that's a backend concern)

## Module Conventions

### Visibility

All public APIs must have comprehensive KDoc:
- Summary sentence
- Detailed description if needed
- `@param` tags for all parameters
- `@return` tag describing output
- `@throws` tag for exceptions (or note if none)
- `@sample` tag pointing to example code
- `@see` tags for related APIs

Example:
```kotlin
/**
 * Serializable chart configuration specifying query and rendering options.
 *
 * @param title The chart title displayed at the top.
 * @param chartType The chart type (Line, Bar, Pie, etc.).
 * @param tableName The database table to query.
 * @param xColumn The column name for X-axis values.
 * @param yColumn The column name for Y-axis values.
 */
@Serializable
data class ChartConfig(
    val title: String,
    val chartType: ChartType,
    val tableName: String,
    val xColumn: String,
    val yColumn: String,
    // optional fields...
)
```

### Serialization

All data classes that may be persisted must be `@Serializable` with kotlinx.serialization:

```kotlin
@Serializable
data class ChartConfig(...)

@Serializable
data class ChartData(...)
```

### Sealed Classes

Use sealed classes for fixed-set algebraic types:

```kotlin
public sealed class PrismResult<T> {
    public data class Success<T>(val data: T) : PrismResult<T>()
    public data class Error<T>(
        val exception: PrismException,
        val code: String,
        val message: String
    ) : PrismResult<T>()
}
```

### Enums

Use enums for finite, mutually-exclusive sets:

```kotlin
public enum class ChartType {
    LINE,
    BAR,
    PIE,
    SCATTER,
    AREA
}
```

### No Implementations

This module defines **what** modules must implement, not **how**:

```kotlin
// ✓ CORRECT - interface only
public interface AnalyticsDataSource {
    fun queryChart(config: ChartConfig): Flow<PrismResult<ChartData>>
}

// ✗ WRONG - implementation goes in :db-room
// public class RoomAnalyticsDataSource : AnalyticsDataSource { }
```

### Immutability

Prefer immutable data classes and sealed classes:

```kotlin
// ✓ CORRECT
data class ChartConfig(
    val title: String,
    val chartType: ChartType,
    // ...
)

// ✗ WRONG
class ChartConfig {
    var title: String = ""
    var chartType: ChartType = LINE
}
```

## Testing

**Framework:** JUnit 5 + Kotest

**Test Coverage:** 100% (contracts are critical)

**What to Test:**
- Data class serialization/deserialization
- Enum variants and pattern matching
- Sealed class structure
- Extension functions on core types

**Location:** `src/test/kotlin/dev/seenu/prism/...`

**Example:**
```kotlin
class ChartConfigTest : FunSpec({
    test("serializes and deserializes correctly") {
        val config = ChartConfig(
            title = "Sales",
            chartType = ChartType.LINE,
            tableName = "sales",
            xColumn = "date",
            yColumn = "amount"
        )
        val json = Json.encodeToString(ChartConfig.serializer(), config)
        val deserialized = Json.decodeFromString(ChartConfig.serializer(), json)
        deserialized shouldBe config
    }
})
```

## Code Organization

```
core/
├── CLAUDE.md (this file)
├── build.gradle.kts
└── src/
    ├── main/kotlin/dev/seenu/prism/
    │   ├── annotation/           # @PrismEntity, @ExperimentalPrismApi
    │   ├── datasource/           # AnalyticsDataSource, ChartConfigStore
    │   ├── exception/            # PrismException, SchemaDiscoveryException
    │   ├── model/                # ChartConfig, ChartData, ChartTheme
    │   ├── result/               # PrismResult sealed class
    │   ├── schema/               # SchemaProvider, SchemaInfo
    │   └── ...
    └── test/kotlin/dev/seenu/prism/
        ├── model/                # Model tests
        ├── result/               # Result tests
        └── ...
```

## Adding New APIs to :core

Before adding a new public API:

1. **Check dependency rules** — Will this create upward dependency?
2. **Write KDoc first** — What's the contract? What are the use cases?
3. **Define as interface if** — Multiple backends will implement it
4. **Define as model if** — Data that flows between modules
5. **Add to package** — Follow existing organization
6. **Add tests** — 100% coverage required
7. **Update docs** — Reference in `docs/api-design-rules.md` if it's a new pattern

## Links

- Architecture: `docs/architecture.md`
- API Design: `docs/api-design-rules.md`
- Testing: `docs/testing-guidelines.md`
- Root CLAUDE.md: `../CLAUDE.md`
