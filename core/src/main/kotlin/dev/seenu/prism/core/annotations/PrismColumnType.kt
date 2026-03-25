package dev.seenu.prism.core.annotations

/**
 * Defines the analytical type of a column in Prism.
 *
 * This type determines how Prism treats the column for aggregation,
 * filtering, grouping, and chart axis assignment.
 */
enum class PrismColumnType {
    /** Automatically infer the column type from the Kotlin/Room field type. */
    AUTO,
    /** Free-form text. Used as labels, categories, or group-by dimensions. */
    TEXT,
    /** Numeric value. Used as measures for aggregation (sum, avg, count, etc.). */
    NUMBER,
    /** Date or timestamp. Used for time-series axes and date-based grouping. */
    DATE,
    /** Boolean flag. Used for filtering and segmentation. */
    BOOLEAN
}
