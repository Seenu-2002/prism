package dev.seenu.prism.core.model

import dev.seenu.prism.core.query.Filter
import dev.seenu.prism.core.query.FilterGroup
import dev.seenu.prism.core.query.FilterGroupOperator
import dev.seenu.prism.core.query.FilterOperator
import dev.seenu.prism.core.query.canonicalFilterExpression
import dev.seenu.prism.core.query.effectiveFilters
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class ChartConfigTest {

    private fun baseConfig(
        filters: List<Filter> = emptyList(),
        filterExpression: dev.seenu.prism.core.query.FilterExpression? = null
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
    fun `canonical root is null when there is no filtering`() {
        baseConfig().canonicalFilterExpression().shouldBeNull()
    }

    @Test
    fun `legacy filters only config normalizes to an AND tree`() {
        val filters = listOf(
            Filter("category", FilterOperator.EQUALS, "Food"),
            Filter("amount", FilterOperator.GREATER_THAN, "10")
        )

        val config = baseConfig(filters = filters)

        config.canonicalFilterExpression() shouldBe FilterGroup(FilterGroupOperator.AND, filters)
        config.effectiveFilters() shouldBe filters
    }

    @Test
    fun `mixed filters and filterExpression prefers filterExpression`() {
        val legacyFilters = listOf(Filter("category", FilterOperator.EQUALS, "Food"))
        val nestedExpression = FilterGroup(
            operator = FilterGroupOperator.OR,
            children = listOf(
                Filter("category", FilterOperator.EQUALS, "Travel"),
                Filter("category", FilterOperator.EQUALS, "Transport")
            )
        )

        val config = baseConfig(filters = legacyFilters, filterExpression = nestedExpression)

        config.canonicalFilterExpression() shouldBe nestedExpression
        config.effectiveFilters() shouldBe nestedExpression.children.filterIsInstance<Filter>()
    }

    @Test
    fun `canonical root shape is always null or a FilterGroup`() {
        val bareRuleConfig = baseConfig(
            filterExpression = Filter("category", FilterOperator.EQUALS, "Food")
        )

        val root: FilterGroup? = bareRuleConfig.canonicalFilterExpression()

        root shouldBe FilterGroup(
            FilterGroupOperator.AND,
            listOf(Filter("category", FilterOperator.EQUALS, "Food"))
        )
    }
}
