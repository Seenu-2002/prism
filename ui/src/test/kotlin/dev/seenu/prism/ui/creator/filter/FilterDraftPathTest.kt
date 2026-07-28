package dev.seenu.prism.ui.creator.filter

import dev.seenu.prism.core.query.Filter
import dev.seenu.prism.core.query.FilterExpression
import dev.seenu.prism.core.query.FilterGroup
import dev.seenu.prism.core.query.FilterGroupOperator
import dev.seenu.prism.core.query.FilterOperator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class FilterDraftPathTest {

    @Test
    fun parse_returnsEmptyIndices_forRoot() {
        assertEquals(emptyList<Int>(), FilterDraftPath.parse(FilterDraftPath.ROOT))
    }

    @Test
    fun parse_returnsIndices_forNestedPath() {
        assertEquals(listOf(0, 1, 2), FilterDraftPath.parse("root/0/1/2"))
    }

    @Test
    fun child_appendsIndexSegment() {
        assertEquals("root/0", FilterDraftPath.child("root", 0))
        assertEquals("root/0/1", FilterDraftPath.child("root/0", 1))
    }

    @Test
    fun addRule_createsRootGroup_whenDraftIsNull() {
        val rule = Filter("category", FilterOperator.EQUALS, "Food")

        val result = (null as FilterExpression?).addRule(FilterDraftPath.ROOT, rule)

        assertEquals(FilterGroup(FilterGroupOperator.AND, listOf(rule)), result)
    }

    @Test
    fun addRule_appendsToExistingGroup() {
        val existingRule = Filter("category", FilterOperator.EQUALS, "Food")
        val draft: FilterExpression = FilterGroup(FilterGroupOperator.AND, listOf(existingRule))
        val newRule = Filter("amount", FilterOperator.GREATER_THAN, "100")

        val result = draft.addRule(FilterDraftPath.ROOT, newRule)

        assertEquals(FilterGroup(FilterGroupOperator.AND, listOf(existingRule, newRule)), result)
    }

    @Test
    fun addRule_appendsToNestedGroup() {
        val nested = FilterGroup(FilterGroupOperator.OR, emptyList())
        val draft: FilterExpression = FilterGroup(FilterGroupOperator.AND, listOf(nested))
        val newRule = Filter("category", FilterOperator.EQUALS, "Food")

        val result = draft.addRule("root/0", newRule)

        assertEquals(
            FilterGroup(
                FilterGroupOperator.AND,
                listOf(FilterGroup(FilterGroupOperator.OR, listOf(newRule)))
            ),
            result
        )
    }

    @Test
    fun addGroup_createsRootGroup_whenDraftIsNull() {
        val result = (null as FilterExpression?).addGroup(FilterDraftPath.ROOT)

        assertEquals(
            FilterGroup(FilterGroupOperator.AND, listOf(FilterGroup(FilterGroupOperator.AND, emptyList()))),
            result
        )
    }

    @Test
    fun updateRule_replacesRuleAtNestedPath() {
        val originalRule = Filter("category", FilterOperator.EQUALS, "Food")
        val draft: FilterExpression = FilterGroup(
            FilterGroupOperator.AND,
            listOf(FilterGroup(FilterGroupOperator.OR, listOf(originalRule)))
        )
        val updatedRule = Filter("category", FilterOperator.EQUALS, "Travel")

        val result = draft.updateRule("root/0/0", updatedRule)

        assertEquals(
            FilterGroup(
                FilterGroupOperator.AND,
                listOf(FilterGroup(FilterGroupOperator.OR, listOf(updatedRule)))
            ),
            result
        )
    }

    @Test
    fun updateRule_returnsNull_whenDraftIsNull() {
        val result = (null as FilterExpression?).updateRule("root/0", Filter("x", FilterOperator.EQUALS, "y"))

        assertNull(result)
    }

    @Test
    fun updateGroupOperator_changesOperatorAtPath() {
        val draft: FilterExpression = FilterGroup(
            FilterGroupOperator.AND,
            listOf(FilterGroup(FilterGroupOperator.AND, emptyList()))
        )

        val result = draft.updateGroupOperator("root/0", FilterGroupOperator.OR)

        assertEquals(
            FilterGroup(FilterGroupOperator.AND, listOf(FilterGroup(FilterGroupOperator.OR, emptyList()))),
            result
        )
    }

    @Test
    fun removeNode_removesChildAtPath() {
        val ruleToKeep = Filter("category", FilterOperator.EQUALS, "Food")
        val ruleToRemove = Filter("amount", FilterOperator.GREATER_THAN, "100")
        val draft: FilterExpression = FilterGroup(FilterGroupOperator.AND, listOf(ruleToKeep, ruleToRemove))

        val result = draft.removeNode("root/1")

        assertEquals(FilterGroup(FilterGroupOperator.AND, listOf(ruleToKeep)), result)
    }

    @Test
    fun removeNode_clearsDraft_whenPathIsRoot() {
        val draft: FilterExpression = FilterGroup(
            FilterGroupOperator.AND,
            listOf(Filter("category", FilterOperator.EQUALS, "Food"))
        )

        val result = draft.removeNode(FilterDraftPath.ROOT)

        assertNull(result)
    }

    @Test
    fun collapseIfEmpty_returnsNull_forEmptyRootGroup() {
        val draft: FilterExpression = FilterGroup(FilterGroupOperator.AND, emptyList())

        assertNull(draft.collapseIfEmpty())
    }

    @Test
    fun collapseIfEmpty_preservesNonEmptyGroup() {
        val draft: FilterExpression = FilterGroup(
            FilterGroupOperator.AND,
            listOf(Filter("category", FilterOperator.EQUALS, "Food"))
        )

        assertEquals(draft, draft.collapseIfEmpty())
    }

    @Test
    fun updateRule_throws_whenPathAddressesRoot() {
        val draft: FilterExpression = FilterGroup(FilterGroupOperator.AND, emptyList())

        assertThrows(IllegalArgumentException::class.java) {
            draft.updateRule(FilterDraftPath.ROOT, Filter("x", FilterOperator.EQUALS, "y"))
        }
    }
}
