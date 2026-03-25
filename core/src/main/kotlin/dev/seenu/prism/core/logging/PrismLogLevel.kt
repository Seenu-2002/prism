package dev.seenu.prism.core.logging

/**
 * Log severity levels for Prism's logging system.
 *
 * Levels are ordered by severity. When a minimum level is configured,
 * only messages at that level or above are emitted.
 *
 * @property priority Numeric priority used for level comparison. Higher means more severe.
 */
enum class PrismLogLevel(val priority: Int) {
    /** Fine-grained tracing information. */
    VERBOSE(1),

    /** Debugging information useful during development. */
    DEBUG(2),

    /** General operational information. */
    INFO(3),

    /** Potential issues that do not prevent operation. */
    WARN(4),

    /** Errors that indicate a failure in an operation. */
    ERROR(5),

    /** Disables all logging output. */
    NONE(Int.MAX_VALUE)
}