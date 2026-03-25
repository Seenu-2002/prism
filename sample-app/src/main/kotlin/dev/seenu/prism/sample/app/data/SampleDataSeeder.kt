package dev.seenu.prism.sample.app.data

/**
 * Generates realistic sample data for demonstrating Prism analytics.
 */
object SampleDataSeeder {

    /**
     * Seeds the database with sample data across all entities.
     */
    suspend fun seed(database: SampleDatabase) {
        seedExpenses(database.expenseDao())
        seedHabits(database.habitDao())
        seedWorkoutSessions(database.workoutSessionDao())
    }

    private suspend fun seedExpenses(dao: ExpenseDao) {
        val categories = listOf("Food", "Transport", "Entertainment", "Shopping", "Bills", "Health")
        val methods = listOf("Cash", "Credit Card", "Debit Card", "UPI")
        val baseTime = System.currentTimeMillis() - (30L * 24 * 60 * 60 * 1000) // 30 days ago

        val expenses = (1..50).map { i ->
            Expense(
                category = categories[i % categories.size],
                amount = (10 + (i * 7) % 200).toDouble(),
                description = "Sample expense $i",
                date = baseTime + (i * 12L * 60 * 60 * 1000),
                paymentMethod = methods[i % methods.size]
            )
        }
        dao.insertAll(expenses)
    }

    private suspend fun seedHabits(dao: HabitDao) {
        val habitNames = listOf("Meditation", "Reading", "Exercise", "Journaling", "Water Intake")
        val categories = listOf("Health", "Productivity", "Fitness", "Mindfulness", "Health")
        val baseTime = System.currentTimeMillis() - (14L * 24 * 60 * 60 * 1000) // 14 days ago

        val habits = (1..70).map { i ->
            Habit(
                name = habitNames[i % habitNames.size],
                completed = i % 3 != 0,
                date = baseTime + (i * 4L * 60 * 60 * 1000),
                streakCount = (i * 3) % 15,
                category = categories[i % categories.size]
            )
        }
        dao.insertAll(habits)
    }

    private suspend fun seedWorkoutSessions(dao: WorkoutSessionDao) {
        val exercises = listOf("Running", "Cycling", "Swimming", "Yoga", "Weight Training", "HIIT")
        val intensities = listOf("Low", "Medium", "High")
        val baseTime = System.currentTimeMillis() - (21L * 24 * 60 * 60 * 1000) // 21 days ago

        val sessions = (1..40).map { i ->
            WorkoutSession(
                exerciseType = exercises[i % exercises.size],
                durationMinutes = 20 + (i * 5) % 80,
                caloriesBurned = (100 + (i * 11) % 500).toDouble(),
                date = baseTime + (i * 10L * 60 * 60 * 1000),
                intensity = intensities[i % intensities.size]
            )
        }
        dao.insertAll(sessions)
    }
}
