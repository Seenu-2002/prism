package dev.seenu.prism.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dev.seenu.prism.ui.creator.PrismChartCreatorScreen
import dev.seenu.prism.ui.dashboard.PrismDashboardScreen

/**
 * Navigation routes for the Prism analytics UI.
 */
object PrismRoutes {
    /** Dashboard screen showing all saved charts. */
    const val DASHBOARD = "prism_dashboard"

    /** Chart creator screen for building new charts. */
    const val CREATOR = "prism_creator"

    /** Chart detail screen for fullscreen viewing and drilldown. */
    const val DETAIL = "prism_detail/{chartId}"

    /**
     * Builds the detail route for a specific chart.
     *
     * @param chartId The ID of the chart to view.
     * @return The navigation route string.
     */
    fun detail(chartId: String) = "prism_detail/$chartId"
}

/**
 * Self-contained navigation host for all Prism screens.
 *
 * Drop this into any composable to get the full Prism analytics experience
 * with navigation between dashboard, chart creator, and chart detail screens.
 *
 * @param modifier [Modifier] for layout customization.
 * @param navController Optional [NavHostController] for external navigation control.
 */
@Composable
fun PrismNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    NavHost(
        navController = navController,
        startDestination = PrismRoutes.DASHBOARD,
        modifier = modifier
    ) {
        composable(PrismRoutes.DASHBOARD) {
            PrismDashboardScreen(
                onChartClick = { chartId ->
                    navController.navigate(PrismRoutes.detail(chartId))
                },
                onCreateChart = {
                    navController.navigate(PrismRoutes.CREATOR)
                }
            )
        }

        composable(PrismRoutes.CREATOR) {
            PrismChartCreatorScreen(
                onSave = { navController.popBackStack() },
                onCancel = { navController.popBackStack() }
            )
        }
    }
}
