package dev.seenu.prism.core.query

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.serialization.SerializationException
import org.junit.jupiter.api.Test

class FilterTreeSerializationTest {

    @Test
    fun `filter serializes with rule discriminator`() {
        val filter: FilterExpression = Filter("amount", FilterOperator.GREATER_THAN, "100")

        val json = FilterTreeJson.json.encodeToString(FilterExpression.serializer(), filter)

        json shouldBe """{"type":"rule","column":"amount","operator":"GREATER_THAN","value":"100"}"""
    }

    @Test
    fun `filterGroup serializes with group discriminator and nested children`() {
        val tree: FilterExpression = FilterGroup(
            operator = FilterGroupOperator.OR,
            children = listOf(
                Filter("category", FilterOperator.EQUALS, "Food"),
                FilterGroup(
                    operator = FilterGroupOperator.AND,
                    children = listOf(
                        Filter("amount", FilterOperator.GREATER_THAN, "50"),
                        Filter("amount", FilterOperator.LESS_THAN, "200")
                    )
                )
            )
        )

        val json = FilterTreeJson.json.encodeToString(FilterExpression.serializer(), tree)
        val decoded = FilterTreeJson.json.decodeFromString(FilterExpression.serializer(), json)

        decoded shouldBe tree
        json.contains("\"type\":\"group\"") shouldBe true
        json.contains("\"type\":\"rule\"") shouldBe true
    }

    @Test
    fun `polymorphic round trip preserves rule and group node types`() {
        val tree = FilterGroup(
            operator = FilterGroupOperator.AND,
            children = listOf(Filter("status", FilterOperator.EQUALS, "active"))
        )

        val json = FilterTreeJson.json.encodeToString(FilterExpression.serializer(), tree)
        val decoded = FilterTreeJson.json.decodeFromString(FilterExpression.serializer(), json)

        (decoded is FilterGroup) shouldBe true
        ((decoded as FilterGroup).children.single() is Filter) shouldBe true
    }

    @Test
    fun `malformed payload missing discriminator fails to deserialize`() {
        val malformed = """{"column":"amount","operator":"EQUALS","value":"1"}"""

        shouldThrow<SerializationException> {
            FilterTreeJson.json.decodeFromString(FilterExpression.serializer(), malformed)
        }
    }

    @Test
    fun `malformed payload with unknown discriminator fails to deserialize`() {
        val malformed = """{"type":"not-a-real-type","column":"amount"}"""

        shouldThrow<SerializationException> {
            FilterTreeJson.json.decodeFromString(FilterExpression.serializer(), malformed)
        }
    }

    @Test
    fun `resolveFilterExpression prefers filterExpression over legacy filters`() {
        val legacyFilters = listOf(Filter("category", FilterOperator.EQUALS, "Food"))
        val nestedExpression = FilterGroup(
            operator = FilterGroupOperator.OR,
            children = listOf(Filter("category", FilterOperator.EQUALS, "Travel"))
        )

        val canonical = resolveFilterExpression(legacyFilters, nestedExpression)

        canonical shouldBe nestedExpression
    }

    @Test
    fun `resolveFilterExpression normalizes legacy filters into an AND tree`() {
        val legacyFilters = listOf(
            Filter("category", FilterOperator.EQUALS, "Food"),
            Filter("amount", FilterOperator.GREATER_THAN, "10")
        )

        val canonical = resolveFilterExpression(legacyFilters, null)

        canonical shouldBe FilterGroup(FilterGroupOperator.AND, legacyFilters)
    }

    @Test
    fun `resolveFilterExpression wraps a bare rule root into a group`() {
        val bareRule = Filter("category", FilterOperator.EQUALS, "Food")

        val canonical = resolveFilterExpression(emptyList(), bareRule)

        canonical shouldBe FilterGroup(FilterGroupOperator.AND, listOf(bareRule))
    }

    @Test
    fun `resolveFilterExpression returns null when there is no filtering`() {
        resolveFilterExpression(emptyList(), null).shouldBeNull()
    }

    @Test
    fun `flattenFilters collects leaves in depth first order`() {
        val tree = FilterGroup(
            operator = FilterGroupOperator.AND,
            children = listOf(
                Filter("a", FilterOperator.EQUALS, "1"),
                FilterGroup(
                    operator = FilterGroupOperator.OR,
                    children = listOf(
                        Filter("b", FilterOperator.EQUALS, "2"),
                        Filter("c", FilterOperator.EQUALS, "3")
                    )
                )
            )
        )

        tree.flattenFilters() shouldBe listOf(
            Filter("a", FilterOperator.EQUALS, "1"),
            Filter("b", FilterOperator.EQUALS, "2"),
            Filter("c", FilterOperator.EQUALS, "3")
        )
    }

    @Test
    fun `flattenFilters of null group returns empty list`() {
        (null as FilterGroup?).flattenFilters() shouldBe emptyList()
    }
}
