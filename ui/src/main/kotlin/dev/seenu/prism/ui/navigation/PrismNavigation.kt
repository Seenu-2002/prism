package dev.seenu.prism.ui.navigation

import android.util.Log
import android.util.Base64
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.seenu.prism.ui.creator.ChartCreatorViewModel
import dev.seenu.prism.ui.creator.PrismChartCreatorScreen
import dev.seenu.prism.ui.creator.PrismChartFilterEditorScreen
import dev.seenu.prism.ui.creator.filter.FilterDraftAction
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

    /** Full-screen filter editor for the shared creator session. */
    const val FILTER_EDITOR = "prism_filter_editor"

    /** Chart detail screen for fullscreen viewing and drilldown. */
    const val DETAIL = "prism_detail/{chartId}"

    /** Drilldown records screen for selected chart data point. */
    const val DRILLDOWN = "prism_drilldown/{chartId}/{xAxisValue}/{xAxisIsNull}"
    private const val ROUTE_ARG_ENCODING_PREFIX = "prismb64_"
    private val ROUTE_ARG_PAYLOAD_REGEX = Regex("^[A-Za-z0-9_-]*$")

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
    fun drilldown(chartId: String, xAxisValue: String, xAxisIsNull: Boolean = false): String {
        return "prism_drilldown/${encodeRouteArg(chartId)}/${encodeRouteArg(xAxisValue)}/${encodeRouteArg(xAxisIsNull.toString())}"
    }

    /** Builds the route for the full-screen filter editor. */
    fun filterEditor(): String = FILTER_EDITOR

    internal fun encodeRouteArg(value: String): String {
        val encoded = Base64.encodeToString(
            value.toByteArray(Charsets.UTF_8),
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
        return ROUTE_ARG_ENCODING_PREFIX + encoded
    }

    internal fun decodeRouteArg(value: String): String {
        require(value.startsWith(ROUTE_ARG_ENCODING_PREFIX))
        val payload = value.removePrefix(ROUTE_ARG_ENCODING_PREFIX)
        require(ROUTE_ARG_PAYLOAD_REGEX.matches(payload))
        val decodedBytes = Base64.decode(payload, Base64.URL_SAFE)
        return decodedBytes.toString(Charsets.UTF_8)
    }

    internal fun decodeRouteArgOrNull(value: String): String? {
        if (!value.startsWith(ROUTE_ARG_ENCODING_PREFIX)) {
            return null
        }
        return runCatching { decodeRouteArg(value) }.getOrNull()
    }

    internal fun decodeBooleanRouteArgOrNull(value: String): Boolean? {
        return when (decodeRouteArgOrNull(value)) {
            "true" -> true
            "false" -> false
            else -> null
        }
    }

    internal fun recoverFromMalformedRoute(
        popBackStack: () -> Boolean,
        navigateToDashboard: () -> Unit
    ) {
        if (!popBackStack()) {
            navigateToDashboard()
        }
    }

    internal fun finishCreatorSession(
        popBackStack: () -> Boolean,
        resetCreatorSession: () -> Unit,
        navigateToDashboard: () -> Unit
    ) {
        if (popBackStack()) {
            resetCreatorSession()
        } else {
            resetCreatorSession()
            navigateToDashboard()
        }
    }

    internal fun recoverFromInvalidFilterEditorEntry(
        hasCreatorBackStack: Boolean,
        clearCreatorDraft: () -> Unit,
        popBackStack: () -> Boolean,
        resetCreatorSession: () -> Unit,
        navigateToDashboard: () -> Unit
    ) {
        clearCreatorDraft()
        val popped = popBackStack()
        if (hasCreatorBackStack && popped) {
            return
        }
        resetCreatorSession()
        navigateToDashboard()
    }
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
    val chartCreatorViewModel: ChartCreatorViewModel = viewModel()
    val creatorUiState by chartCreatorViewModel.uiState.collectAsState()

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
                onSave = {
                    PrismRoutes.finishCreatorSession(
                        popBackStack = { navController.popBackStack() },
                        resetCreatorSession = { chartCreatorViewModel.reset() },
                        navigateToDashboard = { navController.navigate(PrismRoutes.DASHBOARD) }
                    )
                },
                onCancel = {
                    PrismRoutes.finishCreatorSession(
                        popBackStack = { navController.popBackStack() },
                        resetCreatorSession = { chartCreatorViewModel.reset() },
                        navigateToDashboard = { navController.navigate(PrismRoutes.DASHBOARD) }
                    )
                },
                onEditFilters = {
                    navController.navigate(PrismRoutes.filterEditor())
                },
                viewModel = chartCreatorViewModel
            )
        }

        composable(PrismRoutes.FILTER_EDITOR) {
            val selectedTable = creatorUiState.selectedTable
            if (selectedTable == null) {
                val hasCreatorBackStack = navController.previousBackStackEntry?.destination?.route == PrismRoutes.CREATOR
                LaunchedEffect(creatorUiState.selectedTable?.tableName ?: "missing") {
                    Log.w(
                        "PrismNavigation",
                        "Ignoring filter editor navigation because no table is selected"
                    )
                    PrismRoutes.recoverFromInvalidFilterEditorEntry(
                        hasCreatorBackStack = hasCreatorBackStack,
                        clearCreatorDraft = { chartCreatorViewModel.onFilterAction(FilterDraftAction.Clear) },
                        popBackStack = { navController.popBackStack() },
                        resetCreatorSession = { chartCreatorViewModel.reset() },
                        navigateToDashboard = { navController.navigate(PrismRoutes.DASHBOARD) }
                    )
                }
                return@composable
            }

            PrismChartFilterEditorScreen(
                onBack = { navController.popBackStack() },
                viewModel = chartCreatorViewModel
            )
        }

        composable(
            route = PrismRoutes.DETAIL,
            arguments = listOf(navArgument("chartId") { type = NavType.StringType })
        ) { backStackEntry ->
            val encodedChartId = backStackEntry.arguments?.getString("chartId")
            val chartId = encodedChartId?.let(PrismRoutes::decodeRouteArgOrNull)
            if (chartId.isNullOrBlank()) {
                Log.w(
                    "PrismNavigation",
                    "Ignoring detail navigation due to malformed chartId arg: '$encodedChartId'"
                )
                PrismRoutes.recoverFromMalformedRoute(
                    popBackStack = { navController.popBackStack() },
                    navigateToDashboard = { navController.navigate(PrismRoutes.DASHBOARD) }
                )
                return@composable
            }
            PrismChartDetailScreen(
                chartId = chartId,
                onBack = { navController.popBackStack() },
                onShowDrilldown = { selectedChartId, selectedXAxisValue, selectedXAxisIsNull ->
                    navController.navigate(
                        PrismRoutes.drilldown(
                            chartId = selectedChartId,
                            xAxisValue = selectedXAxisValue,
                            xAxisIsNull = selectedXAxisIsNull
                        )
                    )
                }
            )
        }

        composable(
            route = PrismRoutes.DRILLDOWN,
            arguments = listOf(
                navArgument("chartId") { type = NavType.StringType },
                navArgument("xAxisValue") { type = NavType.StringType },
                navArgument("xAxisIsNull") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val encodedChartId = backStackEntry.arguments?.getString("chartId")
            val chartId = encodedChartId?.let(PrismRoutes::decodeRouteArgOrNull)
            if (chartId == null) {
                Log.w("PrismNavigation", "Ignoring drilldown navigation due to malformed chartId arg: '$encodedChartId'")
                PrismRoutes.recoverFromMalformedRoute(
                    popBackStack = { navController.popBackStack() },
                    navigateToDashboard = { navController.navigate(PrismRoutes.DASHBOARD) }
                )
                return@composable
            }
            val encodedXAxisValue = backStackEntry.arguments?.getString("xAxisValue")
            val xAxisValue = encodedXAxisValue?.let(PrismRoutes::decodeRouteArgOrNull)
            if (xAxisValue == null) {
                Log.w(
                    "PrismNavigation",
                    "Ignoring drilldown navigation due to malformed xAxisValue arg: '$encodedXAxisValue'"
                )
                PrismRoutes.recoverFromMalformedRoute(
                    popBackStack = { navController.popBackStack() },
                    navigateToDashboard = { navController.navigate(PrismRoutes.DASHBOARD) }
                )
                return@composable
            }
            val encodedXAxisIsNull = backStackEntry.arguments?.getString("xAxisIsNull")
            val xAxisIsNull = encodedXAxisIsNull?.let(PrismRoutes::decodeBooleanRouteArgOrNull)
            if (xAxisIsNull == null) {
                Log.w(
                    "PrismNavigation",
                    "Ignoring drilldown navigation due to malformed xAxisIsNull arg: '$encodedXAxisIsNull'"
                )
                PrismRoutes.recoverFromMalformedRoute(
                    popBackStack = { navController.popBackStack() },
                    navigateToDashboard = { navController.navigate(PrismRoutes.DASHBOARD) }
                )
                return@composable
            }
            PrismDrilldownRecordsScreen(
                chartId = chartId,
                selectedXAxisValue = xAxisValue,
                selectedXAxisIsNull = xAxisIsNull,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
