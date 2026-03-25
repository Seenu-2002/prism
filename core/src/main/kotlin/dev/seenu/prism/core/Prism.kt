package dev.seenu.prism.core

import dev.seenu.prism.core.contracts.AnalyticsDataSource
import dev.seenu.prism.core.contracts.ChartConfigStore
import dev.seenu.prism.core.contracts.SchemaProvider
import dev.seenu.prism.core.logging.NoOpPrismLogger
import dev.seenu.prism.core.logging.PrismLogger

/**
 * Main entry point for the Prism analytics library.
 *
 * [Prism] is a singleton that holds references to the active [AnalyticsDataSource],
 * [ChartConfigStore], and [SchemaProvider]. It is initialized by the host application
 * during app startup.
 *
 * ## Usage
 *
 * ```kotlin
 * // Option A — Automatic (scans all @PrismEntity annotated entities)
 * Prism.init(database = myRoomDatabase)
 *
 * // Option B — Explicit (developer registers specific tables)
 * Prism.init(
 *     database = myRoomDatabase,
 *     tables = listOf(ExpenseTable::class, HabitTable::class)
 * )
 * ```
 *
 * The actual `init` overloads that accept a Room database live in the `:db-room` module
 * as extension functions. This object provides the core state management.
 */
object Prism {

    private var _dataSource: AnalyticsDataSource? = null
    private var _configStore: ChartConfigStore? = null
    private var _schemaProvider: SchemaProvider? = null
    private var _logger: PrismLogger = NoOpPrismLogger
    private var _initialized: Boolean = false

    /**
     * The active [AnalyticsDataSource] for querying the host database.
     *
     * @throws IllegalStateException if Prism has not been initialized.
     */
    val dataSource: AnalyticsDataSource
        get() = _dataSource ?: throw IllegalStateException(
            "Prism has not been initialized. Call Prism.init() first."
        )

    /**
     * The active [ChartConfigStore] for persisting chart configurations.
     *
     * @throws IllegalStateException if Prism has not been initialized.
     */
    val configStore: ChartConfigStore
        get() = _configStore ?: throw IllegalStateException(
            "Prism has not been initialized. Call Prism.init() first."
        )

    /**
     * The active [SchemaProvider] for discovering table schemas.
     *
     * @throws IllegalStateException if Prism has not been initialized.
     */
    val schemaProvider: SchemaProvider
        get() = _schemaProvider ?: throw IllegalStateException(
            "Prism has not been initialized. Call Prism.init() first."
        )

    /**
     * The active [PrismLogger] for diagnostic output.
     *
     * Returns [NoOpPrismLogger] if no logger was provided during initialization.
     * This property is always safe to access regardless of initialization state.
     */
    val logger: PrismLogger
        get() = _logger

    /**
     * Whether Prism has been initialized.
     */
    val isInitialized: Boolean
        get() = _initialized

    /**
     * Initializes Prism with the provided contract implementations.
     *
     * This is the low-level initialization method used by database backend modules.
     * Most developers should use the convenience `Prism.init(database = ...)` extension
     * functions provided by their database backend module (e.g., `:db-room`).
     *
     * @param dataSource The [AnalyticsDataSource] implementation for data access.
     * @param configStore The [ChartConfigStore] implementation for config persistence.
     * @param schemaProvider The [SchemaProvider] implementation for schema discovery.
     * @param logger Optional [PrismLogger] for diagnostic output. Defaults to [NoOpPrismLogger].
     * @throws IllegalStateException if Prism is already initialized. Call [reset] first
     *   if re-initialization is needed (typically only in tests).
     */
    fun initialize(
        dataSource: AnalyticsDataSource,
        configStore: ChartConfigStore,
        schemaProvider: SchemaProvider,
        logger: PrismLogger = NoOpPrismLogger
    ) {
        check(!_initialized) {
            "Prism is already initialized. Call Prism.reset() before re-initializing."
        }
        _dataSource = dataSource
        _configStore = configStore
        _schemaProvider = schemaProvider
        _logger = logger
        _initialized = true
        _logger.info(TAG, "Prism initialized successfully")
    }

    /**
     * Resets Prism to an uninitialized state.
     *
     * This is intended for testing only. Do not call in production code.
     */
    fun reset() {
        _logger.debug(TAG, "Resetting Prism to uninitialized state")
        _dataSource = null
        _configStore = null
        _schemaProvider = null
        _logger = NoOpPrismLogger
        _initialized = false
    }

    private const val TAG = "Prism"
}
