package dev.seenu.prism.core

import dev.seenu.prism.core.labels.ColumnLabelProvider
import dev.seenu.prism.core.labels.TitleCaseColumnLabelProvider
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class PrismTest {

    @BeforeEach
    fun setUp() {
        Prism.reset()
    }

    @Test
    fun `test_resolveColumnLabel_uses_current_provider`() {
        val provider = TitleCaseColumnLabelProvider()
        Prism.columnLabelProvider = provider

        Prism.resolveColumnLabel("users", "user_id")
            .shouldBe("User Id")
    }

    @Test
    fun `test_resolveColumnLabel_returns_raw_when_provider_is_null`() {
        Prism.columnLabelProvider = null

        Prism.resolveColumnLabel("users", "user_id")
            .shouldBe("user_id")
    }

    @Test
    fun `test_resolveColumnLabel_returns_raw_when_provider_throws`() {
        val throwingProvider = object : ColumnLabelProvider {
            override fun resolveLabel(tableName: String, columnName: String): String {
                throw RuntimeException("Provider error")
            }
        }
        Prism.columnLabelProvider = throwingProvider

        // Should not throw, should return raw columnName
        Prism.resolveColumnLabel("users", "user_id")
            .shouldBe("user_id")
    }

    @Test
    fun `test_reset_clears_columnLabelProvider`() {
        val custom = object : ColumnLabelProvider {
            override fun resolveLabel(tableName: String, columnName: String) = "Custom"
        }
        Prism.columnLabelProvider = custom
        Prism.reset()

        Prism.columnLabelProvider.shouldBeInstanceOf<TitleCaseColumnLabelProvider>()
    }

    @Test
    fun `test_mutating_columnLabelProvider_affects_subsequent_calls`() {
        val provider1 = object : ColumnLabelProvider {
            override fun resolveLabel(tableName: String, columnName: String): String {
                return "Provider1"
            }
        }
        Prism.columnLabelProvider = provider1
        Prism.resolveColumnLabel("users", "user_id").shouldBe("Provider1")

        val provider2 = object : ColumnLabelProvider {
            override fun resolveLabel(tableName: String, columnName: String): String {
                return "Provider2"
            }
        }
        Prism.columnLabelProvider = provider2
        Prism.resolveColumnLabel("users", "user_id").shouldBe("Provider2")
    }
}
