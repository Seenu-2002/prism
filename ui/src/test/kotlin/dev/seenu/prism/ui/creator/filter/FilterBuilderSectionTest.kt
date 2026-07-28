package dev.seenu.prism.ui.creator.filter

import dev.seenu.prism.core.query.FilterOperator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FilterBuilderSectionTest {

    @Test
    fun errorMessageAt_returnsNull_whenValidationIsValid() {
        val message = errorMessageAt("root/0", FilterTreeValidationState.Valid)

        assertNull(message)
    }

    @Test
    fun errorMessageAt_returnsNull_whenPathHasNoMatchingError() {
        val validation = FilterTreeValidationState.Invalid(
            listOf(FilterTreeValidationError.MissingColumn("root/1"))
        )

        val message = errorMessageAt("root/0", validation)

        assertNull(message)
    }

    @Test
    fun errorMessageAt_returnsMatchingMessage_forPath() {
        val validation = FilterTreeValidationState.Invalid(
            listOf(
                FilterTreeValidationError.MissingColumn("root/0"),
                FilterTreeValidationError.MissingValue("root/1")
            )
        )

        assertEquals("Choose a column", errorMessageAt("root/0", validation))
        assertEquals("Enter a value", errorMessageAt("root/1", validation))
    }

    @Test
    fun errorMessageFor_rendersEmptyGroupMessage() {
        val message = errorMessageFor(FilterTreeValidationError.EmptyGroup("root"))

        assertEquals("Add at least one rule or group", message)
    }

    @Test
    fun errorMessageFor_rendersMissingColumnMessage() {
        val message = errorMessageFor(FilterTreeValidationError.MissingColumn("root/0"))

        assertEquals("Choose a column", message)
    }

    @Test
    fun errorMessageFor_rendersMissingValueMessage() {
        val message = errorMessageFor(FilterTreeValidationError.MissingValue("root/0"))

        assertEquals("Enter a value", message)
    }

    @Test
    fun errorMessageFor_rendersUnsupportedOperatorMessage() {
        val message = errorMessageFor(
            FilterTreeValidationError.UnsupportedOperator("root/0", FilterOperator.GREATER_THAN)
        )

        assertEquals("GREATER_THAN is not supported for this column", message)
    }

    @Test
    fun errorMessageFor_rendersStaleColumnMessage() {
        val message = errorMessageFor(FilterTreeValidationError.StaleColumn("root/0", "deleted_column"))

        assertEquals("Column 'deleted_column' no longer exists", message)
    }

    @Test
    fun errorMessageFor_rendersInvalidValueReason() {
        val message = errorMessageFor(FilterTreeValidationError.InvalidValue("root/0", "Value is not a valid number"))

        assertEquals("Value is not a valid number", message)
    }

    @Test
    fun groupOperatorLabel_rendersGuidedAndOrCopy() {
        assertEquals("Match ALL (AND)", groupOperatorLabel(dev.seenu.prism.core.query.FilterGroupOperator.AND))
        assertEquals("Match ANY (OR)", groupOperatorLabel(dev.seenu.prism.core.query.FilterGroupOperator.OR))
    }

    @Test
    fun groupRemoveContentDescription_usesRootAndNestedWording() {
        assertEquals("Clear filters", groupRemoveContentDescription(true))
        assertEquals("Remove group", groupRemoveContentDescription(false))
    }

    @Test
    fun addLabels_useGuidedCopy() {
        assertEquals("+ Add Condition", addConditionLabel())
        assertEquals("+ Add Group", addGroupLabel())
    }
}
