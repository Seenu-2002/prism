package dev.seenu.prism.sample.app

import android.app.Application
import dev.seenu.prism.core.Prism
import dev.seenu.prism.core.logging.PrintPrismLogger
import dev.seenu.prism.core.logging.PrismLogLevel
import dev.seenu.prism.db.room.init
import dev.seenu.prism.sample.app.data.SampleDatabase
import dev.seenu.prism.sample.app.data.SampleAppColumnLabelProvider
import dev.seenu.prism.sample.app.data.SampleAppFormatterRegistry

/**
 * Sample application demonstrating Prism initialization.
 *
 * Shows both Option A (automatic discovery) and Option B (explicit registration).
 */
class SampleApplication : Application() {

    lateinit var database: SampleDatabase
        private set

    override fun onCreate() {
        super.onCreate()

        database = SampleDatabase.getInstance(this)

        // Option A — Automatic discovery of all @PrismEntity annotated entities
        Prism.init(context = this, database = database, logger = PrintPrismLogger(minLevel = PrismLogLevel.VERBOSE))
        Prism.columnLabelProvider = SampleAppColumnLabelProvider
        // Override formatter registry so date columns (stored as INTEGER in SQLite)
        // are formatted as human-readable dates instead of comma-separated numbers.
        Prism.uiValueFormatterRegistry = SampleAppFormatterRegistry

        // Option B — Explicit registration (commented out, showing the alternative):
        // Prism.init(
        //     context = this,
        //     database = database,
        //     tables = listOf(Expense::class, Habit::class, WorkoutSession::class)
        // )
    }
}
