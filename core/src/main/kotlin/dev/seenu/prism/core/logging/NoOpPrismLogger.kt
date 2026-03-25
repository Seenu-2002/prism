package dev.seenu.prism.core.logging

/**
 * A no-op [PrismLogger] that discards all log messages.
 *
 * This is the default logger used when no custom logger is provided during
 * Prism initialization. All logging calls are effectively free since the
 * convenience methods in [PrismLogger] short-circuit on [minLevel] before
 * reaching [log].
 */
object NoOpPrismLogger : PrismLogger {

    override val minLevel: PrismLogLevel = PrismLogLevel.NONE

    override fun log(level: PrismLogLevel, tag: String, message: String, throwable: Throwable?) {
        // Intentionally empty — discard all messages.
    }
}
