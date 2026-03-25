# :sample-app — Full End-to-End Demo

## Single Responsibility

Demonstrate Prism integrated with a real Room database and Material3 UI. Test all features end-to-end with realistic sample data.

## Dependencies

- `:core` (for annotations)
- `:db-room` (for `Prism.init()`)
- `:ui` (for dashboard, creator, detail screens)
- `:ui-charts` (for chart composables)
- `androidx.room:room-runtime`
- `androidx.compose:compose-bom`
- `androidx.activity:activity-compose`
- `androidx.navigation:navigation-compose`
- Kotlin coroutines

## Dependents

- None (this is a standalone demo application)

## What's in This Module

### Application Setup

- `SampleApplication` — Android Application class, initializes Prism
- `MainActivity` — entry point Activity, hosts PrismNavHost
- `SampleDatabaseProvider` — setup for Room database

### Sample Room Database

- `SampleDatabase` — Room database definition
- Sample entities with `@PrismEntity`:
  - `Expense` — financial transactions
  - `Habit` — daily habit tracking
  - `WorkoutSession` — exercise sessions

### Sample Data

- `SampleDataSeeder` — generates realistic test data on first launch
- Sample values for each entity (100+ records per type)

### Navigation & Main Screen

- `SampleMainScreen` — wraps `PrismNavHost`
- `SampleTheme` — Material3 theme configuration

## What MUST NOT be in This Module

- Library code (this is a demo app only, not published)
- Prism implementation code (only uses public APIs from `:ui`, `:db-room`)
- Custom chart types or renderers (use only what's in `:ui-charts`)
- Test utilities (those belong in test modules of their respective libraries)

## Module Conventions

### Sample Entities

Create a few representative Room entities annotated with `@PrismEntity`:

```kotlin
/**
 * Sample entity representing a financial expense.
 *
 * Used to demonstrate Prism's analytics on spending patterns.
 */
@Entity(tableName = "expenses")
@PrismEntity(displayName = "Expenses")
data class Expense(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    @ColumnInfo(name = "amount")
    @PrismColumn(displayName = "Amount")
    val amount: Double,

    @ColumnInfo(name = "category")
    @PrismColumn(displayName = "Category")
    val category: String,

    @ColumnInfo(name = "date")
    val date: Long // milliseconds since epoch
)

/**
 * Sample entity representing a daily habit.
 *
 * Used to demonstrate tracking habits over time.
 */
@Entity(tableName = "habits")
@PrismEntity(displayName = "Daily Habits")
data class Habit(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    @ColumnInfo(name = "name")
    @PrismColumn(displayName = "Habit Name")
    val name: String,

    @ColumnInfo(name = "completed")
    @PrismColumn(displayName = "Completed")
    val completed: Boolean,

    @ColumnInfo(name = "date")
    val date: Long
)

/**
 * Sample entity representing a workout.
 *
 * Used to demonstrate time-series analytics on fitness data.
 */
@Entity(tableName = "workouts")
@PrismEntity(displayName = "Workouts")
data class WorkoutSession(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    @ColumnInfo(name = "type")
    @PrismColumn(displayName = "Workout Type")
    val type: String,  // "Running", "Cycling", "Strength"

    @ColumnInfo(name = "duration_minutes")
    @PrismColumn(displayName = "Duration (min)")
    val durationMinutes: Int,

    @ColumnInfo(name = "calories_burned")
    @PrismColumn(displayName = "Calories")
    val caloriesBurned: Int,

    @ColumnInfo(name = "date")
    val date: Long
)
```

### Sample Data Seeding

Generate realistic test data on first app launch:

```kotlin
/**
 * Seeds the sample database with realistic test data.
 *
 * Generates historical data for the last 90 days to provide
 * sufficient data for all chart types and aggregations.
 */
class SampleDataSeeder(private val database: SampleDatabase) {
    suspend fun seedIfEmpty() {
        if (database.expenseDao().count() == 0) {
            seedExpenses()
            seedHabits()
            seedWorkouts()
        }
    }

    private suspend fun seedExpenses() {
        val categories = listOf("Food", "Transport", "Entertainment", "Utilities", "Shopping")
        val expenses = (0..100).map { i ->
            Expense(
                amount = (10..200).random().toDouble(),
                category = categories.random(),
                date = System.currentTimeMillis() - (i * 86_400_000) // each day going back
            )
        }
        database.expenseDao().insertAll(expenses)
    }

    private suspend fun seedHabits() {
        val habitNames = listOf("Exercise", "Read", "Meditate", "Drink Water", "Sleep Early")
        val habits = habitNames.flatMap { name ->
            (0..90).map { dayOffset ->
                Habit(
                    name = name,
                    completed = (0..1).random() == 1,  // 50% completion
                    date = System.currentTimeMillis() - (dayOffset * 86_400_000)
                )
            }
        }
        database.habitDao().insertAll(habits)
    }

    private suspend fun seedWorkouts() {
        val types = listOf("Running", "Cycling", "Strength", "Yoga")
        val workouts = (0..60).map { i ->
            WorkoutSession(
                type = types.random(),
                durationMinutes = (20..120).random(),
                caloriesBurned = (100..800).random(),
                date = System.currentTimeMillis() - (i * 86_400_000)
            )
        }
        database.workoutDao().insertAll(workouts)
    }
}
```

### Initialization

Initialize Prism in the Application class:

```kotlin
/**
 * Application class for the Prism sample app.
 *
 * Initializes Prism with the sample Room database on first launch.
 */
class SampleApplication : Application() {
    override fun onCreate() {
        super.onCreate()

        // Initialize Room database
        val database = Room.databaseBuilder(
            this,
            SampleDatabase::class.java,
            "sample-app.db"
        ).build()

        // Seed sample data
        GlobalScope.launch(Dispatchers.IO) {
            SampleDataSeeder(database).seedIfEmpty()
        }

        // Initialize Prism with Room database
        // Option A: Automatic initialization (Prism discovers all @PrismEntity tables)
        Prism.init(database = database)

        // Option B: Explicit initialization (specify tables manually)
        // Prism.init(
        //     database = database,
        //     tables = listOf(Expense::class, Habit::class, WorkoutSession::class)
        // )
    }
}
```

### Main Activity

Create a simple Activity that hosts the Prism dashboard:

```kotlin
/**
 * Main activity for the sample app.
 *
 * Displays the Prism dashboard with navigation to creator and detail screens.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            SampleTheme {
                // Display the Prism dashboard with navigation
                PrismNavHost()
            }
        }
    }
}
```

## Code Organization

```
sample-app/
├── CLAUDE.md (this file)
├── build.gradle.kts
├── src/
│   ├── main/
│   │   ├── AndroidManifest.xml
│   │   └── kotlin/dev/seenu/prism/sample/
│   │       ├── SampleApplication.kt      # App class, Prism.init()
│   │       ├── MainActivity.kt            # Entry point Activity
│   │       ├── db/
│   │       │   ├── SampleDatabase.kt      # Room database
│   │       │   ├── SampleDataSeeder.kt    # Test data generation
│   │       │   ├── entity/
│   │       │   │   ├── Expense.kt         # @PrismEntity
│   │       │   │   ├── Habit.kt           # @PrismEntity
│   │       │   │   └── WorkoutSession.kt  # @PrismEntity
│   │       │   └── dao/
│   │       │       ├── ExpenseDao.kt
│   │       │       ├── HabitDao.kt
│   │       │       └── WorkoutDao.kt
│   │       ├── ui/
│   │       │   ├── SampleMainScreen.kt
│   │       │   └── SampleTheme.kt
│   │       └── di/
│   │           └── DatabaseModule.kt      # Optional: Hilt/DI setup
│   └── test/
│       └── kotlin/dev/seenu/prism/sample/
│           ├── SampleDatabaseTest.kt
│           └── SampleDataSeederTest.kt
└── build.gradle.kts
```

## Features Demonstrated

1. **@PrismEntity Annotation**
   - Shows how to mark Room entities for Prism
   - Uses `@PrismColumn` for field customization

2. **Prism.init() Extension**
   - Demonstrates both automatic and explicit initialization
   - Shows the one-time setup needed in Application class

3. **Dashboard Screen**
   - View all saved charts
   - Create new charts via FAB
   - Delete charts with swipe/delete action
   - Responsive loading/error states

4. **Chart Creator**
   - Select table and columns
   - Choose chart type
   - Configure aggregation, filters, sort order
   - Save chart configuration

5. **Chart Detail**
   - View full-screen chart
   - Tap for drilldown/details
   - Navigate back to dashboard

6. **Sample Data**
   - Realistic data for 3 entities
   - 90+ days of historical data
   - Multiple data types and distributions

## Testing

This module has basic integration tests to verify Prism initialization works correctly:

```kotlin
class SampleDatabaseTest {
    @Test
    fun `database initialized successfully`() = runTest {
        val database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            SampleDatabase::class.java
        ).build()

        database.expenseDao().insert(testExpense)
        val expenses = database.expenseDao().getAll()

        expenses shouldHaveSize 1
        expenses[0].category shouldBe "Food"
    }
}
```

## Links

- Architecture: `docs/architecture.md`
- Root CLAUDE.md: `../CLAUDE.md`
