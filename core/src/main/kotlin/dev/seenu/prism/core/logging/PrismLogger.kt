package dev.seenu.prism.core.logging

/**
 * Abstract logging contract for the Prism library.
 *
 * Modules log diagnostic messages through this interface. The host application
 * can provide a custom implementation (e.g., wrapping Timber, android.util.Log,
 * SLF4J, or any other logging framework) via [dev.seenu.prism.core.Prism.initialize].
 *
 * ## Dependency Inversion
 *
 * This interface lives in `:core` so every module can log without depending on
 * a concrete logging library. Implementations are injected at initialization time:
 *
 * ```kotlin
 * // Use the built-in PrintPrismLogger for stdout
 * val logger = PrintPrismLogger(minLevel = PrismLogLevel.DEBUG)
 *
 * // Or wrap your own logging framework
 * val logger = object : PrismLogger {
 *     override val minLevel = PrismLogLevel.DEBUG
 *     override fun log(level: PrismLogLevel, tag: String, message: String, throwable: Throwable?) {
 *         Timber.tag(tag).log(level.toTimberPriority(), throwable, message)
 *     }
 * }
 *
 * Prism.initialize(dataSource, configStore, schemaProvider, logger)
 * ```
 *
 * ## Default Behavior
 *
 * If no logger is provided, [NoOpPrismLogger] is used and all log calls are discarded
 * with zero overhead.
 */
interface PrismLogger {

    /**
     * The minimum log level. Messages below this level are discarded.
     */
    val minLevel: PrismLogLevel

    /**
     * Emits a log message.
     *
     * Implementations should write the message to their backing logging system.
     * This method is only called when [level] >= [minLevel], so implementations
     * do not need to perform their own level check.
     *
     * @param level The severity level of the message.
     * @param tag A short tag identifying the source (e.g., class name or module).
     * @param message The log message.
     * @param throwable An optional throwable associated with the message.
     */
    fun log(level: PrismLogLevel, tag: String, message: String, throwable: Throwable? = null)

    /**
     * Logs a message at [PrismLogLevel.VERBOSE] level.
     *
     * @param tag A short tag identifying the source.
     * @param message The log message.
     */
    fun verbose(tag: String, message: String) {
        if (minLevel.priority <= PrismLogLevel.VERBOSE.priority) {
            log(PrismLogLevel.VERBOSE, tag, message)
        }
    }

    /**
     * Logs a message at [PrismLogLevel.DEBUG] level.
     *
     * @param tag A short tag identifying the source.
     * @param message The log message.
     */
    fun debug(tag: String, message: String) {
        if (minLevel.priority <= PrismLogLevel.DEBUG.priority) {
            log(PrismLogLevel.DEBUG, tag, message)
        }
    }

    /**
     * Logs a message at [PrismLogLevel.INFO] level.
     *
     * @param tag A short tag identifying the source.
     * @param message The log message.
     */
    fun info(tag: String, message: String) {
        if (minLevel.priority <= PrismLogLevel.INFO.priority) {
            log(PrismLogLevel.INFO, tag, message)
        }
    }

    /**
     * Logs a message at [PrismLogLevel.WARN] level.
     *
     * @param tag A short tag identifying the source.
     * @param message The log message.
     * @param throwable An optional throwable associated with the warning.
     */
    fun warn(tag: String, message: String, throwable: Throwable? = null) {
        if (minLevel.priority <= PrismLogLevel.WARN.priority) {
            log(PrismLogLevel.WARN, tag, message, throwable)
        }
    }

    /**
     * Logs a message at [PrismLogLevel.ERROR] level.
     *
     * @param tag A short tag identifying the source.
     * @param message The log message.
     * @param throwable An optional throwable associated with the error.
     */
    fun error(tag: String, message: String, throwable: Throwable? = null) {
        if (minLevel.priority <= PrismLogLevel.ERROR.priority) {
            log(PrismLogLevel.ERROR, tag, message, throwable)
        }
    }
}
