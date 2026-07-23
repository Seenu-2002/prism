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

        assertEquals(2, encodedArgs.size)

        val decodedChartId = PrismRoutes.decodeRouteArg(encodedArgs[0])
        val decodedXAxisValue = PrismRoutes.decodeRouteArg(encodedArgs[1])

        assertEquals(chartId, decodedChartId)
        assertEquals(xAxisValue, decodedXAxisValue)
        assertTrue(route.contains("%2F"))
        assertTrue(route.contains("%3F"))
        assertTrue(route.contains("%25"))
    }
}
