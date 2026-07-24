package dev.seenu.prism.core.labels

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class TitleCaseColumnLabelProviderTest {

    private val provider = TitleCaseColumnLabelProvider()

    @Test
    fun `test_snake_case_converts_to_title_case`() {
        provider.resolveLabel("users", "transaction_date")
            .shouldBe("Transaction Date")
    }

    @Test
    fun `test_user_id_converts_correctly`() {
        provider.resolveLabel("users", "user_id")
            .shouldBe("User Id")
    }

    @Test
    fun `test_single_word_id_converts_correctly`() {
        provider.resolveLabel("users", "id")
            .shouldBe("Id")
    }

    @Test
    fun `test_leading_underscores_are_collapsed`() {
        provider.resolveLabel("users", "_leading_underscore")
            .shouldBe("Leading Underscore")
    }

    @Test
    fun `test_double_underscores_are_collapsed`() {
        provider.resolveLabel("users", "__double__underscore__")
            .shouldBe("Double Underscore")
    }

    @Test
    fun `test_empty_string_returns_empty`() {
        provider.resolveLabel("users", "")
            .shouldBe("")
    }

    @Test
    fun `test_all_underscores_returns_empty`() {
        provider.resolveLabel("users", "___")
            .shouldBe("")
    }

    @Test
    fun `test_already_title_cased_stays_unchanged`() {
        provider.resolveLabel("users", "Transaction Date")
            .shouldBe("Transaction Date")
    }
}
