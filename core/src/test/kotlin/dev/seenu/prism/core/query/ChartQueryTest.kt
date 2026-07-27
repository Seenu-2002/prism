package dev.seenu.prism.core.query

import dev.seenu.prism.core.model.ChartConfig
import dev.seenu.prism.core.model.ChartType
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class ChartQueryTest {

    private fun baseConfig(
        filters: List<Filter> = emptyList(),
        filterExpression: FilterExpression? = null
    ) = ChartConfig(
        id = "chart-1",
        title = "Spend by category",
        chartType = ChartType.BAR,
        tableName = "expenses",
        xAxisColumn = "category",
        yAxisColumn = "amount",
        filters = filters,
        filterExpression = filterExpression
    )

    @Test
    fun `fromConfig carries no filter expression when config has no filters`() {
        val query = ChartQuery.fromConfig(baseConfig())

        query.filters shouldBe emptyList()
        query.filterExpression.shouldBeNull()
    }

    @Test
    fun `fromConfig mirrors legacy filters into canonical AND tree`() {
        val filters = listOf(Filter("category", FilterOperator.EQUALS, "Food"))

        val query = ChartQuery.fromConfig(baseConfig(filters = filters))

        query.filters shouldBe filters
        query.filterExpression shouldBe FilterGroup(FilterGroupOperator.AND, filters)
    }

    @Test
    fun `fromConfig flattens nested filterExpression into legacy filters`() {
        val nested = FilterGroup(
            operator = FilterGroupOperator.OR,
            children = listOf(
                Filter("category", FilterOperator.EQUALS, "Food"),
                Filter("category", FilterOperator.EQUALS, "Travel")
            )
        )

        val query = ChartQuery.fromConfig(baseConfig(filterExpression = nested))

        query.filterExpression shouldBe nested
        query.filters shouldBe listOf(
            Filter("category", FilterOperator.EQUALS, "Food"),
            Filter("category", FilterOperator.EQUALS, "Travel")
        )
    }
}
