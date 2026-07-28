package dev.seenu.prism.ui.creator.filter

import dev.seenu.prism.core.annotations.PrismColumnType
import dev.seenu.prism.core.model.ColumnSchema
import dev.seenu.prism.core.query.Filter
import dev.seenu.prism.core.query.FilterGroup
import dev.seenu.prism.core.query.FilterGroupOperator
import dev.seenu.prism.core.query.FilterOperator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FilterDraftModelsTest {

    private val columns = listOf(
        ColumnSchema("category", "Category", PrismColumnType.TEXT),
        ColumnSchema("amount", "Amount", PrismColumnType.NUMBER),
        ColumnSchema("created_at", "Created At", PrismColumnType.DATE),
        ColumnSchema("is_active", "Is Active", PrismColumnType.BOOLEAN)
    )

    @Test
    fun validateFilterDraft_isValid_whenDraftIsNull() {
        val result = validateFilterDraft(null, columns)

        assertEquals(FilterTreeValidationState.Valid, result)
    }

    @Test
    fun validateFilterDraft_isValid_forWellFormedRule() {
        val draft = FilterGroup(
            FilterGroupOperator.AND,
            listOf(Filter("category", FilterOperator.EQUALS, "Food"))
        )

        val result = validateFilterDraft(draft, columns)

        assertEquals(FilterTreeValidationState.Valid, result)
    }

    @Test
    fun validateFilterDraft_flagsEmptyGroup() {
        val draft = FilterGroup(FilterGroupOperator.AND, emptyList())

        val result = validateFilterDraft(draft, columns) as FilterTreeValidationState.Invalid

        assertEquals(listOf(FilterTreeValidationError.EmptyGroup("root")), result.errors)
    }

    @Test
    fun validateFilterDraft_flagsEmptyNestedGroup() {
        val draft = FilterGroup(
            FilterGroupOperator.AND,
            listOf(
                Filter("category", FilterOperator.EQUALS, "Food"),
                FilterGroup(FilterGroupOperator.OR, emptyList())
            )
        )

        val result = validateFilterDraft(draft, columns) as FilterTreeValidationState.Invalid

        assertEquals(listOf(FilterTreeValidationError.EmptyGroup("root/1")), result.errors)
    }

    @Test
    fun validateFilterDraft_flagsMissingColumn() {
        val draft = FilterGroup(FilterGroupOperator.AND, listOf(Filter("", FilterOperator.EQUALS, "Food")))

        val result = validateFilterDraft(draft, columns) as FilterTreeValidationState.Invalid

        assertEquals(listOf(FilterTreeValidationError.MissingColumn("root/0")), result.errors)
    }

    @Test
    fun validateFilterDraft_flagsStaleColumn() {
        val draft = FilterGroup(
            FilterGroupOperator.AND,
            listOf(Filter("deleted_column", FilterOperator.EQUALS, "x"))
        )

        val result = validateFilterDraft(draft, columns) as FilterTreeValidationState.Invalid

        assertEquals(listOf(FilterTreeValidationError.StaleColumn("root/0", "deleted_column")), result.errors)
    }

    @Test
    fun validateFilterDraft_flagsUnsupportedOperator() {
        val draft = FilterGroup(
            FilterGroupOperator.AND,
            listOf(Filter("category", FilterOperator.GREATER_THAN, "Food"))
        )

        val result = validateFilterDraft(draft, columns) as FilterTreeValidationState.Invalid

        assertEquals(
            listOf(FilterTreeValidationError.UnsupportedOperator("root/0", FilterOperator.GREATER_THAN)),
            result.errors
        )
    }

    @Test
    fun validateFilterDraft_flagsMissingValue_unlessNullCheckOperator() {
        val draft = FilterGroup(FilterGroupOperator.AND, listOf(Filter("category", FilterOperator.EQUALS, "")))

        val result = validateFilterDraft(draft, columns) as FilterTreeValidationState.Invalid

        assertEquals(listOf(FilterTreeValidationError.MissingValue("root/0")), result.errors)
    }

    @Test
    fun validateFilterDraft_isValid_forNullCheckOperatorWithoutValue() {
        val draft = FilterGroup(FilterGroupOperator.AND, listOf(Filter("category", FilterOperator.IS_NULL, "")))

        val result = validateFilterDraft(draft, columns)

        assertEquals(FilterTreeValidationState.Valid, result)
    }

    @Test
    fun validateFilterDraft_flagsInvalidNumberValue() {
        val draft = FilterGroup(FilterGroupOperator.AND, listOf(Filter("amount", FilterOperator.EQUALS, "abc")))

        val result = validateFilterDraft(draft, columns) as FilterTreeValidationState.Invalid

        assertTrue(result.errors.single() is FilterTreeValidationError.InvalidValue)
        assertEquals("root/0", result.errors.single().path)
    }

    @Test
    fun validateFilterDraft_collectsErrorsAcrossNestedGroups() {
        val draft = FilterGroup(
            FilterGroupOperator.AND,
            listOf(
                Filter("", FilterOperator.EQUALS, "Food"),
                FilterGroup(
                    FilterGroupOperator.OR,
                    listOf(Filter("amount", FilterOperator.EQUALS, "not-a-number"))
                )
            )
        )

        val result = validateFilterDraft(draft, columns) as FilterTreeValidationState.Invalid

        assertEquals(2, result.errors.size)
        assertEquals(FilterTreeValidationError.MissingColumn("root/0"), result.errors[0])
        assertTrue(result.errors[1] is FilterTreeValidationError.InvalidValue)
        assertEquals("root/1/0", result.errors[1].path)
    }

    @Test
    fun allowedOperatorsFor_number_excludesTextOperators() {
        val operators = allowedOperatorsFor(PrismColumnType.NUMBER)

        assertTrue(FilterOperator.GREATER_THAN in operators)
        assertTrue(FilterOperator.CONTAINS !in operators)
    }

    @Test
    fun allowedOperatorsFor_boolean_isEqualityAndNullChecksOnly() {
        val operators = allowedOperatorsFor(PrismColumnType.BOOLEAN)

        assertEquals(
            setOf(FilterOperator.EQUALS, FilterOperator.NOT_EQUALS, FilterOperator.IS_NULL, FilterOperator.IS_NOT_NULL),
            operators
        )
    }

    @Test
    fun allowedOperatorsFor_unknownType_fallsBackToTextSafeOperators() {
        val operators = allowedOperatorsFor(null)

        assertEquals(allowedOperatorsFor(PrismColumnType.TEXT), operators)
        assertEquals(allowedOperatorsFor(PrismColumnType.AUTO), operators)
    }

    @Test
    fun canonicalRuleValueOrNull_canonicalizesNumberTrimmingTrailingZeros() {
        assertEquals("1213.5", canonicalRuleValueOrNull(PrismColumnType.NUMBER, "1213.500"))
        assertEquals("1213", canonicalRuleValueOrNull(PrismColumnType.NUMBER, "1213.000"))
    }

    @Test
    fun canonicalRuleValueOrNull_rejectsUnparseableNumber() {
        assertEquals(null, canonicalRuleValueOrNull(PrismColumnType.NUMBER, "abc"))
    }

    @Test
    fun canonicalRuleValueOrNull_canonicalizesBooleanSynonyms() {
        assertEquals("true", canonicalRuleValueOrNull(PrismColumnType.BOOLEAN, "1"))
        assertEquals("false", canonicalRuleValueOrNull(PrismColumnType.BOOLEAN, "FALSE"))
    }

    @Test
    fun canonicalRuleValueOrNull_rejectsUnparseableBoolean() {
        assertEquals(null, canonicalRuleValueOrNull(PrismColumnType.BOOLEAN, "maybe"))
    }

    @Test
    fun canonicalRuleValueOrNull_canonicalizesLocalDateToEpochMillis() {
        val expected = java.time.LocalDate.parse("2026-01-01")
            .atStartOfDay(java.time.ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
            .toString()

        assertEquals(expected, canonicalRuleValueOrNull(PrismColumnType.DATE, "2026-01-01"))
    }

    @Test
    fun canonicalRuleValueOrNull_passesThroughAlreadyCanonicalEpochMillis() {
        assertEquals("1704067200000", canonicalRuleValueOrNull(PrismColumnType.DATE, "1704067200000"))
    }

    @Test
    fun canonicalizeFilterDraft_normalizesRuleValuesAcrossTree() {
        val draft = FilterGroup(
            FilterGroupOperator.AND,
            listOf(
                Filter("amount", FilterOperator.EQUALS, "100.500"),
                FilterGroup(
                    FilterGroupOperator.OR,
                    listOf(Filter("is_active", FilterOperator.EQUALS, "1"))
                )
            )
        )

        val result = canonicalizeFilterDraft(draft, columns) as FilterGroup

        assertEquals("100.5", (result.children[0] as Filter).value)
        val nestedRule = (result.children[1] as FilterGroup).children[0] as Filter
        assertEquals("true", nestedRule.value)
    }

    @Test
    fun canonicalizeFilterDraft_clearsValueForNullCheckOperators() {
        val draft = FilterGroup(FilterGroupOperator.AND, listOf(Filter("category", FilterOperator.IS_NULL, "ignored")))

        val result = canonicalizeFilterDraft(draft, columns) as FilterGroup

        assertEquals("", (result.children[0] as Filter).value)
    }
}
