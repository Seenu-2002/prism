package dev.seenu.prism.sample.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * DAO for the Habit entity.
 */
@Dao
interface HabitDao {
    @Query("SELECT * FROM habits ORDER BY date DESC")
    fun observeAll(): Flow<List<Habit>>

    @Insert
    suspend fun insert(habit: Habit)

    @Insert
    suspend fun insertAll(habits: List<Habit>)

    @Query("DELETE FROM habits")
    suspend fun deleteAll()
}
