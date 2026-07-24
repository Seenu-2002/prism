package dev.seenu.prism.sample.charts

import dev.seenu.prism.core.labels.ColumnLabelProvider
import dev.seenu.prism.core.labels.TitleCaseColumnLabelProvider

/**
 * Demo-only label provider for the sample table chart.
 *
 * It shows explicit labels for the showcased transaction table and falls back to
 * Prism's standard title-casing behavior for anything else.
 */
object DemoTableLabelProvider : ColumnLabelProvider {

    private val fallback = TitleCaseColumnLabelProvider()

    override fun resolveLabel(tableName: String, columnName: String): String {
        return when (tableName) {
            "transactions" -> when (columnName) {
                "transaction_date" -> "Transaction Date"
                "category" -> "Expense Category"
                "amount" -> "Amount"
                "status" -> "Payment Status"
                else -> fallback.resolveLabel(tableName, columnName)
            }
            else -> fallback.resolveLabel(tableName, columnName)
        }
    }
}
