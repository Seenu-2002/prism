# Adding a New Database Backend to Prism

This guide explains how to support a new database backend (e.g., SQLDelight, Realm, PostgreSQL) in Prism. The process involves creating a new module and implementing three core interfaces from `:core`.

---

## Overview

Prism's contract-first architecture allows new database backends without modifying core or UI code. A backend is a module that implements these interfaces from `:core`:

1. `AnalyticsDataSource` — Query the host database for chart data
2. `ChartConfigStore` — Persist/retrieve saved chart configurations
3. `SchemaProvider` — Discover tables and columns at runtime

Once implemented, the backend is initialized via an extension function, and all UI components work transparently with it.

---

## Architecture: Contract-First Design

```
┌─────────────────────────────────────────┐
│            :core (Contracts)            │
│  AnalyticsDataSource, ChartConfigStore, │
│        SchemaProvider, Models           │
└──────────────┬──────────────────────────┘
               │
     ┌─────────┼─────────┐
     │         │         │
  ┌──▼──┐  ┌──▼──┐  ┌───▼───┐
  │:db- │  │:db- │  │:llm   │
  │room │  │sql  │  │(stub) │
  │     │  │de   │  │       │
  └─────┘  └─────┘  └───────┘
  (Room)   (SQLDel)
```

Each backend module is independent and interchangeable. The `:ui` module depends on `:core` contracts only, not on specific backend implementations.

---

## Step 1: Create a New Module

### Module Naming Convention

Use the format: `prism-db-<backend-name>`

Examples:
- `prism-db-room` (existing)
- `prism-db-sqldelight`
- `prism-db-realm`
- `prism-db-postgres`

### Directory Structure

```
prism-db-sqldelight/
├── build.gradle.kts
├── CLAUDE.md
└── src/
    ├── main/
    │   ├── kotlin/dev/seenu/prism/db/sqldelight/
    │   │   ├── SqlDelightAnalyticsDataSource.kt
    │   │   ├── SqlDelightChartConfigStore.kt
    │   │   ├── SqlDelightSchemaProvider.kt
    │   │   ├── Prism.kt (extension functions)
    │   │   └── internal/
    │   │       ├── ChartQuery.kt
    │   │       └── ConfigDatabase.kt
    │   └── sqldelight/
    │       └── dev/seenu/prism/db/config/
    │           └── config.sq (SQLDelight schema)
    └── test/
        └── kotlin/.../sqldelight/
            └── SqlDelightDataSourceTest.kt
```

### Create `build.gradle.kts`

```gradle
plugins {
    id("com.android.library")
    id("kotlin-android")
    id("com.squareup.sqldelight") version "2.0.0"  // If using SQLDelight
}

android {
    // ... standard Android library config
}

dependencies {
    // Core contracts
    implementation(project(":core"))

    // SQLDelight (if applicable)
    implementation("com.squareup.sqldelight:android-driver:2.0.0")

    // Kotlin coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.7.1")

    // Testing
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.7.1")
    androidTestImplementation("androidx.test:runner:1.5.2")
}
```

### Update `settings.gradle.kts` (Root)

```gradle
include(":prism-db-sqldelight")
```

---

## Step 2: Implement `AnalyticsDataSource`

This interface queries the host database for chart data.

**File:** `src/main/kotlin/.../sqldelight/SqlDelightAnalyticsDataSource.kt`

```kotlin
package dev.seenu.prism.db.sqldelight

import dev.seenu.prism.datasource.AnalyticsDataSource
import dev.seenu.prism.model.ChartConfig
import dev.seenu.prism.model.ChartData
import dev.seenu.prism.model.PrismResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext

/**
 * SQLDelight implementation of [AnalyticsDataSource].
 * Queries the host database and returns chart data.
 */
internal class SqlDelightAnalyticsDataSource(
    private val database: YourHostDatabase  // User's database object
) : AnalyticsDataSource {

    /**
     * Query the database using the provided chart configuration.
     *
     * @param config The chart configuration specifying table, columns, and filters.
     * @return A Flow emitting chart data or error wrapped in PrismResult.
     */
    override fun queryChart(config: ChartConfig): Flow<PrismResult<ChartData>> = flow {
        try {
            val chartQuery = ChartQuery.build(config)
            val data = withContext(Dispatchers.IO) {
                database.execute(chartQuery.sql, chartQuery.args)
            }
            emit(PrismResult.Success(data))
        } catch (e: Exception) {
            emit(
                PrismResult.Error(
                    exception = PrismException("Query failed: ${e.message}"),
                    code = "QUERY_FAILED",
                    message = "Failed to execute chart query: ${e.message}"
                )
            )
        }
    }

    /**
     * Validate that a chart configuration can be executed.
     *
     * @param config The configuration to validate.
     * @return Success if valid, Error otherwise.
     */
    override suspend fun validateChartConfig(
        config: ChartConfig
    ): PrismResult<Unit> = withContext(Dispatchers.IO) {
        try {
            // Check that the table exists
            val tables = database.getAllTables()
            if (config.tableName !in tables.map { it.name }) {
                return@withContext PrismResult.Error(
                    exception = PrismException("Table not found"),
                    code = "TABLE_NOT_FOUND",
                    message = "Table '${config.tableName}' does not exist"
                )
            }
            PrismResult.Success(Unit)
        } catch (e: Exception) {
            PrismResult.Error(
                exception = PrismException("Validation failed"),
                code = "VALIDATION_ERROR",
                message = e.message ?: "Unknown error"
            )
        }
    }
}
```

**Key Points:**
- Wraps all exceptions in `PrismResult.Error`
- Returns `Flow<PrismResult<T>>` for reactive updates
- No throwing across boundaries
- Uses `Dispatchers.IO` for database access
- Validates input before querying

---

## Step 3: Implement `ChartConfigStore`

This interface persists and retrieves saved chart configurations.

**File:** `src/main/kotlin/.../sqldelight/SqlDelightChartConfigStore.kt`

```kotlin
package dev.seenu.prism.db.sqldelight

import dev.seenu.prism.config.ChartConfigStore
import dev.seenu.prism.model.ChartConfig
import dev.seenu.prism.model.PrismResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * SQLDelight implementation of [ChartConfigStore].
 * Persists chart configurations in a local database.
 */
internal class SqlDelightChartConfigStore(
    private val configDb: ConfigDatabase
) : ChartConfigStore {

    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Save a chart configuration.
     *
     * @param config The configuration to save.
     * @return Success with the saved config ID, or Error.
     */
    override suspend fun saveConfig(config: ChartConfig): PrismResult<String> =
        withContext(Dispatchers.IO) {
            try {
                val serialized = json.encodeToString(ChartConfig.serializer(), config)
                val id = configDb.chartConfigQueries.insertConfig(
                    name = config.title,
                    configJson = serialized
                )
                PrismResult.Success(id.toString())
            } catch (e: Exception) {
                PrismResult.Error(
                    exception = PrismException("Save failed"),
                    code = "SAVE_ERROR",
                    message = e.message ?: "Could not save configuration"
                )
            }
        }

    /**
     * Retrieve all saved configurations.
     *
     * @return A Flow emitting list of configs or error.
     */
    override fun getAllConfigs(): Flow<PrismResult<List<ChartConfig>>> = flow {
        try {
            val configs = withContext(Dispatchers.IO) {
                configDb.chartConfigQueries.getAllConfigs()
                    .executeAsList()
                    .mapNotNull { entity ->
                        try {
                            json.decodeFromString(
                                ChartConfig.serializer(),
                                entity.configJson
                            )
                        } catch (e: Exception) {
                            null  // Skip malformed configs
                        }
                    }
            }
            emit(PrismResult.Success(configs))
        } catch (e: Exception) {
            emit(
                PrismResult.Error(
                    exception = PrismException("Retrieval failed"),
                    code = "RETRIEVAL_ERROR",
                    message = e.message ?: "Could not retrieve configurations"
                )
            )
        }
    }

    /**
     * Retrieve a single configuration by ID.
     *
     * @param configId The ID of the configuration.
     * @return Success with config, or Error if not found.
     */
    override suspend fun getConfig(configId: String): PrismResult<ChartConfig> =
        withContext(Dispatchers.IO) {
            try {
                val entity = configDb.chartConfigQueries.getConfigById(configId.toLong())
                    .executeAsOneOrNull()
                    ?: return@withContext PrismResult.Error(
                        exception = PrismException("Config not found"),
                        code = "CONFIG_NOT_FOUND",
                        message = "No configuration with ID $configId"
                    )

                val config = json.decodeFromString(
                    ChartConfig.serializer(),
                    entity.configJson
                )
                PrismResult.Success(config)
            } catch (e: Exception) {
                PrismResult.Error(
                    exception = PrismException("Retrieval failed"),
                    code = "RETRIEVAL_ERROR",
                    message = e.message ?: "Could not retrieve configuration"
                )
            }
        }

    /**
     * Delete a configuration.
     *
     * @param configId The ID to delete.
     * @return Success if deleted, Error otherwise.
     */
    override suspend fun deleteConfig(configId: String): PrismResult<Unit> =
        withContext(Dispatchers.IO) {
            try {
                configDb.chartConfigQueries.deleteConfigById(configId.toLong())
                PrismResult.Success(Unit)
            } catch (e: Exception) {
                PrismResult.Error(
                    exception = PrismException("Delete failed"),
                    code = "DELETE_ERROR",
                    message = e.message ?: "Could not delete configuration"
                )
            }
        }
}
```

---

## Step 4: Implement `SchemaProvider`

This interface discovers tables and columns at runtime.

**File:** `src/main/kotlin/.../sqldelight/SqlDelightSchemaProvider.kt`

```kotlin
package dev.seenu.prism.db.sqldelight

import dev.seenu.prism.schema.SchemaProvider
import dev.seenu.prism.model.PrismResult
import dev.seenu.prism.model.SchemaInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * SQLDelight implementation of [SchemaProvider].
 * Discovers schema information from the host database.
 */
internal class SqlDelightSchemaProvider(
    private val database: YourHostDatabase
) : SchemaProvider {

    /**
     * Get all tables in the database.
     *
     * @return Success with list of tables, or Error.
     */
    override suspend fun getTables(): PrismResult<List<SchemaInfo.Table>> =
        withContext(Dispatchers.IO) {
            try {
                // SQLDelight: Use pragma_table_list() or similar
                val tables = database.execute("PRAGMA table_list")
                    .mapNotNull { row ->
                        SchemaInfo.Table(
                            name = row.getString("name"),
                            rowCount = estimateRowCount(row.getString("name"))
                        )
                    }
                PrismResult.Success(tables)
            } catch (e: Exception) {
                PrismResult.Error(
                    exception = PrismException("Schema discovery failed"),
                    code = "SCHEMA_ERROR",
                    message = e.message ?: "Could not discover tables"
                )
            }
        }

    /**
     * Get columns for a specific table.
     *
     * @param tableName The table to introspect.
     * @return Success with list of columns, or Error.
     */
    override suspend fun getColumns(tableName: String): PrismResult<List<SchemaInfo.Column>> =
        withContext(Dispatchers.IO) {
            try {
                val columns = database.execute("PRAGMA table_info($tableName)")
                    .mapNotNull { row ->
                        SchemaInfo.Column(
                            name = row.getString("name"),
                            type = row.getString("type"),
                            nullable = row.getInt("notnull") == 0
                        )
                    }
                PrismResult.Success(columns)
            } catch (e: Exception) {
                PrismResult.Error(
                    exception = PrismException("Column discovery failed"),
                    code = "COLUMN_ERROR",
                    message = "Could not discover columns for table: $tableName"
                )
            }
        }

    private suspend fun estimateRowCount(tableName: String): Long =
        withContext(Dispatchers.IO) {
            try {
                val result = database.execute("SELECT COUNT(*) FROM $tableName")
                result.firstOrNull()?.getLong(0) ?: 0L
            } catch (e: Exception) {
                0L
            }
        }
}
```

---

## Step 5: Create Initialization Extension Function

**File:** `src/main/kotlin/.../sqldelight/Prism.kt`

```kotlin
package dev.seenu.prism.db.sqldelight

import dev.seenu.prism.Prism
import dev.seenu.prism.config.ChartConfigStore
import dev.seenu.prism.datasource.AnalyticsDataSource
import dev.seenu.prism.schema.SchemaProvider

/**
 * Initialize Prism with SQLDelight as the database backend.
 *
 * This extension function sets up the three core service providers
 * and makes the Prism dashboard available.
 *
 * @param hostDatabase Your application's SQLDelight database instance.
 * @param configDatabaseName Name of the internal config database file.
 * @return A configured [Prism] instance.
 *
 * @sample
 * val database = MyDatabase(sqlDriver)
 * val prism = Prism.initSqlDelight(database)
 */
fun Prism.Companion.initSqlDelight(
    hostDatabase: YourHostDatabase,
    configDatabaseName: String = "prism_config.db"
): Prism {
    val configDb = ConfigDatabase.open(configDatabaseName)

    val dataSource = SqlDelightAnalyticsDataSource(hostDatabase)
    val configStore = SqlDelightChartConfigStore(configDb)
    val schemaProvider = SqlDelightSchemaProvider(hostDatabase)

    return Prism(
        analyticsDataSource = dataSource,
        chartConfigStore = configStore,
        schemaProvider = schemaProvider
    )
}
```

---

## Step 6: Create Test Suite

Tests should match or exceed the coverage of `:db-room`. Create both unit tests (pure logic) and integration tests (actual database).

**File:** `src/test/kotlin/.../sqldelight/SqlDelightAnalyticsDataSourceTest.kt`

```kotlin
package dev.seenu.prism.db.sqldelight

import junit.framework.TestCase.assertEquals
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

class SqlDelightAnalyticsDataSourceTest {

    private lateinit var dataSource: SqlDelightAnalyticsDataSource
    private lateinit var database: TestDatabase

    @Before
    fun setUp() {
        database = createTestDatabase()
        dataSource = SqlDelightAnalyticsDataSource(database)
    }

    @Test
    fun queryChart_success_returns_chart_data() = runTest {
        // Insert test data
        database.insertTestTable("users", listOf(
            mapOf("id" to 1, "revenue" to 100f),
            mapOf("id" to 2, "revenue" to 200f),
            mapOf("id" to 3, "revenue" to 300f)
        ))

        // Build chart config
        val config = ChartConfig(
            title = "Revenue by User",
            tableName = "users",
            xColumn = "id",
            yColumn = "revenue",
            chartType = ChartType.LINE
        )

        // Query
        var result: PrismResult<ChartData>? = null
        dataSource.queryChart(config).collect { result = it }

        // Assert
        result as PrismResult.Success
        assertEquals(3, result.data.points.size)
        assertEquals(1f, result.data.points[0].x)
        assertEquals(100f, result.data.points[0].y)
    }

    @Test
    fun queryChart_invalid_table_returns_error() = runTest {
        val config = ChartConfig(
            title = "Invalid",
            tableName = "nonexistent_table",
            xColumn = "x",
            yColumn = "y",
            chartType = ChartType.LINE
        )

        var result: PrismResult<ChartData>? = null
        dataSource.queryChart(config).collect { result = it }

        result as PrismResult.Error
        assertEquals("QUERY_FAILED", result.code)
    }

    @Test
    fun validateChartConfig_valid_returns_success() = runTest {
        database.insertTestTable("sales", listOf(
            mapOf("date" to "2024-01-01", "amount" to 100)
        ))

        val config = ChartConfig(
            title = "Sales",
            tableName = "sales",
            xColumn = "date",
            yColumn = "amount",
            chartType = ChartType.LINE
        )

        val result = dataSource.validateChartConfig(config)

        result as PrismResult.Success
    }

    @Test
    fun validateChartConfig_invalid_table_returns_error() = runTest {
        val config = ChartConfig(
            title = "Invalid",
            tableName = "does_not_exist",
            xColumn = "x",
            yColumn = "y",
            chartType = ChartType.LINE
        )

        val result = dataSource.validateChartConfig(config)

        result as PrismResult.Error
        assertEquals("TABLE_NOT_FOUND", result.code)
    }
}
```

**File:** `src/androidTest/kotlin/.../sqldelight/SqlDelightChartConfigStoreTest.kt`

```kotlin
package dev.seenu.prism.db.sqldelight

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SqlDelightChartConfigStoreTest {

    private lateinit var store: SqlDelightChartConfigStore

    @Before
    fun setUp() {
        val configDb = createInMemoryConfigDatabase()
        store = SqlDelightChartConfigStore(configDb)
    }

    @Test
    fun saveConfig_success() = runTest {
        val config = ChartConfig(
            title = "Test Chart",
            tableName = "test_table",
            xColumn = "x",
            yColumn = "y",
            chartType = ChartType.LINE
        )

        val result = store.saveConfig(config)

        result as PrismResult.Success
        assertEquals("1", result.data)  // ID should be returned
    }

    @Test
    fun getConfig_retrieves_saved_config() = runTest {
        val originalConfig = ChartConfig(
            title = "Saved Chart",
            tableName = "users",
            xColumn = "age",
            yColumn = "salary",
            chartType = ChartType.BAR
        )

        store.saveConfig(originalConfig)
        val result = store.getConfig("1")

        result as PrismResult.Success
        assertEquals("Saved Chart", result.data.title)
        assertEquals("users", result.data.tableName)
    }

    @Test
    fun deleteConfig_removes_config() = runTest {
        val config = ChartConfig(
            title = "To Delete",
            tableName = "test",
            xColumn = "x",
            yColumn = "y",
            chartType = ChartType.PIE
        )

        store.saveConfig(config)
        store.deleteConfig("1")

        val result = store.getConfig("1")
        result as PrismResult.Error
        assertEquals("CONFIG_NOT_FOUND", result.code)
    }

    @Test
    fun getAllConfigs_returns_all_saved() = runTest {
        repeat(3) { i ->
            store.saveConfig(
                ChartConfig(
                    title = "Chart $i",
                    tableName = "table_$i",
                    xColumn = "x",
                    yColumn = "y",
                    chartType = ChartType.LINE
                )
            )
        }

        var result: PrismResult<List<ChartConfig>>? = null
        store.getAllConfigs().collect { result = it }

        result as PrismResult.Success
        assertEquals(3, result.data.size)
    }
}
```

---

## Step 7: Document the Module

Create a module-level `CLAUDE.md` file:

**File:** `prism-db-sqldelight/CLAUDE.md`

```markdown
# SQLDelight Backend Module

**Responsibility:** Implement Prism analytics contracts using SQLDelight ORM.

**Single Responsibility:** Provide data access and schema discovery for SQLDelight-backed applications.

**Dependency:** `:core` contracts only

**Dependents:** `:ui` (via dependency injection), `:sample-app` (optional alternative backend)

**Key Public APIs:**
- `Prism.initSqlDelight(database)` — Initializes Prism with SQLDelight
- `SqlDelightAnalyticsDataSource` — Queries chart data (internal, accessed via interface)
- `SqlDelightChartConfigStore` — Persists chart configs (internal, accessed via interface)
- `SqlDelightSchemaProvider` — Discovers schema (internal, accessed via interface)

**What MUST NOT be in this module:**
- Chart rendering logic
- UI/Compose code
- ViewModels or state management
- Business logic unrelated to data access

**Module Conventions:**
- All public functions return `PrismResult<T>` or `Flow<PrismResult<T>>`
- No exceptions thrown across module boundaries
- All database operations use `Dispatchers.IO`
- Serialization of ChartConfig uses kotlinx.serialization
- Internal classes are package-private with `internal` modifier
```

---

## Step 8: Integration with Sample App (Optional)

Update `:sample-app` to allow switching backends:

**File:** `sample-app/src/main/kotlin/.../MainActivity.kt`

```kotlin
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Initialize Prism with choice of backend
        val database = AppDatabase.getInstance(this)

        val prism = when (BACKEND) {
            Backend.ROOM -> Prism.init(database.roomDb)
            Backend.SQLDELIGHT -> Prism.initSqlDelight(database.sqlDelightDb)
        }

        setContent {
            PrismTheme {
                Surface {
                    PrismDashboardScreen()
                }
            }
        }
    }
}

enum class Backend {
    ROOM,
    SQLDELIGHT
}

private const val BACKEND = Backend.ROOM  // Or SQLDELIGHT
```

---

## Step 9: Update Root `build.gradle.kts`

If using version catalog:

**File:** `gradle/libs.versions.toml`

```toml
[versions]
prism-version = "1.0.0"
sqldelight = "2.0.0"

[libraries]
sqldelight-android = { module = "com.squareup.sqldelight:android-driver", version.ref = "sqldelight" }
sqldelight-runtime = { module = "com.squareup.sqldelight:runtime", version.ref = "sqldelight" }

[plugins]
sqldelight = { id = "com.squareup.sqldelight", version.ref = "sqldelight" }
```

---

## Verification Checklist

Before publishing your backend module:

- [ ] All three interfaces implemented: `AnalyticsDataSource`, `ChartConfigStore`, `SchemaProvider`
- [ ] Initialization extension function created on `Prism` companion object
- [ ] All public functions have KDoc with `@param`, `@return`, `@throws` (where applicable)
- [ ] No exceptions thrown across module boundaries (all wrapped in `PrismResult`)
- [ ] All database operations use `Dispatchers.IO`
- [ ] Unit test coverage ≥ 90% (match `:db-room` coverage)
- [ ] Integration tests cover happy path and error cases
- [ ] Module-level `CLAUDE.md` created
- [ ] No Material3 or UI dependencies
- [ ] No internal Room entities or DAOs exposed
- [ ] `:core` is the only lower-layer dependency

---

## Testing Different Database Backends

To test that a new backend works with the full Prism stack:

1. Create a variant of `:sample-app` that uses your backend
2. Run the same feature tests against both Room and your backend
3. Verify that all dashboard screens, chart creator, and detail views work identically
4. Performance test: ensure queries complete within SLA (e.g., 500ms for typical schemas)

---

## FAQ

**Q: Can I add custom features specific to my backend (e.g., full-text search)?**

A: Yes, but expose them via a new interface in `:core` first, so other backends can implement them too. This maintains the contract-first design.

**Q: How do I handle transactions or batch operations?**

A: Wrap them in `PrismResult` and expose as new methods on the relevant interface. Test thoroughly since transaction semantics vary by backend.

**Q: What if my backend doesn't support PRAGMA table_info?**

A: Implement `SchemaProvider` using your backend's equivalent introspection API. For example, Realm has `Realm.schema`, PostgreSQL has `information_schema`, etc.

**Q: Can I make this backend part of the main Prism project?**

A: Yes. Follow this guide completely, ensure 100% test coverage, add comprehensive documentation, and submit a PR to the main repository. See `docs/versioning-publishing.md`.

---

## Next Steps

1. Test your implementation against the sample app
2. Add to Maven Central (see `docs/versioning-publishing.md`)
3. Create a wiki page or blog post documenting setup
4. Consider adding to `docs/README.md` as a supported backend

