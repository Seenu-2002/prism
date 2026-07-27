package dev.seenu.prism.sample.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import dev.seenu.prism.core.annotations.PrismColumn
import dev.seenu.prism.core.annotations.PrismColumnType
import dev.seenu.prism.core.annotations.PrismEntity

/**
 * Sample habit tracking entity demonstrating @PrismEntity annotation usage.
 */
@PrismEntity(displayName = "Habits")
@Entity(tableName = "habits")
data class Habit(
    @PrimaryKey(autoGenerate = true)
    @PrismColumn(displayName = "ID")
    val id: Long = 0,

    @PrismColumn(displayName = "Habit Name")
    val name: String,

    @PrismColumn(displayName = "Completed", type = PrismColumnType.BOOLEAN)
    val completed: Boolean,

    @PrismColumn(displayName = "Date", type = PrismColumnType.DATE)
    val date: Long,

    @PrismColumn(displayName = "Streak Count", type = PrismColumnType.NUMBER)
    val streakCount: Int,

    @PrismColumn(displayName = "Category")
    val category: String
)
