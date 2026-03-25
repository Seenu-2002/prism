# :db-room — Room/SQLite Implementation

## Single Responsibility

Implement all core contracts using Room and SQLite. Manage read-only access to the host database and maintain an internal configuration database for saved charts.

## Dependencies

- `:core` (implements its contracts)
- `androidx.room:room-runtime`
- `androidx.room:room-ktx`
- `org.jetbrains.kotlinx:kotlinx-serialization-json`
- Kotlin coroutines

## Dependents

- `:ui` (uses contract implementations via Prism singleton)
- `:sample-app` (calls `Prism.init(database: RoomDatabase)`)

## What's in This Module

### Public API

- `Prism.init(database: RoomDatabase)` — extension function to initialize Prism with a Room database
- `Prism.init(context: Context, database: RoomDatabase)` — alternative initialization with context

### Internal Implementations

- `RoomAnalyticsDataSource` — implements `AnalyticsDataSource`, executes raw SQL queries
- `RoomChartConfigStore` — implements `ChartConfigStore`, persists configs in internal Room DB
- `RoomSchemaProvider` — implements `SchemaProvider`, uses PRAGMA to discover tables/columns

### Internal Database

- `PrismInternalDatabase` — Room database for storing chart configs (stored in app cache)
- `ChartConfigEntity` — Room entity representing a saved chart config
- `ChartConfigDao` — DAO for CRUD operations on chart configs

### Internal Utilities

- `ChartQueryBuilder` — constructs SQL SELECT statements from `ChartConfig`
- `DataPointMapper` — maps database query results to `ChartData.Point`
- `TypeMapper` — maps SQL column types to `ColumnType` enum

## What MUST NOT be in This Module

- UI code (composables, ViewModels, screens)
- Chart rendering logic (that's `:ui-charts`)
- Public Room entities or DAOs (keep all database internals private)
- Code that modifies the host database (read-only only)
- Hard-coded chart configurations
- Network/HTTP code
- File I/O beyond internal database storage

## Module Conventions

### Visibility

- Only `Prism.init()` extensions are public
- All implementations are `internal` (not public)
- All Room entities and DAOs are `internal`
- All query builders are `internal`

```kotlin
/**
 * Initialize Prism with a Room database.
 *
 * This sets up the internal database for storing chart configurations
 * and establishes a read-only connection to the host database.
 *
 * @param database The host application's Room database.
 * @throws IllegalStateException if Prism is already initialized.
 *
 * @sample dev.seenu.prism.db.room.PrismInitSample
 */
public fun Prism.init(database: RoomDatabase) {
    // implementation
}
```

### Read-Only Host Access

Never modify the host database. All access goes through `Query` and `RawQuery`:

```kotlin
// ✓ CORRECT - read-only
suspend fun executeQuery(config: ChartConfig): PrismResult<ChartData> {
    val query = ChartQueryBuilder.build(config)
    val cursor = database.query(query) // read-only query
    // map results to ChartData
}

// ✗ WRONG - write to host DB
suspend fun saveChart(config: ChartConfig) {
    database.insert(...) // never do this
}
```

### Internal Database Management

The internal database is separate from the host app's data:

```
Host Database (read-only)
├── User's tables (Expense, Habit, etc.)
└── Not touched by Prism

Prism Internal Database (separate file)
├── chart_config (stores saved chart definitions)
└── Managed solely by Prism
```

### Error Handling

All operations that can fail return `PrismResult<T>`:

```kotlin
// ✓ CORRECT
suspend fun executeQuery(config: ChartConfig): PrismResult<ChartData> {
    return try {
        val data = buildChartData(config)
        PrismResult.Success(data)
    } catch (e: Exception) {
        PrismResult.Error(
            exception = PrismException.QueryException(e),
            code = "QUERY_FAILED",
            message = e.message ?: "Unknown error"
        )
    }
}

// ✗ WRONG - throwing exceptions
suspend fun executeQuery(config: ChartConfig): ChartData {
    // throws directly across boundary - bad!
}
```

### Reactive Queries with Flow

Use `Flow` for reactive updates, not polling:

```kotlin
// ✓ CORRECT - reactive
fun getChartConfigs(): Flow<List<ChartConfig>> {
    return chartConfigDao.observeAll()
        .map { entities -> entities.map { it.toModel() } }
}

// ✗ WRONG - polling
suspend fun getChartConfigs(): List<ChartConfig> {
    // caller must poll repeatedly
}
```

### SQL Query Construction

Always use parameterized queries to prevent SQL injection:

```kotlin
// ✓ CORRECT - parameterized
val query = """
    SELECT x_col, y_col FROM $tableName
    WHERE category = ?
    GROUP BY x_col
    ORDER BY x_col ASC
""".trimIndent()
val cursor = database.query(
    SimpleSQLiteQuery(query, arrayOf("Electronics"))
)

// ✗ WRONG - string concatenation
val query = """
    SELECT x_col, y_col FROM $tableName
    WHERE category = '$category'  // SQL injection risk!
""".trimIndent()
```

## Code Organization

```
db-room/
├── CLAUDE.md (this file)
├── build.gradle.kts
└── src/
    ├── main/kotlin/dev/seenu/prism/db/room/
    │   ├── PrismRoomInitializer.kt      # Prism.init() extension
    │   ├── RoomAnalyticsDataSource.kt   # AnalyticsDataSource impl
    │   ├── RoomChartConfigStore.kt      # ChartConfigStore impl
    │   ├── RoomSchemaProvider.kt        # SchemaProvider impl
    │   ├── database/
    │   │   ├── PrismInternalDatabase.kt # Room database definition
    │   │   ├── ChartConfigEntity.kt     # internal entity
    │   │   └── ChartConfigDao.kt        # internal DAO
    │   ├── query/
    │   │   ├── ChartQueryBuilder.kt     # SQL construction
    │   │   └── TypeMapper.kt            # SQL → Prism type mapping
    │   └── mapper/
    │       ├── DataPointMapper.kt       # cursor → DataPoint
    │       └── SchemaMapper.kt          # PRAGMA → SchemaInfo
    └── test/kotlin/dev/seenu/prism/db/room/
        ├── RoomAnalyticsDataSourceTest.kt
        ├── RoomChartConfigStoreTest.kt
        ├── RoomSchemaProviderTest.kt
        └── query/
            └── ChartQueryBuilderTest.kt
```

## Testing

**Framework:** JUnit 5 + Robolectric + in-memory Room + Turbine + Kotest assertions

**Test Coverage:** 80%+ (all contract methods, error cases, edge cases)

**Test Patterns:**

1. **Contract Implementation Tests:**
   ```kotlin
   @RunWith(RobolectricTestRunner::class)
   class RoomAnalyticsDataSourceTest {
       private lateinit var database: SupportSQLiteDatabase
       private lateinit var dataSource: RoomAnalyticsDataSource

       @BeforeEach
       fun setup() {
           // Create in-memory database with test schema
           database = createInMemoryDatabase()
           insertTestData()
           dataSource = RoomAnalyticsDataSource(database)
       }

       @Test
       fun `executeQuery returns correct data for COUNT aggregation`() = runTest {
           val config = ChartConfig(
               title = "Test",
               chartType = ChartType.BAR,
               tableName = "expenses",
               xColumn = "category",
               yColumn = "amount",
               aggregation = Aggregation.COUNT
           )

           val result = dataSource.executeQuery(config)

           result.shouldBeInstanceOf<PrismResult.Success<ChartData>>()
           result.data.dataPoints shouldHaveSize 3
       }
   }
   ```

2. **Error Handling Tests:**
   ```kotlin
   @Test
   fun `executeQuery returns Error for missing table`() = runTest {
       val config = ChartConfig(
           tableName = "nonexistent_table",
           // ...
       )

       val result = dataSource.executeQuery(config)

       result.shouldBeInstanceOf<PrismResult.Error<ChartData>>()
       result.exception shouldBeInstanceOf PrismException.QueryException::class
   }
   ```

3. **Flow Tests with Turbine:**
   ```kotlin
   @Test
   fun `getChartConfigs emits updates`() = runTest {
       val flow = configStore.getChartConfigs()

       turbineScope {
           val turbine = flow.testIn(this)

           turbine.awaitItem() shouldHaveSize 0 // initial empty

           configStore.saveChartConfig(testConfig)

           turbine.awaitItem() shouldHaveSize 1 // updated with new config

           turbine.cancel()
       }
   }
   ```

## Adding New Features to :db-room

Before adding new contract implementations:

1. **Check contracts in `:core`** — Is there a new interface?
2. **Create implementation class** — Follow naming: `Room<ContractName>`
3. **Use Room features** — Leverage `@Entity`, `@Dao`, `@Database`, `Query`, `RawQuery`
4. **Wrap errors in `PrismResult`** — Never throw across boundaries
5. **Add tests** — Match test pattern above (80%+ coverage)
6. **Keep internal** — Don't export Room classes or DAO directly

## Links

- Architecture: `docs/architecture.md`
- Adding DB Backend: `docs/adding-db-backend.md`
- Testing: `docs/testing-guidelines.md`
- Root CLAUDE.md: `../CLAUDE.md`
