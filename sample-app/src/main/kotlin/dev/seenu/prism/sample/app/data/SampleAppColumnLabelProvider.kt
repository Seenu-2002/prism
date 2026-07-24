package dev.seenu.prism.sample.app.data

import dev.seenu.prism.core.labels.ColumnLabelProvider
import dev.seenu.prism.core.labels.TitleCaseColumnLabelProvider

/**
 * Sample-app label provider that makes workout fields look polished in Prism screens.
 *
 * It overrides only the workout session columns called out in the demo and falls back to
 * Prism's default title-casing for everything else.
 */
object SampleAppColumnLabelProvider : ColumnLabelProvider {

    private val fallback = TitleCaseColumnLabelProvider()

    override fun resolveLabel(tableName: String, columnName: String): String {
        return when (tableName) {
            "workout_sessions" -> when (columnName) {
                "id" -> "ID"
                "exerciseType" -> "Exercise Type"
                "durationMinutes" -> "Duration (min)"
                else -> fallback.resolveLabel(tableName, columnName)
            }
            else -> fallback.resolveLabel(tableName, columnName)
        }
    }
}
