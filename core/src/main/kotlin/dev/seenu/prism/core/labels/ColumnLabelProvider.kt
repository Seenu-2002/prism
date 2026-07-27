package dev.seenu.prism.core.labels

/**
 * Contract for resolving human-readable display labels for database column names.
 *
 * Implementations map raw column names (e.g., `transaction_date`) to presentation strings
 * (e.g., `Transaction Date`). This is the sole responsibility of this interface.
 *
 * **Exception safety:** Implementations must handle all edge cases gracefully; exceptions
 * are not expected by callers, so throwing is a contract violation.
 */
public interface ColumnLabelProvider {
    /**
     * Resolve a display label for a given column name within a table context.
     *
     * @param tableName The table/entity name for context (e.g., `users`, `transactions`).
     * @param columnName The raw database column name (e.g., `transaction_date`).
     * @return A human-readable display label (e.g., `Transaction Date`), or the raw
     *         `columnName` if no mapping is available. Must never throw.
     */
    public fun resolveLabel(tableName: String, columnName: String): String
}
