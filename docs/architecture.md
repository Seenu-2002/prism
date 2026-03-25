# Prism Architecture Guide

## Overview

Prism is a modular Android library providing in-app analytics dashboards with a strictly layered architecture. The library is built around a **contract-first** design where `:core` defines all interfaces and the `:db-room` module provides the concrete Room-based implementation.

## Module Responsibilities

### `:core` — Pure Kotlin Contracts & Models

**Responsibility:** Define all public contracts, data models, sealed results, and annotations. Zero Android dependencies.

**Contains:**
- `AnalyticsDataSource` interface — contract for querying chart data from any database
- `ChartConfigStore` interface — contract for persisting/retrieving saved charts
- `SchemaProvider` interface — contract for runtime table/column discovery
- `PrismResult<T>` sealed class — universal error handling wrapper
- `ChartConfig` — serializable chart definition (Kotlin data class or sealed)
- `ChartData` — query result model with axes and data points
- `ChartTheme` — colors, dimensions, fonts for rendering
- `ChartType` enum — Line, Bar, Pie, etc.
- `@PrismEntity` annotation — marks Room entities for schema discovery
- Exception types — `PrismException`, `SchemaDiscoveryException`, etc.

**What MUST NOT be here:**
- Android imports (android.*, androidx.*)
- Database-specific code (Room, SQLite)
- UI/Compose code
- ViewModels or state management

**Who depends on it:** Everyone. This is the foundation.

---

### `:core:processor` — KSP Annotation Processor

**Responsibility:** Generate schema metadata at compile-time from `@PrismEntity` annotations.

**Contains:**
- KSP processor implementation
- Code generation for schema introspection helpers
- Compile-time validation that entities are valid for Prism

**Output:** Generated `PrismSchema` helpers and constants

**What MUST NOT be here:**
- Runtime reflection (everything is compile-time)
- Database queries
- UI code

**Dependency:** Consumes `:core` annotations only

---

### `:db-room` — Room Implementation

**Responsibility:** Implement the three core contracts using Room, manage read-only access to the host database, and maintain an internal config database for saved charts.

**Contains:**
- `RoomAnalyticsDataSource` — implements `AnalyticsDataSource`, reads host DB
- `RoomChartConfigStore` — implements `ChartConfigStore`, persists configs in internal DB
- `RoomSchemaProvider` — implements `SchemaProvider`, uses PRAGMA to discover tables/columns
- `Prism.init(database: RoomDatabase)` — extension function, one-time setup
- Internal `@Entity` classes for config storage (e.g., `SavedChartEntity`)
- Internal DAOs (never exposed publicly)
- `ChartQuery` builder — constructs SQL from `ChartConfig`

**Read-Only Access Model:**
- Reads from host DB via `Query` and `RawQuery`
- Never writes to host DB
- Maintains separate internal config database in app cache/files
- All database operations wrapped in `PrismResult<T>`

**What MUST NOT be here:**
- Chart rendering (that's `:ui-charts`)
- ViewModels or UI logic
- Hard-coded chart configs
- Public Room entities or DAOs

**Dependency:** Implements contracts from `:core`

---

### `:ui-charts` — Stateless Canvas Composables

**Responsibility:** Provide low-level, stateless chart rendering composables. No Material3 dependency. No state management.

**Contains:**
- `PrismLineChart()` — stateless Compose Canvas composable
- `PrismBarChart()` — stateless Compose Canvas composable
- `PrismPieChart()` — stateless Compose Canvas composable
- Canvas rendering logic using `drawLine()`, `drawRect()`, `drawCircle()`, etc.
- Axis rendering, labels, legends
- Theme-driven styling via `ChartTheme`
- `onDataPointClick` callbacks for interactivity

**Signature Example:**
```kotlin
@Composable
fun PrismLineChart(
    data: ChartData,
    config: ChartConfig,
    theme: ChartTheme,
    modifier: Modifier = Modifier,
    onDataPointClick: (dataPoint: ChartData.Point) -> Unit = {}
)
```

**Stateless Design:**
- No internal state (no `mutableStateOf`, no ViewModels)
- No Layout measurement or recomposition-driven calculations
- All values derived from parameters
- Parent composable is responsible for state

**What MUST NOT be here:**
- Material3 (Button, Card, TextField, etc.)
- Feature logic (filtering, sorting)
- ViewModels or state management
- Hard-coded dimensions or colors
- Database queries

**Dependency:** `:core` for data models only

---

### `:ui` — Full Dashboard & Feature Screens

**Responsibility:** Assemble high-level user-facing screens using Material3, coordinate data flow, manage UI state.

**Contains:**
- `PrismDashboardScreen()` — main dashboard with chart list and creation
- `PrismChartCreatorScreen()` — interactive chart builder (table/column picker, config editor)
- `PrismChartDetailScreen()` — full-screen chart view
- ViewModels for each screen (`DashboardViewModel`, `ChartCreatorViewModel`, etc.)
- Material3 components (Button, Card, TextField, TopAppBar, etc.)
- Screen state classes (`DashboardUiState`, etc.)
- Integration of `:ui-charts` composables
- Navigation logic

**ViewModel Responsibilities:**
- Fetch data via injected `AnalyticsDataSource` and `ChartConfigStore`
- Manage UI state (`StateFlow<UiState>`)
- Handle user actions (chart creation, deletion, refresh)
- Transform `PrismResult` to `UiState`

**What MUST NOT be here:**
- Canvas rendering (that's `:ui-charts`)
- Database queries (injected via contracts)
- Hard-coded chart rendering logic
- Internal Room entities

**Dependency:** `:core` (contracts), `:core:processor` (generated helpers), `:db-room` (injected implementations), `:ui-charts` (composables)

---

### `:llm` — Stub for NLP Chart Generation

**Responsibility:** FUTURE — provide natural language → ChartConfig generation.

**Current Status:** Stub module, not implemented.

**Future Interface:**
```kotlin
interface PromptToChartConfig {
    suspend fun generate(prompt: String): PrismResult<ChartConfig>
}
```

---

### `:sample-app` — Full Demo

**Responsibility:** Demonstrate Prism integrated with a real Room database. Test all features end-to-end.

**Contains:**
- Sample Room database schema
- Sample entities
- Sample data seeding
- Full `MainActivity` using `PrismDashboardScreen()`
- Navigation setup
- Dependency injection setup (Hilt recommended)

**What MUST NOT be here:**
- Prism implementation code (only depends on :ui)
- Chart rendering logic
- Core contracts

---

### `:sample-charts` — Chart Component Testing

**Responsibility:** Isolated testing and preview of chart composables without full app complexity.

**Contains:**
- Previews for each chart type
- Edge case data sets
- Theme variations
- Paparazzi screenshot tests

---

## Dependency Graph

```
                    ┌─────────┐
                    │ :sample-app
                    └────┬────┘
                         │
         ┌───────────────┼───────────────┐
         │               │               │
      ┌──▼───┐        ┌──▼──┐      ┌────▼────┐
      │ :ui  │───────▶│:core│◀─────│:db-room │
      └──────┘        └──┬──┘      └─────────┘
         │               │
         │          ┌────▼───────┐
         │          │:core:processor (compile-time only)
         │          └─────────────┘
      ┌──▼────────┐
      │:ui-charts │
      └───────────┘

      :ui-charts ──▶ :core
      :ui ─────────▶ :core, :ui-charts, :db-room
      :db-room ────▶ :core
      :sample-app ──▶ :ui, :db-room
```

**Rules:**
- `:core` has NO upward dependencies
- `:db-room` only depends on `:core`
- `:ui-charts` only depends on `:core`
- `:ui` may depend on `:core`, `:db-room`, `:ui-charts`
- No circular dependencies
- Lower layers know nothing about layers above them

---

## Data Flow Architecture

### Scenario: User Creates a Chart

1. **User Interaction (`:ui`):**
   - User selects table, columns, chart type in `ChartCreatorScreen`
   - `ChartCreatorViewModel` collects: `table`, `xColumn`, `yColumn`, `chartType`

2. **Schema Discovery (`:db-room`):**
   - ViewModel calls `SchemaProvider.getTables()`
   - `RoomSchemaProvider` executes `PRAGMA table_info(tableName)` on host DB
   - Returns `PrismResult<SchemaInfo>`

3. **Config Creation (`:ui`):**
   - ViewModel builds `ChartConfig` with selected parameters
   - Calls `ChartConfigStore.saveConfig(config)`
   - `RoomChartConfigStore` inserts into internal config DB, wraps in `PrismResult`

4. **Data Query (`:db-room`):**
   - UI ViewModel calls `AnalyticsDataSource.queryChart(config)`
   - `RoomAnalyticsDataSource` builds SQL from `ChartConfig`
   - Executes on host DB using `Query.flow()`
   - Returns `Flow<PrismResult<ChartData>>`

5. **Rendering (`:ui-charts`):**
   - UI composes `PrismLineChart(data = chartData, config = config, theme = theme)`
   - Stateless composable renders Canvas based on data

### Data Flow Diagram

```
Room Entity (@PrismEntity)
        │
        ▼
@PrismEntity Annotation
        │
        ▼ (KSP processor at compile-time)
Generated PrismSchema Helpers
        │
        ▼
RoomSchemaProvider.getTables() / getColumns()
        │
        ▼
ChartCreatorViewModel
        │
        ├──▶ ChartConfigStore.saveConfig()
        │
        ├──▶ AnalyticsDataSource.queryChart()
        │
        └──▶ Flow<PrismResult<ChartData>>
             │
             ▼
        PrismLineChart / PrismBarChart / PrismPieChart
             │
             ▼
        Canvas Rendering
```

---

## Error Handling: `PrismResult<T>`

All fallible operations return `PrismResult<T>`, a sealed class:

```kotlin
sealed class PrismResult<T> {
    data class Success<T>(val data: T) : PrismResult<T>()
    data class Error<T>(
        val exception: PrismException,
        val code: String,
        val message: String
    ) : PrismResult<T>()
}
```

**Usage:**
```kotlin
when (val result = dataSource.queryChart(config)) {
    is PrismResult.Success -> updateUiState(result.data)
    is PrismResult.Error -> showError(result.message)
}
```

**No throwing across module boundaries.** All exceptions from lower layers are caught and wrapped in `PrismResult.Error`.

---

## Layer Interaction Rules

### `:core` ↔ Everything
- `:core` exports only: interfaces, enums, data classes, annotations, sealed classes
- `:core` knows nothing about Android, Room, Compose, or other modules
- All interactions via published contracts
- Example: `AnalyticsDataSource` is an interface; implementations are in `:db-room`

### `:db-room` ↔ `:core`
- Implements contracts from `:core`
- No visibility of `:ui` or `:ui-charts`
- All public functions return `PrismResult<T>` or `Flow<PrismResult<T>>`
- Example: `RoomAnalyticsDataSource(roomDatabase)` implements `AnalyticsDataSource`

### `:ui-charts` ↔ `:core`
- Consumes `ChartData`, `ChartConfig`, `ChartTheme` from `:core`
- No visibility of `:ui`, `:db-room`, or ViewModels
- Composables are **100% stateless**
- All rendering logic is deterministic: `f(ChartData, ChartConfig, ChartTheme) → Canvas`

### `:ui` ↔ `:core`, `:db-room`, `:ui-charts`
- Orchestrates data flow
- Owns state via ViewModels
- Calls `AnalyticsDataSource` and `ChartConfigStore` (implementations injected at runtime)
- Composes `:ui-charts` composables
- Example: `DashboardViewModel` injects `AnalyticsDataSource`, collects `ChartData`, passes to `PrismLineChart()`

---

## Extension Points

### Adding a New Chart Type

1. Add variant to `ChartType` enum in `:core`
2. Create `PrismXxxChart()` composable in `:ui-charts`
3. Register in chart factory (`:ui`)
4. Add tests and previews

See `docs/adding-chart-type.md`.

### Adding a New Database Backend

1. Create module `:prism-db-<name>`
2. Implement `AnalyticsDataSource`, `ChartConfigStore`, `SchemaProvider` from `:core`
3. Create `Prism.init()` extension function
4. Ensure same test coverage as `:db-room`

See `docs/adding-db-backend.md`.

### Adding Custom Chart Themes

Extend `ChartTheme` data class or create a factory function:

```kotlin
data class ChartTheme(
    val primaryColor: Color,
    val secondaryColor: Color,
    val backgroundColor: Color,
    val textColor: Color,
    val gridColor: Color,
    val axisLabelSize: TextUnit,
    val padding: Dp
)
```

---

## Performance Considerations

### Database Access
- All host DB queries are **read-only**
- Use `Flow` for reactive updates (not polling)
- Queries should include WHERE clauses and indexes where feasible
- Large result sets are paginated by the chart UI (configurable)

### Canvas Rendering
- Stateless composables allow aggressive recomposition skipping
- Heavy calculations (axis scaling, legend layout) happen once during composition
- Canvas drawing is GPU-accelerated on modern devices

### Memory
- Chart data is immutable and flows through the composition hierarchy
- Internal config DB is kept small (stored in app cache or files)
- No caching in `:db-room` or `:ui-charts` (parent composable manages cache if needed)

---

## Testing Strategy

Each module has specific test patterns:

- **`:core`** — Pure JVM tests, no Android
- **`:core:processor`** — KSP compile-time tests with `kotlin-compile-testing`
- **`:db-room`** — Robolectric with in-memory Room, no device
- **`:ui-charts`** — Paparazzi screenshot tests, Compose UI tests
- **`:ui`** — Paparazzi, Compose UI tests, ViewModel unit tests

See `docs/testing-guidelines.md`.

---

## Versioning & Stability

- **Single version** in `gradle/libs.versions.toml` under `prism-version`
- All artifacts use the same version (e.g., `prism-core:1.0.0`, `prism-ui:1.0.0`)
- Unstable APIs marked with `@ExperimentalPrismApi`
- Deprecated APIs removed after 2 minor versions

See `docs/versioning-publishing.md`.

---

## Summary

Prism's architecture is **strictly layered, contract-first, and stateless at the chart rendering layer**. Data flows upward from the source of truth (`:db-room` reading the host DB), through composed contracts, into stateless composables. Each module has a single responsibility and knows nothing about layers above it. Error handling is uniform via `PrismResult<T>`, and there are no thrown exceptions across module boundaries.
