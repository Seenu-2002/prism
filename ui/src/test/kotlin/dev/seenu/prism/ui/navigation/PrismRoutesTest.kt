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

    @Test
    fun drilldownRoute_roundTripsEmptyXAxisValue() {
        val route = PrismRoutes.drilldown("chart-id", "")
        val encodedArgs = route.removePrefix("prism_drilldown/").split("/")

        assertEquals(2, encodedArgs.size)
        assertEquals("chart-id", PrismRoutes.decodeRouteArg(encodedArgs[0]))
        assertEquals("", PrismRoutes.decodeRouteArg(encodedArgs[1]))
    }

    @Test
    fun decodeRouteArgOrNull_returnsNull_forMalformedPercentEncoding() {
        assertEquals(null, PrismRoutes.decodeRouteArgOrNull("%"))
        assertEquals(null, PrismRoutes.decodeRouteArgOrNull("%2"))
        assertEquals(null, PrismRoutes.decodeRouteArgOrNull("%GG"))
    }
}
