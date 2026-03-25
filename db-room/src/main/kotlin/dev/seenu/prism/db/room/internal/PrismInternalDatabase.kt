package dev.seenu.prism.db.room.internal

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Prism's internal Room database for storing library configuration data.
 *
 * This database is completely separate from the host application's database.
 * It stores chart configurations and any other Prism-internal persistent state.
 */
@Database(
    entities = [ChartConfigEntity::class],
    version = 1,
    exportSchema = true
)
internal abstract class PrismInternalDatabase : RoomDatabase() {

    abstract fun chartConfigDao(): ChartConfigDao

    companion object {
        private const val DATABASE_NAME = "prism_internal.db"

        @Volatile
        private var instance: PrismInternalDatabase? = null

        /**
         * Returns the singleton instance of the internal database.
         *
         * @param context Application context for database creation.
         * @return The [PrismInternalDatabase] singleton.
         */
        fun getInstance(context: Context): PrismInternalDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PrismInternalDatabase::class.java,
                    DATABASE_NAME
                ).build().also { instance = it }
            }
        }
    }
}
