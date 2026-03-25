package dev.seenu.prism.sample.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import dev.seenu.prism.sample.app.data.SampleDataSeeder
import dev.seenu.prism.ui.navigation.PrismNavHost
import dev.seenu.prism.ui.theme.PrismTheme

/**
 * Main activity for the Prism sample application.
 *
 * Demonstrates the full Prism analytics experience with a realistic
 * Room database containing expenses, habits, and workout sessions.
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val app = application as SampleApplication

        setContent {
            PrismTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    // Seed sample data on first launch
                    LaunchedEffect(Unit) {
                        SampleDataSeeder.seed(app.database)
                    }

                    // Drop-in Prism navigation host — that's all it takes!
                    PrismNavHost(modifier = Modifier.fillMaxSize())
                }
            }
        }
    }
}
