package dev.seenu.prism.sample.app.data

import dev.seenu.prism.core.labels.ColumnLabelProvider
import dev.seenu.prism.core.labels.TitleCaseColumnLabelProvider

/**
 * Sample-app label provider that makes all demo tables read nicely in Prism screens.
 *
 * It maps every column in the three demo tables explicitly and falls back to Prism's
 * default title-casing for everything else.
 */
object SampleAppColumnLabelProvider : ColumnLabelProvider {

    private val fallback = TitleCaseColumnLabelProvider()

    override fun resolveLabel(tableName: String, columnName: String): String {
        return when (tableName) {
            "expenses" -> when (columnName) {
                "id" -> "ID"
                "category" -> "Category"
                "amount" -> "Amount"
                "description" -> "Description"
                "date" -> "Date"
                "paymentMethod" -> "Payment Method"
                else -> fallback.resolveLabel(tableName, columnName)
            }
            "habits" -> when (columnName) {
                "id" -> "ID"
                "name" -> "Habit Name"
                "completed" -> "Completed"
                "date" -> "Date"
                "streakCount" -> "Streak Count"
                "category" -> "Category"
                else -> fallback.resolveLabel(tableName, columnName)
            }
            "workout_sessions" -> when (columnName) {
                "id" -> "ID"
                "exerciseType" -> "Exercise Type"
                "durationMinutes" -> "Duration (min)"
                "caloriesBurned" -> "Calories Burned"
                "date" -> "Date"
                "intensity" -> "Intensity"
                else -> fallback.resolveLabel(tableName, columnName)
            }
            else -> fallback.resolveLabel(tableName, columnName)
        }
    }
}
