package dev.seenu.prism.db.room

import android.content.Context
import androidx.room.RoomDatabase
import dev.seenu.prism.core.Prism
import dev.seenu.prism.db.room.internal.PrismInternalDatabase
import kotlin.reflect.KClass

/**
 * Initializes Prism with a Room database for analytics.
 *
 * This is the primary initialization path for apps using Room. It sets up
 * schema discovery, query execution, and chart configuration persistence
 * using the provided Room database.
 *
 * ## Option A — Automatic discovery
 *
 * Scans all `@PrismEntity`-annotated entities:
 * ```kotlin
 * Prism.init(context = applicationContext, database = myRoomDatabase)
 * ```
 *
 * ## Option B — Explicit table registration
 *
 * Registers specific entity classes only:
 * ```kotlin
 * Prism.init(
 *     context = applicationContext,
 *     database = myRoomDatabase,
 *     tables = listOf(Expense::class, Habit::class)
 * )
 * ```
 *
 * @param context Application context (used for internal database creation).
 * @param database The host application's Room database instance.
 * @param tables Optional explicit list of entity classes to register.
 *   If null, all `@PrismEntity`-annotated entities are discovered automatically.
 */
fun Prism.init(
    context: Context,
    database: RoomDatabase,
    tables: List<KClass<*>>? = null
) {
    val sqliteDb = database.openHelper.readableDatabase

    // Determine which tables to register
    val registeredTables: Set<String> = if (tables != null) {
        tables.map { it.simpleName ?: "" }.filter { it.isNotEmpty() }.toSet()
    } else {
        // Auto-discover from @PrismEntity annotations
        // In production, this would scan generated PrismSchema_* objects
        // For now, discover all user tables from the database
        discoverAllUserTables(sqliteDb)
    }

    val internalDb = PrismInternalDatabase.getInstance(context)

    val schemaProvider = RoomSchemaProvider(sqliteDb, registeredTables)
    val dataSource = RoomAnalyticsDataSource(sqliteDb, schemaProvider)
    val configStore = RoomChartConfigStore(internalDb.chartConfigDao())

    initialize(
        dataSource = dataSource,
        configStore = configStore,
        schemaProvider = schemaProvider
    )
}

/**
 * Discovers all user-created tables in the SQLite database.
 *
 * Filters out system tables (android_metadata, room_master_table, sqlite_*)
 * and Prism's own internal tables.
 */
private fun discoverAllUserTables(database: androidx.sqlite.db.SupportSQLiteDatabase): Set<String> {
    val tables = mutableSetOf<String>()
    val cursor = database.query(
        "SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name NOT LIKE 'android_%' AND name NOT LIKE 'room_%' AND name NOT LIKE 'prism_%'"
    )
    while (cursor.moveToNext()) {
        cursor.getString(0)?.let { tables.add(it) }
    }
    cursor.close()
    return tables
}
