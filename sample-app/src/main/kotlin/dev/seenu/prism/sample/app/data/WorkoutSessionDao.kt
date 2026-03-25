package dev.seenu.prism.sample.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * DAO for the WorkoutSession entity.
 */
@Dao
interface WorkoutSessionDao {
    @Query("SELECT * FROM workout_sessions ORDER BY date DESC")
    fun observeAll(): Flow<List<WorkoutSession>>

    @Insert
    suspend fun insert(session: WorkoutSession)

    @Insert
    suspend fun insertAll(sessions: List<WorkoutSession>)

    @Query("DELETE FROM workout_sessions")
    suspend fun deleteAll()
}
