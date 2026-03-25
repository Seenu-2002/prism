package dev.seenu.prism.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import dev.seenu.prism.ui.charts.contract.ChartTheme
import dev.seenu.prism.ui.charts.theme.DefaultPrismChartTheme

/**
 * CompositionLocal for providing a [ChartTheme] through the Compose tree.
 */
val LocalPrismChartTheme = staticCompositionLocalOf<ChartTheme> { DefaultPrismChartTheme() }

/**
 * Prism theme wrapper that provides both Material3 theming and chart theming.
 *
 * Wrap your Prism UI screens with this composable to ensure consistent styling
 * across both Material3 components and chart composables.
 *
 * @param chartTheme The [ChartTheme] to use for all chart composables.
 * @param content The composable content to render within this theme.
 */
@Composable
fun PrismTheme(
    chartTheme: ChartTheme = DefaultPrismChartTheme(),
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(
        LocalPrismChartTheme provides chartTheme
    ) {
        MaterialTheme {
            content()
        }
    }
}
