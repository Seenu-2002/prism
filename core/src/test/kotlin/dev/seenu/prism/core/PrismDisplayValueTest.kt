package dev.seenu.prism.core

import dev.seenu.prism.core.annotations.PrismColumnType
import dev.seenu.prism.core.formatting.UiValueFormattingConfig
import dev.seenu.prism.core.formatting.UiValueFormatter
import dev.seenu.prism.core.formatting.UiValueContext
import dev.seenu.prism.core.formatting.UiValueFormatterRegistry
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.ZoneId
import java.time.format.FormatStyle
import java.util.Locale

class PrismDisplayValueTest {

    @BeforeEach
    fun setUp() {
        Prism.reset()
        // Set a specific config for consistent test behavior
        Prism.uiValueFormattingConfig = UiValueFormattingConfig(
            locale = Locale.US,
            zoneId = ZoneId.of("UTC"),
            dateStyle = FormatStyle.MEDIUM,
            timeStyle = FormatStyle.SHORT,
            useGroupingForNumbers = true,
            maxFractionDigits = 2,
            trueLabel = "True",
            falseLabel = "False"
        )
    }

    // ============ NULL HANDLING ============

    @Test
    fun `resolveDisplayValue_returns_null_for_null_raw_value`() {
        val result = Prism.resolveDisplayValue(
            tableName = "users",
            columnName = "name",
            rawValue = null,
            columnType = PrismColumnType.TEXT
        )
        result.shouldBeNull()
    }

    // ============ TYPE DEFAULT PRECEDENCE ============

    @Test
    fun `resolveDisplayValue_uses_type_default_when_no_overrides`() {
        val result = Prism.resolveDisplayValue(
            tableName = "events",
            columnName = "timestamp",
            rawValue = "1609459200000",
            columnType = PrismColumnType.DATE
        )
        // Should use default date/time formatter
        result.shouldBe("Jan 1, 2021, 12:00 AM")
    }

    @Test
    fun `resolveDisplayValue_uses_number_type_default_when_no_overrides`() {
        val result = Prism.resolveDisplayValue(
            tableName = "sales",
            columnName = "quantity",
            rawValue = "1000",
            columnType = PrismColumnType.NUMBER
        )
        result.shouldBe("1,000")
    }

    @Test
    fun `resolveDisplayValue_uses_boolean_type_default_when_no_overrides`() {
        val result = Prism.resolveDisplayValue(
            tableName = "users",
            columnName = "is_active",
            rawValue = "true",
            columnType = PrismColumnType.BOOLEAN
        )
        result.shouldBe("True")
    }

    @Test
    fun `resolveDisplayValue_uses_text_type_default_when_no_overrides`() {
        val result = Prism.resolveDisplayValue(
            tableName = "users",
            columnName = "name",
            rawValue = "John Doe",
            columnType = PrismColumnType.TEXT
        )
        result.shouldBe("John Doe")
    }

    // ============ UNKNOWN/NULL TYPE HANDLING ============

    @Test
    fun `resolveDisplayValue_skips_type_default_when_columnType_is_null`() {
        val result = Prism.resolveDisplayValue(
            tableName = "users",
            columnName = "unknown_column",
            rawValue = "some_value",
            columnType = null
        )
        // Without type hint and no overrides, should return raw value
        result.shouldBe("some_value")
    }

    @Test
    fun `resolveDisplayValue_skips_type_default_when_columnType_is_auto`() {
        val result = Prism.resolveDisplayValue(
            tableName = "users",
            columnName = "unknown_column",
            rawValue = "some_value",
            columnType = PrismColumnType.AUTO
        )
        // AUTO is not a valid type for formatting
        result.shouldBe("some_value")
    }

    // ============ CONFIGURATION BEHAVIOR ============

    @Test
    fun `resolveDisplayValue_respects_formatting_config_changes`() {
        val customConfig = UiValueFormattingConfig(
            locale = Locale.US,
            zoneId = ZoneId.of("UTC"),
            dateStyle = FormatStyle.SHORT,
            timeStyle = FormatStyle.SHORT,
            trueLabel = "Yes",
            falseLabel = "No"
        )
        Prism.uiValueFormattingConfig = customConfig

        val boolResult = Prism.resolveDisplayValue(
            tableName = "users",
            columnName = "is_active",
            rawValue = "true",
            columnType = PrismColumnType.BOOLEAN
        )
        boolResult.shouldBe("Yes")
    }

    // ============ EXCEPTION SAFETY ============

    @Test
    fun `resolveDisplayValue_fallback_to_raw_on_formatter_exception`() {
        val faultyRegistry = object : UiValueFormatterRegistry {
            override fun formatterFor(tableName: String, columnName: String): UiValueFormatter? = null
            override fun formatterForTable(tableName: String): UiValueFormatter? = null
            override fun formatterForType(type: PrismColumnType): UiValueFormatter? {
                return UiValueFormatter { _ ->
                    throw RuntimeException("Formatter error")
                }
            }
        }

        Prism.uiValueFormatterRegistry = faultyRegistry

        val result = Prism.resolveDisplayValue(
            tableName = "data",
            columnName = "value",
            rawValue = "test_value",
            columnType = PrismColumnType.DATE
        )
        // Should fallback to raw value
        result.shouldBe("test_value")
    }

    // ============ REGISTRY SWAP ============

    @Test
    fun `resolveDisplayValue_uses_swapped_registry_immediately`() {
        val customRegistry = object : UiValueFormatterRegistry {
            override fun formatterFor(tableName: String, columnName: String): UiValueFormatter? = null
            override fun formatterForTable(tableName: String): UiValueFormatter? = null
            override fun formatterForType(type: PrismColumnType): UiValueFormatter? {
                return UiValueFormatter { _ -> "CUSTOM_FORMAT" }
            }
        }

        Prism.uiValueFormatterRegistry = customRegistry

        val result = Prism.resolveDisplayValue(
            tableName = "any",
            columnName = "any",
            rawValue = "any_value",
            columnType = PrismColumnType.TEXT
        )
        result.shouldBe("CUSTOM_FORMAT")
    }

    // ============ RESET BEHAVIOR ============

    @Test
    fun `resolveDisplayValue_after_reset_uses_default_formatters`() {
        // First, swap to a custom registry
        val customRegistry = object : UiValueFormatterRegistry {
            override fun formatterFor(tableName: String, columnName: String): UiValueFormatter? = null
            override fun formatterForTable(tableName: String): UiValueFormatter? = null
            override fun formatterForType(type: PrismColumnType): UiValueFormatter? {
                return UiValueFormatter { _ -> "CUSTOM" }
            }
        }
        Prism.uiValueFormatterRegistry = customRegistry

        // Verify custom registry is used
        var result = Prism.resolveDisplayValue(
            tableName = "test",
            columnName = "test",
            rawValue = "value",
            columnType = PrismColumnType.TEXT
        )
        result.shouldBe("CUSTOM")

        // Reset
        Prism.reset()

        // After reset, should use default formatters
        result = Prism.resolveDisplayValue(
            tableName = "users",
            columnName = "name",
            rawValue = "John",
            columnType = PrismColumnType.TEXT
        )
        result.shouldBe("John")
    }

    @Test
    fun `reset_restores_default_formatting_config`() {
        // Change config
        val customConfig = UiValueFormattingConfig(
            trueLabel = "Custom True"
        )
        Prism.uiValueFormattingConfig = customConfig

        // Verify it's changed
        var result = Prism.resolveDisplayValue(
            tableName = "users",
            columnName = "flag",
            rawValue = "true",
            columnType = PrismColumnType.BOOLEAN
        )
        result.shouldBe("Custom True")

        // Reset
        Prism.reset()

        // After reset, should use default config
        result = Prism.resolveDisplayValue(
            tableName = "users",
            columnName = "flag",
            rawValue = "true",
            columnType = PrismColumnType.BOOLEAN
        )
        result.shouldBe("True")
    }

    // ============ COLUMN/TABLE OVERRIDE PRECEDENCE ============

    @Test
    fun `resolveDisplayValue_prefers_column_override_over_type_default`() {
        val registryWithColumnOverride = object : UiValueFormatterRegistry {
            override fun formatterFor(tableName: String, columnName: String): UiValueFormatter? {
                if (tableName == "users" && columnName == "age") {
                    return UiValueFormatter { "AGE_OVERRIDE" }
                }
                return null
            }

            override fun formatterForTable(tableName: String): UiValueFormatter? = null
            override fun formatterForType(type: PrismColumnType): UiValueFormatter? {
                return UiValueFormatter { "TYPE_DEFAULT" }
            }
        }

        Prism.uiValueFormatterRegistry = registryWithColumnOverride

        val result = Prism.resolveDisplayValue(
            tableName = "users",
            columnName = "age",
            rawValue = "25",
            columnType = PrismColumnType.NUMBER
        )
        result.shouldBe("AGE_OVERRIDE")
    }

    @Test
    fun `resolveDisplayValue_prefers_table_override_over_type_default`() {
        val registryWithTableOverride = object : UiValueFormatterRegistry {
            override fun formatterFor(tableName: String, columnName: String): UiValueFormatter? = null

            override fun formatterForTable(tableName: String): UiValueFormatter? {
                if (tableName == "special_table") {
                    return UiValueFormatter { "TABLE_OVERRIDE" }
                }
                return null
            }

            override fun formatterForType(type: PrismColumnType): UiValueFormatter? {
                return UiValueFormatter { "TYPE_DEFAULT" }
            }
        }

        Prism.uiValueFormatterRegistry = registryWithTableOverride

        val result = Prism.resolveDisplayValue(
            tableName = "special_table",
            columnName = "any_column",
            rawValue = "any_value",
            columnType = PrismColumnType.NUMBER
        )
        result.shouldBe("TABLE_OVERRIDE")
    }

    @Test
    fun `resolveDisplayValue_column_override_precedence_over_table_override`() {
        val registryWithBoth = object : UiValueFormatterRegistry {
            override fun formatterFor(tableName: String, columnName: String): UiValueFormatter? {
                if (tableName == "users" && columnName == "special_field") {
                    return UiValueFormatter { "COLUMN_OVERRIDE" }
                }
                return null
            }

            override fun formatterForTable(tableName: String): UiValueFormatter? {
                if (tableName == "users") {
                    return UiValueFormatter { "TABLE_OVERRIDE" }
                }
                return null
            }

            override fun formatterForType(type: PrismColumnType): UiValueFormatter? {
                return UiValueFormatter { "TYPE_DEFAULT" }
            }
        }

        Prism.uiValueFormatterRegistry = registryWithBoth

        val result = Prism.resolveDisplayValue(
            tableName = "users",
            columnName = "special_field",
            rawValue = "any_value",
            columnType = PrismColumnType.TEXT
        )
        result.shouldBe("COLUMN_OVERRIDE")
    }

    @Test
    fun `resolveDisplayValue_uses_column_override_when_no_type_hint`() {
        val registryWithColumnOverride = object : UiValueFormatterRegistry {
            override fun formatterFor(tableName: String, columnName: String): UiValueFormatter? {
                if (tableName == "users" && columnName == "custom_field") {
                    return UiValueFormatter { "COLUMN_OVERRIDE" }
                }
                return null
            }

            override fun formatterForTable(tableName: String): UiValueFormatter? = null
            override fun formatterForType(type: PrismColumnType): UiValueFormatter? {
                return UiValueFormatter { "TYPE_DEFAULT" }
            }
        }

        Prism.uiValueFormatterRegistry = registryWithColumnOverride

        val result = Prism.resolveDisplayValue(
            tableName = "users",
            columnName = "custom_field",
            rawValue = "value",
            columnType = null
        )
        result.shouldBe("COLUMN_OVERRIDE")
    }
}
