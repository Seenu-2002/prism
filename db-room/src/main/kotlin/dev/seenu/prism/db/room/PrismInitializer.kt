package dev.seenu.prism.db.room

import android.content.Context
import androidx.room.RoomDatabase
import dev.seenu.prism.core.Prism
import dev.seenu.prism.core.logging.NoOpPrismLogger
import dev.seenu.prism.core.logging.PrismLogger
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
 * ## Option C — With custom logger
 *
 * ```kotlin
 * Prism.init(
 *     context = applicationContext,
 *     database = myRoomDatabase,
 *     logger = PrintPrismLogger(minLevel = PrismLogLevel.DEBUG)
 * )
 * ```
 *
 * @param context Application context (used for internal database creation).
 * @param database The host application's Room database instance.
 * @param tables Optional explicit list of entity classes to register.
 *   If null, all `@PrismEntity`-annotated entities are discovered automatically.
 * @param logger Optional [PrismLogger] for diagnostic output. Defaults to [NoOpPrismLogger].
 */
fun Prism.init(
    context: Context,
    database: RoomDatabase,
    tables: List<KClass<*>>? = null,
    logger: PrismLogger = NoOpPrismLogger
) {
    logger.info(TAG, "Initializing Prism with Room database")

    val sqliteDb = database.openHelper.readableDatabase
    logger.debug(TAG, "Obtained readable SQLite database")

    // Determine which tables to register
    val registeredTables: Set<String> = if (tables != null) {
        logger.debug(TAG, "Using explicit table registration: ${tables.map { it.simpleName }}")
        tables.map { it.simpleName ?: "" }.filter { it.isNotEmpty() }.toSet()
    } else {
        // Auto-discover from @PrismEntity annotations
        // In production, this would scan generated PrismSchema_* objects
        // For now, discover all user tables from the database
        logger.debug(TAG, "Auto-discovering user tables from database")
        val discovered = discoverAllUserTables(sqliteDb, logger)
        logger.info(TAG, "Discovered ${discovered.size} user tables: $discovered")
        discovered
    }

    val internalDb = PrismInternalDatabase.getInstance(context)
    logger.debug(TAG, "Internal config database initialized")

    val schemaProvider = RoomSchemaProvider(sqliteDb, registeredTables, logger)
    val dataSource = RoomAnalyticsDataSource(sqliteDb, schemaProvider, logger)
    val configStore = RoomChartConfigStore(internalDb.chartConfigDao(), logger)

    initialize(
        dataSource = dataSource,
        configStore = configStore,
        schemaProvider = schemaProvider,
        logger = logger
    )
}

private const val TAG = "PrismInitializer"

/**
 * Discovers all user-created tables in the SQLite database.
 *
 * Filters out system tables (android_metadata, room_master_table, sqlite_*)
 * and Prism's own internal tables.
 */
private fun discoverAllUserTables(
    database: androidx.sqlite.db.SupportSQLiteDatabase,
    logger: PrismLogger = NoOpPrismLogger
): Set<String> {
    val tables = mutableSetOf<String>()
    val sql = "SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name NOT LIKE 'android_%' AND name NOT LIKE 'room_%' AND name NOT LIKE 'prism_%'"
    logger.debug(TAG, "SQLite query: $sql")
    val cursor = database.query(sql)
    while (cursor.moveToNext()) {
        cursor.getString(0)?.let { tables.add(it) }
    }
    cursor.close()
    return tables
}
