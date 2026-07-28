package dev.seenu.prism.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PrismRoutesTest {

    @Test
    fun drilldownRoute_roundTripsEncodedArguments_withSpecialCharacters() {
        val chartId = "chart/id ? 100%"
        val xAxisValue = "A/B test ? value 50%"

        val route = PrismRoutes.drilldown(chartId, xAxisValue)
        val encodedArgs = route.removePrefix("prism_drilldown/").split("/")

        assertEquals(3, encodedArgs.size)

        val decodedChartId = PrismRoutes.decodeRouteArg(encodedArgs[0])
        val decodedXAxisValue = PrismRoutes.decodeRouteArg(encodedArgs[1])
        val decodedXAxisIsNull = PrismRoutes.decodeBooleanRouteArgOrNull(encodedArgs[2])

        assertEquals(chartId, decodedChartId)
        assertEquals(xAxisValue, decodedXAxisValue)
        assertEquals(false, decodedXAxisIsNull)
        assertTrue(encodedArgs.all { it.startsWith("prismb64_") })
    }

    @Test
    fun drilldownRoute_roundTripsEmptyXAxisValue() {
        val route = PrismRoutes.drilldown("chart-id", "")
        val encodedArgs = route.removePrefix("prism_drilldown/").split("/")

        assertEquals(3, encodedArgs.size)
        assertEquals("chart-id", PrismRoutes.decodeRouteArg(encodedArgs[0]))
        assertEquals("", PrismRoutes.decodeRouteArg(encodedArgs[1]))
        assertEquals(false, PrismRoutes.decodeBooleanRouteArgOrNull(encodedArgs[2]))
    }

    @Test
    fun filterEditorRoute_isArgless() {
        assertEquals(PrismRoutes.FILTER_EDITOR, PrismRoutes.filterEditor())
    }

    @Test
    fun drilldownRoute_roundTripsNullXAxisMarker() {
        val route = PrismRoutes.drilldown("chart-id", "", true)
        val encodedArgs = route.removePrefix("prism_drilldown/").split("/")

        assertEquals(3, encodedArgs.size)
        assertEquals("chart-id", PrismRoutes.decodeRouteArg(encodedArgs[0]))
        assertEquals("", PrismRoutes.decodeRouteArg(encodedArgs[1]))
        assertEquals(true, PrismRoutes.decodeBooleanRouteArgOrNull(encodedArgs[2]))
    }

    @Test
    fun decodeRouteArgOrNull_returnsNull_forMalformedEncodedValues() {
        assertEquals(null, PrismRoutes.decodeRouteArgOrNull("plain-text"))
        assertEquals(null, PrismRoutes.decodeRouteArgOrNull("prismb64_@@@"))
    }

    @Test
    fun decodeBooleanRouteArgOrNull_returnsNull_forInvalidBooleanPayload() {
        assertEquals(null, PrismRoutes.decodeBooleanRouteArgOrNull("plain-text"))
        assertEquals(null, PrismRoutes.decodeBooleanRouteArgOrNull(PrismRoutes.encodeRouteArg("maybe")))
    }

    @Test
    fun malformedDrilldownRecovery_navigatesToDashboard_whenPopBackStackFails() {
        var popBackStackCalled = 0
        var navigateToDashboardCalled = 0

        PrismRoutes.recoverFromMalformedRoute(
            popBackStack = {
                popBackStackCalled++
                false
            },
            navigateToDashboard = { navigateToDashboardCalled++ }
        )

        assertEquals(1, popBackStackCalled)
        assertEquals(1, navigateToDashboardCalled)
    }

    @Test
    fun malformedDrilldownRecovery_doesNotNavigateToDashboard_whenPopBackStackSucceeds() {
        var popBackStackCalled = 0
        var navigateToDashboardCalled = 0

        PrismRoutes.recoverFromMalformedRoute(
            popBackStack = {
                popBackStackCalled++
                true
            },
            navigateToDashboard = { navigateToDashboardCalled++ }
        )

        assertEquals(1, popBackStackCalled)
        assertEquals(0, navigateToDashboardCalled)
    }

    @Test
    fun finishCreatorSession_resetsAfterPopBackStackSucceeds() {
        var popBackStackCalled = 0
        var resetCalled = 0
        var navigateToDashboardCalled = 0

        PrismRoutes.finishCreatorSession(
            popBackStack = {
                popBackStackCalled++
                true
            },
            resetCreatorSession = { resetCalled++ },
            navigateToDashboard = { navigateToDashboardCalled++ }
        )

        assertEquals(1, popBackStackCalled)
        assertEquals(1, resetCalled)
        assertEquals(0, navigateToDashboardCalled)
    }

    @Test
    fun finishCreatorSession_resetsAndFallsBackWhenPopBackStackFails() {
        var popBackStackCalled = 0
        var resetCalled = 0
        var navigateToDashboardCalled = 0

        PrismRoutes.finishCreatorSession(
            popBackStack = {
                popBackStackCalled++
                false
            },
            resetCreatorSession = { resetCalled++ },
            navigateToDashboard = { navigateToDashboardCalled++ }
        )

        assertEquals(1, popBackStackCalled)
        assertEquals(1, resetCalled)
        assertEquals(1, navigateToDashboardCalled)
    }

    @Test
    fun invalidFilterEditorRecovery_fallsBackToDashboardWhenPopBackStackFails() {
        var popBackStackCalled = 0
        var clearCalled = 0
        var resetCalled = 0
        var navigateToDashboardCalled = 0

        PrismRoutes.recoverFromInvalidFilterEditorEntry(
            hasCreatorBackStack = true,
            clearCreatorDraft = { clearCalled++ },
            popBackStack = {
                popBackStackCalled++
                false
            },
            resetCreatorSession = { resetCalled++ },
            navigateToDashboard = { navigateToDashboardCalled++ }
        )

        assertEquals(1, popBackStackCalled)
        assertEquals(1, clearCalled)
        assertEquals(1, resetCalled)
        assertEquals(1, navigateToDashboardCalled)
    }

    @Test
    fun invalidFilterEditorRecovery_doesNotResetWhenPopBackStackSucceeds() {
        var popBackStackCalled = 0
        var clearCalled = 0
        var resetCalled = 0
        var navigateToDashboardCalled = 0

        PrismRoutes.recoverFromInvalidFilterEditorEntry(
            hasCreatorBackStack = true,
            clearCreatorDraft = { clearCalled++ },
            popBackStack = {
                popBackStackCalled++
                true
            },
            resetCreatorSession = { resetCalled++ },
            navigateToDashboard = { navigateToDashboardCalled++ }
        )

        assertEquals(1, popBackStackCalled)
        assertEquals(1, clearCalled)
        assertEquals(0, resetCalled)
        assertEquals(0, navigateToDashboardCalled)
    }

    @Test
    fun invalidFilterEditorRecovery_resetsWhenCreatorStackIsMissing() {
        var clearCalled = 0
        var popBackStackCalled = 0
        var resetCalled = 0
        var navigateToDashboardCalled = 0

        PrismRoutes.recoverFromInvalidFilterEditorEntry(
            hasCreatorBackStack = false,
            clearCreatorDraft = { clearCalled++ },
            popBackStack = {
                popBackStackCalled++
                true
            },
            resetCreatorSession = { resetCalled++ },
            navigateToDashboard = { navigateToDashboardCalled++ }
        )

        assertEquals(1, clearCalled)
        assertEquals(1, popBackStackCalled)
        assertEquals(1, resetCalled)
        assertEquals(1, navigateToDashboardCalled)
    }
}
