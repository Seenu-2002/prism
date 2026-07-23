package dev.seenu.prism.ui.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import dev.seenu.prism.ui.creator.PrismChartCreatorScreen
import dev.seenu.prism.ui.dashboard.PrismDashboardScreen
import dev.seenu.prism.ui.detail.PrismChartDetailScreen
import dev.seenu.prism.ui.detail.PrismDrilldownRecordsScreen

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

    /** Drilldown records screen for selected chart data point. */
    const val DRILLDOWN = "prism_drilldown/{chartId}/{xAxisValue}"

    private const val EMPTY_ROUTE_ARG_SENTINEL = "__prism_empty_route_arg__"

    /**
     * Builds the detail route for a specific chart.
     *
     * @param chartId The ID of the chart to view.
     * @return The navigation route string.
     */
    fun detail(chartId: String) = "prism_detail/${encodeRouteArg(chartId)}"

    /**
     * Builds the drilldown route for a selected x-axis value.
     */
    fun drilldown(chartId: String, xAxisValue: String): String {
        return "prism_drilldown/${encodeRouteArg(chartId)}/${encodeRouteArg(xAxisValue)}"
    }

    internal fun encodeRouteArg(value: String): String {
        if (value.isEmpty()) {
            return EMPTY_ROUTE_ARG_SENTINEL
        }
        return Uri.encode(value)
    }

    internal fun decodeRouteArg(value: String): String {
        if (value == EMPTY_ROUTE_ARG_SENTINEL) {
            return ""
        }
        return Uri.decode(value)
    }

    internal fun decodeRouteArgOrNull(value: String): String? {
        if (hasMalformedPercentEncoding(value)) {
            return null
        }
        return runCatching { decodeRouteArg(value) }.getOrNull()
    }

    private fun hasMalformedPercentEncoding(value: String): Boolean {
        var index = value.indexOf('%')
        while (index >= 0) {
            if (index + 2 >= value.length) {
                return true
            }
            val first = value[index + 1]
            val second = value[index + 2]
            if (!first.isHexDigit() || !second.isHexDigit()) {
                return true
            }
            index = value.indexOf('%', index + 1)
        }
        return false
    }

    private fun Char.isHexDigit(): Boolean = this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'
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

        composable(
            route = PrismRoutes.DETAIL,
            arguments = listOf(navArgument("chartId") { type = NavType.StringType })
        ) { backStackEntry ->
            val chartId = backStackEntry.arguments?.getString("chartId")
                ?.let(PrismRoutes::decodeRouteArgOrNull)
                ?: return@composable
            PrismChartDetailScreen(
                chartId = chartId,
                onBack = { navController.popBackStack() },
                onShowDrilldown = { selectedChartId, selectedXAxisValue ->
                    navController.navigate(PrismRoutes.drilldown(selectedChartId, selectedXAxisValue))
                }
            )
        }

        composable(
            route = PrismRoutes.DRILLDOWN,
            arguments = listOf(
                navArgument("chartId") { type = NavType.StringType },
                navArgument("xAxisValue") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val chartId = backStackEntry.arguments?.getString("chartId")
                ?.let(PrismRoutes::decodeRouteArgOrNull)
                ?: return@composable
            val xAxisValue = backStackEntry.arguments?.getString("xAxisValue")
                ?.let(PrismRoutes::decodeRouteArgOrNull)
                ?: return@composable
            PrismDrilldownRecordsScreen(
                chartId = chartId,
                selectedXAxisValue = xAxisValue,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
