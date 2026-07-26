package dev.seenu.prism.core.formatting

import dev.seenu.prism.core.Prism
import dev.seenu.prism.core.annotations.PrismColumnType
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Default implementation of [UiValueFormatterRegistry] with built-in formatters
 * for DATE, NUMBER, BOOLEAN, and TEXT column types.
 *
 * This registry is always available and provides sensible defaults based on
 * a [UiValueFormattingConfig]. Apps may wrap or replace this registry with
 * custom override behavior (e.g., to add column-specific formatters or
 * to customize type defaults).
 *
 * ## Type defaults
 *
 * - **DATE:** Parses raw dates in order of precedence:
 *   1. Epoch milliseconds (integer string)
 *   2. Epoch seconds (integer string, converted to millis)
 *   3. ISO-8601 OffsetDateTime (preserves timezone offset)
 *   4. ISO-8601 Instant (UTC instant)
 *   5. ISO-8601 LocalDateTime (interpreted in configured timezone)
 *   6. ISO-8601 LocalDate (interpreted as start-of-day in configured timezone)
 *   Falls back to raw value if no parse succeeds.
 *
 * - **NUMBER:** Formats parsed numbers respecting [UiValueFormattingConfig.useGroupingForNumbers]
 *   and [UiValueFormattingConfig.maxFractionDigits]. Returns raw value if parsing fails
 *   or if the value is NaN or Infinity.
 *
 * - **BOOLEAN:** Maps token strings to labels:
 *   - True: "true", "1", "yes", "y" (case-insensitive)
 *   - False: "false", "0", "no", "n" (case-insensitive)
 *   - Unknown tokens fall back to raw value
 *   Labels are configurable via [UiValueFormattingConfig.trueLabel] and
 *   [UiValueFormattingConfig.falseLabel].
 *
 * - **TEXT:** Identity mapping; raw value is returned unchanged.
 *
 * ## Exception safety
 *
 * All formatters wrap parsing and formatting logic in try-catch blocks.
 * If any exception occurs, the formatter returns the original raw value unchanged.
 * The caller ([Prism.resolveDisplayValue]) logs warnings for unexpected exceptions.
 *
 * @see UiValueFormatterRegistry
 * @see UiValueFormatter
 * @see UiValueFormattingConfig
 */
class DefaultUiValueFormatterRegistry : UiValueFormatterRegistry {

    override fun formatterFor(tableName: String, columnName: String): UiValueFormatter? = null

    override fun formatterForTable(tableName: String): UiValueFormatter? = null

    override fun formatterForType(type: PrismColumnType): UiValueFormatter? {
        return when (type) {
            PrismColumnType.DATE -> createDateFormatter()
            PrismColumnType.NUMBER -> createNumberFormatter()
            PrismColumnType.BOOLEAN -> createBooleanFormatter()
            PrismColumnType.TEXT -> createTextFormatter()
            PrismColumnType.AUTO -> null
        }
    }

    private fun createDateFormatter(): UiValueFormatter = UiValueFormatter { context ->
        context.rawValue?.let { raw ->
            try {
                parseDateValue(raw)?.let { instant ->
                    formatInstant(instant)
                } ?: raw
            } catch (e: Exception) {
                raw
            }
        }
    }

    private fun createNumberFormatter(): UiValueFormatter = UiValueFormatter { context ->
        context.rawValue?.let { raw ->
            try {
                val value = raw.toDouble()
                if (value.isNaN() || value.isInfinite()) {
                    raw
                } else {
                    formatNumber(value)
                }
            } catch (e: Exception) {
                raw
            }
        }
    }

    private fun createBooleanFormatter(): UiValueFormatter = UiValueFormatter { context ->
        context.rawValue?.let { raw ->
            parseBooleanValue(raw)?.let { boolValue ->
                val config = Prism.uiValueFormattingConfig
                if (boolValue) config.trueLabel else config.falseLabel
            } ?: raw
        }
    }

    private fun createTextFormatter(): UiValueFormatter = UiValueFormatter { context ->
        context.rawValue
    }

    /**
     * Attempts to parse a date string in the following order:
     * 1. Epoch milliseconds (Long, values typically 1e12-1e13 for recent dates)
     * 2. Epoch seconds (Long, values typically 1e9-1e10 for recent dates)
     * 3. ISO-8601 datetime strings (in order):
     *    - OffsetDateTime (e.g., "2021-01-01T00:00:00+05:00")
     *    - Instant (e.g., "2021-01-01T00:00:00Z")
     *    - LocalDateTime (interpreted in configured timezone)
     *    - LocalDate (start-of-day in configured timezone)
     *
     * Parse order uses strict precedence: heuristic to distinguish millis from seconds,
     * then try millis with safe bounds, then try seconds as fallback.
     *
     * @param raw The raw date string.
     * @return An Instant if parsing succeeds, or null if all formats fail.
     */
    private fun parseDateValue(raw: String): Instant? {
        raw.toLongOrNull()?.let { valueAsLong ->
            // Heuristic to distinguish epoch millis from epoch seconds:
            // - Epoch millis for 2021-01-01: ~1.6e12
            // - Epoch seconds for 2021-01-01: ~1.6e9
            // Use 1e10 as the threshold: values >= 1e10 are likely millis, < 1e10 are likely seconds
            
            if (valueAsLong >= 1e10.toLong()) {
                // Treat as epoch milliseconds (typical range: 1e12 - 1e13)
                try {
                    return Instant.ofEpochMilli(valueAsLong)
                } catch (e: Exception) {
                    // Fall through to seconds
                }
            }
            
            // Treat as epoch seconds
            if (valueAsLong >= 0) {
                try {
                    return Instant.ofEpochSecond(valueAsLong)
                } catch (e: Exception) {
                    // Continue to ISO-8601 formats
                }
            }
        }

        // 3. Try ISO-8601 OffsetDateTime
        try {
            return OffsetDateTime.parse(raw).toInstant()
        } catch (e: Exception) {
            // Continue
        }

        // 4. Try ISO-8601 Instant
        try {
            return Instant.parse(raw)
        } catch (e: Exception) {
            // Continue
        }

        val config = Prism.uiValueFormattingConfig

        // 5. Try ISO-8601 LocalDateTime (interpreted in configured timezone)
        try {
            val ldt = LocalDateTime.parse(raw)
            return ldt.atZone(config.zoneId).toInstant()
        } catch (e: Exception) {
            // Continue
        }

        // 6. Try ISO-8601 LocalDate (interpreted as start-of-day in configured timezone)
        try {
            val ld = LocalDate.parse(raw)
            return ld.atStartOfDay(config.zoneId).toInstant()
        } catch (e: Exception) {
            // Continue
        }

        return null
    }

    /**
     * Formats an Instant into a localized date/time string.
     *
     * @param instant The instant to format.
     * @return A formatted date/time string using configured date and time styles.
     */
    private fun formatInstant(instant: Instant): String {
        val config = Prism.uiValueFormattingConfig
        val zdt = instant.atZone(config.zoneId)
        val formatter = DateTimeFormatter.ofLocalizedDateTime(config.dateStyle, config.timeStyle)
            .withLocale(config.locale)
        return zdt.format(formatter)
    }

    /**
     * Formats a Double value as a localized number string.
     *
     * Respects [UiValueFormattingConfig.useGroupingForNumbers] and [UiValueFormattingConfig.maxFractionDigits].
     *
     * @param value The numeric value to format.
     * @return A formatted number string.
     */
    private fun formatNumber(value: Double): String {
        val config = Prism.uiValueFormattingConfig
        val nf = NumberFormat.getInstance(config.locale)
        nf.isGroupingUsed = config.useGroupingForNumbers
        nf.maximumFractionDigits = config.maxFractionDigits
        return nf.format(value)
    }

    /**
     * Attempts to parse a boolean token string.
     *
     * Truthy tokens: "true", "1", "yes", "y" (case-insensitive)
     * Falsy tokens: "false", "0", "no", "n" (case-insensitive)
     *
     * @param raw The raw boolean string.
     * @return `true` or `false` if the token matches a known value, or `null` if unknown.
     */
    private fun parseBooleanValue(raw: String): Boolean? {
        val lower = raw.lowercase()
        return when (lower) {
            "true", "1", "yes", "y" -> true
            "false", "0", "no", "n" -> false
            else -> null
        }
    }
}
