package dev.seenu.prism.core.annotations

/**
 * Marks a Prism API as experimental.
 *
 * Experimental APIs may change or be removed in future versions without
 * following the standard deprecation cycle. Use with caution in production code.
 */
@RequiresOptIn(
    level = RequiresOptIn.Level.WARNING,
    message = "This Prism API is experimental and may change in future releases."
)
@Retention(AnnotationRetention.BINARY)
@Target(
    AnnotationTarget.CLASS,
    AnnotationTarget.FUNCTION,
    AnnotationTarget.PROPERTY,
    AnnotationTarget.TYPEALIAS
)
annotation class ExperimentalPrismApi
