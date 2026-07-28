# :ui — Dashboard, Creator, and Detail Screens

## Single Responsibility

Assemble high-level user-facing screens using Material3. Coordinate data flow, manage UI state via ViewModels, and integrate chart composables.

## Dependencies

- `:core` (contracts and models)
- `:ui-charts` (stateless chart composables)
- `:db-room` (for Prism singleton access via injected contracts)
- `androidx.compose.material3:material3`
- `androidx.compose.foundation:foundation`
- `androidx.lifecycle:lifecycle-viewmodel-compose`
- `androidx.navigation:navigation-compose`
- Kotlin coroutines

## Dependents

- `:sample-app` (uses screens via `PrismNavHost`)

## What's in This Module

### Public Screens (Composables)

- `PrismDashboardScreen()` — main dashboard with grid of saved charts and creation FAB
- `PrismChartCreatorScreen()` — interactive chart builder (table/column picker, config editor)
- `PrismChartDetailScreen()` — full-screen chart view with drilldown support
- `PrismNavHost()` — self-contained navigation between all three screens

### Public Theme

- `PrismTheme()` — Material3 wrapper that includes `ChartTheme` for child charts

### Internal ViewModels

- `DashboardViewModel` — state for dashboard (list of configs, loading, errors)
- `ChartCreatorViewModel` — state for chart builder (schema, config in progress)
- `ChartDetailViewModel` — state for detail view (selected chart, drilldown level)

### Internal State Classes

- `DashboardUiState` — UI state for dashboard (sealed Success/Loading/Error)
- `ChartCreatorUiState` — UI state for creator
- `ChartDetailUiState` — UI state for detail

### Internal Screen Implementations

- `DashboardScreenImpl()` — composable implementing dashboard layout
- `ChartCreatorScreenImpl()` — composable implementing creator flow
- `ChartDetailScreenImpl()` — composable implementing detail view

## What MUST NOT be in This Module

- Custom chart Canvas drawing (that's `:ui-charts`)
- Direct database queries (always via injected `:core` contracts)
- Room entities, DAOs, or database classes (belongs in `:db-room`)
- Pure business logic (belongs in `:core`)
- Internal Prism database setup (belongs in `:db-room`)

## Module Conventions

### ViewModel Pattern

Every screen has a corresponding ViewModel:

```kotlin
/**
 * ViewModel for the dashboard screen.
 *
 * Manages loading and displaying saved chart configurations,
 * handling chart creation/deletion actions, and error states.
 */
class DashboardViewModel(
    private val configStore: ChartConfigStore,
    private val dataSource: AnalyticsDataSource,
    private val schemaProvider: SchemaProvider
) : ViewModel() {
    // Dependencies injected (provided by Prism singleton or DI framework)

    private val _uiState = MutableStateFlow<DashboardUiState>(DashboardUiState.Loading)
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            // Load initial configs
            loadCharts()
        }
    }

    fun deleteChart(chartId: String) {
        viewModelScope.launch {
            when (val result = configStore.deleteChartConfig(chartId)) {
                is PrismResult.Success -> loadCharts() // refresh
                is PrismResult.Error -> _uiState.value = DashboardUiState.Error(result.message)
            }
        }
    }

    private suspend fun loadCharts() {
        configStore.getChartConfigs()
            .onStart { _uiState.value = DashboardUiState.Loading }
            .catch { e -> _uiState.value = DashboardUiState.Error(e.message ?: "Unknown error") }
            .collect { configs -> _uiState.value = DashboardUiState.Success(configs) }
    }
}
```

### Sealed State Classes

Use sealed classes for UI state:

```kotlin
sealed class DashboardUiState {
    object Loading : DashboardUiState()
    data class Success(val configs: List<ChartConfig>) : DashboardUiState()
    data class Error(val message: String) : DashboardUiState()
}
```

### Screen Composable Signature

```kotlin
/**
 * The main dashboard screen displaying all saved charts.
 *
 * This screen coordinates chart loading, creation, and deletion.
 * It composes stateless chart composables and responds to user interactions.
 *
 * @param viewModel The dashboard view model (injected by navigation).
 * @param modifier Optional modifier for layout customization.
 * @param onNavigateToCreator Callback to navigate to the chart creator.
 * @param onNavigateToDetail Callback to navigate to chart detail view.
 */
@Composable
public fun PrismDashboardScreen(
    viewModel: DashboardViewModel = hiltViewModel(),
    modifier: Modifier = Modifier,
    onNavigateToCreator: () -> Unit = {},
    onNavigateToDetail: (chartId: String) -> Unit = {}
)
```

### Data Injection Pattern

ViewModels receive contracts via constructor injection:

```kotlin
// ✓ CORRECT - inject contracts
class DashboardViewModel(
    private val configStore: ChartConfigStore,  // interface from :core
    private val dataSource: AnalyticsDataSource  // interface from :core
) : ViewModel() {
    // Uses injected contracts (implementations provided by :db-room)
}

// ✗ WRONG - directly importing :db-room
class DashboardViewModel(
    private val roomDataSource: RoomAnalyticsDataSource  // NO! Implementation detail
) : ViewModel()
```

### Material3 Components

Use Material3 for all Material components:

```kotlin
// ✓ CORRECT
Button(onClick = { /* ... */ }) { Text("Create Chart") }
TopAppBar(title = { Text("Prism Dashboard") })
Card(modifier = Modifier.fillMaxWidth()) { /* ... */ }

// ✗ WRONG - not Material3
OutlinedButton(onClick = { /* ... */ }) { Text("Create") }  // Not imported
```

### Chart Composable Integration

Pass data and theme to stateless chart composables:

```kotlin
// ✓ CORRECT - pass data and theme only
PrismLineChart(
    data = chartData,
    theme = LocalPrismChartTheme.current,
    onDataPointClick = { point -> navigateToDetail(point) }
)

// ✗ WRONG - don't pass state or behavior
PrismLineChart(
    data = chartData,
    viewModel = viewModel,  // NO!
    onQueryChange = { /* ... */ }  // NOT a chart responsibility
)
```

### Navigation Setup

Use sealed routes for new navigation work by default. The chart filter editor flow is a deliberate exception: it keeps the existing `PrismRoutes` string-based helpers so the shared `ChartCreatorViewModel` can stay route-argument-free.

```kotlin
sealed class PrismRoute(val route: String) {
    object Dashboard : PrismRoute("dashboard")
    object ChartCreator : PrismRoute("creator")
    data class ChartDetail(val chartId: String) : PrismRoute("detail/{chartId}") {
        fun createRoute(id: String) = "detail/$id"
    }
}

@Composable
fun PrismNavHost(modifier: Modifier = Modifier) {
    NavHost(
        navController = rememberNavController(),
        startDestination = PrismRoute.Dashboard.route,
        modifier = modifier
    ) {
        composable(PrismRoute.Dashboard.route) {
            PrismDashboardScreen(
                onNavigateToCreator = { /* navigate */ },
                onNavigateToDetail = { id -> /* navigate */ }
            )
        }
        composable(PrismRoute.ChartCreator.route) {
            PrismChartCreatorScreen(
                onSave = { /* navigate back */ },
                onCancel = { /* navigate back */ }
            )
        }
        composable(PrismRoute.ChartDetail.route) { backStackEntry ->
            val chartId = backStackEntry.arguments?.getString("chartId") ?: return@composable
            PrismChartDetailScreen(
                chartId = chartId,
                onBack = { /* navigate back */ }
            )
        }
    }
}
```

## Code Organization

```
ui/
├── CLAUDE.md (this file)
├── build.gradle.kts
└── src/
    ├── main/kotlin/dev/seenu/prism/ui/
    │   ├── PrismDashboardScreen.kt      # Public screen entry point
    │   ├── PrismChartCreatorScreen.kt   # Public screen entry point
    │   ├── PrismChartDetailScreen.kt    # Public screen entry point
    │   ├── PrismNavHost.kt              # Public navigation composable
    │   ├── dashboard/
    │   │   ├── DashboardViewModel.kt    # internal
    │   │   ├── DashboardUiState.kt      # internal
    │   │   └── DashboardScreenImpl.kt    # internal
    │   ├── creator/
    │   │   ├── ChartCreatorViewModel.kt
    │   │   ├── ChartCreatorUiState.kt
    │   │   └── ChartCreatorScreenImpl.kt
    │   ├── detail/
    │   │   ├── ChartDetailViewModel.kt
    │   │   ├── ChartDetailUiState.kt
    │   │   └── ChartDetailScreenImpl.kt
    │   ├── navigation/
    │   │   ├── PrismRoute.kt            # Route definitions
    │   │   └── PrismNavController.kt    # navigation setup
    │   ├── theme/
    │   │   ├── PrismTheme.kt            # Material3 + ChartTheme
    │   │   └── LocalPrismChartTheme.kt  # CompositionLocal for chart theme
    │   └── components/
    │       ├── ChartCard.kt              # reusable chart grid card
    │       └── ChartCreatorForm.kt       # form for config editing
    └── test/kotlin/dev/seenu/prism/ui/
        ├── PrismDashboardScreenTest.kt
        ├── PrismChartCreatorScreenTest.kt
        ├── dashboard/
        │   └── DashboardViewModelTest.kt
        ├── creator/
        │   └── ChartCreatorViewModelTest.kt
        └── detail/
            └── ChartDetailViewModelTest.kt
```

## Testing

**Framework:** JUnit 5 + Paparazzi + Compose UI Test + MockK

**Test Coverage:** ViewModel logic 80%+, key screen states tested visually

**Test Patterns:**

1. **ViewModel Tests:**
   ```kotlin
   class DashboardViewModelTest {
       @Test
       fun `loadCharts emits Success state`() = runTest {
           val mockConfigStore = mockk<ChartConfigStore>()
           coEvery { mockConfigStore.getChartConfigs() } returns
               flowOf(listOf(testConfig))

           val viewModel = DashboardViewModel(mockConfigStore, mockDataSource)
           viewModel.uiState.value.shouldBeInstanceOf<DashboardUiState.Success>()
       }

       @Test
       fun `deleteChart calls configStore and refreshes`() = runTest {
           val mockConfigStore = mockk<ChartConfigStore>()
           coEvery { mockConfigStore.deleteChartConfig(any()) } returns
               PrismResult.Success(Unit)

           val viewModel = DashboardViewModel(mockConfigStore, mockDataSource)
           viewModel.deleteChart("123")

           coVerify { mockConfigStore.deleteChartConfig("123") }
       }
   }
   ```

2. **Screen Snapshot Tests (Paparazzi):**
   ```kotlin
   class PrismDashboardScreenTest {
       @get:Rule
       val paparazzi = Paparazzi()

       @Test
       fun dashboardScreen_loading() {
           paparazzi.snapshot {
               PrismDashboardScreen(
                   viewModel = mockViewModel(state = DashboardUiState.Loading)
               )
           }
       }

       @Test
       fun dashboardScreen_success() {
           paparazzi.snapshot {
               PrismDashboardScreen(
                   viewModel = mockViewModel(
                       state = DashboardUiState.Success(listOf(testConfig))
                   )
               )
           }
       }

       @Test
       fun dashboardScreen_error() {
           paparazzi.snapshot {
               PrismDashboardScreen(
                   viewModel = mockViewModel(
                       state = DashboardUiState.Error("Network error")
                   )
               )
           }
       }
   }
   ```

## Links

- Architecture: `docs/architecture.md`
- API Design: `docs/api-design-rules.md`
- Testing: `docs/testing-guidelines.md`
- Root CLAUDE.md: `../CLAUDE.md`
