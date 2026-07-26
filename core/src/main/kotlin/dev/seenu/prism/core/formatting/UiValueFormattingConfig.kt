package dev.seenu.prism.core.formatting

import java.time.ZoneId
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Configuration for display value formatting across all UI surfaces.
 *
 * [UiValueFormattingConfig] controls how raw database values are transformed into
 * human-readable display strings. It is owned by `:core` and is process-wide,
 * similar to [Prism.uiValueFormatterRegistry].
 *
 * The default configuration uses the device's current locale and timezone:
 * ```kotlin
 * UiValueFormattingConfig(
 *     locale = Locale.getDefault(),
 *     zoneId = ZoneId.systemDefault(),
 *     dateStyle = FormatStyle.MEDIUM,
 *     timeStyle = FormatStyle.SHORT,
 *     useGroupingForNumbers = true,
 *     maxFractionDigits = 2,
 *     trueLabel = "True",
 *     falseLabel = "False"
 * )
 * ```
 *
 * Apps may override this configuration at runtime to customize formatting behavior:
 * ```kotlin
 * Prism.uiValueFormattingConfig = UiValueFormattingConfig(
 *     locale = Locale.FRANCE,
 *     trueLabel = "Oui",
 *     falseLabel = "Non"
 * )
 * ```
 *
 * ## Thread safety
 *
 * The active configuration is swapped atomically via [Prism.uiValueFormattingConfig].
 * Formatters may cache this configuration during initialization (e.g., in
 * [DefaultUiValueFormatterRegistry]), or access it dynamically for each format call.
 * Either approach is safe as long as reads are consistent within a single format operation.
 *
 * @property locale Locale for date/time and number formatting (default: `Locale.getDefault()`).
 * @property zoneId Timezone for interpreting and displaying date/time values
 *                  (default: `ZoneId.systemDefault()`).
 * @property dateStyle [FormatStyle] for date components in date/time formatting
 *                     (default: `FormatStyle.MEDIUM`).
 * @property timeStyle [FormatStyle] for time components in date/time formatting
 *                     (default: `FormatStyle.SHORT`).
 * @property useGroupingForNumbers Whether to use grouping separators in number formatting
 *                                 (default: `true`, e.g., "1,000" instead of "1000").
 * @property maxFractionDigits Maximum number of fractional digits for number formatting
 *                             (default: `2`).
 * @property trueLabel Display label for boolean `true` values (default: `"True"`).
 * @property falseLabel Display label for boolean `false` values (default: `"False"`).
 *
 * @see Prism.uiValueFormattingConfig
 * @see Prism.reset
 */
data class UiValueFormattingConfig(
    val locale: Locale = Locale.getDefault(),
    val zoneId: ZoneId = ZoneId.systemDefault(),
    val dateStyle: FormatStyle = FormatStyle.MEDIUM,
    val timeStyle: FormatStyle = FormatStyle.SHORT,
    val useGroupingForNumbers: Boolean = true,
    val maxFractionDigits: Int = 2,
    val trueLabel: String = "True",
    val falseLabel: String = "False"
)
