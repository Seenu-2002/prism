package dev.seenu.prism.core.labels

/**
 * Default [ColumnLabelProvider] that converts snake_case column names to Title Case labels.
 *
 * Examples:
 * - `transaction_date` → `Transaction Date`
 * - `user_id` → `User Id`
 * - `id` → `Id`
 * - `__leading__underscores__` → `Leading Underscores`
 *
 * Leading and consecutive underscores are treated as delimiters and collapsed.
 */
public class TitleCaseColumnLabelProvider : ColumnLabelProvider {
    override fun resolveLabel(tableName: String, columnName: String): String {
        if (columnName.isEmpty()) return columnName

        // Replace underscores with spaces, collapse consecutive underscores
        val normalized = columnName
            .replace(Regex("_+"), " ")
            .trim()

        if (normalized.isEmpty()) return ""

        // Title case: split on space, capitalize first char of each word, rejoin
        return normalized
            .split(" ")
            .joinToString(" ") { word ->
                if (word.isEmpty()) "" else word[0].uppercase() + word.drop(1).lowercase()
            }
    }
}
