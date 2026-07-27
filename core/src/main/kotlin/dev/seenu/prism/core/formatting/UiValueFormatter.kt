package dev.seenu.prism.core.formatting

/**
 * Functional interface for formatting raw database values into display-friendly strings.
 *
 * Formatters are responsible for parsing and formatting values according to their
 * configuration and semantics. All formatting operations are exception-safe from the
 * caller's perspective: exceptions are caught internally, and the raw value is
 * returned as a fallback.
 *
 * ## Behavior contract
 *
 * - **Null input:** If [context].[rawValue][UiValueContext.rawValue] is `null`,
 *   this formatter MUST return `null` (never a placeholder string).
 *   The UI layer owns rendering the null placeholder ("—", empty, etc.).
 *
 * - **Parse/format failure:** If parsing or formatting fails for any reason,
 *   return the original raw value unchanged. Do not throw exceptions;
 *   they will be caught by [Prism.resolveDisplayValue] and logged as warnings.
 *
 * - **Performance:** Keep formatters lightweight and deterministic.
 *   Avoid allocations beyond necessary parsing and formatting work.
 *
 * ## Implementation guidelines
 *
 * ```kotlin
 * // Example: safe date formatter with fallback
 * UiValueFormatter { context ->
 *     context.rawValue?.let { raw ->
 *         try {
 *             val instant = Instant.ofEpochMilli(raw.toLong())
 *             // format instant using config...
 *         } catch (e: Exception) {
 *             raw // fallback to raw value
 *         }
 *     }
 * }
 * ```
 *
 * @see UiValueContext
 * @see UiValueFormatterRegistry
 */
fun interface UiValueFormatter {
    /**
     * Formats a raw database value in the given context into a display string.
     *
     * @param context The formatting context containing table, column, raw value, and type.
     * @return A formatted display string, the original raw value if formatting fails,
     *         or `null` if the input is `null`.
     */
    fun format(context: UiValueContext): String?
}
