package dev.seenu.prism.sample.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Sample Room database demonstrating Prism integration with realistic entities.
 */
@Database(
    entities = [Expense::class, Habit::class, WorkoutSession::class],
    version = 1,
    exportSchema = true
)
abstract class SampleDatabase : RoomDatabase() {

    abstract fun expenseDao(): ExpenseDao
    abstract fun habitDao(): HabitDao
    abstract fun workoutSessionDao(): WorkoutSessionDao

    companion object {
        @Volatile
        private var instance: SampleDatabase? = null

        fun getInstance(context: Context): SampleDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SampleDatabase::class.java,
                    "prism_sample.db"
                ).build().also { instance = it }
            }
        }
    }
}
