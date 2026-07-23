package dev.seenu.prism.core.model

/**
 * Shared metadata conventions for [DataPoint.metadata].
 */
object DataPointMetadata {

    /**
     * Sentinel value used to represent SQL `NULL` in [DataPoint.metadata].
     *
     * Metadata values are strings only, so `NULL` requires an explicit marker
     * to preserve the distinction between null and empty string.
     */
    const val SQL_NULL_SENTINEL: String = "__prism_sql_null__"
}
