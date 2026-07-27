package dev.seenu.prism.sample.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import dev.seenu.prism.core.annotations.PrismColumn
import dev.seenu.prism.core.annotations.PrismColumnType
import dev.seenu.prism.core.annotations.PrismEntity

/**
 * Sample workout session entity demonstrating @PrismEntity annotation usage.
 */
@PrismEntity(displayName = "Workout Sessions")
@Entity(tableName = "workout_sessions")
data class WorkoutSession(
    @PrimaryKey(autoGenerate = true)
    @PrismColumn(displayName = "ID")
    val id: Long = 0,

    @PrismColumn(displayName = "Exercise Type")
    val exerciseType: String,

    @PrismColumn(displayName = "Duration (min)", type = PrismColumnType.NUMBER)
    val durationMinutes: Int,

    @PrismColumn(displayName = "Calories Burned", type = PrismColumnType.NUMBER)
    val caloriesBurned: Double,

    @PrismColumn(displayName = "Date", type = PrismColumnType.DATE)
    val date: Long,

    @PrismColumn(displayName = "Intensity")
    val intensity: String
)
