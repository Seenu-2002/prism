package dev.seenu.prism.core.model

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ChartTypeTest {

    @Test
    fun `chartType contains table`() {
        assertTrue(ChartType.entries.contains(ChartType.TABLE))
    }
}
