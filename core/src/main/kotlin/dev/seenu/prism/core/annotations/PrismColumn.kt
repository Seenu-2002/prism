package dev.seenu.prism.core.annotations

/**
 * Configures how a Room entity column is treated by Prism analytics.
 *
 * Use this annotation to customize column display names, override automatic type
 * detection, or hide columns from the analytics UI entirely.
 *
 * @property displayName Optional human-readable name for this column. If empty,
 *   the field name is used with camelCase-to-title conversion applied automatically.
 * @property type The [PrismColumnType] to use for this column. Defaults to [PrismColumnType.AUTO],
 *   which infers the type from the Kotlin/Room type.
 * @property hidden When true, this column is excluded from Prism analytics entirely.
 *   Useful for internal IDs or sensitive fields that should not appear in charts.
 *
 * @sample dev.seenu.prism.core.annotations.PrismColumnSample
 */
@Target(AnnotationTarget.FIELD, AnnotationTarget.PROPERTY)
@Retention(AnnotationRetention.RUNTIME)
annotation class PrismColumn(
    val displayName: String = "",
    val type: PrismColumnType = PrismColumnType.AUTO,
    val hidden: Boolean = false
)
