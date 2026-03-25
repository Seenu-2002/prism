package dev.seenu.prism.core.result

/**
 * Base sealed class for all Prism-specific exceptions.
 *
 * All errors that cross module boundaries in Prism are represented as
 * subtypes of [PrismException], wrapped in [PrismResult.Error].
 *
 * @property message A human-readable description of the error.
 */
sealed class PrismException(message: String) : Exception(message) {

    /**
     * Thrown when schema discovery or validation fails.
     *
     * Common causes include missing tables, incompatible column types,
     * or failure to read PRAGMA table_info.
     */
    class SchemaException(message: String) : PrismException(message)

    /**
     * Thrown when a chart query cannot be executed.
     *
     * Common causes include invalid SQL generation, missing columns
     * referenced in a [ChartConfig], or database access errors.
     */
    class QueryException(message: String) : PrismException(message)

    /**
     * Thrown when chart configuration persistence fails.
     *
     * Common causes include invalid config data, serialization errors,
     * or internal database write failures.
     */
    class ConfigException(message: String) : PrismException(message)
}
