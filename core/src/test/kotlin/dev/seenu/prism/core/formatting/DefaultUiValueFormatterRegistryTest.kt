package dev.seenu.prism.core.formatting

import dev.seenu.prism.core.Prism
import dev.seenu.prism.core.annotations.PrismColumnType
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.FormatStyle
import java.util.Locale

class DefaultUiValueFormatterRegistryTest {

    private lateinit var registry: UiValueFormatterRegistry

    @BeforeEach
    fun setUp() {
        Prism.reset()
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
        registry = DefaultUiValueFormatterRegistry()
    }

    // ============ NULL HANDLING ============

    @Test
    fun `null_raw_value_returns_null`() {
        val context = UiValueContext(
            tableName = "users",
            columnName = "name",
            rawValue = null,
            columnType = PrismColumnType.TEXT
        )
        val formatter = registry.formatterForType(PrismColumnType.TEXT)!!
        formatter.format(context).shouldBeNull()
    }

    // ============ DATE PARSING TESTS ============

    @Test
    fun `date_parser_accepts_epoch_millis`() {
        val context = UiValueContext(
            tableName = "events",
            columnName = "timestamp",
            rawValue = "1609459200000", // 2021-01-01 00:00:00 UTC
            columnType = PrismColumnType.DATE
        )
        val formatter = registry.formatterForType(PrismColumnType.DATE)!!
        val result = formatter.format(context)
        result.shouldBe("Jan 1, 2021, 12:00 AM")
    }

    @Test
    fun `date_parser_accepts_epoch_seconds`() {
        val context = UiValueContext(
            tableName = "events",
            columnName = "created_at",
            rawValue = "1609459200", // 2021-01-01 00:00:00 UTC
            columnType = PrismColumnType.DATE
        )
        val formatter = registry.formatterForType(PrismColumnType.DATE)!!
        val result = formatter.format(context)
        result.shouldBe("Jan 1, 2021, 12:00 AM")
    }

    @Test
    fun `date_parser_accepts_iso_instant`() {
        val context = UiValueContext(
            tableName = "events",
            columnName = "timestamp",
            rawValue = "2021-01-01T00:00:00Z",
            columnType = PrismColumnType.DATE
        )
        val formatter = registry.formatterForType(PrismColumnType.DATE)!!
        val result = formatter.format(context)
        result.shouldBe("Jan 1, 2021, 12:00 AM")
    }

    @Test
    fun `date_parser_accepts_iso_offset_datetime`() {
        val context = UiValueContext(
            tableName = "events",
            columnName = "timestamp",
            rawValue = "2021-01-01T00:00:00+05:00",
            columnType = PrismColumnType.DATE
        )
        val formatter = registry.formatterForType(PrismColumnType.DATE)!!
        val result = formatter.format(context)
        // Should be converted to UTC and displayed (2021-01-01T00:00:00+05:00 = 2020-12-31T19:00:00 UTC)
        result.shouldBe("Dec 31, 2020, 7:00 PM")
    }

    @Test
    fun `date_parser_accepts_iso_local_datetime`() {
        val context = UiValueContext(
            tableName = "events",
            columnName = "timestamp",
            rawValue = "2021-01-01T10:30:45",
            columnType = PrismColumnType.DATE
        )
        val formatter = registry.formatterForType(PrismColumnType.DATE)!!
        val result = formatter.format(context)
        result.shouldBe("Jan 1, 2021, 10:30 AM")
    }

    @Test
    fun `date_parser_accepts_iso_local_date`() {
        val context = UiValueContext(
            tableName = "events",
            columnName = "date",
            rawValue = "2021-01-01",
            columnType = PrismColumnType.DATE
        )
        val formatter = registry.formatterForType(PrismColumnType.DATE)!!
        val result = formatter.format(context)
        result.shouldBe("Jan 1, 2021, 12:00 AM")
    }

    @Test
    fun `date_parser_fallback_to_raw_on_invalid_format`() {
        val context = UiValueContext(
            tableName = "events",
            columnName = "timestamp",
            rawValue = "not-a-date",
            columnType = PrismColumnType.DATE
        )
        val formatter = registry.formatterForType(PrismColumnType.DATE)!!
        formatter.format(context).shouldBe("not-a-date")
    }

    @Test
    fun `date_parser_fallback_to_raw_on_invalid_epoch`() {
        val context = UiValueContext(
            tableName = "events",
            columnName = "timestamp",
            rawValue = "not-a-number",
            columnType = PrismColumnType.DATE
        )
        val formatter = registry.formatterForType(PrismColumnType.DATE)!!
        formatter.format(context).shouldBe("not-a-number")
    }

    // ============ NUMBER PARSING TESTS ============

    @Test
    fun `number_formatter_formats_integer`() {
        val context = UiValueContext(
            tableName = "sales",
            columnName = "quantity",
            rawValue = "1000",
            columnType = PrismColumnType.NUMBER
        )
        val formatter = registry.formatterForType(PrismColumnType.NUMBER)!!
        formatter.format(context).shouldBe("1,000")
    }

    @Test
    fun `number_formatter_formats_decimal_with_grouping`() {
        val context = UiValueContext(
            tableName = "sales",
            columnName = "amount",
            rawValue = "1234.5678",
            columnType = PrismColumnType.NUMBER
        )
        val formatter = registry.formatterForType(PrismColumnType.NUMBER)!!
        formatter.format(context).shouldBe("1,234.57")
    }

    @Test
    fun `number_formatter_respects_grouping_config`() {
        val noGroupConfig = UiValueFormattingConfig(
            useGroupingForNumbers = false,
            maxFractionDigits = 2
        )
        Prism.uiValueFormattingConfig = noGroupConfig
        val registryNoGroup = DefaultUiValueFormatterRegistry()
        val context = UiValueContext(
            tableName = "sales",
            columnName = "amount",
            rawValue = "1234.5678",
            columnType = PrismColumnType.NUMBER
        )
        val formatter = registryNoGroup.formatterForType(PrismColumnType.NUMBER)!!
        formatter.format(context).shouldBe("1234.57")
    }

    @Test
    fun `number_formatter_handles_negative_values`() {
        val context = UiValueContext(
            tableName = "accounts",
            columnName = "balance",
            rawValue = "-1234.56",
            columnType = PrismColumnType.NUMBER
        )
        val formatter = registry.formatterForType(PrismColumnType.NUMBER)!!
        formatter.format(context).shouldBe("-1,234.56")
    }

    @Test
    fun `number_formatter_fallback_on_nan`() {
        val context = UiValueContext(
            tableName = "data",
            columnName = "value",
            rawValue = "NaN",
            columnType = PrismColumnType.NUMBER
        )
        val formatter = registry.formatterForType(PrismColumnType.NUMBER)!!
        formatter.format(context).shouldBe("NaN")
    }

    @Test
    fun `number_formatter_fallback_on_infinity`() {
        val context = UiValueContext(
            tableName = "data",
            columnName = "value",
            rawValue = "Infinity",
            columnType = PrismColumnType.NUMBER
        )
        val formatter = registry.formatterForType(PrismColumnType.NUMBER)!!
        formatter.format(context).shouldBe("Infinity")
    }

    @Test
    fun `number_formatter_fallback_on_invalid_text`() {
        val context = UiValueContext(
            tableName = "data",
            columnName = "value",
            rawValue = "not-a-number",
            columnType = PrismColumnType.NUMBER
        )
        val formatter = registry.formatterForType(PrismColumnType.NUMBER)!!
        formatter.format(context).shouldBe("not-a-number")
    }

    @Test
    fun `number_formatter_handles_scientific_notation`() {
        val context = UiValueContext(
            tableName = "physics",
            columnName = "distance",
            rawValue = "1.23e-4",
            columnType = PrismColumnType.NUMBER
        )
        val formatter = registry.formatterForType(PrismColumnType.NUMBER)!!
        val result = formatter.format(context)
        // Should parse and format the scientific notation value (1.23e-4 = 0.000123 rounds to 0 with 2 fractions)
        result.shouldBe("0")
    }

    // ============ BOOLEAN PARSING TESTS ============

    @Test
    fun `boolean_formatter_maps_true_token`() {
        val context = UiValueContext(
            tableName = "users",
            columnName = "is_active",
            rawValue = "true",
            columnType = PrismColumnType.BOOLEAN
        )
        val formatter = registry.formatterForType(PrismColumnType.BOOLEAN)!!
        formatter.format(context).shouldBe("True")
    }

    @Test
    fun `boolean_formatter_maps_1_token_to_true`() {
        val context = UiValueContext(
            tableName = "users",
            columnName = "is_active",
            rawValue = "1",
            columnType = PrismColumnType.BOOLEAN
        )
        val formatter = registry.formatterForType(PrismColumnType.BOOLEAN)!!
        formatter.format(context).shouldBe("True")
    }

    @Test
    fun `boolean_formatter_maps_yes_token_to_true`() {
        val context = UiValueContext(
            tableName = "users",
            columnName = "has_permission",
            rawValue = "yes",
            columnType = PrismColumnType.BOOLEAN
        )
        val formatter = registry.formatterForType(PrismColumnType.BOOLEAN)!!
        formatter.format(context).shouldBe("True")
    }

    @Test
    fun `boolean_formatter_maps_y_token_to_true`() {
        val context = UiValueContext(
            tableName = "users",
            columnName = "has_permission",
            rawValue = "y",
            columnType = PrismColumnType.BOOLEAN
        )
        val formatter = registry.formatterForType(PrismColumnType.BOOLEAN)!!
        formatter.format(context).shouldBe("True")
    }

    @Test
    fun `boolean_formatter_is_case_insensitive_for_true`() {
        val context = UiValueContext(
            tableName = "users",
            columnName = "is_active",
            rawValue = "TRUE",
            columnType = PrismColumnType.BOOLEAN
        )
        val formatter = registry.formatterForType(PrismColumnType.BOOLEAN)!!
        formatter.format(context).shouldBe("True")
    }

    @Test
    fun `boolean_formatter_maps_false_token`() {
        val context = UiValueContext(
            tableName = "users",
            columnName = "is_active",
            rawValue = "false",
            columnType = PrismColumnType.BOOLEAN
        )
        val formatter = registry.formatterForType(PrismColumnType.BOOLEAN)!!
        formatter.format(context).shouldBe("False")
    }

    @Test
    fun `boolean_formatter_maps_0_token_to_false`() {
        val context = UiValueContext(
            tableName = "users",
            columnName = "is_active",
            rawValue = "0",
            columnType = PrismColumnType.BOOLEAN
        )
        val formatter = registry.formatterForType(PrismColumnType.BOOLEAN)!!
        formatter.format(context).shouldBe("False")
    }

    @Test
    fun `boolean_formatter_maps_no_token_to_false`() {
        val context = UiValueContext(
            tableName = "users",
            columnName = "has_permission",
            rawValue = "no",
            columnType = PrismColumnType.BOOLEAN
        )
        val formatter = registry.formatterForType(PrismColumnType.BOOLEAN)!!
        formatter.format(context).shouldBe("False")
    }

    @Test
    fun `boolean_formatter_maps_n_token_to_false`() {
        val context = UiValueContext(
            tableName = "users",
            columnName = "has_permission",
            rawValue = "n",
            columnType = PrismColumnType.BOOLEAN
        )
        val formatter = registry.formatterForType(PrismColumnType.BOOLEAN)!!
        formatter.format(context).shouldBe("False")
    }

    @Test
    fun `boolean_formatter_is_case_insensitive_for_false`() {
        val context = UiValueContext(
            tableName = "users",
            columnName = "is_active",
            rawValue = "FALSE",
            columnType = PrismColumnType.BOOLEAN
        )
        val formatter = registry.formatterForType(PrismColumnType.BOOLEAN)!!
        formatter.format(context).shouldBe("False")
    }

    @Test
    fun `boolean_formatter_fallback_to_raw_on_unknown_token`() {
        val context = UiValueContext(
            tableName = "users",
            columnName = "is_active",
            rawValue = "maybe",
            columnType = PrismColumnType.BOOLEAN
        )
        val formatter = registry.formatterForType(PrismColumnType.BOOLEAN)!!
        formatter.format(context).shouldBe("maybe")
    }

    @Test
    fun `boolean_formatter_respects_custom_labels`() {
        val customConfig = UiValueFormattingConfig(
            trueLabel = "Enabled",
            falseLabel = "Disabled"
        )
        Prism.uiValueFormattingConfig = customConfig
        val registryCustom = DefaultUiValueFormatterRegistry()
        val contextTrue = UiValueContext(
            tableName = "users",
            columnName = "is_active",
            rawValue = "true",
            columnType = PrismColumnType.BOOLEAN
        )
        val contextFalse = UiValueContext(
            tableName = "users",
            columnName = "is_active",
            rawValue = "false",
            columnType = PrismColumnType.BOOLEAN
        )
        val formatter = registryCustom.formatterForType(PrismColumnType.BOOLEAN)!!
        formatter.format(contextTrue).shouldBe("Enabled")
        formatter.format(contextFalse).shouldBe("Disabled")
    }

    // ============ TEXT PARSING TESTS ============

    @Test
    fun `text_formatter_returns_raw_value`() {
        val context = UiValueContext(
            tableName = "users",
            columnName = "name",
            rawValue = "John Doe",
            columnType = PrismColumnType.TEXT
        )
        val formatter = registry.formatterForType(PrismColumnType.TEXT)!!
        formatter.format(context).shouldBe("John Doe")
    }

    @Test
    fun `text_formatter_preserves_empty_string`() {
        val context = UiValueContext(
            tableName = "users",
            columnName = "description",
            rawValue = "",
            columnType = PrismColumnType.TEXT
        )
        val formatter = registry.formatterForType(PrismColumnType.TEXT)!!
        formatter.format(context).shouldBe("")
    }

    @Test
    fun `text_formatter_preserves_whitespace_string`() {
        val context = UiValueContext(
            tableName = "users",
            columnName = "notes",
            rawValue = "   ",
            columnType = PrismColumnType.TEXT
        )
        val formatter = registry.formatterForType(PrismColumnType.TEXT)!!
        formatter.format(context).shouldBe("   ")
    }

    // ============ REGISTRY LOOKUP TESTS ============

    @Test
    fun `registry_returns_formatter_for_type_date`() {
        registry.formatterForType(PrismColumnType.DATE).shouldNotBe(null)
    }

    @Test
    fun `registry_returns_formatter_for_type_number`() {
        registry.formatterForType(PrismColumnType.NUMBER).shouldNotBe(null)
    }

    @Test
    fun `registry_returns_formatter_for_type_boolean`() {
        registry.formatterForType(PrismColumnType.BOOLEAN).shouldNotBe(null)
    }

    @Test
    fun `registry_returns_formatter_for_type_text`() {
        registry.formatterForType(PrismColumnType.TEXT).shouldNotBe(null)
    }

    @Test
    fun `registry_column_override_returns_null_when_not_set`() {
        registry.formatterFor("users", "name").shouldBeNull()
    }

    @Test
    fun `registry_table_override_returns_null_when_not_set`() {
        registry.formatterForTable("users").shouldBeNull()
    }
}
