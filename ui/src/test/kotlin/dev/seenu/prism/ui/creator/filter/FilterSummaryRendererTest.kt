package dev.seenu.prism.ui.creator.filter

import dev.seenu.prism.core.annotations.PrismColumnType
import dev.seenu.prism.core.model.ColumnSchema
import dev.seenu.prism.core.query.Filter
import dev.seenu.prism.core.query.FilterGroup
import dev.seenu.prism.core.query.FilterGroupOperator
import dev.seenu.prism.core.query.FilterOperator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FilterSummaryRendererTest {

    private val columns = listOf(
        ColumnSchema("category", "Category", PrismColumnType.TEXT),
        ColumnSchema("amount", "Amount", PrismColumnType.NUMBER),
        ColumnSchema("created_at", "Created At", PrismColumnType.DATE),
        ColumnSchema("is_active", "Is Active", PrismColumnType.BOOLEAN),
        ColumnSchema("deleted_at", "Deleted At", PrismColumnType.DATE)
    )

    @Test
    fun renderFilterSummary_rendersSingleRuleCopy() {
        val draft = Filter("category", FilterOperator.EQUALS, "Food")

        assertEquals("Category = Food", renderFilterSummary(draft, columns))
    }

    @Test
    fun renderFilterSummary_collapsesRootAndGroupWithSingleRule() {
        val draft = FilterGroup(
            FilterGroupOperator.AND,
            listOf(Filter("amount", FilterOperator.GREATER_THAN, "12.500"))
        )

        assertEquals("Amount > 12.5", renderFilterSummary(draft, columns))
    }

    @Test
    fun renderFilterSummary_rendersNestedGroups_withParentheses() {
        val draft = FilterGroup(
            FilterGroupOperator.AND,
            listOf(
                Filter("category", FilterOperator.EQUALS, "Food"),
                FilterGroup(
                    FilterGroupOperator.OR,
                    listOf(
                        Filter("amount", FilterOperator.GREATER_THAN, "100"),
                        Filter("deleted_at", FilterOperator.IS_NOT_NULL, "")
                    )
                )
            )
        )

        assertEquals(
            "Match ALL (AND)(Category = Food, Match ANY (OR)(Amount > 100, Deleted At is not null))",
            renderFilterSummary(draft, columns)
        )
    }

    @Test
    fun renderFilterSummary_rendersEmptyGroupPlaceholder() {
        val draft = FilterGroup(FilterGroupOperator.OR, emptyList())

        assertEquals("Match ANY (OR)(<empty group>)", renderFilterSummary(draft, columns))
    }

    @Test
    fun renderFilterSummary_collapsesMissingColumn() {
        val draft = Filter("missing", FilterOperator.EQUALS, "Food")

        assertEquals("Column no longer exists", renderFilterSummary(draft, columns))
    }

    @Test
    fun renderFilterSummary_canonicalizesNumberBooleanAndDateValues() {
        val numberRule = Filter("amount", FilterOperator.EQUALS, "0012.3400")
        val booleanRule = Filter("is_active", FilterOperator.EQUALS, "TRUE")
        val dateRule = Filter("created_at", FilterOperator.EQUALS, "1704067200000")

        assertEquals("Amount = 12.34", renderFilterSummary(numberRule, columns))
        assertEquals("Is Active = true", renderFilterSummary(booleanRule, columns))
        assertEquals("Created At = 1704067200000", renderFilterSummary(dateRule, columns))
    }

    @Test
    fun renderFilterSummary_usesMissingValuePlaceholder_forBlankOrInvalidValues() {
        val draft = FilterGroup(
            FilterGroupOperator.AND,
            listOf(Filter("amount", FilterOperator.GREATER_THAN, ""))
        )

        assertEquals("Amount > <missing value>", renderFilterSummary(draft, columns))
    }

    @Test
    fun firstFilterValidationWarning_returnsFirstValidationMessage() {
        val validation = FilterTreeValidationState.Invalid(
            listOf(
                FilterTreeValidationError.MissingColumn("root/0"),
                FilterTreeValidationError.MissingValue("root/1")
            )
        )

        assertEquals("Choose a column", firstFilterValidationWarning(validation))
    }

    @Test
    fun firstFilterValidationWarning_returnsNull_forValidDraft() {
        assertNull(firstFilterValidationWarning(FilterTreeValidationState.Valid))
    }
}
