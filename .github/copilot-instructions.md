# Prism — Copilot Instructions

Prism is an open-source Android library providing in-app analytics dashboards over Room databases, with zero backend dependency. Contract-first, strictly layered architecture.

## Build & Test Commands

```bash
# Build all modules
./gradlew build

# Run all tests
./gradlew test androidTest

# Test a single module
./gradlew :core:test
./gradlew :db-room:test
./gradlew :ui-charts:test
./gradlew :ui:test

# Run a single test class
./gradlew :core:test --tests "dev.seenu.prism.model.ChartConfigTest"

# Paparazzi screenshot tests (ui-charts, ui)
./gradlew :ui-charts:verifyPaparazziDebug   # verify snapshots match
./gradlew :ui-charts:recordPaparazziDebug   # regenerate golden images after rendering changes

# Full pre-release verification
./gradlew clean build test androidTest jacocoTestReport
```

## Module Architecture

```
:sample-app / :sample-charts
        ↓
      :ui   ──────────────→  :ui-charts
        ↓                         ↓
    :db-room ────────────→  :core (contracts, models, sealed results)
                                  ↑
                        :core:processor (KSP, compile-time only)
```

**Strict dependency rule:** Lower layers know nothing about layers above them. `:core` has zero Android imports.

| Module | Purpose |
|--------|---------|
| `:core` | Pure Kotlin contracts, models, annotations, `PrismResult`. No Android. |
| `:core:processor` | KSP processor generating schema metadata from `@PrismEntity` |
| `:db-room` | Room implementation of core contracts; manages internal config DB |
| `:ui-charts` | Stateless Compose Canvas charts (no Material3, no ViewModels) |
| `:ui` | Dashboard/creator/detail screens with Material3 and ViewModels |
| `:llm` | Stub — future NL → `ChartConfig` generation |

## Non-Negotiable Rules

1. **No upward dependencies** — `:core` knows nothing about `:db-room` or `:ui`. Enforce at every edit.
2. **Sealed results, never throw** — all fallible ops return `PrismResult<T>`. No exceptions across module boundaries.
3. **Coroutines + Flow everywhere** — `suspend` for single async ops, `Flow` for streams. No callbacks.
4. **KDoc on every public API** — `@param`, `@return`, `@throws`, `@sample`, `@see` where applicable.
5. **Stateless charts** — `:ui-charts` composables are pure functions of `(ChartData, ChartConfig, ChartTheme)`. Business/selection state is hoisted to the parent; only ephemeral interaction state (zoom, scrub) lives inside via `remember`.

## Key Interfaces (all in `:core`)

```kotlin
interface AnalyticsDataSource {
    fun queryChart(config: ChartConfig): Flow<PrismResult<ChartData>>
    suspend fun validateChartConfig(config: ChartConfig): PrismResult<Unit>
}

interface ChartConfigStore   // persist/retrieve saved ChartConfigs
interface SchemaProvider     // runtime table/column discovery via PRAGMA

sealed class PrismResult<T> {
    data class Success<T>(val data: T) : PrismResult<T>()
    data class Error<T>(val exception: PrismException, val code: String, val message: String) : PrismResult<T>()
}
```

## Naming Conventions

| What | Convention | Example |
|------|-----------|---------|
| Interfaces | No `I` prefix | `AnalyticsDataSource` |
| Implementations | Backend-prefix, not `Impl` suffix | `RoomAnalyticsDataSource` |
| Public composables | `Prism` prefix | `PrismLineChart()`, `PrismDashboardScreen()` |
| ViewModels | `<Feature>ViewModel` | `DashboardViewModel` |
| UI state | Sealed class, `<Feature>UiState` | `DashboardUiState` |
| Boolean props | `is`/`has`/`can`/`should` prefix | `isEmpty`, `canDelete` |
| Factory functions | `create`, `build`, `of`, or `Factory` suffix | `chartThemeOf()` |

## Package Structure

Organized by feature/layer, not by type:

```
dev.seenu.prism.model/          // core models
dev.seenu.prism.datasource/     // contracts
dev.seenu.prism.db.room/        // Room implementations (internal)
dev.seenu.prism.ui/             // screens and ViewModels
dev.seenu.prism.ui.charts/      // chart composables
dev.seenu.prism.ui.charts.line/ // per-chart-type internals
```

## Module-Specific Conventions

### `:core`
- All data classes that cross module boundaries must be `@Serializable` (kotlinx.serialization).
- All models are **immutable** (`val` only, `data class`).
- Interfaces are contracts only — no implementation code here.

### `:db-room`
- Only `Prism.init(database: RoomDatabase)` is `public`; all implementations are `internal`.
- **Never write to the host database.** Use `Query`/`RawQuery` for reads only.
- Prism's internal config DB is a separate Room database (stored in app cache).
- Always use parameterized queries (`SimpleSQLiteQuery(sql, args)`) — never string-concatenate user values into SQL.

### `:ui-charts`
- **No Material3.** Only `androidx.compose.ui`, `foundation`, and `ui-graphics`.
- All visual properties come from `ChartTheme` — no hardcoded colors, dimensions, or font sizes (exception: tooltip internal padding in `common/TooltipRenderer.kt`).
- Chart composable signature: `(data, modifier, theme, selectedDataPoint, onDataPointClick)`.
- Drawing order: background → grid → data elements → axes → labels → selection highlight → tooltip → legend.
- When `n == 1`, the single element must be centered in the plot area.
- Scrollable layout: use `minBarWidth`/`minPointSpacing` theme props; pin Y-axis panel and scroll only the data canvas.
- **Feature Demo Rule:** every new chart feature must be exercisable in `:sample-charts`.
- Paparazzi golden images under `src/test/snapshots/` are committed with `git add -f`; regenerate with `recordPaparazziDebug` after any rendering change.

### `:ui`
- ViewModels inject `:core` contracts, never `:db-room` concrete types.
- UI state is always a sealed class with `Loading`, `Success`, `Error` variants.
- Expose state as `StateFlow<UiState>` from ViewModels; collect in composables.
- Pass only `data` and `theme` to `:ui-charts` composables — never ViewModels or lambdas that bypass the contract.
- Navigation routes are sealed classes in `PrismRoute`.

## Adding a New Chart Type (summary)

1. Add variant to `ChartType` enum in `:core`
2. Create `Prism<Type>Chart()` composable + `<Type>Renderer` + `<Type>Defaults` in `:ui-charts`
3. Add Paparazzi tests: standard, empty data, single point, custom theme
4. Register in `:ui` chart factory
5. Add demo in `:sample-charts` (required — see Feature Demo Rule)

See `docs/adding-chart-type.md` for the full guide.

## Testing Frameworks by Module

| Module | Framework |
|--------|-----------|
| `:core` | JUnit 5 + Kotest (`FunSpec` style) |
| `:core:processor` | `kotlin-compile-testing` |
| `:db-room` | JUnit 5 + Robolectric + in-memory Room + Turbine + Kotest |
| `:ui-charts` | JUnit 5 + Paparazzi + Compose UI Test |
| `:ui` | JUnit 5 + Paparazzi + Compose UI Test + MockK |

Test naming: `fun methodName_condition_expectedBehavior()` (e.g., `queryChart_invalidTable_returnsError`).

## Versioning

- Single version for all artifacts in `gradle/libs.versions.toml` under `prism-version`.
- Unstable APIs: `@ExperimentalPrismApi`.
- Deprecation policy: deprecated at version N, removed at N+2 (minor versions).
- Group ID: `dev.seenu.prism`

## Reference Docs

| Task | Read |
|------|------|
| Architecture & dependency rules | `docs/architecture.md` |
| Adding a chart type | `docs/adding-chart-type.md` |
| Adding a DB backend | `docs/adding-db-backend.md` |
| Public API standards | `docs/api-design-rules.md` |
| Testing patterns | `docs/testing-guidelines.md` |
| Releasing & publishing | `docs/versioning-publishing.md` |
| Module-specific rules | `<module>/CLAUDE.md` |
